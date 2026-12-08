package com.danieta.homewidgets.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.R
import com.danieta.homewidgets.data.EntityStateEntity
import com.danieta.homewidgets.model.CollectionDocument
import kotlinx.coroutines.runBlocking

class WidgetRemoteViewsService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = Factory(intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, -1))
    private inner class Factory(private val widgetId: Int) : RemoteViewsFactory {
        private var items: List<Pair<String, EntityStateEntity?>> = emptyList()
        override fun onCreate() = Unit
        override fun onDataSetChanged() { runBlocking {
            val services = (application as DanietaApplication).services
            val binding = services.database.dao().widget(widgetId) ?: return@runBlocking
            val collection = services.database.dao().collection(binding.collectionId) ?: return@runBlocking
            val document = services.json.decodeFromString<CollectionDocument>(collection.payloadJson)
            val ids = document.items.sortedBy { it.position }.map { it.entityId }
            val states = services.database.dao().states(ids).associateBy { it.entityId }
            items = ids.map { it to states[it] }
        } }
        override fun onDestroy() { items = emptyList() }
        override fun getCount() = items.size
        override fun getViewAt(position: Int): RemoteViews {
            val (entityId, state) = items[position]
            val views = RemoteViews(packageName, R.layout.widget_item)
            views.setTextViewText(R.id.item_name, state?.friendlyName ?: entityId)
            views.setTextViewText(R.id.item_state, state?.state ?: "No disponible")
            views.setInt(R.id.item_icon, "setAlpha", if (state?.stale == true) 120 else 255)
            val fill = Intent().putExtra(WidgetActionReceiver.EXTRA_ENTITY_ID, entityId).putExtra(WidgetActionReceiver.EXTRA_STATE, state?.state ?: "unknown")
            views.setOnClickFillInIntent(R.id.item_action, fill)
            return views
        }
        override fun getLoadingView(): RemoteViews? = null
        override fun getViewTypeCount() = 1
        override fun getItemId(position: Int) = items[position].first.hashCode().toLong()
        override fun hasStableIds() = true
    }
}

