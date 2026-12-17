package com.danieta.homewidgets.widget

import com.danieta.homewidgets.model.CollectionDocument
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File

class ThermostatTest {
    private val json = Json { ignoreUnknownKeys = true }
    private fun obj(text: String) = json.parseToJsonElement(text).jsonObject
    private val attrs = obj("""{"temperature":21,"min_temp":20,"max_temp":22,"current_temperature":21.84,
        "target_temp_step":0.5,"supported_features":385,"hvac_modes":["off","heat","cool"]}""")
    private val up = PrimaryAction.WARMER
    private val down = PrimaryAction.COLDER
    private fun device(options: String = "{}", mode: String = "heat", state: JsonObject = attrs) =
        Thermostat(obj(options), mode, state, false)

    @Test fun stepsAndLimits() {
        val d = device()
        assertEquals(ClimateCommand("set_temperature", obj("""{"temperature":21.5}""")), d.command(up))
        assertEquals("20.5", d.command(down)!!.data["temperature"].toString())
        assertNull(d.batch(listOf(up, down)))
        assertEquals(22.0, d.batch(List(6) { up })!!.data["temperature"].toString().toDouble(), 0.0)
        assertEquals(20.5, d.batch(listOf(down,down,down,up))!!.data["temperature"].toString().toDouble(), 0.0)
        assertEquals("22", device("""{"step":1}""").command(up)!!.data["temperature"].toString())
        assertEquals(d.command(up), device("""{"step":0.7}""").command(up))
        assertNull(device("""{"editable":false}""").command(up))
    }

    @Test fun availabilityAndCapabilities() {
        for (missing in listOf("temperature","min_temp","max_temp","target_temp_step","supported_features")) {
            assertNull(device(state = JsonObject(attrs - missing)).command(up))
        }
        assertNull(device(mode = "unavailable").command(down))
        assertEquals("—", device(mode = "unknown").value("ambient"))
        assertEquals("—", device(state = obj("{}")).value("target"))
        val d = device("""{"rows":[["power","selector"]]}""")
        assertEquals("turn_off", d.command(PrimaryAction.POWER)?.service)
        assertEquals("cool", d.command(PrimaryAction.NEXT_MODE)?.data?.get("hvac_mode")?.jsonPrimitive?.content)
        assertNull(d.command(up))
    }

    private fun example(name: String): CollectionDocument {
        val raw = obj(File("../../docs/examples/$name.json").readText())
        val doc = JsonObject(raw + obj("""{"id":"test","homeId":"home","revision":1}"""))
        val parsed = json.decodeFromJsonElement<CollectionDocument>(doc)
        return json.decodeFromString(json.encodeToString(CollectionDocument.serializer(), parsed))
    }

    @Test fun importedLayoutsAndOverrides() {
        val root = example("danieta-home-self-contained")
        val sections = CompositeCollectionResolver.resolve(root, emptyMap())
        val section = sections[2]
        assertFalse(section.showTitle)
        val a = WidgetPresentation.appearance(section.appearance)
        assertEquals(54, a.cardHeightDp)
        assertEquals(listOf(2,2), section.items.chunked(WidgetPresentation.columns(a, 360, 4)).map { it.size })
        val d = Thermostat(a.thermostat!!,"heat",attrs,false)
        assertEquals(listOf(listOf("name"),listOf("ambient","minus","target","plus")), d.rows)
        assertEquals("21.8°", d.value("ambient"))
        assertEquals("21°", d.value("target"))
        val large = example("thermostats")
        val custom = large.items.last()
        val b = WidgetPresentation.appearance(large.appearance)
        val merged = b.controls(custom.entityId, custom.overrides)!!
        assertEquals("#FFD36A", merged.obj("styles").obj("ambient").str("color"))
        assertEquals(26, merged.obj("styles").obj("ambient").number("size",0))
        val single = WidgetPresentation.appearance(example("thermostat-single").appearance, obj("""{"automaticColumns":true}"""))
        for (n in listOf(1,2,4,7)) {
            assertEquals(1, WidgetPresentation.columns(single, 600, n))
            assertEquals(minOf(3,n), WidgetPresentation.columns(b, 600, n))
        }
        assertEquals(listOf(listOf("target","name")),device("""{"rows":[["target","plus","name"]],"styles":{"plus":{"visible":false}}}""").rows)
        assertNull(WidgetAppearance().controls("climate.old", emptyMap()))
    }

    @Test fun externalSetpointReevaluatesBothSeasonRules() {
        val section = example("danieta-home-self-contained").sections[1]
        val zones = section.entityGroups.getValue("sueloRadiante")
        assertEquals(5, zones.size)
        for ((index, season) in listOf(0 to "Invierno",2 to "Verano")) {
            val item = section.items[index]
            val states = DynamicStateEvaluator.dependencies(item.overrides,section.entityGroups).associateWith {
                when {
                    it.startsWith("input_select.") -> StateSnapshot(season,obj("{}"))
                    it.startsWith("input_number.") -> StateSnapshot(if (it.endsWith("_on")) "21" else "18",obj("{}"))
                    else -> StateSnapshot("heat",attrs)
                }
            }.toMutableMap()
            fun rule() = DynamicStateEvaluator.evaluateDetailed(item.overrides,states,section.entityGroups)?.visual?.id
            assertEquals("encendida",rule())
            states[zones.first()] = StateSnapshot("heat",obj("""{"temperature":21.5}"""))
            assertEquals("parcial",rule())
        }
    }
}
