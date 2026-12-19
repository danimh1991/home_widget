package com.danieta.homewidgets.widget

import com.danieta.homewidgets.model.CollectionItem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.put
import kotlinx.serialization.json.add
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WidgetPresentationTest {
    @Test fun mdiAttributePrecedesDefaultButRespectsExplicitOverrides() {
        val attributes = buildJsonObject { put("icon", "mdi:wall-sconce-flat") }
        fun render(overrides: JsonObject) = WidgetPresentation.item(
            CollectionItem("light.test", 0, overrides = overrides), "Test", "on", attributes, WidgetAppearance()
        ).icon
        assertEquals("mdi:wall-sconce-flat", render(buildJsonObject {}))
        assertEquals("mdi:floor-lamp", render(buildJsonObject { put("icon", "mdi:floor-lamp") }))
    }

    @Test fun `legacy lighting collection no longer falls back to list`() {
        val resolved = WidgetPresentation.resolvedLayout(WidgetAppearance(), listOf(CollectionItem("switch.salon", 0)), "Iluminación")
        assertEquals(WidgetLayout.COMPACT_GRID, resolved.layout)
    }

    @Test fun `fixed five column lighting layout is honored`() {
        assertEquals(5, WidgetPresentation.columns(WidgetAppearance(layout = WidgetLayout.COMPACT_GRID, columns = 5, automaticColumns = false), 330, 9))
    }

    @Test fun `switch can render as light without changing service domain`() {
        val item = CollectionItem("switch.salon_lampara_enchufe", 0, overrides = mapOf("visualType" to JsonPrimitive("light")))
        val model = WidgetPresentation.item(item, "Lámpara", "on", JsonObject(emptyMap()), WidgetAppearance())
        assertEquals(VisualType.LIGHT, model.visualType)
        assertEquals("mdi:lightbulb-on", model.icon)
        assertEquals(ServiceAction("switch", "toggle"), ActionResolver.resolve(item.entityId, "on", model.action))
    }

    @Test fun `on and off lights have distinct accessible presentations`() {
        val item = CollectionItem("light.salon", 0)
        val on = WidgetPresentation.item(item, "Salón", "on", JsonObject(emptyMap()), WidgetAppearance())
        val off = WidgetPresentation.item(item, "Salón", "off", JsonObject(emptyMap()), WidgetAppearance())
        assertNotEquals(on.icon, off.icon)
        assertNotEquals(on.backgroundColor, off.backgroundColor)
        assertEquals("Encendido", on.stateText)
        assertEquals("Apagado", off.stateText)
    }

    @Test fun `unavailable is not rendered as off`() {
        val model = WidgetPresentation.item(CollectionItem("switch.salon", 0), "Salón", "unavailable", JsonObject(emptyMap()), WidgetAppearance())
        assertEquals(VisualState.UNAVAILABLE, model.state)
        assertEquals("No disponible", model.stateText)
    }

    @Test fun `local appearance has precedence over collection`() {
        val remote = mapOf("columns" to JsonPrimitive(3), "automaticColumns" to JsonPrimitive(false))
        val local = mapOf("columns" to JsonPrimitive(2))
        assertEquals(2, WidgetPresentation.appearance(remote, local).columns)
    }

    @Test fun `cover collections select the specialized list renderer`() {
        val resolved = WidgetPresentation.resolvedLayout(WidgetAppearance(), listOf(CollectionItem("cover.salon", 0)), "Toldos")
        assertEquals(WidgetLayout.COVER_LIST, resolved.layout)
    }

    @Test fun `button and cover actions use native domain services`() {
        assertEquals(ServiceAction("button", "press"), ActionResolver.resolve("button.encender_calefaccion", "unknown", PrimaryAction.EXECUTE))
        assertEquals(ServiceAction("cover", "open_cover"), ActionResolver.resolve("cover.salon", "closed", PrimaryAction.OPEN))
        assertEquals(ServiceAction("cover", "stop_cover"), ActionResolver.resolve("cover.salon", "opening", PrimaryAction.STOP))
        assertEquals(ServiceAction("cover", "close_cover"), ActionResolver.resolve("cover.salon", "open", PrimaryAction.CLOSE))
    }

    @Test fun `momentary actions expose successful delivery feedback`() {
        val model = WidgetPresentation.item(
            CollectionItem("button.encender_calefaccion", 0),
            "Cal. ON",
            "unknown",
            JsonObject(emptyMap()),
            WidgetAppearance(),
            success = true,
        )
        assertEquals(VisualState.SUCCESS, model.state)
        assertEquals("Enviado", model.stateText)
    }

    @Test fun `dynamic climate rules use first matching priority and referenced setpoint`() {
        val dynamic = buildJsonObject {
            put("dependencies", buildJsonArray { add("input_select.temporada"); add("climate.salon"); add("input_number.heat_on") })
            put("rules", buildJsonArray {
                add(buildJsonObject {
                    put("id", "out-of-season"); put("background", "#00000000"); put("iconColor", "#DC2626")
                    put("conditions", buildJsonArray { add(condition("input_select.temporada", "state", "not-equals", value = "Invierno")) })
                })
                add(buildJsonObject {
                    put("id", "on"); put("background", "#DC2626"); put("iconColor", "#FFFFFF")
                    put("conditions", buildJsonArray {
                        add(buildJsonObject {
                            put("entities", buildJsonArray { add("climate.salon") }); put("checks", buildJsonArray {
                                add(buildJsonObject { put("attribute", "state"); put("operator", "not-equals"); put("value", "off") })
                                add(buildJsonObject { put("attribute", "temperature"); put("operator", "equals"); put("valueFrom", buildJsonObject { put("entityId", "input_number.heat_on") }) })
                            })
                        })
                    })
                })
            })
        }
        val item = CollectionItem("button.encender_calefaccion", 0, overrides = mapOf("dynamicState" to dynamic))
        val states = mapOf(
            "input_select.temporada" to StateSnapshot("Invierno", JsonObject(emptyMap())),
            "input_number.heat_on" to StateSnapshot("22", JsonObject(emptyMap())),
            "climate.salon" to StateSnapshot("heat", buildJsonObject { put("temperature", 22) }),
        )
        val model = WidgetPresentation.item(item, "Cal. ON", "unknown", JsonObject(emptyMap()), WidgetAppearance(), dependencyStates = states)
        assertEquals(0xffdc2626.toInt(), model.backgroundColor)
        assertEquals(0xffffffff.toInt(), model.iconColor)
    }

    @Test fun `position editing requires reported position and set-position capability`() {
        val supported = WidgetPresentation.item(CollectionItem("cover.toldo", 0), "Toldo", "open", buildJsonObject {
            put("current_position", 40); put("supported_features", 15)
        }, WidgetAppearance())
        val unsupported = WidgetPresentation.item(CollectionItem("cover.toldo", 0), "Toldo", "open", buildJsonObject {
            put("current_position", 40); put("supported_features", 11)
        }, WidgetAppearance())
        val disabled = WidgetPresentation.item(CollectionItem("cover.toldo", 0, overrides = mapOf("positionEditable" to JsonPrimitive(false))), "Toldo", "open", buildJsonObject {
            put("current_position", 40); put("supported_features", 15)
        }, WidgetAppearance())
        assertEquals(true, supported.positionEditable)
        assertEquals(false, unsupported.positionEditable)
        assertEquals(false, disabled.positionEditable)
        assertEquals(0xff14b8a6.toInt(), supported.iconColor)
    }

    @Test fun `all entities may satisfy different checks and numeric strings are normalized`() {
        val dynamic = Json.parseToJsonElement("""
            {"rules":[
              {"id":"off","background":"#00FF00","iconColor":"#112233","conditions":[
                {"entityGroup":"zones","quantifier":"all","match":"any","checks":[
                  {"attribute":"state","operator":"equals","value":"off"},
                  {"attribute":"temperature","operator":"equals","valueFrom":{"entityId":"input_number.off"}}
                ]}
              ]},
              {"id":"partial","background":"#FECACA","iconColor":"#DC2626","conditions":[
                {"entityGroup":"zones","checks":[{"attribute":"state","operator":"exists"}]}
              ]}
            ]}
        """.trimIndent()).jsonObject
        val overrides = mapOf("dynamicState" to dynamic)
        val groups = mapOf("zones" to listOf("climate.one", "climate.two", "climate.three"))
        val states = mapOf(
            "climate.one" to StateSnapshot("off", JsonObject(emptyMap())),
            "climate.two" to StateSnapshot("heat", buildJsonObject { put("temperature", 8) }),
            "climate.three" to StateSnapshot("heat", buildJsonObject { put("temperature", 8.0) }),
            "input_number.off" to StateSnapshot("8.0", JsonObject(emptyMap())),
        )
        val result = DynamicStateEvaluator.evaluateDetailed(overrides, states, groups)
        assertEquals("off", result?.visual?.id)
        assertEquals(0xff00ff00.toInt(), result?.visual?.backgroundColor)
        assertEquals(setOf("climate.one", "climate.two", "climate.three", "input_number.off"), DynamicStateEvaluator.dependencies(overrides, groups))
    }

    @Test fun `empty and missing groups never satisfy all quantifier`() {
        val dynamic = Json.parseToJsonElement("""
            {"rules":[{"id":"invalid","background":"#00000000","iconColor":"#FFFFFF","conditions":[
              {"entityGroup":"missing","quantifier":"all","checks":[{"attribute":"state","operator":"exists"}]}
            ]}]}
        """.trimIndent()).jsonObject
        val result = DynamicStateEvaluator.evaluateDetailed(mapOf("dynamicState" to dynamic), emptyMap(), emptyMap())
        assertEquals(null, result?.visual)
        assertEquals(true, result?.diagnostics.toString().contains("Grupo de entidades inexistente"))
        assertEquals(0x00000000, parseDynamicColor("#00000000"))
        assertEquals(0xffdc2626.toInt(), parseDynamicColor("#DC2626"))
        assertEquals(0x80112233.toInt(), parseDynamicColor("#11223380"))
        assertEquals("#11223380", dynamicColorText(0x80112233.toInt()))
    }

    @Test fun `off thermostat without temperature is not classified as error`() {
        val dynamic = Json.parseToJsonElement("""
            {"rules":[
              {"id":"error","background":"#E9D5FF","iconColor":"#9333EA","conditions":[
                {"entityGroup":"zones","quantifier":"any","match":"all","checks":[
                  {"attribute":"state","operator":"not-equals","value":"off"},
                  {"attribute":"temperature","operator":"missing"}
                ]}
              ]},
              {"id":"off","background":"#E0F2FE","iconColor":"#DC2626","conditions":[
                {"entityGroup":"zones","quantifier":"all","match":"any","checks":[
                  {"attribute":"state","operator":"equals","value":"off"},
                  {"attribute":"temperature","operator":"equals","valueFrom":{"entityId":"input_number.off"}}
                ]}
              ]}
            ]}
        """.trimIndent()).jsonObject
        val result = DynamicStateEvaluator.evaluateDetailed(
            mapOf("dynamicState" to dynamic),
            mapOf(
                "climate.off" to StateSnapshot("off", JsonObject(emptyMap())),
                "climate.at_setpoint" to StateSnapshot("heat", buildJsonObject { put("temperature", "8.0") }),
                "input_number.off" to StateSnapshot("8", JsonObject(emptyMap())),
            ),
            mapOf("zones" to listOf("climate.off", "climate.at_setpoint")),
        )
        assertEquals("off", result?.visual?.id)
    }

    private fun condition(entity: String, attribute: String, operator: String, value: String) = buildJsonObject {
        put("entities", buildJsonArray { add(entity) })
        put("checks", buildJsonArray { add(buildJsonObject { put("attribute", attribute); put("operator", operator); put("value", value) }) })
    }
}
