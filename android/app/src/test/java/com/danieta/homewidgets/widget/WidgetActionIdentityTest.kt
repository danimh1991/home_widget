package com.danieta.homewidgets.widget

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class WidgetActionIdentityTest {
    private fun identity(
        widget: Int = 7,
        collection: String = "climate",
        section: String = WidgetActionIdentity.ROOT_SECTION,
        entity: String = "button.encender_calefaccion",
        action: PrimaryAction = PrimaryAction.EXECUTE,
    ) = WidgetActionIdentity(widget, collection, section, entity, entity, action)

    @Test fun `four execute buttons have independent identities`() {
        val entities = listOf(
            "button.encender_calefaccion",
            "button.apagar_calefaccion",
            "button.encender_refrigeracion",
            "button.apagar_refrigeracion",
        )
        assertEquals(4, entities.map { identity(entity = it).key }.toSet().size)
        assertEquals(4, entities.map { identity(entity = it).stableId() }.toSet().size)
    }

    @Test fun `same entity is independent across widgets collections and sections`() {
        val base = identity()
        assertNotEquals(base.key, identity(widget = 8).key)
        assertNotEquals(base.key, identity(collection = "danieta-home").key)
        assertNotEquals(base.key, identity(section = "climate-section").key)
    }

    @Test fun `cover operations are independent for the same entity`() {
        val cover = "cover.salon_awning_0001"
        val actions = listOf(PrimaryAction.OPEN, PrimaryAction.STOP, PrimaryAction.CLOSE)
        assertEquals(3, actions.map { identity(entity = cover, action = it).key }.toSet().size)
    }

    @Test fun `identity is stable because it does not depend on item position`() {
        assertEquals(identity().key, identity().key)
        assertEquals(identity().stableId(), identity().stableId())
    }
}
