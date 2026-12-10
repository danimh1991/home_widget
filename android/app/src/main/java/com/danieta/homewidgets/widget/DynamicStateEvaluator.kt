package com.danieta.homewidgets.widget

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.put

data class StateSnapshot(
    val state: String,
    val attributes: JsonObject,
    val lastUpdated: Long? = null,
    val stale: Boolean = false,
)

data class DynamicVisual(val id: String, val backgroundColor: Int, val iconColor: Int)
data class DynamicEvaluation(val visual: DynamicVisual?, val diagnostics: JsonObject)

/** Generic first-match rule engine. It has no knowledge of domains, seasons, temperatures or rule ids. */
object DynamicStateEvaluator {
    fun dependencies(
        overrides: Map<String, JsonElement>,
        entityGroups: Map<String, List<String>> = emptyMap(),
    ): Set<String> {
        val config = overrides["dynamicState"] as? JsonObject ?: return emptySet()
        val result = linkedSetOf<String>()
        result += (config["dependencies"] as? JsonArray).strings()
        (config["rules"] as? JsonArray).orEmpty().forEach ruleLoop@ { ruleElement ->
            val rule = ruleElement as? JsonObject ?: return@ruleLoop
            (rule["conditions"] as? JsonArray).orEmpty().forEach conditionLoop@ { conditionElement ->
                val condition = conditionElement as? JsonObject ?: return@conditionLoop
                result += resolvedEntities(condition, entityGroups).first
                (condition["checks"] as? JsonArray).orEmpty().forEach { checkElement ->
                    val reference = (checkElement as? JsonObject)?.get("valueFrom") as? JsonObject
                    reference?.string("entityId")?.let(result::add)
                }
            }
        }
        return result
    }

    fun evaluate(
        overrides: Map<String, JsonElement>,
        states: Map<String, StateSnapshot>,
        entityGroups: Map<String, List<String>> = emptyMap(),
    ): DynamicVisual? = evaluateDetailed(overrides, states, entityGroups)?.visual

    fun evaluateDetailed(
        overrides: Map<String, JsonElement>,
        states: Map<String, StateSnapshot>,
        entityGroups: Map<String, List<String>> = emptyMap(),
    ): DynamicEvaluation? {
        val config = overrides["dynamicState"] as? JsonObject ?: return null
        val rules = config["rules"] as? JsonArray ?: return null
        val errors = mutableListOf<String>()
        val ruleDiagnostics = mutableListOf<JsonObject>()
        var selected: DynamicVisual? = null
        var selectedRule: String? = null

        for ((index, element) in rules.withIndex()) {
            val rule = element as? JsonObject
            if (rule == null) {
                errors += "Regla $index no es un objeto"
                continue
            }
            val conditionDiagnostics = mutableListOf<JsonObject>()
            val conditionResults = (rule["conditions"] as? JsonArray).orEmpty().map { conditionElement ->
                evaluateCondition(conditionElement as? JsonObject, states, entityGroups, errors).also(conditionDiagnostics::add).bool("result")
            }
            val result = combine(conditionResults, rule.string("match") ?: "all")
            val id = rule.string("id") ?: "rule-$index"
            val backgroundText = rule.string("background")
            val iconText = rule.string("iconColor")
            val background = backgroundText?.let(::parseDynamicColor)
            val icon = iconText?.let(::parseDynamicColor)
            if (background == null || icon == null) errors += "La regla $id contiene un color inválido"
            val chosen = selected == null && result && background != null && icon != null
            if (chosen) {
                selected = DynamicVisual(id, background!!, icon!!)
                selectedRule = id
            }
            ruleDiagnostics += buildJsonObject {
                put("index", index); put("id", id); put("match", rule.string("match") ?: "all")
                put("conditions", JsonArray(conditionDiagnostics)); put("result", result); put("selected", chosen)
                backgroundText?.let { put("background", it) }; iconText?.let { put("iconColor", it) }
            }
        }

        val effectiveDependencies = dependencies(overrides, entityGroups)
        val requestedAttributes = requestedAttributes(config, entityGroups)
        val now = System.currentTimeMillis()
        val diagnostics = buildJsonObject {
            put("selectedRule", selectedRule?.let(::JsonPrimitive) ?: JsonNull)
            put("dependencies", buildJsonArray { effectiveDependencies.forEach { add(JsonPrimitive(it)) } })
            put("entityGroups", buildJsonObject {
                entityGroups.toSortedMap().forEach { (name, entities) ->
                    put(name, buildJsonArray { entities.distinct().forEach { add(JsonPrimitive(it)) } })
                }
            })
            put("states", buildJsonObject {
                effectiveDependencies.forEach { entityId ->
                    val snapshot = states[entityId]
                    put(entityId, if (snapshot == null) JsonNull else buildJsonObject {
                        put("state", snapshot.state); put("stale", snapshot.stale)
                        snapshot.lastUpdated?.let { put("lastUpdated", it); put("ageMs", (now - it).coerceAtLeast(0)) }
                        put("attributes", buildJsonObject {
                            requestedAttributes[entityId].orEmpty().forEach { attribute ->
                                snapshot.attributes[attribute]?.let { put(attribute, it) }
                            }
                        })
                    })
                }
            })
            put("rules", JsonArray(ruleDiagnostics))
            put("errors", buildJsonArray { errors.distinct().forEach { add(JsonPrimitive(it)) } })
            selected?.let {
                put("selectedVisual", buildJsonObject {
                    put("background", dynamicColorText(it.backgroundColor)); put("iconColor", dynamicColorText(it.iconColor))
                })
            }
        }
        return DynamicEvaluation(selected, diagnostics)
    }

