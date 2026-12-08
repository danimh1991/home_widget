package com.danieta.homewidgets.network

import com.danieta.homewidgets.model.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class WorkerApi(private val http: OkHttpClient, private val json: Json) {
    private val mediaType = "application/json".toMediaType()
    private suspend inline fun <reified T> request(url: String, token: String? = null, method: String = "GET", body: String? = null): T {
        val builder = Request.Builder().url(url).header("Accept", "application/json")
        token?.let { builder.header("Authorization", "Bearer $it") }
        if (body != null) builder.method(method, body.toRequestBody(mediaType)) else builder.method(method, null)
        return http.newCall(builder.build()).await().requireSuccess().use { response -> json.decodeFromString(response.body.string()) }
    }
    suspend fun exchange(base: String, request: PairingRequest): SessionResponse = request("$base/api/v1/pairing/exchange", method = "POST", body = json.encodeToString(request))
    suspend fun refresh(base: String, refreshToken: String): AccessTokenResponse = request("$base/api/v1/sessions/refresh", method = "POST", body = json.encodeToString(RefreshRequest(refreshToken)))
    suspend fun homes(base: String, token: String): HomeList = request("$base/api/v1/homes", token)
    suspend fun collections(base: String, token: String, homeId: String): CollectionList = request("$base/api/v1/homes/$homeId/collections", token)
    suspend fun registerDevice(base: String, token: String, registration: DeviceRegistration): DeviceResponse = request("$base/api/v1/devices/register", token, "POST", json.encodeToString(registration))
    suspend fun updatePushToken(base: String, token: String, deviceId: String, pushToken: String) {
        val body = json.encodeToString(PushTokenRequest(pushToken)).toRequestBody(mediaType)
        val request = Request.Builder().url("$base/api/v1/devices/$deviceId/push-token")
            .header("Authorization", "Bearer $token").post(body).build()
        http.newCall(request).await().requireSuccess().close()
    }
    suspend fun subscribe(base: String, token: String, deviceId: String, homeId: String) {
        val request = Request.Builder().url("$base/api/v1/devices/$deviceId/subscriptions/$homeId")
            .header("Authorization", "Bearer $token").put(ByteArray(0).toRequestBody(null)).build()
        http.newCall(request).await().requireSuccess().close()
    }
    suspend fun release(base: String, token: String, channel: String): ReleaseInfo = request("$base/api/v1/releases/latest?channel=$channel", token)
}

