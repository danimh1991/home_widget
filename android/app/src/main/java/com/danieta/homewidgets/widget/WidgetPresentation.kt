package com.danieta.homewidgets.widget

import com.danieta.homewidgets.model.CollectionItem
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.jsonPrimitive

enum class WidgetLayout { AUTO, COMPACT_GRID, STANDARD_GRID, DETAILED_GRID, LIST, COVER_LIST }
enum class VisualType { AUTO, LIGHT, SWITCH, OUTLET, BUTTON, HEATING, COOLING, THERMOSTAT, AWNING, BLIND, FAN, SENSOR, TEMPERATURE, HUMIDITY, PRESENCE, WEATHER, MEDIA, GENERIC }
enum class VisualState { ON, OFF, PROCESSING, SUCCESS, UNAVAILABLE, UNKNOWN, STALE, ERROR, ACTION }
enum class PrimaryAction { AUTO, TOGGLE, TURN_ON, TURN_OFF, EXECUTE, OPEN, STOP, CLOSE, SET_POSITION, WARMER, COLDER, NEXT_MODE, POWER, OPEN_DETAILS, OPEN_ADVANCED, NONE }

data class WidgetAppearance(
    val thermostat: JsonObject? = null,
    val layout: WidgetLayout = WidgetLayout.AUTO,
    val defaultVisualType: VisualType = VisualType.AUTO,
    val theme: String = "dark",
    val columns: Int? = null,
    val automaticColumns: Boolean = true,
    val showTitle: Boolean = true,
    val showNames: Boolean = true,
    val showStates: Boolean = false,
    val showSecondary: Boolean = true,
    val showConnection: Boolean = true,
    val showSummary: Boolean = false,
    val showIcons: Boolean = true,
    val showRefreshButton: Boolean = false,
    val sectionGapDp: Int = 8,
    val showSectionSeparators: Boolean = true,
    val separatorColor: Int = 0xff3a4a59.toInt(),
    val separatorThicknessDp: Int = 1,
    val cardHeightDp: Int = 0,
    val minCardWidthDp: Int = 76,
    val iconSizeDp: Int = 0,
    val textSizeSp: Int = 0,
    val valueTextSizeSp: Int = 0,
    val secondaryButtonSizeDp: Int = 40,
    val progressBarHeightDp: Int = 5,
    val horizontalGapDp: Int = 4,
    val verticalGapDp: Int = 4,
    val itemPaddingDp: Int = 4,
    val widgetPaddingDp: Int = 8,
    val components: Set<String> = emptySet(),
    val widgetBackground: Int = 0xff19232f.toInt(),
    val activeBackground: Int = 0xff62502e.toInt(),
    val inactiveBackground: Int = 0xff2b3745.toInt(),
    val unavailableBackground: Int = 0xff39414b.toInt(),
    val errorBackground: Int = 0xff5b3438.toInt(),
    val activeIcon: Int = 0xffffd36a.toInt(),
    val inactiveIcon: Int = 0xffaab5c5.toInt(),
    val primaryText: Int = 0xffffffff.toInt(),
    val secondaryText: Int = 0xffb9c9df.toInt(),
)

data class ItemPresentation(
    val entityId: String,
    val name: String,
    val visualType: VisualType,
    val state: VisualState,
    val icon: String,
    val stateText: String,
    val secondaryText: String?,
    val action: PrimaryAction,
    val showName: Boolean,
    val showState: Boolean,
    val backgroundColor: Int,
    val iconColor: Int,
    val showIcon: Boolean = true,
    val components: Set<String> = emptySet(),
    val iconSizeDp: Int = 0,
    val textSizeSp: Int = 0,
    val cardHeightDp: Int = 0,
    val position: Int? = null,
    val supportsOpen: Boolean = true,
    val supportsStop: Boolean = true,
    val supportsClose: Boolean = true,
    val supportsSetPosition: Boolean = false,
    val positionEditable: Boolean = false,
    val iconBackgroundColor: Int = 0x00000000,
    val dynamicRuleId: String? = null,
    val dynamicDiagnostics: String? = null,
)

