package com.opencode.habitflow.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.text.format.DateFormat
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opencode.habitflow.data.BadHabitMath
import com.opencode.habitflow.data.Relapse
import com.opencode.habitflow.data.Urge
import com.opencode.habitflow.ui.UiState
import com.opencode.habitflow.ui.components.ProgressRing
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BadHabitDetailScreen(
    badHabitId: Long,
    state: UiState,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onDelete: (Long) -> Unit,
    onArchive: (Long, Boolean) -> Unit,
    onRelapse: (Long, String, Long) -> Unit,
    onUpdateRelapse: (Relapse) -> Unit,
    onDeleteRelapse: (Long) -> Unit,
    onRegisterUrge: (Long, String) -> Unit,
    onDeleteUrge: (Long) -> Unit,
) {
    val habit = state.badHabit(badHabitId)
    val relapses = state.relapsesFor(badHabitId)
    val urges = state.urgesFor(badHabitId)
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var menuOpen by remember { mutableStateOf(false) }
    var showRelapse by remember { mutableStateOf(false) }
    var showUrge by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var relapseToDelete by remember { mutableStateOf<Relapse?>(null) }
    var relapseToEdit by remember { mutableStateOf<Relapse?>(null) }
    var urgeToDelete by remember { mutableStateOf<Urge?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        while (true) {
            delay(1_000)
            now = System.currentTimeMillis()
        }
    }

    if (habit == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Mau hábito não encontrado")
        }
        return
    }

    val currentMillis = BadHabitMath.currentMillis(habit, relapses, now)
    val currentDays = BadHabitMath.currentDays(habit, relapses, now)
    val goal = BadHabitMath.goalDays(habit, relapses, now)
    val progress = BadHabitMath.progress(habit, relapses, now)
    val attempts = BadHabitMath.attempts(relapses)
    val best = BadHabitMath.bestDays(habit, relapses, now)
    val parts = BadHabitMath.split(currentMillis)
    val accent = Color(habit.color)
    var lastGoal by remember(habit.id) { mutableIntStateOf(goal) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(goal) {
        if (goal > lastGoal) {
            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
            snackbarHostState.showSnackbar("Marco de $goal dias alcançado!")
        }
        lastGoal = goal
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = { Text(habit.name, maxLines = 1) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Mais opções")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text(if (habit.archived) "Desarquivar" else "Arquivar") },
                                onClick = {
                                    menuOpen = false
                                    onArchive(habit.id, !habit.archived)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Editar") },
                                onClick = {
                                    menuOpen = false
                                    onEdit(habit.id)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Excluir") },
                                onClick = {
                                    menuOpen = false
                                    confirmDelete = true
                                },
                            )
                        }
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
                    shape = RoundedCornerShape(28.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        ProgressRing(
                            progress = progress,
                            modifier = Modifier.size(210.dp),
                            strokeWidth = 14.dp,
                            color = accent,
                            trackColor = accent.copy(alpha = 0.16f),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(habit.emoji, fontSize = 46.sp)
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    "Meta $goal ${if (goal == 1) "dia" else "dias"}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                        if (habit.archived) {
                            Spacer(Modifier.height(10.dp))
                            Text(
                                "Arquivado",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            if (habit.reason.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "Meu porquê",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                habit.reason,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                        }
                    }
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(modifier = Modifier.fillMaxWidth()) {
                            TimerCell("Dias", parts.days, Modifier.weight(1f))
                            TimerCell("Horas", parts.hours, Modifier.weight(1f))
                            TimerCell("Min", parts.minutes, Modifier.weight(1f))
                            TimerCell("Seg", parts.seconds, Modifier.weight(1f))
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Tempo sem recair",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (habit.note.isNotBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 1.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text("Observação", style = MaterialTheme.typography.titleSmall)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                habit.note,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatBox("Tentativa", attempts.toString(), Modifier.weight(1f))
                    StatBox("Recorde", "$best ${if (best == 1) "dia" else "dias"}", Modifier.weight(1f))
                }
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showUrge = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                    ) {
                        Text("Estou com vontade", fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { showRelapse = true },
                        modifier = Modifier.fillMaxWidth().height(52.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                    ) {
                        Text("Recaída", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Histórico de recaídas",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${relapses.size} ${if (relapses.size == 1) "registro" else "registros"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (relapses.isEmpty()) {
                item {
                    Text(
                        "Nenhuma recaída registrada. Continue assim!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            } else {
                items(relapses, key = { it.id }) { relapse ->
                    RelapseRow(
                        relapse = relapse,
                        accent = accent,
                        onEdit = { relapseToEdit = relapse },
                        onDelete = { relapseToDelete = relapse },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        "Vontades registradas",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        "${urges.size} ${if (urges.size == 1) "registro" else "registros"}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            if (urges.isEmpty()) {
                item {
                    Text(
                        "Use “Estou com vontade” para registrar impulsos sem perder a sequência.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 4.dp),
                    )
                }
            } else {
                items(urges, key = { "u-${it.id}" }) { urge ->
                    UrgeRow(
                        urge = urge,
                        accent = accent,
                        onDelete = { urgeToDelete = urge },
                    )
                }
            }
        }
    }

    if (showRelapse) {
        RelapseEditorDialog(
            title = "Registrar recaída?",
            description = "Sua sequência atual de $currentDays ${if (currentDays == 1) "dia" else "dias"} será encerrada e o contador recomeça na data escolhida.",
            initialNote = "",
            initialOccurredAt = System.currentTimeMillis(),
            confirmLabel = "Registrar",
            onDismiss = { showRelapse = false },
            onConfirm = { note, occurredAt ->
                onRelapse(habit.id, note, occurredAt)
                showRelapse = false
            },
        )
    }

    relapseToEdit?.let { relapse ->
        RelapseEditorDialog(
            title = "Editar recaída",
            description = "Ajuste a data, a hora ou a nota deste registro. A sequência será recalculada.",
            initialNote = relapse.note,
            initialOccurredAt = relapse.occurredAt,
            confirmLabel = "Salvar",
            onDismiss = { relapseToEdit = null },
            onConfirm = { note, occurredAt ->
                onUpdateRelapse(relapse.copy(occurredAt = occurredAt, note = note))
                relapseToEdit = null
            },
        )
    }

    if (showUrge) {
        var urgeNote by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showUrge = false },
            title = { Text("Estou com vontade") },
            text = {
                Column {
                    Text(
                        "Registrar uma vontade não encerra sua sequência. Use este espaço para entender seus gatilhos.",
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = urgeNote,
                        onValueChange = { if (it.length <= 300) urgeNote = it },
                        modifier = Modifier.fillMaxWidth(),
                        label = { Text("O que aconteceu? (opcional)") },
                        minLines = 2,
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onRegisterUrge(habit.id, urgeNote)
                    showUrge = false
                }) { Text("Registrar") }
            },
            dismissButton = {
                TextButton(onClick = { showUrge = false }) { Text("Cancelar") }
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir ${habit.name}?") },
            text = { Text("O histórico de recaídas e de vontades também será removido. Esta ação não pode ser desfeita.") },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete(habit.id)
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") }
            },
        )
    }

    relapseToDelete?.let { relapse ->
        AlertDialog(
            onDismissRequest = { relapseToDelete = null },
            title = { Text("Excluir registro?") },
            text = { Text("Este registro de recaída será removido do histórico e a sequência será recalculada.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteRelapse(relapse.id)
                    relapseToDelete = null
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { relapseToDelete = null }) { Text("Cancelar") }
            },
        )
    }

    urgeToDelete?.let { urge ->
        AlertDialog(
            onDismissRequest = { urgeToDelete = null },
            title = { Text("Excluir vontade?") },
            text = { Text("Este registro de vontade será removido.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteUrge(urge.id)
                    urgeToDelete = null
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { urgeToDelete = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun RelapseEditorDialog(
    title: String,
    description: String,
    initialNote: String,
    initialOccurredAt: Long,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: (String, Long) -> Unit,
) {
    val context = LocalContext.current
    var note by remember { mutableStateOf(initialNote) }
    var occurredAt by remember { mutableLongStateOf(initialOccurredAt) }
    val now = System.currentTimeMillis()
    val isFuture = occurredAt > now + 60_000L

    fun openDatePicker() {
        val current = LocalDateTime.ofInstant(Instant.ofEpochMilli(occurredAt), ZoneId.systemDefault())
        DatePickerDialog(
            context,
            { _, year, month, day ->
                val updated = current.withYear(year).withMonth(month + 1).withDayOfMonth(day)
                occurredAt = updated.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            },
            current.year,
            current.monthValue - 1,
            current.dayOfMonth,
        ).show()
    }

    fun openTimePicker() {
        val current = LocalDateTime.ofInstant(Instant.ofEpochMilli(occurredAt), ZoneId.systemDefault())
        TimePickerDialog(
            context,
            { _, hour, minute ->
                val updated = current.withHour(hour).withMinute(minute)
                occurredAt = updated.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
            },
            current.hour,
            current.minute,
            DateFormat.is24HourFormat(context),
        ).show()
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column {
                Text(description, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                Text(
                    formatDateTime(occurredAt),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                )
                Row {
                    TextButton(onClick = { openDatePicker() }) { Text("Mudar data") }
                    TextButton(onClick = { openTimePicker() }) { Text("Mudar hora") }
                }
                if (isFuture) {
                    Text(
                        "A data não pode estar no futuro.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 300) note = it },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text("Nota (opcional)") },
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isFuture,
                onClick = { onConfirm(note.trim(), occurredAt) },
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        },
    )
}

private fun formatDateTime(epochMillis: Long): String {
    val formatter = DateTimeFormatter.ofPattern("dd/MM/yyyy 'às' HH:mm", Locale("pt", "BR"))
    return formatter.format(Instant.ofEpochMilli(epochMillis).atZone(ZoneId.systemDefault()))
}

@Composable
private fun TimerCell(label: String, value: Long, modifier: Modifier = Modifier) {
    Column(modifier = modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            value.toString().padStart(2, '0'),
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
        )
        Text(
            label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun StatBox(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RelapseRow(
    relapse: Relapse,
    accent: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 2.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.RestartAlt,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(21.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    formatDateTime(relapse.occurredAt),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    "Sequência antes do recomeço: ${relapse.streakDays} ${if (relapse.streakDays == 1) "dia" else "dias"}.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (relapse.note.isNotBlank()) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        relapse.note,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Start,
                    )
                }
            }
            IconButton(onClick = onEdit) {
                Icon(
                    Icons.Rounded.Edit,
                    contentDescription = "Editar registro",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Excluir registro",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun UrgeRow(urge: Urge, accent: Color, onDelete: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                Text("💭", fontSize = 18.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    formatDateTime(urge.occurredAt),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium,
                )
                if (urge.note.isNotBlank()) {
                    Text(
                        urge.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Excluir vontade",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