    private fun evaluateCondition(
        condition: JsonObject?,
        states: Map<String, StateSnapshot>,
        groups: Map<String, List<String>>,
        errors: MutableList<String>,
    ): JsonObject {
        if (condition == null) return buildJsonObject { put("result", false); put("error", "Condición inválida") }
        val (entities, groupErrors) = resolvedEntities(condition, groups)
        errors += groupErrors
        val checks = condition["checks"] as? JsonArray ?: JsonArray(emptyList())
        val perEntity = entities.map { entityId ->
            val checkDiagnostics = checks.map { evaluateCheck(it as? JsonObject, states[entityId], states) }
            val result = combine(checkDiagnostics.map { it.bool("result") }, condition.string("match") ?: "all")
            buildJsonObject {
                put("entityId", entityId); put("checks", JsonArray(checkDiagnostics)); put("result", result)
            }
        }
        val result = combine(perEntity.map { it.bool("result") }, condition.string("quantifier") ?: "all")
        return buildJsonObject {
            condition.string("entityGroup")?.let { put("entityGroup", it) }
            put("entities", buildJsonArray { entities.forEach { add(JsonPrimitive(it)) } })
            put("quantifier", condition.string("quantifier") ?: "all")
            put("match", condition.string("match") ?: "all")
            put("perEntity", JsonArray(perEntity)); put("result", result)
            if (entities.isEmpty()) put("error", "La condición no contiene entidades")
        }
    }

    private fun evaluateCheck(check: JsonObject?, snapshot: StateSnapshot?, states: Map<String, StateSnapshot>): JsonObject {
        if (check == null) return buildJsonObject { put("result", false); put("error", "Check inválido") }
        val attribute = check.string("attribute") ?: "state"
        val actual = value(snapshot, attribute)
        val operator = check.string("operator") ?: "equals"
        val reference = check["valueFrom"] as? JsonObject
        val referenced = reference?.string("entityId")?.let { entityId ->
            value(states[entityId], reference.string("attribute") ?: "state")
        }
        val expected = referenced ?: check["value"]
        val values = (check["values"] as? JsonArray)?.toList() ?: listOfNotNull(expected)
        val equal = values.any { equivalent(actual, it) }
        val result = when (operator) {
            "exists" -> actual != null && actual !is JsonNull
            "missing" -> actual == null || actual is JsonNull
            "equals", "in" -> equal
            "not-equals", "not-in" -> actual != null && actual !is JsonNull && !equal
            else -> false
        }
        return buildJsonObject {
            put("attribute", attribute); put("operator", operator)
            put("actual", actual ?: JsonNull)
            put("expected", JsonArray(values))
            reference?.let { put("valueFrom", it) }
            put("result", result)
        }
    }

