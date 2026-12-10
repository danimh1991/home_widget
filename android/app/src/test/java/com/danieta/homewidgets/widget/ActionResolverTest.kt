package com.danieta.homewidgets.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class ActionResolverTest {
    @Test fun programadorButtonUsesNativePress() {
        assertEquals(ServiceAction("button", "press"), ActionResolver.resolve("button.encender_calefaccion", "unknown"))
        assertEquals(ServiceAction("button", "press"), ActionResolver.resolve("button.apagar_calefaccion", "unknown", PrimaryAction.EXECUTE))
        assertEquals(ServiceAction("button", "press"), ActionResolver.resolve("button.encender_refrigeracion", "unknown", PrimaryAction.EXECUTE))
        assertEquals(ServiceAction("button", "press"), ActionResolver.resolve("button.apagar_refrigeracion", "unknown", PrimaryAction.EXECUTE))
    }
    @Test fun coverActionDependsOnCurrentState() {
        assertEquals("close_cover", ActionResolver.resolve("cover.toldo", "open").service)
        assertEquals("open_cover", ActionResolver.resolve("cover.toldo", "closed").service)
    }
    @Test fun climateTogglesWithoutDuplicatingAutomationLogic() {
        assertEquals("turn_on", ActionResolver.resolve("climate.casa", "off").service)
        assertEquals("turn_off", ActionResolver.resolve("climate.casa", "heat").service)
    }
    @Test fun sensorsAreReadOnly() {
        assertThrows(IllegalArgumentException::class.java) { ActionResolver.resolve("sensor.temperatura", "21") }
    }
}

