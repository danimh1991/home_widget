package com.danieta.homewidgets.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.R
import kotlinx.coroutines.launch

class CollectionWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = updateAll(context, manager, ids, "provider")
    override fun onDeleted(context: Context, ids: IntArray) {
        val app = context.applicationContext as DanietaApplication
        app.services.scope.launch { ids.forEach { app.services.database.dao().deleteWidget(it) } }
    }
    companion object {
        fun updateAll(context: Context, manager: AppWidgetManager, ids: IntArray, reason: String) {
            val app = context.applicationContext as DanietaApplication
            ids.forEach { id -> app.services.scope.launch {
                val binding = app.services.database.dao().widget(id)
                val collection = binding?.let { app.services.database.dao().collection(it.collectionId) }
                val views = RemoteViews(context.packageName, R.layout.widget_collection)
                views.setTextViewText(R.id.widget_title, collection?.name ?: "Selecciona una colección")
                views.setViewVisibility(R.id.widget_stale, if (System.currentTimeMillis() - app.services.preferences.lastSync() > 20 * 60_000) View.VISIBLE else View.GONE)
                val serviceIntent = Intent(context, WidgetRemoteViewsService::class.java).putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id).also { it.data = android.net.Uri.parse(it.toUri(Intent.URI_INTENT_SCHEME)) }
                views.setRemoteAdapter(R.id.widget_list, serviceIntent)
                views.setEmptyView(R.id.widget_list, R.id.widget_empty)
                val template = PendingIntent.getBroadcast(context, id, Intent(context, WidgetActionReceiver::class.java), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE)
                views.setPendingIntentTemplate(R.id.widget_list, template)
                manager.updateAppWidget(id, views)
                manager.notifyAppWidgetViewDataChanged(id, R.id.widget_list)
            } }
        }
    }
}

