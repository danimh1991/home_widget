package com.danieta.homewidgets.network

import com.danieta.homewidgets.auth.AuthRepository
import com.danieta.homewidgets.data.AppPreferences
import com.danieta.homewidgets.data.DanietaDao
import com.danieta.homewidgets.data.EntityStateEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.atomic.AtomicBoolean
import com.danieta.homewidgets.widget.WidgetActionReceiver
import kotlin.math.min

class HaWebSocketManager(
    private val http: OkHttpClient, private val json: Json, private val scope: CoroutineScope,
    private val auth: AuthRepository, private val preferences: AppPreferences, private val dao: DanietaDao,
    private val onStateChanged: () -> Unit = {},
) {
    private var socket: WebSocket? = null
    private val stopped = AtomicBoolean(false)
    private var attempt = 0
    fun start() { stopped.set(false); scope.launch { connect() } }
    fun stop() { stopped.set(true); socket?.close(1000, "stopped"); socket = null }
    private suspend fun connect() {
        val base = preferences.haUrl() ?: return
        val token = runCatching { auth.homeAssistantAccessToken() }.getOrNull() ?: return
        val wsUrl = base.replaceFirst("https://", "wss://").replaceFirst("http://", "ws://").trimEnd('/') + "/api/websocket"
        socket = http.newWebSocket(Request.Builder().url(wsUrl).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val message = runCatching { json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                when (message["type"]?.jsonPrimitive?.contentOrNull) {
                    "auth_required" -> webSocket.send(buildJsonObject { put("type", "auth"); put("access_token", token) }.toString())
                    "auth_ok" -> { attempt = 0; scope.launch { preferences.setWebsocketConnected(true) }; webSocket.send("{\"id\":1,\"type\":\"subscribe_events\",\"event_type\":\"state_changed\"}") }
                    "event" -> handleEvent(message)
                    "auth_invalid" -> webSocket.close(4001, "auth invalid")
                }
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) = reconnect()
            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) = reconnect()
        })
    }
    private fun handleEvent(message: kotlinx.serialization.json.JsonObject) {
        val data = message["event"]?.jsonObject?.get("data")?.jsonObject ?: return
        val entityId = data["entity_id"]?.jsonPrimitive?.contentOrNull ?: return
        val state = data["new_state"]?.jsonObject ?: return
        val attributes = state["attributes"]?.jsonObject ?: return
        scope.launch {
            dao.upsertStates(listOf(EntityStateEntity(
                entityId, state["state"]?.jsonPrimitive?.contentOrNull ?: "unknown",
                attributes["friendly_name"]?.jsonPrimitive?.contentOrNull ?: entityId,
                attributes.toString(), System.currentTimeMillis(), false,
            )))
            WidgetActionReceiver.confirmed(entityId)
            onStateChanged()
        }
    }
    private fun reconnect() {
        scope.launch { preferences.setWebsocketConnected(false) }
        if (stopped.get()) return
        val seconds = min(60, 1 shl min(attempt++, 5))
        scope.launch { delay(seconds * 1000L); connect() }
    }
}

