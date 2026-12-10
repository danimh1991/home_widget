package com.danieta.homewidgets.sync
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.danieta.homewidgets.widget.CollectionWidgetProvider

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        SyncWorker.schedule(context)
        SyncWorker.now(context, if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) "package_replaced" else "boot")
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CollectionWidgetProvider::class.java))
            CollectionWidgetProvider.updateAll(context, manager, ids, "package_replaced")
        }
    }
}

