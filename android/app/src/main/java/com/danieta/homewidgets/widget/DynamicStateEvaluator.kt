package com.danieta.homewidgets.widget

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive

data class StateSnapshot(val state: String, val attributes: JsonObject)

data class DynamicVisual(
    val id: String,
    val backgroundColor: Int,
    val iconColor: Int,
)

/** Evaluates the first matching rule. Array order is therefore the explicit priority order. */
object DynamicStateEvaluator {
    fun dependencies(overrides: Map<String, JsonElement>): Set<String> {
        val config = overrides["dynamicState"] as? JsonObject ?: return emptySet()
        val explicit = (config["dependencies"] as? JsonArray).strings()
        val referenced = (config["rules"] as? JsonArray).orEmpty().flatMap ruleMap@ { rule ->
            val conditions = ((rule as? JsonObject)?.get("conditions") as? JsonArray).orEmpty()
            conditions.flatMap conditionMap@ { condition ->
                val value = condition as? JsonObject ?: return@conditionMap emptyList()
                val entities = (value["entities"] as? JsonArray).strings()
                val references = (value["checks"] as? JsonArray).orEmpty().mapNotNull { check ->
                    (((check as? JsonObject)?.get("valueFrom") as? JsonObject)?.get("entityId") as? JsonPrimitive)?.contentOrNull
                }
                entities + references
            }
        }
        return (explicit + referenced).toSet()
    }

    fun evaluate(overrides: Map<String, JsonElement>, states: Map<String, StateSnapshot>): DynamicVisual? {
        val config = overrides["dynamicState"] as? JsonObject ?: return null
        val rules = config["rules"] as? JsonArray ?: return null
        for (element in rules) {
            val rule = element as? JsonObject ?: continue
            val conditions = rule["conditions"] as? JsonArray ?: continue
            val match = rule.string("match") ?: "all"
            val results = conditions.map { matchesCondition(it as? JsonObject ?: return@map false, states) }
            if (combine(results, match)) {
                val background = rule.string("background")?.let(::parseDynamicColor) ?: continue
                val icon = rule.string("iconColor")?.let(::parseDynamicColor) ?: continue
                return DynamicVisual(rule.string("id") ?: "dynamic", background, icon)
            }
        }
        return null
    }

    private fun matchesCondition(condition: JsonObject, states: Map<String, StateSnapshot>): Boolean {
        val entities = (condition["entities"] as? JsonArray).strings()
        if (entities.isEmpty()) return false
        val checks = condition["checks"] as? JsonArray ?: return false
        val perEntityMatch = condition.string("match") ?: "all"
        val entityResults = entities.map entityMap@ { entityId ->
            val snapshot = states[entityId]
            combine(checks.map checkMap@ { matchesCheck(it as? JsonObject ?: return@checkMap false, snapshot, states) }, perEntityMatch)
        }
        return combine(entityResults, condition.string("quantifier") ?: "all")
    }

    private fun matchesCheck(check: JsonObject, snapshot: StateSnapshot?, states: Map<String, StateSnapshot>): Boolean {
        val attribute = check.string("attribute") ?: "state"
        val actual = value(snapshot, attribute)
        val operator = check.string("operator") ?: "equals"
        if (operator == "exists") return actual != null && actual !is JsonNull
        if (operator == "missing") return actual == null || actual is JsonNull
        val expected = (check["valueFrom"] as? JsonObject)?.let { reference ->
            val entityId = reference.string("entityId") ?: return@let null
            value(states[entityId], reference.string("attribute") ?: "state")
        } ?: check["value"]
        val values = (check["values"] as? JsonArray)?.toList() ?: listOfNotNull(expected)
        val equal = values.any { equivalent(actual, it) }
        return when (operator) {
            "equals", "in" -> equal
            "not-equals", "not-in" -> !equal
            else -> false
        }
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
        return if (ln != null && rn != null) ln == rn else l == r
    }

    private fun combine(values: List<Boolean>, mode: String) = values.isNotEmpty() && if (mode == "any") values.any { it } else values.all { it }
    private fun JsonObject.string(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
    private fun JsonArray?.strings() = this.orEmpty().mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
}

internal fun parseDynamicColor(value: String): Int? = runCatching {
    val clean = value.removePrefix("#")
    (if (clean.length == 6) "ff$clean" else clean).toLong(16).toInt()
}.getOrNull()
