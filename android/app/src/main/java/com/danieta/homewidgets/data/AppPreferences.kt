package com.danieta.homewidgets.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first
import java.util.UUID

private val Context.dataStore by preferencesDataStore("danieta_preferences")

class AppPreferences(private val context: Context) {
    private object Keys {
        val haUrl = stringPreferencesKey("ha_url")
        val workerUrl = stringPreferencesKey("worker_url")
        val homeId = stringPreferencesKey("home_id")
        val deviceId = stringPreferencesKey("device_id")
        val installationId = stringPreferencesKey("installation_id")
        val lastSync = longPreferencesKey("last_sync")
        val websocketConnected = booleanPreferencesKey("websocket_connected")
        val releaseChannel = stringPreferencesKey("release_channel")
    }
    suspend fun installationId(): String {
        val existing = context.dataStore.data.first()[Keys.installationId]
        if (existing != null) return existing
        return UUID.randomUUID().toString().also { value -> context.dataStore.edit { it[Keys.installationId] = value } }
    }
    suspend fun configure(haUrl: String? = null, workerUrl: String? = null, homeId: String? = null, deviceId: String? = null) {
        context.dataStore.edit { values ->
            haUrl?.let { values[Keys.haUrl] = it.trimEnd('/') }
            workerUrl?.let { values[Keys.workerUrl] = it.trimEnd('/') }
            homeId?.let { values[Keys.homeId] = it }
            deviceId?.let { values[Keys.deviceId] = it }
        }
    }
    suspend fun haUrl() = context.dataStore.data.first()[Keys.haUrl]
    suspend fun workerUrl() = context.dataStore.data.first()[Keys.workerUrl]
    suspend fun homeId() = context.dataStore.data.first()[Keys.homeId]
    suspend fun deviceId() = context.dataStore.data.first()[Keys.deviceId]
    suspend fun lastSync() = context.dataStore.data.first()[Keys.lastSync] ?: 0L
    suspend fun setLastSync(value: Long) = context.dataStore.edit { it[Keys.lastSync] = value }
    suspend fun setWebsocketConnected(value: Boolean) = context.dataStore.edit { it[Keys.websocketConnected] = value }
    suspend fun websocketConnected() = context.dataStore.data.first()[Keys.websocketConnected] ?: false
    suspend fun releaseChannel() = context.dataStore.data.first()[Keys.releaseChannel] ?: "stable"
    suspend fun setReleaseChannel(value: String) = context.dataStore.edit { it[Keys.releaseChannel] = value }
    suspend fun clearConnection() = context.dataStore.edit { values ->
        listOf(Keys.haUrl, Keys.workerUrl, Keys.homeId, Keys.deviceId).forEach(values::remove)
    }
}

