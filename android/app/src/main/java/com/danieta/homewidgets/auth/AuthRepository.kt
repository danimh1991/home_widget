package com.danieta.homewidgets.auth

import com.danieta.homewidgets.BuildConfig
import com.danieta.homewidgets.data.AppPreferences
import com.danieta.homewidgets.model.DeviceRegistration
import com.danieta.homewidgets.model.PairingRequest
import com.danieta.homewidgets.network.HomeAssistantApi
import com.danieta.homewidgets.network.WorkerApi
import com.danieta.homewidgets.security.SecureTokenStore
import java.util.UUID

class AuthRepository(
    private val preferences: AppPreferences,
    private val tokens: SecureTokenStore,
    private val haApi: HomeAssistantApi,
    private val workerApi: WorkerApi,
) {
    fun beginHomeAssistantAuthorization(haUrl: String, workerUrl: String): Pair<android.net.Uri, String> {
        val state = UUID.randomUUID().toString()
        tokens.put("oauth_state", state)
        return haApi.authorizationUrl(haUrl, oauthClientId(workerUrl), state) to state
    }
    suspend fun completeHomeAssistantAuthorization(haUrl: String, code: String, state: String) {
        require(tokens.get("oauth_state") == state) { "La respuesta OAuth no coincide con la solicitud" }
        val result = haApi.exchangeCode(haUrl, oauthClientId(requireNotNull(preferences.workerUrl())), code)
        tokens.put("ha_access", result.accessToken)
        result.refreshToken?.let { tokens.put("ha_refresh", it) }
        tokens.put("ha_expiry", (System.currentTimeMillis() + result.expiresIn * 1000 - 30_000).toString())
        tokens.put("oauth_state", null)
        preferences.configure(haUrl = haUrl)
    }
    suspend fun pairWorker(workerUrl: String, code: String, deviceName: String): String {
        val session = workerApi.exchange(workerUrl, PairingRequest(code.uppercase(), preferences.installationId()))
        tokens.put("worker_access", session.accessToken)
        tokens.put("worker_refresh", session.refreshToken)
        tokens.put("worker_expiry", (System.currentTimeMillis() + session.expiresIn * 1000 - 30_000).toString())
        preferences.configure(workerUrl = workerUrl, homeId = session.homeId)
        val device = workerApi.registerDevice(workerUrl, session.accessToken, DeviceRegistration(
            installationId = preferences.installationId(), appVersion = BuildConfig.VERSION_NAME,
            protocolVersion = BuildConfig.PROTOCOL_VERSION, name = deviceName,
        ))
        preferences.configure(deviceId = device.id)
        workerApi.subscribe(workerUrl, session.accessToken, device.id, session.homeId)
        return session.homeId
    }
    suspend fun workerAccessToken(): String {
        val current = tokens.get("worker_access") ?: error("Sesión de Worker no configurada")
        if ((tokens.get("worker_expiry")?.toLongOrNull() ?: 0) > System.currentTimeMillis()) return current
        val base = preferences.workerUrl() ?: error("Worker no configurado")
        val refresh = tokens.get("worker_refresh") ?: error("Sesión caducada")
        val result = workerApi.refresh(base, refresh)
        tokens.put("worker_access", result.accessToken)
        tokens.put("worker_expiry", (System.currentTimeMillis() + result.expiresIn * 1000 - 30_000).toString())
        return result.accessToken
    }
    suspend fun homeAssistantAccessToken(): String {
        val current = tokens.get("ha_access") ?: error("Home Assistant no configurado")
        if ((tokens.get("ha_expiry")?.toLongOrNull() ?: 0) > System.currentTimeMillis()) return current
        val base = preferences.haUrl() ?: error("Home Assistant no configurado")
        val refresh = tokens.get("ha_refresh") ?: error("Se requiere volver a autenticar Home Assistant")
        val result = haApi.refresh(base, oauthClientId(requireNotNull(preferences.workerUrl())), refresh)
        tokens.put("ha_access", result.accessToken)
        tokens.put("ha_expiry", (System.currentTimeMillis() + result.expiresIn * 1000 - 30_000).toString())
        return result.accessToken
    }
    suspend fun isConfigured() = preferences.haUrl() != null && preferences.workerUrl() != null && tokens.get("worker_refresh") != null
    suspend fun logout() { tokens.clear(); preferences.clearConnection() }

    private fun oauthClientId(workerUrl: String) = "${workerUrl.trimEnd('/')}/"
}

