package com.opencode.habitflow.ui.screens

import android.widget.Toast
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opencode.habitflow.data.CheckIn
import com.opencode.habitflow.data.HabitMath
import com.opencode.habitflow.ui.UiState
import com.opencode.habitflow.ui.components.FocusTimerDialog
import com.opencode.habitflow.ui.components.MoodPicker
import com.opencode.habitflow.ui.components.StatTile
import com.opencode.habitflow.ui.components.WeekStrip
import com.opencode.habitflow.util.shortLabel
import java.time.LocalDate
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitDetailScreen(
    habitId: Long,
    state: UiState,
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onToggle: (Long) -> Unit,
    onSetCount: (Long, Int) -> Unit,
    onSaveJournal: (Long, String, Int) -> Unit,
    onDelete: (Long) -> Unit,
    onArchive: (Long, Boolean) -> Unit,
) {
    val habit = state.habits.firstOrNull { it.id == habitId }
    if (habit == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Hábito não encontrado", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val context = LocalContext.current
    val today = state.today
    val todayCheckIn = state.checkIn(habit.id)
    val byDate = remember(state.checkIns, habit.id) {
        state.checkIns.filter { it.habitId == habit.id }.associateBy { it.date }
    }
    val streak = HabitMath.currentStreak(habit, byDate, today)
    val best = HabitMath.bestStreak(habit, byDate, today)
    val rate30 = HabitMath.completionRate(habit, byDate, 30, today)
    val done = HabitMath.isCompleted(habit, todayCheckIn)
    val count = todayCheckIn?.count ?: 0
    val history = remember(state.checkIns, habit.id) {
        state.checkIns
            .filter { it.habitId == habit.id && (it.count > 0 || it.note.isNotBlank()) }
            .sortedByDescending { it.date }
            .take(12)
    }

    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var showTimer by remember { mutableStateOf(false) }
    var note by remember(habit.id) { mutableStateOf(todayCheckIn?.note.orEmpty()) }
    var mood by remember(habit.id) { mutableStateOf(todayCheckIn?.mood ?: 0) }
    var noteEdited by remember(habit.id) { mutableStateOf(false) }

    LaunchedEffect(habit.id, todayCheckIn?.id) {
        if (!noteEdited) note = todayCheckIn?.note.orEmpty()
        mood = todayCheckIn?.mood ?: 0
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar")
                    }
                },
                actions = {
                    IconButton(onClick = { onEdit(habit.id) }) {
                        Icon(Icons.Rounded.Edit, contentDescription = "Editar")
                    }
                    Box {
                        IconButton(onClick = { menuOpen = true }) {
                            Icon(Icons.Rounded.MoreVert, contentDescription = "Mais opções")
                        }
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            DropdownMenuItem(
                                text = { Text("Editar hábito") },
                                leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                                onClick = {
                                    menuOpen = false
                                    onEdit(habit.id)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text(if (habit.archived) "Desarquivar" else "Arquivar") },
                                leadingIcon = {
                                    Icon(
                                        if (habit.archived) Icons.Rounded.Restore else Icons.Rounded.Archive,
                                        contentDescription = null,
                                    )
                                },
                                onClick = {
                                    menuOpen = false
                                    onArchive(habit.id, !habit.archived)
                                },
                            )
                            DropdownMenuItem(
                                text = { Text("Excluir hábito", color = MaterialTheme.colorScheme.error) },
                                leadingIcon = {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                },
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
                start = 20.dp, end = 20.dp, top = 6.dp, bottom = 32.dp,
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
                    Row(modifier = Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(68.dp)
                                .clip(CircleShape)
                                .background(Color(habit.color).copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(habit.emoji, fontSize = 32.sp)
                        }
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(habit.name, style = MaterialTheme.typography.headlineSmall)
                            Spacer(Modifier.height(3.dp))
                            Text(
                                HabitMath.scheduleLabel(habit),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                "Desde ${createdLabel(habit.createdAt)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StatTile("Sequência", "$streak", Modifier.weight(1f))
                    StatTile("Recorde", "$best", Modifier.weight(1f), MaterialTheme.colorScheme.secondary)
                    StatTile("30 dias", "${(rate30 * 100).toInt()}%", Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
                }
            }

            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Esta semana", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(12.dp))
                        WeekStrip(habit = habit, byDate = byDate, today = today)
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
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Hoje", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            Text(
                                if (habit.targetCount > 1) "$count de ${habit.targetCount}" else if (done) "Concluído" else "Pendente",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (done) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        if (habit.targetCount > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center,
                            ) {
                                CircleStepButton(
                                    icon = Icons.Rounded.Remove,
                                    enabled = count > 0,
                                    onClick = { onSetCount(habit.id, count - 1) },
                                )
                                Text(
                                    "$count",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 26.dp),
                                )
                                CircleStepButton(
                                    icon = Icons.Rounded.Add,
                                    enabled = count < habit.targetCount,
                                    onClick = { onSetCount(habit.id, count + 1) },
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                        }
                        Button(
                            onClick = { onToggle(habit.id) },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(if (done) "Desmarcar hoje" else "Marcar como concluído")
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
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Diário de hoje", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Registre como foi e como você se sentiu.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(12.dp))
                        MoodPicker(selected = mood, onSelect = { mood = it })
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = note,
                            onValueChange = {
                                noteEdited = true
                                if (it.length <= 280) note = it
                            },
                            modifier = Modifier.fillMaxWidth(),
                            placeholder = { Text("Como foi esse hábito hoje?") },
                            minLines = 2,
                            maxLines = 4,
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                "${note.length}/280",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.weight(1f))
                            TextButton(onClick = {
                                onSaveJournal(habit.id, note, mood)
                                noteEdited = false
                                Toast.makeText(context, "Diário salvo", Toast.LENGTH_SHORT).show()
                            }) { Text("Salvar diário") }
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
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Timer,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Timer de foco", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Foque de 5 a 25 minutos neste hábito.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        TextButton(onClick = { showTimer = true }) { Text("Abrir") }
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
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text("Histórico recente", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        if (history.isEmpty()) {
                            Text(
                                "Nenhum registro ainda. Seu primeiro check-in aparecerá aqui.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(vertical = 8.dp),
                            )
                        } else {
                            history.forEachIndexed { index, entry ->
                                HistoryRow(entry = entry, target = habit.targetCount)
                                if (index != history.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    TextButton(
                        onClick = { onArchive(habit.id, !habit.archived) },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(if (habit.archived) "Desarquivar" else "Arquivar hábito")
                    }
                    TextButton(
                        onClick = { confirmDelete = true },
                        modifier = Modifier.weight(1f),
                    ) {
                        Text("Excluir", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    if (showTimer) {
        FocusTimerDialog(
            habitName = habit.name,
            onDismiss = { showTimer = false },
            onFinished = {
                if (!done) onToggle(habit.id)
            },
        )
    }

    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Excluir hábito?") },
            text = { Text("Todos os registros de \"${habit.name}\" serão removidos permanentemente.") },
            confirmButton = {
                Button(onClick = {
                    confirmDelete = false
                    onDelete(habit.id)
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun CircleStepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(46.dp)
            .clip(CircleShape)
            .background(
                if (enabled) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .then(
                if (enabled) Modifier.clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer)
                else Modifier
            ),
        contentAlignment = Alignment.Center,
    ) {
        IconButton(onClick = onClick, enabled = enabled) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun HistoryRow(entry: CheckIn, target: Int) {
    val date = runCatching { LocalDate.parse(entry.date) }.getOrNull()
    val moodEmoji = listOf("", "😞", "😕", "😐", "🙂", "😄").getOrElse(entry.mood) { "" }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    date?.shortLabel() ?: entry.date,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                )
                if (target > 1 && entry.count > 0) {
                    Text(
                        "  ·  ${entry.count}/$target",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            if (entry.note.isNotBlank()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    entry.note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (moodEmoji.isNotEmpty()) Text(moodEmoji, fontSize = 20.sp)
    }
}

private fun createdLabel(timestamp: Long): String {
    val date = Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDate()
    return date.format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale("pt", "BR")))
}