object WidgetPresentation {
    fun resolvedLayout(appearance: WidgetAppearance, items: List<CollectionItem>, collectionName: String = ""): WidgetAppearance {
        if (appearance.layout != WidgetLayout.AUTO) return appearance
        val looksLikeLights = collectionName.lowercase().let { "ilumin" in it || "luces" in it } || items.isNotEmpty() && items.all {
            it.overrides.string("visualType") == "light" || it.entityId.startsWith("light.")
        }
        val coversOnly = items.isNotEmpty() && items.all { it.entityId.startsWith("cover.") }
        val hasDetailed = items.any { it.entityId.startsWith("climate.") }
        return appearance.copy(layout = when { coversOnly -> WidgetLayout.COVER_LIST; hasDetailed -> WidgetLayout.DETAILED_GRID; looksLikeLights -> WidgetLayout.COMPACT_GRID; else -> WidgetLayout.STANDARD_GRID })
    }

    fun appearance(remote: Map<String, JsonElement>, local: Map<String, JsonElement> = emptyMap()): WidgetAppearance {
        val value = remote + if ("thermostat" in remote && "columns" !in local)
            local - "automaticColumns" else local
        val theme = value.string("theme") ?: "dark"
        val light = theme == "light"
        return WidgetAppearance(
            thermostat = value["thermostat"] as? JsonObject,
            layout = value.string("layout").asLayout(),
            defaultVisualType = value.string("defaultVisualType").asVisualType(),
            theme = theme,
            columns = value.int("columns")?.coerceIn(1, 8),
            automaticColumns = value.bool("automaticColumns") ?: value.int("columns").let { it == null },
            showTitle = value.bool("showTitle") ?: true,
            showNames = value.bool("showNames") ?: true,
            showStates = value.bool("showStates") ?: false,
            showSecondary = value.bool("showSecondaryValues") ?: true,
            showConnection = value.bool("showConnectionIndicator") ?: true,
            showSummary = value.bool("showSummary") ?: false,
            showIcons = value.bool("showIcons") ?: true,
            showRefreshButton = value.bool("showRefreshButton") ?: false,
            sectionGapDp = value.int("sectionGapDp")?.coerceIn(0, 32) ?: 8,
            showSectionSeparators = value.bool("showSectionSeparators") ?: true,
            separatorColor = value.color("separatorColor", 0xff3a4a59.toInt()),
            separatorThicknessDp = value.int("separatorThicknessDp")?.coerceIn(1, 4) ?: 1,
            cardHeightDp = value.int("cardHeightDp")?.coerceIn(48, 180) ?: 0,
            minCardWidthDp = value.int("minCardWidthDp")?.coerceIn(56, 240) ?: 76,
            iconSizeDp = value.int("iconSizeDp")?.coerceIn(18, 64) ?: 0,
            textSizeSp = value.int("textSizeSp")?.coerceIn(9, 24) ?: 0,
            valueTextSizeSp = value.int("valueTextSizeSp")?.coerceIn(9, 24) ?: 0,
            secondaryButtonSizeDp = value.int("secondaryButtonSizeDp")?.coerceIn(36, 64) ?: 40,
            progressBarHeightDp = value.int("progressBarHeightDp")?.coerceIn(2, 16) ?: 5,
            horizontalGapDp = value.int("horizontalGapDp")?.coerceIn(0, 24) ?: 4,
            verticalGapDp = value.int("verticalGapDp")?.coerceIn(0, 24) ?: 4,
            itemPaddingDp = value.int("itemPaddingDp")?.coerceIn(0, 24) ?: 4,
            widgetPaddingDp = value.int("widgetPaddingDp")?.coerceIn(0, 32) ?: 8,
            components = value.stringSet("components"),
            widgetBackground = value.color("widgetBackground", if (light) 0xffeef3f8.toInt() else 0xff19232f.toInt()),
            activeBackground = value.color("activeBackground", if (light) 0xffffe7aa.toInt() else 0xff62502e.toInt()),
            inactiveBackground = value.color("inactiveBackground", if (light) 0xffffffff.toInt() else 0xff2b3745.toInt()),
            unavailableBackground = value.color("unavailableBackground", if (light) 0xffdce1e7.toInt() else 0xff39414b.toInt()),
            errorBackground = value.color("errorBackground", if (light) 0xffffdadd.toInt() else 0xff5b3438.toInt()),
            activeIcon = value.color("activeIconColor", 0xffffd36a.toInt()),
            inactiveIcon = value.color("inactiveIconColor", if (light) 0xff536170.toInt() else 0xffaab5c5.toInt()),
            primaryText = value.color("primaryTextColor", if (light) 0xff18222e.toInt() else 0xffffffff.toInt()),
            secondaryText = value.color("secondaryTextColor", if (light) 0xff526273.toInt() else 0xffb9c9df.toInt()),
        )
    }

