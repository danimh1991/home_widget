package com.danieta.homewidgets.widget

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle

/** Trampolín explícito solo para colecciones que piden confirmar favoritos. */
class FavoriteActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val identity = WidgetActionIdentity.from(intent) ?: return finish()
        val confirm = identity.operation == PrimaryAction.OPEN_DETAILS &&
            identity.entityId.startsWith("button.danieta_fav_")
        fun dispatch() {
            val command = if (confirm) identity.copy(operation = PrimaryAction.EXECUTE) else identity
            sendBroadcast(Intent(this, WidgetActionReceiver::class.java).apply {
                action = WidgetActionReceiver.ACTION_WIDGET_CONTROL
                command.applyTo(this)
                putExtra(WidgetActionReceiver.EXTRA_STATE, this@FavoriteActivity.intent.getStringExtra(WidgetActionReceiver.EXTRA_STATE))
            })
            finish()
        }
        if (!confirm) return dispatch()
        AlertDialog.Builder(this)
            .setTitle("Roomba · Iniciar limpieza")
            .setMessage("¿Ejecutar el favorito «" + (intent.getStringExtra("favorite_name") ?: "Roomba") + "»?")
            .setNegativeButton("Cancelar") { _, _ -> finish() }
            .setPositiveButton("Iniciar") { _, _ -> dispatch() }
            .setOnCancelListener { finish() }
            .show()
    }
}
