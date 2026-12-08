package com.danieta.homewidgets.push

import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.sync.SyncWorker
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.launch

class DanietaMessagingService : FirebaseMessagingService() {
    override fun onNewToken(token: String) {
        val services = (application as DanietaApplication).services
        services.scope.launch {
            runCatching {
                val base = requireNotNull(services.preferences.workerUrl())
                val device = requireNotNull(services.preferences.deviceId())
                services.workerApi.updatePushToken(base, services.auth.workerAccessToken(), device, token)
            }
        }
    }
    override fun onMessageReceived(message: RemoteMessage) {
        val type = message.data["type"] ?: "push"
        SyncWorker.now(this, type)
    }
}

