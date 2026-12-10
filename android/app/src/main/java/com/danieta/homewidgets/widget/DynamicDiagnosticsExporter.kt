package com.danieta.homewidgets.widget

import com.danieta.homewidgets.Services
import com.danieta.homewidgets.model.CollectionDocument
import com.danieta.homewidgets.model.CollectionItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

object DynamicDiagnosticsExporter {
    private data class Target(
        val collection: String,
        val section: String?,
        val item: CollectionItem,
        val appearance: Map<String, JsonElement>,
        val groups: Map<String, List<String>>,
    )

    suspend fun export(services: Services): String {
        val documents = services.database.dao().collections().mapNotNull { entity ->
            runCatching { services.json.decodeFromString<CollectionDocument>(entity.payloadJson) }.getOrNull()?.let { entity.id to it }
        }.toMap()
        val targets = documents.values.flatMap { document ->
            if (document.type == "composite") {
                CompositeCollectionResolver.resolve(document, documents).flatMap { section ->
                    section.items.filter { it.overrides["dynamicState"] != null }.map {
                        Target(document.name, section.name, it, section.appearance, section.entityGroups)
                    }
                }
            } else {
                document.items.filter { it.overrides["dynamicState"] != null }.map {
                    Target(document.name, null, it, document.appearance, document.entityGroups)
                }
            }
        }
        val ids = targets.flatMap { DynamicStateEvaluator.dependencies(it.item.overrides, it.groups) }.distinct()
        val entities = if (ids.isEmpty()) emptyMap() else services.database.dao().states(ids).associateBy { it.entityId }
        val snapshots = entities.mapValues { (_, state) ->
            StateSnapshot(
                state.state,
                runCatching { services.json.parseToJsonElement(state.attributesJson).jsonObject }.getOrDefault(JsonObject(emptyMap())),
                state.lastUpdated,
                state.stale,
            )
        }
        val root = buildJsonObject {
            put("generatedAt", System.currentTimeMillis())
            put("items", buildJsonArray {
                targets.forEach { target ->
                    val state = entities[target.item.entityId]
                    val attributes = snapshots[target.item.entityId]?.attributes ?: JsonObject(emptyMap())
                    val evaluation = DynamicStateEvaluator.evaluateDetailed(target.item.overrides, snapshots, target.groups)
                    val presentation = WidgetPresentation.item(
                        target.item,
                        state?.friendlyName ?: target.item.entityId,
                        state?.state,
                        attributes,
                        WidgetPresentation.appearance(target.appearance),
                        stale = state?.stale == true,
                        dependencyStates = snapshots,
                        entityGroups = target.groups,
                    )
                    add(buildJsonObject {
                        put("collection", target.collection)
                        target.section?.let { put("section", it) }
                        put("entityId", target.item.entityId)
                        put("evaluation", evaluation?.diagnostics ?: JsonObject(emptyMap()))
                        put("rendered", buildJsonObject {
                            put("background", dynamicColorText(presentation.backgroundColor))
                            put("iconColor", dynamicColorText(presentation.iconColor))
                            put("rule", presentation.dynamicRuleId ?: "")
                        })
                    })
                }
            })
        }
        return Json { prettyPrint = true }.encodeToString(JsonObject.serializer(), root)
    }
}
