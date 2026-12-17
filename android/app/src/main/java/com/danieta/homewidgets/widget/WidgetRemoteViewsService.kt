package com.danieta.homewidgets.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.view.View
import android.os.Build
import android.util.TypedValue
import android.util.Log
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.R
import com.danieta.homewidgets.data.EntityStateEntity
import com.danieta.homewidgets.model.CollectionDocument
import com.danieta.homewidgets.model.CollectionItem
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

class WidgetRemoteViewsService : RemoteViewsService() {
    private data class Row(val item: CollectionItem, val state: EntityStateEntity?)

    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(
        intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1),
        intent.getStringExtra(EXTRA_SECTION_ID),
    )
    private inner class Factory(private val widgetId: Int, private val sectionId: String?) : RemoteViewsFactory {
        private var items: List<Row> = emptyList()
        private var appearance = WidgetAppearance()
        private var collectionId = "unknown"
        private var stateSnapshots: Map<String, StateSnapshot> = emptyMap()
        private var entityGroups: Map<String, List<String>> = emptyMap()
        override fun onCreate() = Unit
        override fun onDataSetChanged() { runBlocking {
            val services = (application as DanietaApplication).services
            val binding = services.database.dao().widget(widgetId) ?: return@runBlocking
            collectionId = binding.collectionId
            val collection = services.database.dao().collection(binding.collectionId) ?: return@runBlocking
            val document = services.json.decodeFromString<CollectionDocument>(collection.payloadJson)
            val local = runCatching { services.json.decodeFromString<Map<String, JsonElement>>(binding.appearanceJson) }.getOrDefault(emptyMap())
            val source = if (sectionId != null && document.type == "composite") {
                val documents = services.database.dao().collections().mapNotNull { entity ->
                    runCatching { services.json.decodeFromString<CollectionDocument>(entity.payloadJson) }.getOrNull()?.let { entity.id to it }
                }.toMap()
                CompositeCollectionResolver.resolve(document, documents, local).firstOrNull { it.id == sectionId }
            } else null
            val sourceItems = source?.items ?: document.items
            val sourceAppearance = source?.appearance ?: document.appearance
            val sourceName = source?.name ?: collection.name
            entityGroups = source?.entityGroups ?: document.entityGroups
            appearance = WidgetPresentation.resolvedLayout(WidgetPresentation.appearance(sourceAppearance, if (source == null) local else emptyMap()), sourceItems, sourceName)
            val sorted = sourceItems.sortedBy { it.position }
            val dependencyIds = sorted.flatMap { DynamicStateEvaluator.dependencies(it.overrides, entityGroups) }
            val states = services.database.dao().states((sorted.map { it.entityId } + dependencyIds).distinct()).associateBy { it.entityId }
            stateSnapshots = states.mapValues { (_, value) ->
                StateSnapshot(value.state, runCatching { services.json.parseToJsonElement(value.attributesJson).jsonObject }.getOrDefault(JsonObject(emptyMap())), value.lastUpdated, value.stale)
            }
            items = sorted.map { Row(it, states[it.entityId]) }
        } }
        override fun onDestroy() { items = emptyList() }
        override fun getCount() = items.size
        override fun getViewAt(position: Int): RemoteViews {
            val (item, state) = items[position]
            val services = (application as DanietaApplication).services
            val attributes = state?.attributesJson?.let { runCatching { services.json.parseToJsonElement(it).jsonObject }.getOrDefault(JsonObject(emptyMap())) } ?: JsonObject(emptyMap())
            val model = WidgetPresentation.item(item, state?.friendlyName ?: item.entityId, state?.state, attributes, appearance, WidgetActionReceiver.isPending(item.entityId), WidgetActionReceiver.hasSuccess(item.entityId), WidgetActionReceiver.hasError(item.entityId), state?.stale == true, stateSnapshots, entityGroups)
            model.dynamicDiagnostics?.let { Log.d("DynamicState", "entity=${item.entityId} $it") }
            appearance.controls(item.entityId, item.overrides)?.let { config ->
                return thermostatView(this@WidgetRemoteViewsService, model, appearance, Thermostat(config, state?.state, attributes, state?.stale == true), false) { view, op ->
                    val identity = WidgetActionIdentity(widgetId, collectionId, sectionId ?: WidgetActionIdentity.ROOT_SECTION, item.entityId, item.entityId, op)
                    view.setOnClickFillInIntent(R.id.thermo_part, identity.applyTo(Intent()))
                }
            }
            val layout = when (appearance.layout) {
                WidgetLayout.LIST -> R.layout.widget_item_list
                WidgetLayout.COVER_LIST -> R.layout.widget_item_cover
                WidgetLayout.DETAILED_GRID -> R.layout.widget_item_detailed
                WidgetLayout.COMPACT_GRID -> R.layout.widget_item_compact
                else -> R.layout.widget_item
            }
            return RemoteViews(packageName, layout).apply {
                val density = resources.displayMetrics.density
                fun px(dp: Int) = (dp * density).toInt()
                setViewPadding(R.id.item_card, px(appearance.itemPaddingDp), px(appearance.itemPaddingDp), px(appearance.itemPaddingDp), px(appearance.itemPaddingDp))
                setTextViewText(R.id.item_name, model.name)
                setViewVisibility(R.id.item_name, if (model.showName) View.VISIBLE else View.GONE)
                setTextViewText(R.id.item_state, model.secondaryText ?: model.stateText)
                val feedbackState = model.state in setOf(VisualState.UNAVAILABLE, VisualState.ERROR, VisualState.PROCESSING, VisualState.SUCCESS, VisualState.STALE)
                setViewVisibility(R.id.item_state, if (model.showState || model.secondaryText != null || feedbackState) View.VISIBLE else View.GONE)
                setTextColor(R.id.item_name, appearance.primaryText)
                setTextColor(R.id.item_state, appearance.secondaryText)
                setImageViewResource(R.id.item_icon, IconCatalog.resource(model.icon))
                setInt(R.id.item_icon, "setColorFilter", model.iconColor)
                setInt(R.id.item_icon, "setBackgroundColor", model.iconBackgroundColor)
                setImageViewBitmap(R.id.item_background, WidgetBackgrounds.rounded(model.backgroundColor))
                setInt(R.id.item_icon, "setAlpha", if (model.state == VisualState.STALE) 160 else 255)
                setViewVisibility(R.id.item_icon, if (model.showIcon && (model.components.isEmpty() || "icon" in model.components)) View.VISIBLE else View.GONE)
                if (model.textSizeSp > 0) setTextViewTextSize(R.id.item_name, TypedValue.COMPLEX_UNIT_SP, model.textSizeSp.toFloat())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (model.cardHeightDp > 0) setViewLayoutHeight(R.id.item_card, model.cardHeightDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                    if (model.iconSizeDp > 0) {
                        setViewLayoutWidth(R.id.item_icon, model.iconSizeDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                        setViewLayoutHeight(R.id.item_icon, model.iconSizeDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                    }
                }
                fun fill(action: PrimaryAction) = Intent().apply {
                    if (item.entityId.startsWith("button.danieta_fav_")) putExtra("favorite_name", model.name)
                    putExtra(WidgetActionReceiver.EXTRA_STATE, state?.state ?: "unknown")
                    WidgetActionIdentity(
                        widgetId,
                        collectionId,
                        sectionId ?: WidgetActionIdentity.ROOT_SECTION,
                        item.entityId,
                        item.entityId,
                        action,
                    ).applyTo(this)
                }
                if (appearance.layout == WidgetLayout.COVER_LIST) {
                    val showPosition = model.position != null && (model.components.isEmpty() || "positionValue" in model.components)
                    val showBar = model.position != null && "positionBar" in model.components
                    setTextViewText(R.id.item_position, model.position?.let { "$it%" } ?: "")
                    setViewVisibility(R.id.item_position, if (showPosition) View.VISIBLE else View.GONE)
                    setViewVisibility(R.id.item_progress, if (showBar) View.VISIBLE else View.GONE)
                    setProgressBar(R.id.item_progress, 100, model.position ?: 0, false)
                    if (appearance.valueTextSizeSp > 0) setTextViewTextSize(R.id.item_position, TypedValue.COMPLEX_UNIT_SP, appearance.valueTextSizeSp.toFloat())
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setViewLayoutHeight(R.id.item_progress, appearance.progressBarHeightDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                        for (button in listOf(R.id.item_open, R.id.item_stop, R.id.item_close)) {
                            setViewLayoutWidth(button, appearance.secondaryButtonSizeDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                            setViewLayoutHeight(button, appearance.secondaryButtonSizeDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                        }
                    }
                    val available = model.state !in setOf(VisualState.UNAVAILABLE, VisualState.UNKNOWN)
                    val open = available && model.supportsOpen && (model.components.isEmpty() || "openButton" in model.components)
                    val stop = available && model.supportsStop && (model.components.isEmpty() || "stopButton" in model.components)
                    val close = available && model.supportsClose && (model.components.isEmpty() || "closeButton" in model.components)
                    setViewVisibility(R.id.item_open, if (open) View.VISIBLE else View.GONE)
                    setViewVisibility(R.id.item_stop, if (stop) View.VISIBLE else View.GONE)
                    setViewVisibility(R.id.item_close, if (close) View.VISIBLE else View.GONE)
                    if (open) setOnClickFillInIntent(R.id.item_open, fill(PrimaryAction.OPEN))
                    if (stop) setOnClickFillInIntent(R.id.item_stop, fill(PrimaryAction.STOP))
                    if (close) setOnClickFillInIntent(R.id.item_close, fill(PrimaryAction.CLOSE))
                    if (showPosition && available && model.positionEditable) setOnClickFillInIntent(R.id.item_position, fill(PrimaryAction.SET_POSITION))
                } else if (model.state !in setOf(VisualState.UNAVAILABLE, VisualState.UNKNOWN)) {
                    setOnClickFillInIntent(R.id.item_action, fill(model.action))
                }
            }
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 6
        override fun getItemId(position: Int) = WidgetActionIdentity(
            widgetId,
            collectionId,
            sectionId ?: WidgetActionIdentity.ROOT_SECTION,
            items[position].item.entityId,
            items[position].item.entityId,
            PrimaryAction.AUTO,
        ).stableId()
        override fun hasStableIds() = true
    }

    companion object { const val EXTRA_SECTION_ID = "section_id" }
}
