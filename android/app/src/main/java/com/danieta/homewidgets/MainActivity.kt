package com.danieta.homewidgets

import android.content.Intent
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.danieta.homewidgets.widget.DynamicDiagnosticsExporter

data class MainUiState(
    val loading: Boolean = true, val configured: Boolean = false, val homeAssistantAuthorized: Boolean = false,
    val collections: Int = 0, val widgets: Int = 0, val lastSync: Long = 0, val webSocket: Boolean = false,
    val message: String? = null, val updateVersion: String? = null, val updateChangelog: String? = null,
)

class MainViewModel(private val services: Services) : ViewModel() {
    private val mutable = MutableStateFlow(MainUiState())
    val state: StateFlow<MainUiState> = mutable.asStateFlow()
    init { refresh() }
    fun refresh() = viewModelScope.launch {
        mutable.value = mutable.value.copy(loading = true)
        val configured = services.auth.isConfigured()
        mutable.value = MainUiState(
            loading = false, configured = configured,
            homeAssistantAuthorized = services.tokens.get("ha_refresh") != null,
            collections = services.database.dao().collections().size,
            widgets = services.database.dao().widgetCount(),
            lastSync = services.preferences.lastSync(),
            webSocket = services.preferences.websocketConnected(),
            message = mutable.value.message,
        )
    }
    fun beginAuth(haUrl: String, workerUrl: String, open: (Uri) -> Unit) = viewModelScope.launch {
        runCatching {
            require(haUrl.startsWith("https://")) { "Home Assistant debe usar HTTPS" }
            require(workerUrl.startsWith("https://")) { "El Worker debe usar HTTPS" }
            services.preferences.configure(haUrl = haUrl, workerUrl = workerUrl)
            open(services.auth.beginHomeAssistantAuthorization(haUrl, workerUrl).first)
        }.onFailure { mutable.value = mutable.value.copy(message = it.message) }
    }
    fun handleOAuth(uri: Uri) = viewModelScope.launch {
        runCatching {
            uri.getQueryParameter("error")?.let { error(it) }
            val code = requireNotNull(uri.getQueryParameter("code"))
            val state = requireNotNull(uri.getQueryParameter("state"))
            services.auth.completeHomeAssistantAuthorization(requireNotNull(services.preferences.haUrl()), code, state)
        }.onSuccess { mutable.value = mutable.value.copy(homeAssistantAuthorized = true, message = "Home Assistant autorizado") }
            .onFailure { mutable.value = mutable.value.copy(message = it.message) }
    }
    fun pair(code: String) = viewModelScope.launch {
        mutable.value = mutable.value.copy(loading = true)
        runCatching { services.auth.pairWorker(requireNotNull(services.preferences.workerUrl()), code, android.os.Build.MODEL) }
            .onSuccess { services.sync.sync("initial_pair"); services.webSocket.start(); mutable.value = mutable.value.copy(message = "Vivienda vinculada") }
            .onFailure { mutable.value = mutable.value.copy(message = it.message) }
        refresh()
    }
    fun synchronize() = viewModelScope.launch {
        mutable.value = mutable.value.copy(loading = true)
        runCatching { services.sync.sync("manual") }.onFailure { mutable.value = mutable.value.copy(message = it.message) }
        refresh()
    }
    fun checkUpdate() = viewModelScope.launch {
        runCatching { services.updates.check() }
            .onSuccess { info -> mutable.value = mutable.value.copy(message = if (info == null) "La aplicación está actualizada" else "Actualización disponible", updateVersion = info?.versionName, updateChangelog = info?.changelog) }
            .onFailure { mutable.value = mutable.value.copy(message = it.message) }
    }
    fun installUpdate(open: (Intent) -> Unit) = viewModelScope.launch {
        runCatching {
            val info = requireNotNull(services.updates.check())
            val uri = services.updates.downloadAndVerify(info) { progress -> mutable.value = mutable.value.copy(message = "Descargando… $progress%") }
            open(services.updates.installationIntent(uri))
        }.onFailure { mutable.value = mutable.value.copy(message = it.message) }
    }
    fun diagnostics(onReady: (String) -> Unit) = viewModelScope.launch {
        runCatching { DynamicDiagnosticsExporter.export(services) }
            .onSuccess(onReady)
            .onFailure { mutable.value = mutable.value.copy(message = it.message ?: "No se pudo generar el diagnóstico") }
    }
    fun logout() = viewModelScope.launch { services.webSocket.stop(); services.auth.logout(); refresh() }
}

