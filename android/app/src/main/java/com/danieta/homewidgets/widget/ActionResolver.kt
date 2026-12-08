package com.danieta.homewidgets.widget

data class ServiceAction(val domain: String, val service: String)

object ActionResolver {
    fun resolve(entityId: String, state: String): ServiceAction {
        val domain = entityId.substringBefore('.')
        val service = when (domain) {
            "button", "input_button" -> "press"
            "script", "scene" -> "turn_on"
            "automation" -> "trigger"
            "cover" -> if (state == "open" || state == "opening") "close_cover" else "open_cover"
            "light", "switch", "fan" -> "toggle"
            "climate" -> if (state == "off") "turn_on" else "turn_off"
            else -> throw IllegalArgumentException("La entidad es informativa")
        }
        return ServiceAction(domain, service)
    }
}

