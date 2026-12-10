package com.danieta.homewidgets.widget

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.Toast
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.sync.SyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.JsonPrimitive

class CoverPositionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val identity = WidgetActionIdentity.from(intent)
        if (identity == null || !identity.entityId.startsWith("cover.")) {
            finish()
            return
        }
        val app = application as DanietaApplication
        app.services.scope.launch {
            val state = app.services.database.dao().states(listOf(identity.entityId)).firstOrNull()
            val attributes = state?.let { runCatching { app.services.json.parseToJsonElement(it.attributesJson).jsonObject }.getOrNull() }
            val position = attributes?.get("current_position")?.jsonPrimitive?.intOrNull
            val features = attributes?.get("supported_features")?.jsonPrimitive?.intOrNull ?: 0
            withContext(Dispatchers.Main) {
                if (state == null || state.state in setOf("unknown", "unavailable") || position == null || features and 4 == 0) {
                    Toast.makeText(this@CoverPositionActivity, "Este toldo no admite posición porcentual", Toast.LENGTH_SHORT).show()
                    finish()
                } else {
                    showPositionDialog(app, identity, position.coerceIn(0, 100))
                }
            }
        }
    }

    private fun showPositionDialog(app: DanietaApplication, identity: WidgetActionIdentity, current: Int) {
        val input = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            setText(current.toString())
            selectAll()
            hint = "0–100"
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Posición del toldo")
            .setView(input)
            .setNegativeButton("Cancelar") { _, _ -> finish() }
            .setPositiveButton("Aceptar", null)
            .setOnCancelListener { finish() }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val value = input.text.toString().toIntOrNull()
                if (value == null || value !in 0..100) {
                    input.error = "Introduce un entero entre 0 y 100"
                    return@setOnClickListener
                }
                dialog.dismiss()
                finish()
                app.services.scope.launch {
                    try {
                        app.services.haApi.callService(
                            requireNotNull(app.services.preferences.haUrl()),
                            app.services.auth.homeAssistantAccessToken(),
                            "cover",
                            "set_cover_position",
                            identity.entityId,
                            mapOf("position" to JsonPrimitive(value)),
                        )
                        SyncWorker.now(this@CoverPositionActivity, "cover_position_confirmation")
                    } catch (_: Throwable) {
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@CoverPositionActivity, "No se pudo enviar la posición", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
            input.requestFocus()
            input.post {
                (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
            }
        }
        dialog.show()
    }
}
