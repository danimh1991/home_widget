package com.danieta.homewidgets.widget

import kotlinx.serialization.json.*
import java.math.BigDecimal

internal fun JsonObject.str(key: String) = (get(key) as? JsonPrimitive)?.contentOrNull
internal fun JsonObject.number(key: String, fallback: Int) = str(key)?.toIntOrNull() ?: fallback
internal fun JsonObject.decimal(key: String) = str(key)?.toBigDecimalOrNull()
    ?.takeIf { it.scale() in -8..8 && it.precision() <= 16 }
internal fun JsonObject.obj(key: String) = get(key) as? JsonObject ?: JsonObject(emptyMap())

internal fun JsonObject.merge(other: JsonObject): JsonObject = JsonObject(this + other.mapValues { (key, value) ->
    if (value is JsonObject) obj(key).merge(value) else value
})

internal fun WidgetAppearance.controls(entity: String, overrides: Map<String, JsonElement>): JsonObject? {
    if (!entity.startsWith("climate.")) return null
    val custom = overrides["thermostat"] as? JsonObject ?: return thermostat
    return thermostat?.merge(custom) ?: custom
}

internal class Thermostat(val config: JsonObject, val mode: String?, val attributes: JsonObject, stale: Boolean) {
    val available = !stale && mode != null && mode !in listOf("unknown", "unavailable")
    private val features = attributes.number("supported_features", 0)
    private val modes = (attributes["hvac_modes"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty()
    val rows = ((config["rows"] as? JsonArray)?.map { row ->
        row.jsonArray.map { it.jsonPrimitive.content }
    } ?: listOf(listOf("name", "ambient"), listOf("minus", "target", "plus"))).map { row ->
        row.filter { style(it).str("visible") != "false" }
    }.filter { it.isNotEmpty() }

    fun style(part: String) = config.obj("styles").obj(part)

    fun value(part: String): String {
        val style = style(part)
        val key = when (part) {
            "ambient" -> "current_temperature"
            "humidity" -> "current_humidity"
            else -> "temperature"
        }
        val value = attributes.decimal(key)?.takeIf { available } ?: return "—"
        val digits = style.number("decimals", -1)
        return (if (digits in 0..4) value.setScale(digits, java.math.RoundingMode.HALF_UP)
            else value.stripTrailingZeros()).toPlainString() + (style.str("unit") ?: if (part == "humidity") "%" else "°")
    }

    fun adjust(base: BigDecimal?, direction: Int): BigDecimal? {
        if (!available || features and 1 == 0 || config.str("editable") == "false" || base == null) return null
        val low = attributes.decimal("min_temp") ?: return null
        val high = attributes.decimal("max_temp") ?: return null
        val step = attributes.decimal("target_temp_step")?.takeIf { it.signum() > 0 } ?: return null
        val delta = config.decimal("step")?.takeIf { it.signum() > 0 && (it % step).signum() == 0 } ?: step
        return (base + delta * direction.toBigDecimal()).takeIf { base in low..high && it in low..high }
    }

    fun batch(operations: List<PrimaryAction>): ClimateCommand? {
        if (operations.size == 1) return command(operations.first())
        val initial = attributes.decimal("temperature") ?: return null
        var target = initial
        for (op in operations) {
            val next = command(op, target) ?: continue
            target = JsonObject(next.data).decimal("temperature") ?: return null
        }
        return if (target.compareTo(initial) == 0) null
            else ClimateCommand("set_temperature", mapOf("temperature" to JsonPrimitive(target)))
    }

    fun command(op: PrimaryAction, base: BigDecimal? = attributes.decimal("temperature")): ClimateCommand? {
        if (!available) return null
        val parts = rows.flatten()
        return when (op) {
            PrimaryAction.WARMER, PrimaryAction.COLDER -> {
                val up = op == PrimaryAction.WARMER
                if ((if (up) "plus" else "minus") !in parts) return null
                adjust(base, if (up) 1 else -1)?.let {
                    ClimateCommand("set_temperature", mapOf("temperature" to JsonPrimitive(it)))
                }
            }
            PrimaryAction.POWER -> {
                val on = mode == "off"
                if ("power" in parts && features and (if (on) 256 else 128) != 0)
                    ClimateCommand(if (on) "turn_on" else "turn_off") else null
            }
            PrimaryAction.NEXT_MODE -> if ("selector" in parts && modes.size > 1 && mode in modes)
                ClimateCommand("set_hvac_mode", mapOf("hvac_mode" to JsonPrimitive(modes[(modes.indexOf(mode) + 1) % modes.size]))) else null
            else -> null
        }
    }
}

internal data class ClimateCommand(val service: String, val data: Map<String, JsonElement> = emptyMap())
