package com.danieta.homewidgets.widget

import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.danieta.homewidgets.DanietaApplication
import com.danieta.homewidgets.data.CollectionEntity
import com.danieta.homewidgets.data.WidgetBindingEntity
import kotlinx.coroutines.launch

class WidgetConfigureActivity : ComponentActivity() {
    private var collections by mutableStateOf<List<CollectionEntity>>(emptyList())
    private var widgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setResult(RESULT_CANCELED)
        widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID) { finish(); return }
        val services = (application as DanietaApplication).services
        services.scope.launch { collections = services.database.dao().collections() }
        setContent { MaterialTheme { Column(Modifier.padding(20.dp)) {
            Text("Elige una colección", style = MaterialTheme.typography.headlineSmall)
            LazyColumn { items(collections, key = { it.id }) { collection ->
                Card(Modifier.fillMaxWidth().padding(vertical = 6.dp).clickable { services.scope.launch {
                    services.database.dao().bindWidget(WidgetBindingEntity(widgetId, collection.id))
                    CollectionWidgetProvider.updateAll(this@WidgetConfigureActivity, AppWidgetManager.getInstance(this@WidgetConfigureActivity), intArrayOf(widgetId), "configured")
                    setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)); finish()
                } }) { Text(collection.name, Modifier.padding(18.dp)) }
            } }
        } } }
    }
}

