package com.danieta.homewidgets.widget

import com.danieta.homewidgets.model.CollectionDocument
import com.danieta.homewidgets.model.CollectionItem
import com.danieta.homewidgets.model.CollectionSection
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

data class ResolvedWidgetSection(
    val id: String,
    val name: String,
    val position: Int,
    val visible: Boolean,
    val showTitle: Boolean,
    val items: List<CollectionItem>,
    val appearance: Map<String, JsonElement>,
    val entityGroups: Map<String, List<String>>,
    val missingReference: String? = null,
    val icon: String? = null,
)

object CompositeCollectionResolver {
    fun resolve(
        root: CollectionDocument,
        collections: Map<String, CollectionDocument>,
        local: Map<String, JsonElement> = emptyMap(),
    ): List<ResolvedWidgetSection> {
        val localSections = local["sections"] as? JsonObject ?: JsonObject(emptyMap())
        return root.sections.flatMap { section ->
            resolveSection(section.copy(entityGroups = root.entityGroups + section.entityGroups), collections, localSections[section.id] as? JsonObject, setOf(root.id))
        }.filter { it.visible }.sortedBy { it.position }
    }

    private fun resolveSection(
        section: CollectionSection,
        collections: Map<String, CollectionDocument>,
        local: JsonObject?,
        path: Set<String>,
    ): List<ResolvedWidgetSection> {
        val localAppearance = local?.get("appearance") as? JsonObject ?: JsonObject(emptyMap())
        val visible = local?.bool("visible") ?: section.visible
        val position = local?.int("position") ?: section.position
        val title = local?.string("name") ?: section.name
        val showTitle = local?.bool("showTitle") ?: section.showTitle ?: true
        val referenceId = section.collectionId
        if (referenceId == null) return listOf(ResolvedWidgetSection(
            section.id, title, position, visible, showTitle, section.items,
            section.appearance + localAppearance, section.entityGroups, icon = section.icon,
        ))
        if (referenceId in path) return listOf(ResolvedWidgetSection(
            section.id, title, position, visible, showTitle, emptyList(), section.appearance + localAppearance, section.entityGroups,
            "Referencia circular",
        ))
        val referenced = collections[referenceId] ?: return listOf(ResolvedWidgetSection(
            section.id, title, position, visible, showTitle, emptyList(), section.appearance + localAppearance, section.entityGroups,
            "Colección referenciada no disponible",
        ))
        if (referenced.type == "composite") {
            return referenced.sections.flatMapIndexed { index, nested ->
                val inherited = nested.copy(
                    id = "${section.id}:${nested.id}",
                    name = if (referenced.sections.size == 1) title else nested.name,
                    icon = section.icon?.takeIf { referenced.sections.size == 1 } ?: nested.icon,
                    position = position * 100 + index,
                    appearance = referenced.appearance + nested.appearance + section.appearance + localAppearance,
                    entityGroups = referenced.entityGroups + nested.entityGroups + section.entityGroups,
                )
                resolveSection(inherited, collections, null, path + referenceId)
            }
        }
        return listOf(ResolvedWidgetSection(
            section.id, title.ifBlank { referenced.name }, position, visible, showTitle,
            referenced.items, referenced.appearance + section.appearance + localAppearance,
            referenced.entityGroups + section.entityGroups, icon = section.icon,
        ))
    }
}

private fun JsonObject.string(key: String) = get(key)?.jsonPrimitive?.contentOrNull
private fun JsonObject.int(key: String) = get(key)?.jsonPrimitive?.intOrNull
private fun JsonObject.bool(key: String) = get(key)?.jsonPrimitive?.booleanOrNull
