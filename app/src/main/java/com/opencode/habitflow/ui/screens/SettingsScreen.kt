package com.opencode.habitflow.ui.screens

import android.Manifest
import android.app.Activity
import android.app.AlarmManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.opencode.habitflow.ui.components.SectionTitle
import com.opencode.habitflow.ui.theme.ThemeMode
import com.opencode.habitflow.util.AppIconStyle
import com.opencode.habitflow.util.AppLock
import com.opencode.habitflow.sync.SyncActivity
import com.opencode.habitflow.util.NotificationHelper
import java.time.LocalDate

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onThemeMode: (ThemeMode) -> Unit,
    onExport: (Uri) -> Unit,
    onImport: (Uri) -> Unit,
    onDeleteAll: () -> Unit,
    onOpenArchived: () -> Unit,
    archivedCount: Int,
    appEmoji: String,
    appIcon: AppIconStyle,
    onAppIcon: (AppIconStyle) -> Unit,
    lockEnabled: Boolean,
    onLockChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    var notificationsAllowed by remember { mutableStateOf(NotificationHelper.canNotify(context)) }
    var exactAllowed by remember { mutableStateOf(canScheduleExact(context)) }
    var pendingImport by remember { mutableStateOf<Uri?>(null) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var showLockAuth by remember { mutableStateOf(false) }
    var deviceSecure by remember { mutableStateOf(AppLock.isDeviceSecure(context)) }
    val biometricAvailable = remember { AppLock.hasBiometric(context) }
    val activity = remember(context) { context.findActivity() }

    val credentialLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            onLockChange(true)
            Toast.makeText(context, "Bloqueio ativado", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(context, "Não foi possível confirmar sua identidade", Toast.LENGTH_SHORT).show()
        }
    }

    fun requestPin() {
        val intent = AppLock.credentialIntent(context)
        if (intent == null) {
            Toast.makeText(context, "Configure um PIN, padrão ou senha no aparelho", Toast.LENGTH_LONG).show()
        } else {
            runCatching { credentialLauncher.launch(intent) }
                .onFailure { Toast.makeText(context, "Não foi possível abrir a confirmação", Toast.LENGTH_SHORT).show() }
        }
    }

    fun requestBiometric() {
        val target = activity
        if (target == null) {
            requestPin()
            return
        }
        val started = AppLock.authenticateBiometric(target) { ok, _ ->
            if (ok) {
                onLockChange(true)
                Toast.makeText(context, "Bloqueio ativado", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(context, "Tente novamente ou use o PIN do aparelho", Toast.LENGTH_SHORT).show()
            }
        }
        if (!started) requestPin()
    }

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        notificationsAllowed = NotificationHelper.canNotify(context)
        exactAllowed = canScheduleExact(context)
        deviceSecure = AppLock.isDeviceSecure(context)
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        notificationsAllowed = granted
        if (!granted) {
            Toast.makeText(context, "Permissão de notificações não concedida", Toast.LENGTH_SHORT).show()
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) onExport(uri)
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) pendingImport = uri
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Ajustes", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Simples, privado e no seu ritmo.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard(title = "Aparência") {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeChip("Sistema", Icons.Rounded.SettingsBrightness, themeMode == ThemeMode.SYSTEM) {
                        onThemeMode(ThemeMode.SYSTEM)
                    }
                    ThemeChip("Claro", Icons.Rounded.LightMode, themeMode == ThemeMode.LIGHT) {
                        onThemeMode(ThemeMode.LIGHT)
                    }
                    ThemeChip("Escuro", Icons.Rounded.DarkMode, themeMode == ThemeMode.DARK) {
                        onThemeMode(ThemeMode.DARK)
                    }
                }
            }
        }

        item {
            SettingsCard(title = "Ícone do app") {
                Text(
                    "Escolha como o HabitFlow aparece na tela inicial.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    AppIconStyle.entries.forEach { option ->
                        val selected = option == appIcon
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(Color(option.backgroundColor))
                                    .then(
                                        if (selected) Modifier.border(
                                            2.dp,
                                            MaterialTheme.colorScheme.onSurface,
                                            RoundedCornerShape(18.dp),
                                        ) else Modifier
                                    )
                                    .clickable {
                                        onAppIcon(option)
                                        Toast.makeText(
                                            context,
                                            "Ícone alterado para ${option.label}",
                                            Toast.LENGTH_SHORT,
                                        ).show()
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(option.emoji, fontSize = 26.sp)
                            }
                            Spacer(Modifier.height(5.dp))
                            Text(
                                option.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    "A tela inicial pode levar alguns segundos para atualizar.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard(title = "Lembretes") {
                Text(
                    if (notificationsAllowed) "Notificações ativadas neste aparelho."
                    else "Ative as notificações para receber seus lembretes.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (!notificationsAllowed) {
                    Spacer(Modifier.height(10.dp))
                    Button(onClick = {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        } else {
                            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                            runCatching { context.startActivity(intent) }
                        }
                    }) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Ativar notificações")
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !exactAllowed) {
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "Alarmes exatos desativados: os lembretes podem atrasar alguns minutos.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = {
                        val intent = Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:${context.packageName}"),
                        )
                        runCatching { context.startActivity(intent) }
                    }) {
                        Icon(Icons.Rounded.Alarm, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Permitir alarmes exatos")
                    }
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "Os lembretes funcionam offline e não usam a internet.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard(title = "Organização") {
                ActionRow(
                    icon = Icons.Rounded.Archive,
                    title = "Arquivados",
                    subtitle = if (archivedCount == 0) "Nenhum item arquivado"
                    else "$archivedCount ${if (archivedCount == 1) "item arquivado" else "itens arquivados"}",
                    onClick = onOpenArchived,
                )
            }
        }

        item {
            SettingsCard(title = "Dados") {
                ActionRow(
                    icon = Icons.Rounded.FileDownload,
                    title = "Exportar backup",
                    subtitle = "Salvar hábitos e registros em JSON",
                ) {
                    exportLauncher.launch("habitflow-${LocalDate.now()}.json")
                }
                Spacer(Modifier.height(8.dp))
                ActionRow(
                    icon = Icons.Rounded.FileUpload,
                    title = "Importar backup",
                    subtitle = "Substituir dados a partir de um arquivo",
                ) {
                    importLauncher.launch(arrayOf("application/json", "text/plain"))
                }
                Spacer(Modifier.height(8.dp))
                ActionRow(
                    icon = Icons.Rounded.FileUpload,
                    title = "Sincronização",
                    subtitle = "Enviar e receber dados via worker",
                ) {
                    context.startActivity(Intent(context, SyncActivity::class.java))
                }
                Spacer(Modifier.height(8.dp))
                ActionRow(
                    icon = Icons.Rounded.DeleteOutline,
                    title = "Apagar todos os dados",
                    subtitle = "Remove hábitos, registros e lembretes",
                    danger = true,
                ) {
                    confirmDeleteAll = true
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    "O arquivo de backup fica apenas onde você escolher salvar.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            SettingsCard(title = "Privacidade") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            "Bloqueio do app",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                        )
                        Text(
                            when {
                                !deviceSecure -> "Configure um PIN, padrão ou senha no aparelho"
                                lockEnabled -> "Biometria ou PIN ao abrir e após 30s fora"
                                biometricAvailable -> "Proteja seus registros com biometria ou PIN"
                                else -> "Proteja seus registros com o PIN do aparelho"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Switch(
                        checked = lockEnabled && deviceSecure,
                        enabled = deviceSecure,
                        onCheckedChange = { checked ->
                            if (checked) {
                                showLockAuth = true
                            } else {
                                onLockChange(false)
                                Toast.makeText(context, "Bloqueio desativado", Toast.LENGTH_SHORT).show()
                            }
                        },
                    )
                }
                Spacer(Modifier.height(10.dp))
                PrivacyLine("Funciona 100% offline")
                PrivacyLine("Sem contas, anúncios ou rastreadores")
                PrivacyLine("Nenhum dado sai deste aparelho")
                PrivacyLine("Sem permissões de localização, contatos ou acessibilidade")
            }
        }

        item {
            SettingsCard(title = "Sobre") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(appEmoji, fontSize = 22.sp)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text("HabitFlow 1.2.1", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Hábitos simples, gratuitos e privados.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (pendingImport != null) {
        AlertDialog(
            onDismissRequest = { pendingImport = null },
            title = { Text("Importar backup?") },
            text = { Text("Todos os dados atuais serão substituídos pelo conteúdo do arquivo.") },
            confirmButton = {
                Button(onClick = {
                    val uri = pendingImport
                    pendingImport = null
                    if (uri != null) onImport(uri)
                }) { Text("Substituir") }
            },
            dismissButton = {
                TextButton(onClick = { pendingImport = null }) { Text("Cancelar") }
            },
        )
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Apagar todos os dados?") },
            text = { Text("Esta ação remove permanentemente hábitos, registros e lembretes.") },
            confirmButton = {
                Button(onClick = {
                    confirmDeleteAll = false
                    onDeleteAll()
                }) { Text("Apagar tudo") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) { Text("Cancelar") }
            },
        )
    }

    if (showLockAuth) {
        AlertDialog(
            onDismissRequest = { showLockAuth = false },
            title = { Text("Ativar bloqueio") },
            text = {
                Text("Confirme sua identidade para ativar o bloqueio do HabitFlow. Você poderá desativá-lo nos Ajustes.")
            },
            confirmButton = {
                Row {
                    if (biometricAvailable) {
                        TextButton(onClick = {
                            showLockAuth = false
                            requestBiometric()
                        }) { Text("Biometria") }
                    }
                    TextButton(onClick = {
                        showLockAuth = false
                        requestPin()
                    }) { Text("PIN do aparelho") }
                }
            },
            dismissButton = {
                TextButton(onClick = { showLockAuth = false }) { Text("Cancelar") }
            },
        )
    }
}

private fun Context.findActivity(): Activity? {
    var current: Context? = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(10.dp))
            content()
        }
    }
}

@Composable
private fun ThemeChip(label: String, icon: ImageVector, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        label = { Text(label) },
        leadingIcon = { Icon(icon, contentDescription = null, modifier = Modifier.size(17.dp)) },
    )
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(tint.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text(
                subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun PrivacyLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(12.dp),
            )
        }
        Spacer(Modifier.width(9.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
}

private fun canScheduleExact(context: android.content.Context): Boolean {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return true
    return context.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() ?: true
}
