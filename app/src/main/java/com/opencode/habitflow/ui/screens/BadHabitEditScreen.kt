package com.opencode.habitflow.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Event
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opencode.habitflow.data.AppIcon
import com.opencode.habitflow.data.BadHabit
import com.opencode.habitflow.data.HABIT_COLORS
import com.opencode.habitflow.ui.UiState
import com.opencode.habitflow.ui.components.IconPickerRow
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BadHabitEditScreen(
    badHabitId: Long?,
    state: UiState,
    onBack: () -> Unit,
    onSave: (BadHabit) -> Unit,
    onAddIcon: (String, (Boolean) -> Unit) -> Unit,
    onRenameIcon: (AppIcon, String, (Boolean) -> Unit) -> Unit,
    onDeleteIcon: (Long) -> Unit,
) {
    val context = LocalContext.current
    val existing = badHabitId?.let { state.badHabit(it) }
    val isEditing = existing != null

    var initialized by remember(badHabitId) { mutableStateOf(false) }
    var name by remember(badHabitId) { mutableStateOf("") }
    var emoji by remember(badHabitId) { mutableStateOf("🚫") }
    var color by remember(badHabitId) { mutableStateOf(HABIT_COLORS.first()) }
    var startedAt by remember(badHabitId) { mutableStateOf(System.currentTimeMillis()) }
    var goalText by remember(badHabitId) { mutableStateOf("") }
    var reason by remember(badHabitId) { mutableStateOf("") }
    var note by remember(badHabitId) { mutableStateOf("") }

    LaunchedEffect(badHabitId, existing?.id) {
        if (!initialized && (badHabitId == null || existing != null)) {
            if (existing != null) {
                name = existing.name
                emoji = existing.emoji
                color = existing.color
                startedAt = existing.startedAt
                goalText = existing.goalDays?.toString().orEmpty()
                reason = existing.reason
                note = existing.note
            }
            initialized = true
        }
    }

    val canSave = name.isNotBlank()

    fun save() {
        if (!canSave) return
        val now = System.currentTimeMillis()
        onSave(
            BadHabit(
                id = existing?.id ?: 0L,
                name = name.trim(),
                emoji = emoji,
                color = color,
                startedAt = startedAt,
                goalDays = goalText.toIntOrNull()?.takeIf { it > 0 },
                archived = existing?.archived ?: false,
                note = note.trim(),
                reason = reason.trim(),
                sortOrder = existing?.sortOrder ?: (now / 1000L % 1_000_000L).toInt(),
                createdAt = existing?.createdAt ?: now,
            )
        )
    }

    fun openDatePicker() {
        val current = LocalDateTime.ofInstant(Instant.ofEpochMilli(startedAt), ZoneId.systemDefault())
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val updated = current.withYear(year).withMonth(month + 1).withDayOfMonth(day)
                startedAt = updated.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth,
        ).show()
    }

    fun openTimePicker() {
        val current = LocalDateTime.ofInstant(Instant.ofEpochMilli(startedAt), ZoneId.systemDefault())
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val updated = current.withHour(hour).withMinute(minute)
                startedAt = updated.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            },
            current.hour,
            current.minute,
            DateFormat.is24HourFormat(context),
        ).show()
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Editar" else "Nova meta") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    TextButton(onClick = { save() }, enabled = canSave) {
                        Text("Salvar", fontWeight = FontWeight.SemiBold)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(
                start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color(color).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(emoji, fontSize = 30.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column {
                            Text(
                                name.ifBlank { "O que quero largar" },
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                if (goalText.isBlank()) "Meta automática"
                                else "Meta de $goalText dias",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                EditCard(title = "O que quero largar") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Ex.: Cigarro, doces, redes sociais") },
                        singleLine = true,
                        isError = name.isBlank(),
                        supportingText = {
                            if (name.isBlank()) Text("Dê um nome ao que quer largar")
                        },
                    )
                }
            }

            item {
                EditCard(title = "Ícone") {
                    IconPickerRow(
                        icons = state.icons,
                        selected = emoji,
                        onSelect = { emoji = it },
                        onAddIcon = onAddIcon,
                        onRenameIcon = { icon, newEmoji, result ->
                            if (icon.emoji == emoji) emoji = newEmoji
                            onRenameIcon(icon, newEmoji, result)
                        },
                        onDeleteIcon = onDeleteIcon,
                    )
                }
            }

            item {
                EditCard(title = "Começa em") {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { openDatePicker() },
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                Icons.Rounded.Event,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                formatStart(startedAt),
                                style = MaterialTheme.typography.bodyLarge,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = { openTimePicker() }) { Text("Hora") }
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Pode ser agora ou uma data passada.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                EditCard(title = "Dias que quero aguentar") {
                    OutlinedTextField(
                        value = goalText,
                        onValueChange = { value ->
                            if (value.length <= 5 && value.all { it.isDigit() }) goalText = value
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Deixe vazio: metas automáticas") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        supportingText = {
                            Text(
                                if (goalText.isBlank()) "Marcos de 1, 3, 7, 14, 30, 60, 90, 180 e 365 dias."
                                else "O anel de progresso acompanha esta meta."
                            )
                        },
                    )
                }
            }

            item {
                EditCard(title = "Meu porquê") {
                    OutlinedTextField(
                        value = reason,
                        onValueChange = { if (it.length <= 300) reason = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Ex.: quero mais disposição e saúde") },
                        minLines = 2,
                        supportingText = { Text("Aparece no detalhe da meta para lembrar sua motivação.") },
                    )
                }
            }

            item {
                EditCard(title = "Observação") {
                    OutlinedTextField(
                        value = note,
                        onValueChange = { if (it.length <= 500) note = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Anotações gerais sobre este processo") },
                        minLines = 3,
                    )
                }
            }

            item {
                EditCard(title = "Cor") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        HABIT_COLORS.forEach { option ->
                            val selected = option == color
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(Color(option))
                                    .then(
                                        if (selected) Modifier.border(
                                            3.dp,
                                            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.55f),
                                            CircleShape,
                                        ) else Modifier
                                    )
                                    .clickable { color = option },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (selected) {
                                    Icon(
                                        Icons.Rounded.Check,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatStart(epochMillis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR"))
    return formatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
}

@Composable
private fun EditCard(title: String, content: @Composable () -> Unit) {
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