    private fun resolvedEntities(condition: JsonObject, groups: Map<String, List<String>>): Pair<List<String>, List<String>> {
        val entities = (condition["entities"] as? JsonArray).strings().toMutableList()
        val names = buildList {
            condition.string("entityGroup")?.let(::add)
            addAll((condition["entityGroups"] as? JsonArray).strings())
        }
        val errors = mutableListOf<String>()
        names.forEach { name ->
            val group = groups[name]
            when {
                group == null -> errors += "Grupo de entidades inexistente: $name"
                group.isEmpty() -> errors += "Grupo de entidades vacío: $name"
                else -> entities += group
            }
        }
        return entities.distinct() to errors
    }

    private fun requestedAttributes(config: JsonObject, groups: Map<String, List<String>>): Map<String, Set<String>> {
        val result = mutableMapOf<String, MutableSet<String>>()
        (config["rules"] as? JsonArray).orEmpty().forEach ruleLoop@ { rule ->
            ((rule as? JsonObject)?.get("conditions") as? JsonArray).orEmpty().forEach conditionLoop@ { conditionElement ->
                val condition = conditionElement as? JsonObject ?: return@conditionLoop
                val entities = resolvedEntities(condition, groups).first
                (condition["checks"] as? JsonArray).orEmpty().forEach checkLoop@ { checkElement ->
                    val check = checkElement as? JsonObject ?: return@checkLoop
                    val attribute = check.string("attribute") ?: "state"
                    if (attribute != "state") entities.forEach { id -> result.getOrPut(id, ::mutableSetOf).add(attribute) }
                    val reference = check["valueFrom"] as? JsonObject
                    reference?.string("entityId")?.let { id ->
                        val attribute = reference.string("attribute") ?: "state"
                        if (attribute != "state") result.getOrPut(id, ::mutableSetOf).add(attribute)
                    }
                }
            }
        }
        return result
    }

    private fun value(snapshot: StateSnapshot?, attribute: String): JsonElement? = when {
        snapshot == null -> null
        attribute == "state" -> JsonPrimitive(snapshot.state)
        else -> snapshot.attributes[attribute]
    }

    private fun equivalent(left: JsonElement?, right: JsonElement?): Boolean {
        if (left == null || right == null || left is JsonNull || right is JsonNull) return left == right
        val l = (left as? JsonPrimitive)?.contentOrNull ?: left.toString()
        val r = (right as? JsonPrimitive)?.contentOrNull ?: right.toString()
        val ln = l.toDoubleOrNull()
        val rn = r.toDoubleOrNull()
        return if (ln != null && rn != null) ln.compareTo(rn) == 0 else l == r
    }

    private fun combine(values: List<Boolean>, mode: String) =
        values.isNotEmpty() && if (mode == "any") values.any { it } else values.all { it }

    private fun JsonObject.string(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.bool(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull == "true"
    private fun JsonArray?.strings() = this.orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
}

internal fun parseDynamicColor(value: String): Int? = runCatching {
    val clean = value.removePrefix("#")
    require(clean.length == 6 || clean.length == 8)
    (if (clean.length == 6) "ff$clean" else clean.takeLast(2) + clean.take(6)).toLong(16).toInt()
}.getOrNull()

internal fun dynamicColorText(color: Int) = "#%02X%02X%02X%02X".format(
    color shr 16 and 0xff, color shr 8 and 0xff, color and 0xff, color ushr 24 and 0xff,
)
