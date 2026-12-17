package com.danieta.homewidgets.widget

data class ServiceAction(val domain: String, val service: String)

object ActionResolver {
    fun resolve(entityId: String, state: String, requested: PrimaryAction = PrimaryAction.AUTO): ServiceAction {
        val domain = entityId.substringBefore('.')
        val service = when (requested) {
            PrimaryAction.TOGGLE -> "toggle".also { require(domain in setOf("light", "switch", "input_boolean", "fan")) { "El dominio no admite alternar" } }
            PrimaryAction.TURN_ON -> "turn_on".also { require(domain in setOf("light", "switch", "input_boolean", "fan", "climate", "automation")) { "El dominio no admite encender" } }
            PrimaryAction.TURN_OFF -> "turn_off".also { require(domain in setOf("light", "switch", "input_boolean", "fan", "climate", "automation")) { "El dominio no admite apagar" } }
            PrimaryAction.EXECUTE -> when (domain) { "button", "input_button" -> "press"; "automation" -> "trigger"; else -> "turn_on" }
            PrimaryAction.OPEN -> "open_cover".also { require(domain == "cover") { "Solo las cubiertas se pueden abrir" } }
            PrimaryAction.STOP -> "stop_cover".also { require(domain == "cover") { "Solo las cubiertas se pueden detener" } }
            PrimaryAction.CLOSE -> "close_cover".also { require(domain == "cover") { "Solo las cubiertas se pueden cerrar" } }
            PrimaryAction.WARMER, PrimaryAction.COLDER, PrimaryAction.NEXT_MODE, PrimaryAction.POWER,
            PrimaryAction.NONE, PrimaryAction.SET_POSITION, PrimaryAction.OPEN_DETAILS, PrimaryAction.OPEN_ADVANCED -> throw IllegalArgumentException("La acción se abre en la aplicación")
            PrimaryAction.AUTO -> when (domain) {
            "button", "input_button" -> "press"
            "script", "scene" -> "turn_on"
            "automation" -> "trigger"
            "cover" -> if (state == "open" || state == "opening") "close_cover" else "open_cover"
            "light", "switch", "fan" -> "toggle"
            "climate" -> if (state == "off") "turn_on" else "turn_off"
            else -> throw IllegalArgumentException("La entidad es informativa")
            }
        }
        return ServiceAction(domain, service)
    }
}

