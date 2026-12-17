package com.danieta.homewidgets.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.TypedValue
import android.util.Log
import android.view.View
import android.widget.RemoteViews
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.R
import com.danieta.homewidgets.data.EntityStateEntity
import com.danieta.homewidgets.model.CollectionDocument
import com.danieta.homewidgets.model.CollectionItem
import com.danieta.homewidgets.sync.SyncWorker
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

class CollectionWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = updateAll(context, manager, ids, "provider")
    override fun onAppWidgetOptionsChanged(context: Context, manager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) = updateAll(context, manager, intArrayOf(appWidgetId), "resized")
    override fun onDeleted(context: Context, ids: IntArray) {
        val app = context.applicationContext as DanietaApplication
        app.services.scope.launch { ids.forEach { app.services.database.dao().deleteWidget(it) } }
    }
    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action == ACTION_REFRESH) {
            SyncWorker.now(context, "widget_refresh")
            val id = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            if (id != AppWidgetManager.INVALID_APPWIDGET_ID) updateAll(context, AppWidgetManager.getInstance(context), intArrayOf(id), "manual_refresh")
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.danieta.homewidgets.action.REFRESH"

        fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray, reason: String) {
            val app = context.applicationContext as DanietaApplication
            ids.forEach { id -> app.services.scope.launch {
                val dao = app.services.database.dao()
                val binding = dao.widget(id)
                val collection = binding?.let { dao.collection(it.collectionId) }
                val documents = dao.collections().mapNotNull { entity ->
                    runCatching { app.services.json.decodeFromString<CollectionDocument>(entity.payloadJson) }.getOrNull()?.let { entity.id to it }
                }.toMap()
                val document = collection?.let { documents[it.id] }
                val local = binding?.appearanceJson?.let {
                    runCatching { app.services.json.decodeFromString<Map<String, JsonElement>>(it) }.getOrDefault(emptyMap())
                } ?: emptyMap()
                val appearance = WidgetPresentation.appearance(document?.appearance ?: emptyMap(), local)
                val width = manager.getAppWidgetOptions(id).getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 320)
                val density = context.resources.displayMetrics.density
                fun px(dp: Int) = (dp * density).toInt()
                val views = RemoteViews(context.packageName, R.layout.widget_collection)
                views.setTextViewText(R.id.widget_title, collection?.name ?: "Selecciona una colección")
                views.setViewVisibility(R.id.widget_title, if (appearance.showTitle) View.VISIBLE else View.GONE)
                val disconnected = !app.services.preferences.websocketConnected() || System.currentTimeMillis() - app.services.preferences.lastSync() > 20 * 60_000
                views.setViewVisibility(R.id.widget_stale, if (appearance.showConnection && disconnected) View.VISIBLE else View.GONE)
                views.setViewVisibility(R.id.widget_refresh, if (appearance.showRefreshButton) View.VISIBLE else View.GONE)
                views.setOnClickPendingIntent(R.id.widget_refresh, PendingIntent.getBroadcast(
                    context, 10_000 + id,
                    Intent(context, CollectionWidgetProvider::class.java).setAction(ACTION_REFRESH)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        .setData(Uri.parse("danieta-widgets://widget/$id/refresh")),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
                ))
                views.setInt(R.id.widget_root, "setBackgroundColor", appearance.widgetBackground)
                views.setViewPadding(R.id.widget_root, px(appearance.widgetPaddingDp), px(appearance.widgetPaddingDp), px(appearance.widgetPaddingDp), px(appearance.widgetPaddingDp))

                val composite = document?.type == "composite"
                views.setViewVisibility(R.id.widget_list, if (composite) View.GONE else View.VISIBLE)
                views.setViewVisibility(R.id.widget_sections, if (composite) View.VISIBLE else View.GONE)
                views.removeAllViews(R.id.widget_sections)

                if (composite && document != null) {
                    val sections = CompositeCollectionResolver.resolve(document, documents, local)
                    val sectionItems = sections.flatMap { it.items }
                    val dependencyIds = sections.flatMap { section -> section.items.flatMap { DynamicStateEvaluator.dependencies(it.overrides, section.entityGroups) } }
                    val allStates = dao.states((sectionItems.map { it.entityId } + dependencyIds).distinct()).associateBy { it.entityId }
                    val lightItems = sections.flatMap { it.items }.filter { it.entityId.startsWith("light.") }
                    val overallSummary = if (appearance.showSummary && lightItems.isNotEmpty()) {
                        "${lightItems.count { allStates[it.entityId]?.state == "on" }}/${lightItems.size} encendidas"
                    } else ""
                    views.setTextViewText(R.id.widget_summary, overallSummary)
                    views.setViewVisibility(R.id.widget_summary, if (overallSummary.isNotEmpty()) View.VISIBLE else View.GONE)
                    sections.forEachIndexed { index, section ->
                        val sectionAppearance = WidgetPresentation.resolvedLayout(WidgetPresentation.appearance(section.appearance), section.items, section.name)
                        val columns = WidgetPresentation.columns(sectionAppearance, width, section.items.size)
                        val sectionViews = RemoteViews(context.packageName, R.layout.widget_section)
                        sectionViews.setTextViewText(R.id.section_title, section.name)
                        sectionViews.setViewVisibility(R.id.section_header, if (section.showTitle) View.VISIBLE else View.GONE)
                        val sectionLights = section.items.filter { it.entityId.startsWith("light.") }
                        val sectionSummary = if (sectionAppearance.showSummary && sectionLights.isNotEmpty()) {
                            "${sectionLights.count { allStates[it.entityId]?.state == "on" }}/${sectionLights.size} encendidas"
                        } else ""
                        sectionViews.setTextViewText(R.id.section_summary, sectionSummary)
                        sectionViews.setViewVisibility(R.id.section_summary, if (sectionSummary.isNotEmpty()) View.VISIBLE else View.GONE)
                        val emptyMessage = section.missingReference ?: if (section.items.isEmpty()) "Sección sin elementos" else ""
                        sectionViews.setTextViewText(R.id.section_error, emptyMessage)
                        sectionViews.setViewVisibility(R.id.section_error, if (emptyMessage.isNotEmpty()) View.VISIBLE else View.GONE)
                        sectionViews.setViewVisibility(R.id.section_rows, if (emptyMessage.isEmpty()) View.VISIBLE else View.GONE)
                        sectionViews.removeAllViews(R.id.section_rows)
                        sectionViews.setViewPadding(R.id.section_root, 0, if (index == 0) 0 else px(if ("sectionGapDp" in section.appearance) sectionAppearance.sectionGapDp else appearance.sectionGapDp), 0, 0)
                        sectionViews.setInt(R.id.section_divider, "setBackgroundColor", appearance.separatorColor)
                        sectionViews.setViewVisibility(R.id.section_divider, if (appearance.showSectionSeparators && index < sections.lastIndex &&
                            sections[index + 1].appearance["showSectionSeparators"]?.toString() != "false") View.VISIBLE else View.GONE)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                            sectionViews.setViewLayoutHeight(R.id.section_divider, appearance.separatorThicknessDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                        }
                        val sortedItems = section.items.sortedBy { it.position }
                        if (sectionAppearance.layout == WidgetLayout.COVER_LIST || sectionAppearance.layout == WidgetLayout.LIST) {
                            sortedItems.forEach { item -> sectionViews.addView(R.id.section_rows, staticItem(context, app, id, document.id, section.id, item, allStates, sectionAppearance, section.entityGroups, sectionAppearance.layout == WidgetLayout.COVER_LIST)) }
                        } else {
                            sortedItems.chunked(columns).forEach { chunk ->
                                val rowViews = RemoteViews(context.packageName, R.layout.widget_composite_row)
                                rowViews.setViewPadding(R.id.composite_row, 0, 0, 0, px(sectionAppearance.verticalGapDp))
                                chunk.forEach { item -> rowViews.addView(R.id.composite_row, staticItem(context, app, id, document.id, section.id, item, allStates, sectionAppearance, section.entityGroups, false)) }
                                repeat(columns - chunk.size) { rowViews.addView(R.id.composite_row, RemoteViews(context.packageName, R.layout.widget_composite_spacer)) }
                                sectionViews.addView(R.id.section_rows, rowViews)
                            }
                        }
                        views.addView(R.id.widget_sections, sectionViews)
                    }
                    views.setViewVisibility(R.id.widget_empty, if (sections.isEmpty()) View.VISIBLE else View.GONE)
                } else {
                    val resolved = WidgetPresentation.resolvedLayout(appearance, document?.items ?: emptyList(), collection?.name.orEmpty())
                    val entityStates = document?.items?.let { dao.states(it.map { item -> item.entityId }) }.orEmpty()
                    val active = entityStates.count { it.state == "on" }
                    val summary = if (resolved.showSummary && entityStates.isNotEmpty()) "$active/${entityStates.size} encendidas" else ""
                    views.setTextViewText(R.id.widget_summary, summary)
                    views.setViewVisibility(R.id.widget_summary, if (summary.isNotEmpty()) View.VISIBLE else View.GONE)
                    views.setInt(R.id.widget_list, "setHorizontalSpacing", px(resolved.horizontalGapDp))
                    views.setInt(R.id.widget_list, "setVerticalSpacing", px(resolved.verticalGapDp))
                    views.setInt(R.id.widget_list, "setNumColumns", WidgetPresentation.columns(resolved, width, document?.items?.size ?: 0))
                    val serviceIntent = Intent(context, WidgetRemoteViewsService::class.java)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        .also { it.data = Uri.parse(it.toUri(Intent.URI_INTENT_SCHEME)) }
                    views.setRemoteAdapter(R.id.widget_list, serviceIntent)
                    views.setPendingIntentTemplate(R.id.widget_list, actionTemplate(context, id,
                        document?.items?.any { it.entityId.startsWith("button.danieta_fav_") &&
                            it.overrides["primaryAction"]?.toString()?.trim('"') == "open-details" } == true))
                    views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
                }
                views.setViewVisibility(R.id.widget_header, if (appearance.showTitle || appearance.showSummary || appearance.showConnection || appearance.showRefreshButton) View.VISIBLE else View.GONE)
                if (!composite) {
                    views.setEmptyView(R.id.widget_list, R.id.widget_empty)
                }
                manager.updateAppWidget(id, views)
                if (!composite) manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
            } }
        }

        private fun staticItem(
            context: Context,
            app: DanietaApplication,
            widgetId: Int,
            collectionId: String,
            sectionId: String,
            item: CollectionItem,
            states: Map<String, EntityStateEntity>,
            appearance: WidgetAppearance,
            entityGroups: Map<String, List<String>>,
            cover: Boolean,
        ): RemoteViews {
            val state = states[item.entityId]
            val attributes = state?.attributesJson?.let {
                runCatching { app.services.json.parseToJsonElement(it).jsonObject }.getOrDefault(JsonObject(emptyMap()))
            } ?: JsonObject(emptyMap())
            val snapshots = states.mapValues { (_, value) ->
                StateSnapshot(value.state, runCatching { app.services.json.parseToJsonElement(value.attributesJson).jsonObject }.getOrDefault(JsonObject(emptyMap())), value.lastUpdated, value.stale)
            }
            val model = WidgetPresentation.item(
                item, state?.friendlyName ?: item.entityId, state?.state, attributes, appearance,
                WidgetActionReceiver.isPending(item.entityId), WidgetActionReceiver.hasSuccess(item.entityId),
                WidgetActionReceiver.hasError(item.entityId), state?.stale == true, snapshots, entityGroups,
            )
            model.dynamicDiagnostics?.let { Log.d("DynamicState", "entity=${item.entityId} $it") }
            appearance.controls(item.entityId, item.overrides)?.let { config ->
                return thermostatView(context, model, appearance, Thermostat(config, state?.state, attributes, state?.stale == true), true) { view, op ->
                    view.setOnClickPendingIntent(R.id.thermo_part, controlIntent(context, widgetId, collectionId, sectionId, item.entityId, state?.state, op))
                }
            }
            val remote = RemoteViews(context.packageName, if (cover) R.layout.widget_item_cover else R.layout.widget_item_compact_static)
            val density = context.resources.displayMetrics.density
            fun px(dp: Int) = (dp * density).toInt()
            remote.setViewPadding(R.id.item_card, px(appearance.horizontalGapDp / 2), px(appearance.verticalGapDp / 2), px(appearance.horizontalGapDp / 2), px(appearance.verticalGapDp / 2))
            remote.setTextViewText(R.id.item_name, model.name)
            remote.setTextViewText(R.id.item_state, model.secondaryText ?: model.stateText)
            val feedback = model.state in setOf(VisualState.UNAVAILABLE, VisualState.ERROR, VisualState.PROCESSING, VisualState.SUCCESS, VisualState.STALE)
            remote.setViewVisibility(R.id.item_state, if (model.showState || model.secondaryText != null || feedback) View.VISIBLE else View.GONE)
            remote.setTextColor(R.id.item_name, appearance.primaryText)
            remote.setTextColor(R.id.item_state, appearance.secondaryText)
            remote.setImageViewResource(R.id.item_icon, IconCatalog.resource(model.icon))
            remote.setInt(R.id.item_icon, "setColorFilter", model.iconColor)
            remote.setInt(R.id.item_icon, "setBackgroundColor", model.iconBackgroundColor)
            remote.setImageViewBitmap(R.id.item_background, WidgetBackgrounds.rounded(model.backgroundColor))
            if (model.textSizeSp > 0) remote.setTextViewTextSize(R.id.item_name, TypedValue.COMPLEX_UNIT_SP, model.textSizeSp.toFloat())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (model.cardHeightDp > 0) remote.setViewLayoutHeight(R.id.item_card, model.cardHeightDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                if (model.iconSizeDp > 0) {
                    remote.setViewLayoutWidth(R.id.item_icon, model.iconSizeDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                    remote.setViewLayoutHeight(R.id.item_icon, model.iconSizeDp.toFloat(), TypedValue.COMPLEX_UNIT_DIP)
                }
            }
            val available = model.state !in setOf(VisualState.UNAVAILABLE, VisualState.UNKNOWN)
            if (cover) {
                val showPosition = model.position != null && (model.components.isEmpty() || "positionValue" in model.components)
                val showBar = model.position != null && "positionBar" in model.components
                remote.setTextViewText(R.id.item_position, model.position?.let { "$it%" } ?: "")
                remote.setViewVisibility(R.id.item_position, if (showPosition) View.VISIBLE else View.GONE)
                remote.setViewVisibility(R.id.item_progress, if (showBar) View.VISIBLE else View.GONE)
                remote.setProgressBar(R.id.item_progress, 100, model.position ?: 0, false)
                val controls = listOf(
                    Triple(R.id.item_open, PrimaryAction.OPEN, model.supportsOpen && (model.components.isEmpty() || "openButton" in model.components)),
                    Triple(R.id.item_stop, PrimaryAction.STOP, model.supportsStop && (model.components.isEmpty() || "stopButton" in model.components)),
                    Triple(R.id.item_close, PrimaryAction.CLOSE, model.supportsClose && (model.components.isEmpty() || "closeButton" in model.components)),
                )
                controls.forEach { (viewId, action, supported) ->
                    val show = available && supported
                    remote.setViewVisibility(viewId, if (show) View.VISIBLE else View.GONE)
                    if (show) remote.setOnClickPendingIntent(viewId, controlIntent(context, widgetId, collectionId, sectionId, item.entityId, state?.state, action))
                }
                if (showPosition && available && model.positionEditable) {
                    remote.setOnClickPendingIntent(R.id.item_position, controlIntent(context, widgetId, collectionId, sectionId, item.entityId, state?.state, PrimaryAction.SET_POSITION))
                }
            } else if (available) {
                remote.setOnClickPendingIntent(R.id.item_action, controlIntent(context, widgetId, collectionId, sectionId, item.entityId, state?.state, model.action, model.name))
            }
            return remote
        }

        private fun controlIntent(context: Context, widgetId: Int, collectionId: String, sectionId: String, entityId: String, state: String?, action: PrimaryAction, name: String? = null): PendingIntent {
            val identity = WidgetActionIdentity(widgetId, collectionId, sectionId, entityId, entityId, action)
            val intent = Intent(context, WidgetActionReceiver::class.java).apply {
                this.action = WidgetActionReceiver.ACTION_WIDGET_CONTROL
                putExtra(WidgetActionReceiver.EXTRA_STATE, state ?: "unknown")
                identity.applyTo(this)
            }
            if (entityId.startsWith("button.danieta_fav_") && action == PrimaryAction.OPEN_DETAILS) {
                intent.setClass(context, FavoriteActivity::class.java).putExtra("favorite_name", name)
                return PendingIntent.getActivity(context, identity.key.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            }
            return PendingIntent.getBroadcast(context, identity.key.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        }

        private fun actionTemplate(context: Context, widgetId: Int, confirm: Boolean): PendingIntent {
            val intent = Intent(context, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_WIDGET_CONTROL
                putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
            }
            if (confirm) {
                intent.setClass(context, FavoriteActivity::class.java)
                return PendingIntent.getActivity(context, widgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
            }
            return PendingIntent.getBroadcast(context, widgetId, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
        }
    }
}
