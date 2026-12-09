package com.danieta.homewidgets.sync

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import com.danieta.homewidgets.auth.AuthRepository
import com.danieta.homewidgets.data.AppPreferences
import com.danieta.homewidgets.data.CollectionEntity
import com.danieta.homewidgets.data.DanietaDao
import com.danieta.homewidgets.data.EntityStateEntity
import com.danieta.homewidgets.model.CollectionDocument
import com.danieta.homewidgets.network.HomeAssistantApi
import com.danieta.homewidgets.network.WorkerApi
import com.danieta.homewidgets.widget.CollectionWidgetProvider
import com.danieta.homewidgets.widget.WidgetActionReceiver
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

class SyncRepository(
    private val context: Context,
    private val dao: DanietaDao,
    private val preferences: AppPreferences,
    private val auth: AuthRepository,
    private val worker: WorkerApi,
    private val ha: HomeAssistantApi,
    private val json: Json,
) {
    suspend fun sync(reason: String = "manual") {
        val workerUrl = preferences.workerUrl() ?: return
        val haUrl = preferences.haUrl() ?: return
        val homeId = preferences.homeId() ?: return
        runCatching {
            val collections = worker.collections(workerUrl, auth.workerAccessToken(), homeId).items
            dao.upsertCollections(collections.map { it.toEntity(homeId) })
            if (collections.isNotEmpty()) dao.deleteMissingCollections(homeId, collections.map(CollectionDocument::id))
            val states = ha.states(haUrl, auth.homeAssistantAccessToken())
            val now = System.currentTimeMillis()
            dao.upsertStates(states.map { state -> EntityStateEntity(
                entityId = state.entityId, state = state.state,
                friendlyName = state.attributes["friendly_name"]?.jsonPrimitive?.contentOrNull ?: state.entityId,
                attributesJson = json.encodeToString(state.attributes), lastUpdated = now, stale = false,
            ) })
            states.forEach { WidgetActionReceiver.confirmed(it.entityId) }
            preferences.setLastSync(now)
        }.onFailure { dao.markAllStale() }.getOrThrow()
        updateWidgets(reason)
    }
    private fun CollectionDocument.toEntity(homeId: String) = CollectionEntity(id, homeId, name, revision, json.encodeToString(this), System.currentTimeMillis())
    fun updateWidgets(reason: String) {
        val manager = AppWidgetManager.getInstance(context)
        val component = ComponentName(context, CollectionWidgetProvider::class.java)
        val ids = manager.getAppWidgetIds(component)
        manager.notifyAppWidgetViewDataChanged(ids, com.danieta.homewidgets.R.id.widget_list)
        CollectionWidgetProvider.updateAll(context, manager, ids, reason)
    }
}