    fun columns(appearance: WidgetAppearance, widthDp: Int, itemCount: Int): Int {
        if (appearance.layout == WidgetLayout.COVER_LIST || appearance.layout == WidgetLayout.LIST) return 1
        if (!appearance.automaticColumns && appearance.columns != null) return minOf(appearance.columns, itemCount.coerceAtLeast(1))
        val byWidth = (widthDp / (if (appearance.thermostat != null) (appearance.minCardWidthDp + appearance.horizontalGapDp) else when (appearance.layout) {
            WidgetLayout.COMPACT_GRID -> 76
            WidgetLayout.DETAILED_GRID -> 142
            WidgetLayout.LIST, WidgetLayout.COVER_LIST -> Int.MAX_VALUE
            else -> appearance.minCardWidthDp.coerceAtLeast(56)
        })).coerceAtLeast(1)
        val desired = if (appearance.thermostat == null && itemCount == 9 && widthDp >= 300) 3 else byWidth
        return minOf(desired, itemCount.coerceAtLeast(1), 8)
    }

    fun item(
        item: CollectionItem,
        friendlyName: String,
        rawState: String?,
        attributes: JsonObject,
        appearance: WidgetAppearance,
        pending: Boolean = false,
        success: Boolean = false,
        error: Boolean = false,
        stale: Boolean = false,
        dependencyStates: Map<String, StateSnapshot> = emptyMap(),
        entityGroups: Map<String, List<String>> = emptyMap(),
    ): ItemPresentation {
        val o = item.overrides
        val domain = item.entityId.substringBefore('.')
        val visualType = (o.string("visualType").asVisualType().takeUnless { it == VisualType.AUTO }
            ?: appearance.defaultVisualType.takeUnless { it == VisualType.AUTO }
            ?: inferVisualType(domain, attributes))
        // Home Assistant buttons have no timestamp before their first press.
        val initialButton = rawState == "unknown" && domain == "button"
        val state = visualState(if (initialButton) "ready" else rawState, domain, pending, success, error, stale)
        val name = o.string("name") ?: friendlyName.takeUnless { it == item.entityId } ?: readableEntityName(item.entityId)
        val icon = resolveIcon(o, attributes, visualType, state, domain)
        val action = o.string("primaryAction").asAction().takeUnless { it == PrimaryAction.AUTO } ?: automaticAction(domain)
        val stateText = localizedState(state, rawState)
        val secondary = if (o.string("secondaryInformation") == "none") null else o.string("unit") ?: secondaryText(visualType, attributes)
        val dynamicEvaluation = DynamicStateEvaluator.evaluateDetailed(o, dependencyStates, entityGroups)
        val dynamic = dynamicEvaluation?.visual
        val defaultBackground = o.color(if (state == VisualState.ON) "activeBackground" else "inactiveBackground", when (state) {
            VisualState.ON -> appearance.activeBackground
            VisualState.ERROR -> appearance.errorBackground
            VisualState.UNAVAILABLE, VisualState.UNKNOWN -> appearance.unavailableBackground
            else -> appearance.inactiveBackground
        })
        val defaultIconColor = o.color(if (state == VisualState.ON) "activeColor" else "inactiveColor", when (state) {
            VisualState.ON -> appearance.activeIcon
            VisualState.PROCESSING -> 0xff91c9ff.toInt()
            VisualState.SUCCESS -> 0xff75d39a.toInt()
            VisualState.ERROR -> 0xfff18e8e.toInt()
            VisualState.STALE -> 0xffe0b66c.toInt()
            else -> appearance.inactiveIcon
        })
        val components = o.stringSet("components").ifEmpty { appearance.components }
        val supportedFeatures = attributes.int("supported_features") ?: 0
        val position = attributes.double("current_position")?.toInt()?.coerceIn(0, 100)
        val coverIdentityColor = visualType in setOf(VisualType.AWNING, VisualType.BLIND)
        val background = dynamic?.backgroundColor ?: defaultBackground
        val coverUnavailable = coverIdentityColor && state in setOf(VisualState.UNAVAILABLE, VisualState.UNKNOWN, VisualState.ERROR)
        val iconColor = if (coverUnavailable) defaultIconColor else dynamic?.iconColor ?: o.string("iconColor")?.let(::parseColor)
            ?: if (coverIdentityColor) 0xff14b8a6.toInt() else defaultIconColor
        val supportsSetPosition = domain == "cover" && supportedFeatures and 4 != 0 && position != null
        return ItemPresentation(item.entityId, name, visualType, state, icon, stateText, secondary, action,
            o.bool("showName") ?: appearance.showNames,
            o.bool("showState") ?: appearance.showStates, background, iconColor,
            showIcon = o.bool("showIcon") ?: appearance.showIcons,
            components = components,
            iconSizeDp = o.int("iconSizeDp")?.coerceIn(18, 64) ?: appearance.iconSizeDp,
            textSizeSp = o.int("textSizeSp")?.coerceIn(9, 24) ?: appearance.textSizeSp,
            cardHeightDp = o.int("cardHeightDp")?.coerceIn(48, 180) ?: appearance.cardHeightDp,
            position = position,
            supportsOpen = supportedFeatures == 0 || supportedFeatures and 1 != 0,
            supportsClose = supportedFeatures == 0 || supportedFeatures and 2 != 0,
            supportsStop = supportedFeatures == 0 || supportedFeatures and 8 != 0,
            supportsSetPosition = supportsSetPosition,
            positionEditable = supportsSetPosition && (o.bool("positionEditable") ?: true),
            iconBackgroundColor = o.color("iconBackground", 0x00000000),
            dynamicRuleId = dynamic?.id,
            dynamicDiagnostics = dynamicEvaluation?.diagnostics?.toString(),
        )
    }

