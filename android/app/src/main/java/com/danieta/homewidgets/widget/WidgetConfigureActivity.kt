package com.danieta.homewidgets.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.data.CollectionEntity
import com.danieta.homewidgets.data.WidgetBindingEntity
import com.danieta.homewidgets.model.CollectionDocument
import kotlinx.coroutines.launch
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

class WidgetConfigureActivity : ComponentActivity() {
    private var collections by mutableStateOf<List<CollectionEntity>>(emptyList())
    private var selected by mutableStateOf<CollectionEntity?>(null)
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private var localColumns by mutableStateOf(0)
    private var localTheme by mutableStateOf("inherit")
    private val sectionColumns = mutableStateMapOf<String, Int>()
    private val sectionVisibility = mutableStateMapOf<String, Boolean>()
    private val sectionPositions = mutableStateMapOf<String, Int>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val services = (application as DanietaApplication).services
        services.scope.launch { collections = services.database.dao().collections() }
        setContent { MaterialTheme { Column(Modifier.padding(20.dp)) {
            val current = selected
            if (current == null) {
                Text("Elige una colección", style = MaterialTheme.typography.headlineSmall)
                LazyColumn { items(collections, key = { it.id }) { collection ->
                    val document = runCatching { services.json.decodeFromString<CollectionDocument>(collection.payloadJson) }.getOrNull()
                    Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable {
                        selected = collection
                        document?.sections?.forEach { section ->
                            sectionVisibility[section.id] = section.visible
                            sectionPositions[section.id] = section.position
                        }
                    }) { Column(Modifier.padding(18.dp)) {
                        Text(collection.name)
                        Text(if (document?.type == "composite") "Colección compuesta" else "Colección simple", style = MaterialTheme.typography.bodySmall)
                    } }
                } }
            } else {
                val document = runCatching { services.json.decodeFromString<CollectionDocument>(current.payloadJson) }.getOrNull()
                Text(current.name, style = MaterialTheme.typography.headlineSmall)
                Row {
                    OutlinedButton(onClick = { localColumns = when (localColumns) { 0 -> 2; 2 -> 3; 3 -> 4; 4 -> 5; else -> 0 } }) {
                        Text(if (localColumns == 0) "Columnas: colección" else "Columnas: $localColumns")
                    }
                    OutlinedButton(onClick = { localTheme = when (localTheme) { "inherit" -> "dark"; "dark" -> "light"; else -> "inherit" } }, Modifier.padding(start = 8.dp)) {
                        Text(when (localTheme) { "dark" -> "Tema oscuro"; "light" -> "Tema claro"; else -> "Tema central" })
                    }
                }
                if (document?.type == "composite") LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    items(document.sections.sortedBy { sectionPositions[it.id] ?: it.position }, key = { it.id }) { section ->
                        Card(Modifier.fillMaxWidth().padding(vertical = 5.dp)) { Column(Modifier.padding(12.dp)) {
                            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                section.icon?.takeIf { it.isNotBlank() }?.let { icon ->
                                    val pixels = with(LocalDensity.current) { 20.dp.roundToPx() }
                                    val color = MaterialTheme.colorScheme.onSurface.toArgb()
                                    val bitmap = IconCatalog.bitmap(this@WidgetConfigureActivity, icon, pixels, color)
                                    Image(bitmap.asImageBitmap(), null, Modifier.padding(end = 6.dp).size(20.dp))
                                }
                                Text(section.name)
                            }
                            Row {
                                OutlinedButton(onClick = {
                                    val currentColumns = sectionColumns[section.id] ?: 0
                                    sectionColumns[section.id] = when (currentColumns) { 0 -> 2; 2 -> 3; 3 -> 4; 4 -> 5; else -> 0 }
                                }) { Text((sectionColumns[section.id] ?: 0).let { if (it == 0) "Columnas centrales" else "$it columnas" }) }
                                OutlinedButton(onClick = { sectionVisibility[section.id] = !(sectionVisibility[section.id] ?: true) }, Modifier.padding(start = 6.dp)) {
                                    Text(if (sectionVisibility[section.id] != false) "Visible" else "Oculta")
                                }
                                OutlinedButton(onClick = { moveSection(document, section.id, -1) }, Modifier.padding(start = 6.dp)) { Text("↑") }
                                OutlinedButton(onClick = { moveSection(document, section.id, 1) }, Modifier.padding(start = 6.dp)) { Text("↓") }
                            }
                        } }
                    }
                }
                Row(Modifier.padding(top = 12.dp)) {
                    OutlinedButton(onClick = { selected = null; sectionColumns.clear(); sectionVisibility.clear(); sectionPositions.clear() }) { Text("Volver") }
                    OutlinedButton(onClick = { localColumns=0;localTheme="inherit";sectionColumns.clear();document?.sections?.forEach { sectionVisibility[it.id]=it.visible } }, Modifier.padding(start=8.dp)) { Text("Restablecer") }
                    Button(onClick = { services.scope.launch {
                        val localAppearance = buildJsonObject {
                            put("automaticColumns", localColumns == 0)
                            if (localColumns > 0) put("columns", localColumns)
                            if (localTheme != "inherit") put("theme", localTheme)
                            if (document?.type == "composite") put("sections", buildJsonObject {
                                document.sections.forEach { section -> put(section.id, buildJsonObject {
                                    put("visible", sectionVisibility[section.id] ?: section.visible)
                                    put("position", sectionPositions[section.id] ?: section.position)
                                    sectionColumns[section.id]?.takeIf { it > 0 }?.let { columns -> put("appearance", buildJsonObject { put("columns", columns); put("automaticColumns", false) }) }
                                }) }
                            })
                        }.toString()
                        services.database.dao().bindWidget(WidgetBindingEntity(widgetId, current.id, localAppearance))
                        runOnUiThread {
                            setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                            finish()
                        }
                        CollectionWidgetProvider.updateAll(this@WidgetConfigureActivity, AppWidgetManager.getInstance(this@WidgetConfigureActivity), intArrayOf(widgetId), "configured")
                    } }, Modifier.padding(start=8.dp)) { Text("Añadir widget") }
                }
            }
        } } }
    }

    private fun moveSection(document: CollectionDocument, sectionId: String, delta: Int) {
        val ordered = document.sections.sortedBy { sectionPositions[it.id] ?: it.position }
        val index = ordered.indexOfFirst { it.id == sectionId }
        val target = index + delta
        if (index !in ordered.indices || target !in ordered.indices) return
        val first = ordered[index]; val second = ordered[target]
        val firstPosition = sectionPositions[first.id] ?: first.position
        val secondPosition = sectionPositions[second.id] ?: second.position
        sectionPositions[first.id] = secondPosition
        sectionPositions[second.id] = firstPosition
    }
}
