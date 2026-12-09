package com.danieta.homewidgets.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.sync.SyncWorker
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entityId = intent.getStringExtra(EXTRA_ENTITY_ID) ?: return
        val previous = recent.put(entityId, System.currentTimeMillis()) ?: 0
        if (System.currentTimeMillis() - previous < 700) return
        val pending = goAsync(); val app = context.applicationContext as DanietaApplication
        processing[entityId] = System.currentTimeMillis()
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, CollectionWidgetProvider::class.java))
        manager.notifyAppWidgetViewDataChanged(ids, com.danieta.homewidgets.R.id.widget_list)
        app.services.scope.launch {
            runCatching {
                val state = intent.getStringExtra(EXTRA_STATE) ?: "unknown"
                val requested = intent.getStringExtra(EXTRA_ACTION)?.let { runCatching { PrimaryAction.valueOf(it) }.getOrNull() } ?: PrimaryAction.AUTO
                val action = ActionResolver.resolve(entityId, state, requested)
                app.services.haApi.callService(
                    requireNotNull(app.services.preferences.haUrl()),
                    app.services.auth.homeAssistantAccessToken(),
                    action.domain,
                    action.service,
                    entityId,
                )
                SyncWorker.now(context, "action_confirmation")
            }.onSuccess {
                if (entityId.substringBefore('.') in setOf("button", "input_button", "script", "scene", "automation")) {
                    processing.remove(entityId)
                    successes[entityId] = System.currentTimeMillis()
                    app.services.scope.launch {
                        delay(2_500)
                        successes.remove(entityId)
                        refreshWidgets(context)
                    }
                }
                refreshWidgets(context)
            }.onFailure { error ->
                processing.remove(entityId)
                successes.remove(entityId)
                failures[entityId] = System.currentTimeMillis()
                Log.e("WidgetAction", "No se pudo ejecutar la acción de $entityId", error)
                refreshWidgets(context)
            }.also { pending.finish() }
        }
    }
    companion object {
        const val ACTION_WIDGET_CONTROL = "com.danieta.homewidgets.action.WIDGET_CONTROL"
        const val EXTRA_ENTITY_ID = "entity_id"; const val EXTRA_STATE = "state"; const val EXTRA_ACTION = "action"
        private val recent = ConcurrentHashMap<String, Long>()
        private val processing = ConcurrentHashMap<String, Long>()
        private val successes = ConcurrentHashMap<String, Long>()
        private val failures = ConcurrentHashMap<String, Long>()
        fun isPending(entityId: String): Boolean {
            val since = processing[entityId] ?: return false
            if (System.currentTimeMillis() - since > 15_000) { processing.remove(entityId); return false }
            return true
        }
        fun hasError(entityId: String): Boolean {
            val since = failures[entityId] ?: return false
            if (System.currentTimeMillis() - since > 10_000) { failures.remove(entityId); return false }
            return true
        }
        fun hasSuccess(entityId: String): Boolean {
            val since = successes[entityId] ?: return false
            if (System.currentTimeMillis() - since > 3_000) { successes.remove(entityId); return false }
            return true
        }
        fun confirmed(entityId: String) { processing.remove(entityId); successes.remove(entityId); failures.remove(entityId) }
        private fun refreshWidgets(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, CollectionWidgetProvider::class.java))
            manager.notifyAppWidgetViewDataChanged(ids, com.danieta.homewidgets.R.id.widget_list)
            CollectionWidgetProvider.updateAll(context, manager, ids, "action_feedback")
        }
    }
}

