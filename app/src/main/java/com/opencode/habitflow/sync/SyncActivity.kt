package com.opencode.habitflow.sync

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.opencode.habitflow.ui.theme.HabitFlowTheme
import com.opencode.habitflow.ui.theme.ThemeMode
import com.opencode.habitflow.util.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.net.URL

class SyncActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val settingsRepo = remember { SettingsRepository(context) }
            val themeMode by settingsRepo.themeMode.collectAsState(initial = ThemeMode.SYSTEM)
            HabitFlowTheme(themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SyncScreen()
                }
            }
        }
    }
}

@Composable
fun SyncScreen() {
    val context = LocalContext.current
    val manager = remember { SyncManager(context) }
    val scope = rememberCoroutineScope()
    var url by remember { mutableStateOf(manager.serverUrl) }
    var email by remember { mutableStateOf(manager.email) }
    var password by remember { mutableStateOf("") }
    var status by remember { mutableStateOf(manager.statusText()) }
    var busy by remember { mutableStateOf(false) }
    var configured by remember { mutableStateOf(manager.isConfigured()) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Sincronização", style = MaterialTheme.typography.headlineSmall)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Rede opcional. O app continua funcionando offline.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("URL do worker") },
                    placeholder = { Text("https://...workers.dev") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text("Email") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Senha") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        enabled = !busy,
                        onClick = {
                            val err = validateUrl(url)
                            if (err != null) {
                                status = "Erro: $err"
                                return@OutlinedButton
                            }
                            if (email.isBlank() || password.length < 6) {
                                status = "Erro: email e senha (mín. 6) obrigatórios"
                                return@OutlinedButton
                            }
                            busy = true
                            scope.launch {
                                try {
                                    manager.serverUrl = url
                                    val r = withContext(Dispatchers.IO) { manager.register(email, password) }
                                    if (r.isSuccess) {
                                        configured = manager.isConfigured()
                                        status = "Registrado com sucesso"
                                        SyncScheduler.schedule(context)
                                    } else {
                                        status = "Erro: ${r.exceptionOrNull()?.message ?: "falha"}"
                                    }
                                } catch (e: Exception) {
                                    status = "Erro: ${e.message ?: "falha de rede"}"
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { Text("Registrar") }
                    Button(
                        enabled = !busy,
                        onClick = {
                            val err = validateUrl(url)
                            if (err != null) {
                                status = "Erro: $err"
                                return@Button
                            }
                            if (email.isBlank() || password.isBlank()) {
                                status = "Erro: email e senha obrigatórios"
                                return@Button
                            }
                            busy = true
                            scope.launch {
                                try {
                                    manager.serverUrl = url
                                    val r = withContext(Dispatchers.IO) { manager.login(email, password) }
                                    if (r.isSuccess) {
                                        configured = manager.isConfigured()
                                        status = "Login OK"
                                        SyncScheduler.schedule(context)
                                    } else {
                                        status = "Erro: ${r.exceptionOrNull()?.message ?: "falha"}"
                                    }
                                } catch (e: Exception) {
                                    status = "Erro: ${e.message ?: "falha de rede"}"
                                } finally {
                                    busy = false
                                }
                            }
                        },
                    ) { Text("Entrar") }
                }
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = !busy && configured,
                    onClick = {
                        val err = validateUrl(url)
                        if (err != null) {
                            status = "Erro: $err"
                            return@Button
                        }
                        busy = true
                        scope.launch {
                            try {
                                manager.serverUrl = url
                                val r = withContext(Dispatchers.IO) { manager.sync() }
                                if (r.isSuccess) {
                                    configured = manager.isConfigured()
                                    status = manager.statusText()
                                } else {
                                    status = "Erro: ${r.exceptionOrNull()?.message ?: "falha"}"
                                }
                            } catch (e: Exception) {
                                status = "Erro: ${e.message ?: "falha de rede"}"
                            } finally {
                                busy = false
                            }
                        }
                    },
                ) { Text("Sincronizar agora") }
                Spacer(Modifier.height(8.dp))
                Text("Status: $status", style = MaterialTheme.typography.bodySmall)
                Spacer(Modifier.height(4.dp))
                TextButton(onClick = { (context as? android.app.Activity)?.finish() }) {
                    Text("Fechar")
                }
            }
        }
    }
}

private fun validateUrl(raw: String): String? {
    val u = raw.trim()
    if (u.isBlank()) return "URL obrigatória"
    return try {
        val parsed = URL(u)
        val scheme = parsed.protocol.lowercase()
        val host = parsed.host.lowercase()
        val local = host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2"
        if (scheme == "https") null
        else if (scheme == "http" && local) null
        else "use HTTPS (http apenas localhost)"
    } catch (e: Exception) {
        "URL inválida"
    }
}
