package com.danieta.homewidgets.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.sync.SyncWorker
import kotlinx.coroutines.launch
import java.util.concurrent.ConcurrentHashMap

class WidgetActionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val entityId = intent.getStringExtra(EXTRA_ENTITY_ID) ?: return
        val previous = recent.put(entityId, System.currentTimeMillis()) ?: 0
        if (System.currentTimeMillis() - previous < 700) return
        val pending = goAsync(); val app = context.applicationContext as DanietaApplication
        app.services.scope.launch {
            runCatching {
                val state = intent.getStringExtra(EXTRA_STATE) ?: "unknown"
                val action = ActionResolver.resolve(entityId, state)
                app.services.haApi.callService(
                    requireNotNull(app.services.preferences.haUrl()),
                    app.services.auth.homeAssistantAccessToken(),
                    action.domain,
                    action.service,
                    entityId,
                )
                SyncWorker.now(context, "action_confirmation")
            }.also { pending.finish() }
        }
    }
    companion object {
        const val EXTRA_ENTITY_ID = "entity_id"; const val EXTRA_STATE = "state"
        private val recent = ConcurrentHashMap<String, Long>()
    }
}

