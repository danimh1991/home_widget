package com.danieta.homewidgets.widget

import android.util.Log
import com.danieta.homewidgets.Services
import com.danieta.homewidgets.model.CollectionDocument
import kotlinx.coroutines.*
import kotlinx.serialization.json.*

// Preserve broadcast order, including across widgets bound to the same entity.
internal object ClimateQueue {
    private data class Tap(val id: WidgetActionIdentity, val finish: () -> Unit)
    private val queues = mutableMapOf<String, MutableList<Tap>>()
    private val adjustments = setOf(PrimaryAction.WARMER, PrimaryAction.COLDER)

    @Synchronized
    fun enqueue(services: Services, id: WidgetActionIdentity, finish: () -> Unit) {
        val entity = id.entityId
        val tap = Tap(id, finish)
        queues[entity]?.let { it.add(tap); return }
        queues[entity] = mutableListOf(tap)
        services.scope.launch {
            while (true) {
                delay(180)
                val batch = take(entity) ?: break
                try {
                    execute(services, batch.map { it.id })
                } catch (error: Exception) {
                    Log.w("ClimateQueue", "No se pudo confirmar la acción", error)
                } finally {
                    batch.forEach { it.finish() }
                }
            }
        }
    }

    @Synchronized
    private fun take(entity: String): List<Tap>? {
        val queue = queues.getValue(entity)
        val first = queue.firstOrNull()?.id
        if (first == null) {
            queues.remove(entity)
            return null
        }
        val count = if (first.operation in adjustments) queue.takeWhile {
            it.id.operation in adjustments && it.id.copy(operation = first.operation) == first
        }.size else 1
        return queue.take(count).also { queue.subList(0, count).clear() }
    }

    private suspend fun execute(s: Services, batch: List<WidgetActionIdentity>) {
        val id = batch.first()
        val dao = s.database.dao()
        val binding = dao.widget(id.appWidgetId) ?: return
        if (binding.collectionId != id.collectionId) return
        val home = s.preferences.homeId() ?: return
        val docs = dao.collections().filter { it.homeId == home }.associate {
            it.id to s.json.decodeFromString<CollectionDocument>(it.payloadJson)
        }
        val doc = docs[id.collectionId] ?: return
        val local = s.json.parseToJsonElement(binding.appearanceJson).jsonObject
        val section = if (doc.type == "composite") {
            CompositeCollectionResolver.resolve(doc, docs, local).find { it.id == id.sectionId } ?: return
        } else null
        val item = (section?.items ?: doc.items).find { it.entityId == id.entityId } ?: return
        val config = WidgetPresentation.appearance(section?.appearance ?: (doc.appearance + local))
            .controls(id.entityId, item.overrides) ?: return
        suspend fun read() = dao.states(listOf(id.entityId)).singleOrNull()?.let {
            Thermostat(config, it.state, s.json.parseToJsonElement(it.attributesJson).jsonObject, it.stale)
        }
        val device = read() ?: return
        val command = device.batch(batch.map { it.operation }) ?: return
        s.haApi.callService(requireNotNull(s.preferences.haUrl()), s.auth.homeAssistantAccessToken(),
            "climate", command.service, id.entityId, command.data)
        val expected = JsonObject(command.data).decimal("temperature")
        // Give the existing websocket a chance to confirm before invoking reconciliation.
        suspend fun confirmed(): Boolean {
            val current = read() ?: return false
            if (expected != null) return current.attributes.decimal("temperature")?.compareTo(expected) == 0
            return current.mode != device.mode
        }
        repeat(8) { if (confirmed()) return; delay(125) }
        s.sync.sync("climate_confirmation")
        repeat(16) { if (confirmed()) return; delay(125) }
        Log.w("ClimateQueue", "Sin confirmación del dispositivo")
    }
}
