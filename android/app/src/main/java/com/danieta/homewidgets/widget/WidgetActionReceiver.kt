package com.danieta.homewidgets.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.network.ApiException
import com.danieta.homewidgets.sync.SyncWorker
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import android.util.Log
import java.util.concurrent.ConcurrentHashMap

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val identity = WidgetActionIdentity.from(intent)
        if (identity == null) {
            Log.w(TAG, "Pulsación descartada: identidad de acción ausente o inválida")
            return
        }
        val entityId = identity.entityId
        Log.d(TAG, "Recibida widget=${identity.appWidgetId} collection=${identity.collectionId} section=${identity.sectionId} item=${identity.itemId} entity=$entityId requested=${identity.operation}")
        if (identity.operation == PrimaryAction.SET_POSITION) {
            context.startActivity(Intent(context, CoverPositionActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                identity.applyTo(this)
            })
            return
        }
        if (identity.operation in setOf(PrimaryAction.WARMER, PrimaryAction.COLDER, PrimaryAction.NEXT_MODE, PrimaryAction.POWER)) {
            val pending = goAsync()
            ClimateQueue.enqueue((context.applicationContext as DanietaApplication).services, identity, pending::finish)
            return
        }
        val now = System.currentTimeMillis()
        val previous = recent.put(identity.key, now) ?: 0
        if (now - previous < 700) {
            Log.d(TAG, "Pulsación duplicada descartada widget=${identity.appWidgetId} collection=${identity.collectionId} section=${identity.sectionId} item=${identity.itemId} entity=$entityId requested=${identity.operation}")
            return
        }
        val pending = goAsync(); val app = context.applicationContext as DanietaApplication
        processing[entityId] = System.currentTimeMillis()
        val manager = AppWidgetManager.getInstance(context)
        val ids = manager.getAppWidgetIds(ComponentName(context, CollectionWidgetProvider::class.java))
        manager.notifyAppWidgetViewDataChanged(ids, com.danieta.homewidgets.R.id.widget_list)
        app.services.scope.launch {
            runCatching {
                val state = intent.getStringExtra(EXTRA_STATE) ?: "unknown"
                val requested = identity.operation
                val action = ActionResolver.resolve(entityId, state, requested)
                Log.d(TAG, "Ejecutando widget=${identity.appWidgetId} collection=${identity.collectionId} section=${identity.sectionId} item=${identity.itemId} entity=$entityId requested=$requested domain=${action.domain} service=${action.service}")
                val status = app.services.haApi.callService(
                    requireNotNull(app.services.preferences.haUrl()),
                    app.services.auth.homeAssistantAccessToken(),
                    action.domain,
                    action.service,
                    entityId,
                )
                Log.i(TAG, "Resultado Home Assistant=success httpStatus=$status widget=${identity.appWidgetId} collection=${identity.collectionId} section=${identity.sectionId} item=${identity.itemId} entity=$entityId requested=$requested domain=${action.domain} service=${action.service}")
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
                val result = if (error is ApiException) "httpStatus=${error.status}" else "error=${error.javaClass.simpleName}"
                Log.e(TAG, "Resultado Home Assistant=failure $result widget=${identity.appWidgetId} collection=${identity.collectionId} section=${identity.sectionId} item=${identity.itemId} entity=$entityId requested=${identity.operation}", error)
                refreshWidgets(context)
            }.also { pending.finish() }
        }
    }
    companion object {
        const val ACTION_WIDGET_CONTROL = "com.danieta.homewidgets.action.WIDGET_CONTROL"
        const val EXTRA_ENTITY_ID = "entity_id"; const val EXTRA_STATE = "state"; const val EXTRA_ACTION = "action"
        private const val TAG = "WidgetAction"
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

