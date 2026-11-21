package com.opencode.habitflow.ui.screens

import android.app.TimePickerDialog
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import com.opencode.habitflow.data.AppIcon
import com.opencode.habitflow.data.HABIT_COLORS
import com.opencode.habitflow.data.Habit
import com.opencode.habitflow.ui.UiState
import com.opencode.habitflow.ui.components.IconPickerRow
import com.opencode.habitflow.util.NotificationHelper
import com.opencode.habitflow.util.formatTime

private val dayLabels = listOf("S", "T", "Q", "Q", "S", "S", "D")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HabitEditScreen(
    habitId: Long?,
    state: UiState,
    onBack: () -> Unit,
    onSave: (Habit, List<Pair<Int, Int>>) -> Unit,
    onAddIcon: (String, (Boolean) -> Unit) -> Unit,
    onRenameIcon: (AppIcon, String, (Boolean) -> Unit) -> Unit,
    onDeleteIcon: (Long) -> Unit,
) {
    val context = LocalContext.current
    val existing = habitId?.let { id -> state.habits.firstOrNull { it.id == id } }
    val isEditing = existing != null

    var initialized by remember(habitId) { mutableStateOf(false) }
    var name by remember(habitId) { mutableStateOf("") }
    var emoji by remember(habitId) { mutableStateOf(state.icons.firstOrNull()?.emoji ?: "✅") }
    var color by remember(habitId) { mutableStateOf(HABIT_COLORS.first()) }
    var target by remember(habitId) { mutableStateOf(1) }
    var days by remember(habitId) { mutableStateOf(127) }
    var reminders by remember(habitId) { mutableStateOf<List<Pair<Int, Int>>>(emptyList()) }

    LaunchedEffect(habitId, existing?.id, state.reminders) {
        if (!initialized && (habitId == null || existing != null)) {
            if (existing != null) {
                name = existing.name
                emoji = existing.emoji
                color = existing.color
                target = existing.targetCount
                days = existing.daysOfWeek
            }
            reminders = if (habitId != null) {
                state.remindersFor(habitId).map { it.hour to it.minute }
            } else {
                emptyList()
            }
            initialized = true
        }
    }

    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    fun addReminder(hour: Int, minute: Int) {
        if (reminders.none { it.first == hour && it.second == minute }) {
            reminders = (reminders + (hour to minute))
                .sortedWith(compareBy({ it.first }, { it.second }))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !NotificationHelper.canNotify(context)
        ) {
            notificationLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    fun openTimePicker() {
        TimePickerDialog(
            context,
            { _, hour, minute -> addReminder(hour, minute) },
            8,
            0,
            DateFormat.is24HourFormat(context),
        ).show()
    }

    val canSave = name.isNotBlank() && days != 0

    fun save() {
        if (!canSave) return
        val now = System.currentTimeMillis()
        val habit = Habit(
            id = existing?.id ?: 0L,
            name = name.trim(),
            emoji = emoji,
            color = color,
            targetCount = target,
            daysOfWeek = days,
            createdAt = existing?.createdAt ?: now,
            archived = existing?.archived ?: false,
            sortOrder = existing?.sortOrder ?: (now / 1000L % 1_000_000L).toInt(),
        )
        onSave(habit, reminders)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (isEditing) "Editar hábito" else "Novo hábito") },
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
                                name.ifBlank { "Seu hábito" },
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                if (days == 127) "Todos os dias"
                                else if (days == 31) "Dias úteis"
                                else if (days == 96) "Fins de semana"
                                else "Dias selecionados",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item {
                FieldCard(title = "Nome") {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { if (it.length <= 40) name = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Ex.: Beber 2L de água") },
                        singleLine = true,
                        isError = name.isBlank(),
                        supportingText = {
                            if (name.isBlank()) Text("Dê um nome ao hábito")
                        },
                    )
                }
            }

            item {
                FieldCard(title = "Ícone") {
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
                FieldCard(title = "Cor") {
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

            item {
                FieldCard(title = "Meta diária") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StepButton(
                            icon = Icons.Rounded.Remove,
                            enabled = target > 1,
                            onClick = { target -= 1 },
                        )
                        Text(
                            "$target ${if (target == 1) "vez" else "vezes"}",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.padding(horizontal = 18.dp),
                        )
                        StepButton(
                            icon = Icons.Rounded.Add,
                            enabled = target < 20,
                            onClick = { target += 1 },
                        )
                    }
                }
            }

            item {
                FieldCard(title = "Dias da semana") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        dayLabels.forEachIndexed { index, label ->
                            val bit = 1 shl index
                            val selected = (days and bit) != 0
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (selected) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.surfaceVariant
                                    )
                                    .clickable {
                                        days = if (selected) days and bit.inv() else days or bit
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = days == 127,
                            onClick = { days = 127 },
                            label = { Text("Todos") },
                        )
                        FilterChip(
                            selected = days == 31,
                            onClick = { days = 31 },
                            label = { Text("Dias úteis") },
                        )
                        FilterChip(
                            selected = days == 96,
                            onClick = { days = 96 },
                            label = { Text("Fim de semana") },
                        )
                    }
                    if (days == 0) {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Escolha pelo menos um dia",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            }

            item {
                FieldCard(title = "Lembretes") {
                    if (reminders.isEmpty()) {
                        Text(
                            "Nenhum lembrete. Adicione horários para não esquecer.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            reminders.forEach { (hour, minute) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 12.dp, end = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.Notifications,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            formatTime(hour, minute),
                                            style = MaterialTheme.typography.bodyLarge,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(onClick = {
                                            reminders = reminders - (hour to minute)
                                        }) {
                                            Icon(
                                                Icons.Rounded.Close,
                                                contentDescription = "Remover lembrete",
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = { openTimePicker() }) {
                        Icon(Icons.Rounded.Add, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Adicionar horário")
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Usa notificações locais. Nenhum dado é enviado para a internet.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            item {
                Button(
                    onClick = { save() },
                    enabled = canSave,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text(if (isEditing) "Salvar alterações" else "Criar hábito")
                }
            }
        }
    }
}

@Composable
private fun FieldCard(title: String, content: @Composable () -> Unit) {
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
private fun StepButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(42.dp)
            .clip(CircleShape)
            .background(
                if (enabled) MaterialTheme.colorScheme.primaryContainer
                else MaterialTheme.colorScheme.surfaceVariant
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
