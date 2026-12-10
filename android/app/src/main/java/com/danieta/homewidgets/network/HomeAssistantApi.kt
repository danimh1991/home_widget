package com.danieta.homewidgets.network

import android.net.Uri
import com.danieta.homewidgets.model.HaState
import com.danieta.homewidgets.model.HaTokenResponse
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.put
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

class HomeAssistantApi(private val http: OkHttpClient, private val json: Json) {
    val redirectUri = "danieta-widgets://auth/callback"
    fun authorizationUrl(baseUrl: String, clientId: String, state: String): Uri = Uri.parse("${baseUrl.trimEnd('/')}/auth/authorize").buildUpon()
        .appendQueryParameter("client_id", clientId).appendQueryParameter("redirect_uri", redirectUri)
        .appendQueryParameter("state", state).build()
    suspend fun exchangeCode(baseUrl: String, clientId: String, code: String): HaTokenResponse = token(baseUrl, FormBody.Builder()
        .add("grant_type", "authorization_code").add("code", code).add("client_id", clientId).build())
    suspend fun refresh(baseUrl: String, clientId: String, refreshToken: String): HaTokenResponse = token(baseUrl, FormBody.Builder()
        .add("grant_type", "refresh_token").add("refresh_token", refreshToken).add("client_id", clientId).build())
    private suspend fun token(baseUrl: String, body: FormBody): HaTokenResponse {
        val request = Request.Builder().url("${baseUrl.trimEnd('/')}/auth/token").post(body).build()
        return http.newCall(request).await().requireSuccess().use { json.decodeFromString(it.body.string()) }
    }
    suspend fun states(baseUrl: String, accessToken: String): List<HaState> {
        val request = Request.Builder().url("${baseUrl.trimEnd('/')}/api/states").header("Authorization", "Bearer $accessToken").build()
        return http.newCall(request).await().requireSuccess().use { json.decodeFromString(it.body.string()) }
    }
    suspend fun callService(baseUrl: String, accessToken: String, domain: String, service: String, entityId: String, data: Map<String, JsonElement> = emptyMap()): Int {
        val payload = buildJsonObject { put("entity_id", entityId); data.forEach { (key, value) -> put(key, value) } }.toString()
        val request = Request.Builder().url("${baseUrl.trimEnd('/')}/api/services/$domain/$service")
            .header("Authorization", "Bearer $accessToken").post(payload.toRequestBody("application/json".toMediaType())).build()
        return http.newCall(request).await().requireSuccess().use { it.code }
    }
}