class MainActivity : ComponentActivity() {
    private lateinit var model: MainViewModel
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val services = (application as DanietaApplication).services
        model = ViewModelProvider(this, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST") override fun <T : ViewModel> create(modelClass: Class<T>): T = MainViewModel(services) as T
        })[MainViewModel::class.java]
        handleIntent(intent)
        setContent { MaterialTheme { MainScreen(model, { url -> CustomTabsIntent.Builder().build().launchUrl(this, url) }, { updateIntent -> startActivity(updateIntent) }, {
            model.diagnostics { value ->
                (getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager).setPrimaryClip(ClipData.newPlainText("Diagnóstico Danieta", value))
                Toast.makeText(this, "Diagnóstico copiado", Toast.LENGTH_SHORT).show()
            }
        }) } }
    }
    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); handleIntent(intent) }
    private fun handleIntent(intent: Intent) { intent.data?.takeIf { it.scheme == "danieta-widgets" }?.let(model::handleOAuth) }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable private fun MainScreen(model: MainViewModel, openUrl: (Uri) -> Unit, openIntent: (Intent) -> Unit, copyDiagnostics: () -> Unit) {
    val state by model.state.collectAsState()
    var haUrl by remember { mutableStateOf("") }; var workerUrl by remember { mutableStateOf("") }; var code by remember { mutableStateOf("") }
    Scaffold(topBar = { TopAppBar(title = { Text("Danieta Home Widgets") }) }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(20.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (state.loading) CircularProgressIndicator()
            state.message?.let { Text(it, color = MaterialTheme.colorScheme.primary) }
            if (!state.configured) {
                Text("Conecta la aplicación", style = MaterialTheme.typography.headlineSmall)
                Text("Autoriza primero Home Assistant en el navegador; después introduce el código generado por Danieta Widget Manager.")
                OutlinedTextField(haUrl, { haUrl = it }, Modifier.fillMaxWidth(), label = { Text("URL HTTPS de Home Assistant") }, singleLine = true)
                OutlinedTextField(workerUrl, { workerUrl = it }, Modifier.fillMaxWidth(), label = { Text("URL HTTPS del Worker") }, singleLine = true)
                Button({ model.beginAuth(haUrl, workerUrl, openUrl) }, enabled = haUrl.isNotBlank() && workerUrl.isNotBlank()) { Text("Autorizar Home Assistant") }
                if (state.homeAssistantAuthorized) {
                    OutlinedTextField(code, { code = it.uppercase() }, Modifier.fillMaxWidth(), label = { Text("Código de vinculación") }, singleLine = true)
                    Button({ model.pair(code) }, enabled = code.length == 8) { Text("Vincular vivienda") }
                }
            } else {
                Text("Estado", style = MaterialTheme.typography.headlineSmall)
                StatusCard("Home Assistant", if (state.webSocket) "WebSocket conectado" else "Reconectando / modo caché")
                StatusCard("Configuración", "${state.collections} colecciones · ${state.widgets} widgets")
                StatusCard("Última sincronización", if (state.lastSync == 0L) "Pendiente" else java.text.DateFormat.getDateTimeInstance().format(java.util.Date(state.lastSync)))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(model::synchronize) { Text("Sincronizar") }
                    OutlinedButton(model::checkUpdate) { Text("Buscar actualización") }
                }
                state.updateVersion?.let { version -> Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) { Text("Versión $version disponible", style = MaterialTheme.typography.titleMedium); Text(state.updateChangelog.orEmpty()); Button({ model.installUpdate(openIntent) }) { Text("Descargar, verificar e instalar") } } } }
                OutlinedButton(copyDiagnostics) { Text("Copiar diagnóstico dinámico") }
                OutlinedButton(model::logout) { Text("Cerrar sesión") }
                Text("Añade un widget desde el selector del launcher. Cada instancia permite elegir una colección sin configurar acciones individuales.")
            }
        }
    }
}

@Composable private fun StatusCard(title: String, value: String) {
    Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(16.dp)) { Text(title, style = MaterialTheme.typography.labelLarge); Text(value) } }
}

