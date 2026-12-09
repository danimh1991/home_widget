package com.danieta.homewidgets

import android.content.Context
import com.danieta.homewidgets.auth.AuthRepository
import com.danieta.homewidgets.data.AppPreferences
import com.danieta.homewidgets.data.DanietaDatabase
import com.danieta.homewidgets.network.HaWebSocketManager
import com.danieta.homewidgets.network.HomeAssistantApi
import com.danieta.homewidgets.network.WorkerApi
import com.danieta.homewidgets.security.SecureTokenStore
import com.danieta.homewidgets.sync.SyncRepository
import com.danieta.homewidgets.update.UpdateManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import java.util.concurrent.TimeUnit

class Services(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }
    val http = OkHttpClient.Builder().connectTimeout(15, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).pingInterval(30, TimeUnit.SECONDS).build()
    val preferences = AppPreferences(context)
    val tokens = SecureTokenStore(context)
    val database = DanietaDatabase.get(context)
    val workerApi = WorkerApi(http, json)
    val haApi = HomeAssistantApi(http, json)
    val auth = AuthRepository(preferences, tokens, haApi, workerApi)
    val sync = SyncRepository(context, database.dao(), preferences, auth, workerApi, haApi, json)
    val webSocket = HaWebSocketManager(http, json, scope, auth, preferences, database.dao()) { sync.updateWidgets("websocket") }
    val updates = UpdateManager(context, http, workerApi, auth, preferences)
}

