package com.danieta.homewidgets.widget

import com.danieta.homewidgets.model.CollectionItem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WidgetPresentationTest {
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
}