    private fun inferVisualType(domain: String, a: JsonObject) = when {
        domain == "light" -> VisualType.LIGHT
        domain == "climate" -> VisualType.THERMOSTAT
        domain == "cover" && a.string("device_class") == "awning" -> VisualType.AWNING
        domain == "cover" -> VisualType.BLIND
        domain == "fan" -> VisualType.FAN
        domain in setOf("button", "input_button", "script", "scene", "automation") -> VisualType.BUTTON
        domain == "binary_sensor" && a.string("device_class") in setOf("occupancy", "presence", "motion") -> VisualType.PRESENCE
        domain == "sensor" && a.string("device_class") == "temperature" -> VisualType.TEMPERATURE
        domain == "sensor" && a.string("device_class") == "humidity" -> VisualType.HUMIDITY
        domain in setOf("sensor", "binary_sensor") -> VisualType.SENSOR
        domain == "weather" -> VisualType.WEATHER
        domain == "media_player" -> VisualType.MEDIA
        domain == "switch" && a.string("device_class") == "outlet" -> VisualType.OUTLET
        domain == "switch" -> VisualType.SWITCH
        else -> VisualType.GENERIC
    }

    private fun visualState(raw: String?, domain: String, pending: Boolean, success: Boolean, error: Boolean, stale: Boolean): VisualState = when {
        pending -> VisualState.PROCESSING
        error -> VisualState.ERROR
        success -> VisualState.SUCCESS
        raw == null || raw == "unavailable" -> VisualState.UNAVAILABLE
        raw == "unknown" -> VisualState.UNKNOWN
        stale -> VisualState.STALE
        domain in setOf("button", "input_button", "script", "scene") -> VisualState.ACTION
        raw in setOf("on", "open", "opening", "heat", "cool", "playing", "home") -> VisualState.ON
        else -> VisualState.OFF
    }

    private fun resolveIcon(o: Map<String, JsonElement>, a: JsonObject, type: VisualType, state: VisualState, domain: String): String {
        val stateKey = when (state) { VisualState.ON -> "activeIcon"; VisualState.OFF -> "inactiveIcon"; VisualState.ERROR -> "errorIcon"; else -> null }
        return stateKey?.let(o::string) ?: o.string("icon")?.takeIf { it.isNotBlank() }
            ?: a.string("icon")?.takeIf { it.startsWith("mdi:", ignoreCase = true) }
            ?: defaultIcon(type, state) ?: defaultDomainIcon(domain)
    }

