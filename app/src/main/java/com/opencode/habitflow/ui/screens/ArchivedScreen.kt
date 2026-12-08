package com.opencode.habitflow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opencode.habitflow.ui.UiState
import com.opencode.habitflow.ui.components.SectionTitle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ArchivedScreen(
    state: UiState,
    onBack: () -> Unit,
    onRestoreHabit: (Long) -> Unit,
    onDeleteHabit: (Long) -> Unit,
    onRestoreBadHabit: (Long) -> Unit,
    onDeleteBadHabit: (Long) -> Unit,
) {
    var habitToDelete by remember { mutableStateOf<Long?>(null) }
    var badToDelete by remember { mutableStateOf<Long?>(null) }
    val habits = state.archivedHabits
    val badHabits = state.archivedBadHabits()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text("Arquivados") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Rounded.ArrowBack, contentDescription = "Voltar")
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
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (habits.isEmpty() && badHabits.isEmpty()) {
                item {
                    Text(
                        "Nenhum item arquivado. Ao arquivar um hábito, ele sai da tela Hoje e aparece aqui.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                }
            }
            if (habits.isNotEmpty()) {
                item { SectionTitle("Hábitos") }
                items(habits, key = { "h-${it.id}" }) { habit ->
                    ArchivedRow(
                        emoji = habit.emoji,
                        name = habit.name,
                        accent = Color(habit.color),
                        onRestore = { onRestoreHabit(habit.id) },
                        onDelete = { habitToDelete = habit.id },
                    )
                }
            }
            if (badHabits.isNotEmpty()) {
                item {
                    if (habits.isNotEmpty()) Spacer(Modifier.size(8.dp))
                    SectionTitle("Metas para largar")
                }
                items(badHabits, key = { "b-${it.id}" }) { habit ->
                    ArchivedRow(
                        emoji = habit.emoji,
                        name = habit.name,
                        accent = Color(habit.color),
                        onRestore = { onRestoreBadHabit(habit.id) },
                        onDelete = { badToDelete = habit.id },
                    )
                }
            }
        }
    }

    habitToDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { habitToDelete = null },
            title = { Text("Excluir hábito?") },
            text = { Text("O histórico deste hábito será removido permanentemente.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteHabit(id)
                    habitToDelete = null
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { habitToDelete = null }) { Text("Cancelar") }
            },
        )
    }

    badToDelete?.let { id ->
        AlertDialog(
            onDismissRequest = { badToDelete = null },
            title = { Text("Excluir meta?") },
            text = { Text("O histórico de recaídas será removido permanentemente.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteBadHabit(id)
                    badToDelete = null
                }) { Text("Excluir") }
            },
            dismissButton = {
                TextButton(onClick = { badToDelete = null }) { Text("Cancelar") }
            },
        )
    }
}

@Composable
private fun ArchivedRow(
    emoji: String,
    name: String,
    accent: Color,
    onRestore: () -> Unit,
    onDelete: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(emoji, fontSize = 20.sp)
            }
            Spacer(Modifier.width(12.dp))
            Text(
                name,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onRestore) {
                Icon(
                    Icons.Rounded.Unarchive,
                    contentDescription = "Restaurar",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            IconButton(onClick = onDelete) {
                Icon(
                    Icons.Rounded.DeleteOutline,
                    contentDescription = "Excluir",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
