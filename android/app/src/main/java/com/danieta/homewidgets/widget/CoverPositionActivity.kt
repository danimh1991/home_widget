package com.danieta.homewidgets.widget

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.R
import com.danieta.homewidgets.sync.SyncWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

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
                    showPositionDialog(app, identity, state.friendlyName, position.coerceIn(0, 100))
                }
            }
        }
    }

    private fun showPositionDialog(app: DanietaApplication, identity: WidgetActionIdentity, name: String, current: Int) {
        val dialog = Dialog(this).apply {
            requestWindowFeature(Window.FEATURE_NO_TITLE)
            setContentView(R.layout.dialog_cover_position)
            setCanceledOnTouchOutside(true)
            setOnCancelListener { finish() }
        }
        val input = dialog.findViewById<EditText>(R.id.cover_position_input)
        val error = dialog.findViewById<TextView>(R.id.cover_error)
        val displayName = name.takeUnless { it == identity.entityId } ?: "Toldo"
        dialog.findViewById<TextView>(R.id.cover_current).text = "$displayName · Posición actual $current %"
        input.setText(current.toString())
        input.selectAll()
        fun preset(value: Int) {
            input.setText(value.toString())
            input.selectAll()
            error.visibility = View.GONE
        }
        dialog.findViewById<Button>(R.id.cover_preset_closed).setOnClickListener { preset(0) }
        dialog.findViewById<Button>(R.id.cover_preset_half).setOnClickListener { preset(50) }
        dialog.findViewById<Button>(R.id.cover_preset_open).setOnClickListener { preset(100) }
        dialog.findViewById<Button>(R.id.cover_cancel).setOnClickListener { dialog.dismiss(); finish() }
        dialog.findViewById<Button>(R.id.cover_accept).setOnClickListener {
            val value = input.text.toString().toIntOrNull()
            if (value == null || value !in 0..100) {
                error.text = "Introduce un número entero entre 0 y 100"
                error.visibility = View.VISIBLE
                input.requestFocus()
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
                        Toast.makeText(applicationContext, "No se pudo enviar la posición", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
        dialog.setOnDismissListener { if (!isFinishing) finish() }
        dialog.show()
        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            attributes = attributes.apply {
                width = (resources.displayMetrics.widthPixels * 0.90f).toInt()
                dimAmount = 0.68f
            }
        }
        input.requestFocus()
        input.postDelayed({
            (getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager).showSoftInput(input, InputMethodManager.SHOW_IMPLICIT)
        }, 180)
    }
}
