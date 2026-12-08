package com.opencode.habitflow.sync

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SyncActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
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

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text("Sincronização", style = MaterialTheme.typography.headlineSmall)
        Text("Rede opcional. O app continua funcionando offline.", style = MaterialTheme.typography.bodySmall)
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(value = url, onValueChange = { url = it }, label = { Text("URL do worker") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = email, onValueChange = { email = it }, label = { Text("Email") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
        OutlinedTextField(value = password, onValueChange = { password = it }, label = { Text("Senha") }, modifier = Modifier.fillMaxWidth(), singleLine = true, visualTransformation = PasswordVisualTransformation())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    manager.serverUrl = url
                    val r = withContext(Dispatchers.IO) { manager.register(email, password) }
                    status = if (r.isSuccess) "Registrado com sucesso" else "Erro: ${r.exceptionOrNull()?.message}"
                    busy = false
                }
            }) { Text("Registrar") }
            Button(enabled = !busy, onClick = {
                busy = true
                scope.launch {
                    manager.serverUrl = url
                    val r = withContext(Dispatchers.IO) { manager.login(email, password) }
                    status = if (r.isSuccess) "Login OK" else "Erro: ${r.exceptionOrNull()?.message}"
                    busy = false
                }
            }) { Text("Entrar") }
        }
        Button(enabled = !busy && manager.isConfigured(), onClick = {
            busy = true
            scope.launch {
                manager.serverUrl = url
                val r = withContext(Dispatchers.IO) { manager.sync() }
                status = if (r.isSuccess) manager.statusText() else "Erro: ${r.exceptionOrNull()?.message}"
                busy = false
            }
        }) { Text("Sincronizar agora") }
        Text("Status: $status")
    }
}