    private fun defaultIcon(type: VisualType, state: VisualState): String? = when (type) {
        VisualType.LIGHT -> if (state == VisualState.ON) "mdi:lightbulb-on" else "mdi:lightbulb-off-outline"
        VisualType.HEATING -> "mdi:radiator"
        VisualType.COOLING -> "mdi:snowflake"
        VisualType.THERMOSTAT, VisualType.TEMPERATURE -> "mdi:thermometer"
        VisualType.HUMIDITY -> "mdi:water-percent"
        VisualType.AWNING, VisualType.BLIND -> "mdi:blinds"
        VisualType.FAN -> "mdi:fan"
        VisualType.OUTLET -> "mdi:power-socket-eu"
        VisualType.BUTTON, VisualType.SWITCH -> "mdi:power"
        VisualType.PRESENCE -> "mdi:account"
        VisualType.WEATHER -> "mdi:weather-partly-cloudy"
        VisualType.MEDIA -> "mdi:play-circle"
        VisualType.SENSOR -> "mdi:gauge"
        else -> null
    }

    private fun defaultDomainIcon(domain: String) = if (domain == "light") "mdi:lightbulb" else "mdi:home-assistant"
    private fun automaticAction(domain: String) = when (domain) {
        "light", "switch", "input_boolean", "fan" -> PrimaryAction.TOGGLE
        "button", "input_button", "script", "scene", "automation" -> PrimaryAction.EXECUTE
        "climate", "cover" -> PrimaryAction.AUTO
        else -> PrimaryAction.NONE
    }

    private fun readableEntityName(entityId: String) = entityId.substringAfter('.').replace('_', ' ').split(' ')
        .joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
    private fun localizedState(state: VisualState, raw: String?) = when (state) {
        VisualState.ON -> "Encendido"; VisualState.OFF -> "Apagado"; VisualState.PROCESSING -> "Procesando…"
        VisualState.SUCCESS -> "Enviado"
        VisualState.UNAVAILABLE -> "No disponible"; VisualState.UNKNOWN -> "Desconocido"; VisualState.STALE -> "Desactualizado"
        VisualState.ERROR -> "Error"; VisualState.ACTION -> "Ejecutar"
    }
    private fun secondaryText(type: VisualType, a: JsonObject): String? = when (type) {
        VisualType.THERMOSTAT -> listOfNotNull(a.string("current_temperature")?.let { "$it°" }, a.string("temperature")?.let { "Objetivo $it°" }).joinToString(" · ").ifBlank { null }
        VisualType.TEMPERATURE, VisualType.HUMIDITY, VisualType.SENSOR -> a.string("unit_of_measurement")
        else -> null
    }
}

private fun Map<String, JsonElement>.string(key: String) = get(key)?.jsonPrimitive?.contentOrNull
private fun Map<String, JsonElement>.int(key: String) = get(key)?.jsonPrimitive?.intOrNull
private fun Map<String, JsonElement>.double(key: String) = get(key)?.jsonPrimitive?.doubleOrNull
private fun Map<String, JsonElement>.bool(key: String) = get(key)?.jsonPrimitive?.booleanOrNull
private fun JsonObject.string(key: String) = get(key)?.jsonPrimitive?.contentOrNull
private fun JsonObject.int(key: String) = get(key)?.jsonPrimitive?.intOrNull
private fun JsonObject.double(key: String) = get(key)?.jsonPrimitive?.doubleOrNull
private fun Map<String, JsonElement>.stringSet(key: String) = (get(key) as? JsonArray)?.mapNotNull { it.jsonPrimitive.contentOrNull }?.toSet().orEmpty()
private fun Map<String, JsonElement>.color(key: String, fallback: Int): Int = string(key)?.let(::parseColor) ?: fallback
internal fun parseColor(value: String): Int? = runCatching {
    val clean = value.removePrefix("#")
    require(clean.length == 6 || clean.length == 8)
    (if (clean.length == 6) "ff$clean" else clean.takeLast(2) + clean.take(6)).toLong(16).toInt()
}.getOrNull()
private fun String?.asLayout() = runCatching { WidgetLayout.valueOf(this.orEmpty().replace('-', '_').uppercase()) }.getOrDefault(WidgetLayout.AUTO)
private fun String?.asVisualType() = runCatching { VisualType.valueOf(this.orEmpty().replace('-', '_').uppercase()) }.getOrDefault(VisualType.AUTO)
private fun String?.asAction() = runCatching { PrimaryAction.valueOf(this.orEmpty().replace('-', '_').uppercase()) }.getOrDefault(PrimaryAction.AUTO)
