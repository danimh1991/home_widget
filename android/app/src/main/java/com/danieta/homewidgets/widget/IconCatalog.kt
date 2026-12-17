package com.danieta.homewidgets.widget

import com.danieta.homewidgets.R

object IconCatalog {
    private val icons = mapOf(
        "mdi:robot-vacuum" to R.drawable.ic_roomba,
        "mdi:lightbulb" to R.drawable.ic_lightbulb, "mdi:lightbulb-on" to R.drawable.ic_lightbulb,
        "mdi:lightbulb-off-outline" to R.drawable.ic_lightbulb_outline, "mdi:lamp" to R.drawable.ic_lightbulb,
        "mdi:ceiling-light" to R.drawable.ic_lightbulb, "mdi:led-strip" to R.drawable.ic_lightbulb,
        "mdi:radiator" to R.drawable.ic_radiator, "mdi:radiator-off" to R.drawable.ic_radiator_off,
        "mdi:snowflake" to R.drawable.ic_snowflake, "mdi:snowflake-off" to R.drawable.ic_snowflake_off,
        "mdi:thermometer" to R.drawable.ic_thermometer, "mdi:water-percent" to R.drawable.ic_water,
        "mdi:blinds" to R.drawable.ic_blinds, "mdi:awning" to R.drawable.ic_blinds, "mdi:fan" to R.drawable.ic_fan, "mdi:power" to R.drawable.ic_power,
        "mdi:power-socket-eu" to R.drawable.ic_power, "mdi:account" to R.drawable.ic_person,
        "mdi:weather-partly-cloudy" to R.drawable.ic_weather, "mdi:play-circle" to R.drawable.ic_play,
        "mdi:gauge" to R.drawable.ic_gauge, "mdi:home-assistant" to R.drawable.ic_device,
    )
    fun resource(name: String): Int = icons[name] ?: R.drawable.ic_device
}
