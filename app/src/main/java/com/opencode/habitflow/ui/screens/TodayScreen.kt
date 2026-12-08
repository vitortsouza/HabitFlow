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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opencode.habitflow.data.HabitMath
import com.opencode.habitflow.ui.UiState
import com.opencode.habitflow.ui.components.EmptyCard
import com.opencode.habitflow.ui.components.HabitCard
import com.opencode.habitflow.ui.components.ProgressRing
import com.opencode.habitflow.ui.components.SectionTitle
import com.opencode.habitflow.util.greetingForHour
import java.time.LocalTime

@Composable
fun TodayScreen(
    state: UiState,
    appEmoji: String,
    onToggle: (Long) -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
    onMoveUp: ((Long) -> Unit)? = null,
    onMoveDown: ((Long) -> Unit)? = null,
    onMoveToTop: ((Long) -> Unit)? = null,
    onMoveToBottom: ((Long) -> Unit)? = null,
) {
    val todayHabits = state.todayHabits()
    val done = todayHabits.count { HabitMath.isCompleted(it, state.checkIn(it.id)) }
    val total = todayHabits.size
    val progress = if (total == 0) 0f else done.toFloat() / total.toFloat()
    val byHabitDate = remember(state.checkIns) {
        state.checkIns.groupBy { it.habitId }.mapValues { (_, values) ->
            values.associateBy { it.date }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            greetingForHour(LocalTime.now().hour),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(appEmoji, fontSize = 22.sp)
                    }
                }
            }

            item {
                SummaryCard(done = done, total = total, progress = progress)
            }

            if (total == 0) {
                item {
                    EmptyCard(
                        emoji = "🌱",
                        title = "Comece hoje",
                        text = "Crie um hábito simples e acompanhe sua evolução dia após dia.",
                        buttonText = "Criar primeiro hábito",
                        onClick = onAdd,
                    )
                }
            } else {
                item {
                    SectionTitle("Seus hábitos de hoje")
                }
                items(todayHabits, key = { it.id }) { habit ->
                    val byDate = byHabitDate[habit.id].orEmpty()
                    HabitCard(
                        habit = habit,
                        checkIn = state.checkIn(habit.id),
                        streak = HabitMath.currentStreak(habit, byDate, state.today),
                        onClick = { onOpen(habit.id) },
                        onToggle = { onToggle(habit.id) },
                        onMoveUp = onMoveUp?.let { cb -> { cb(habit.id) } },
                        onMoveDown = onMoveDown?.let { cb -> { cb(habit.id) } },
                        onMoveToTop = onMoveToTop?.let { cb -> { cb(habit.id) } },
                        onMoveToBottom = onMoveToBottom?.let { cb -> { cb(habit.id) } },
                    )
                }
                item {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        if (done == total) "Excelente! Um dia de cada vez. 🌿"
                        else "Pequenos passos constroem grandes mudanças.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(4.dp),
                    )
                }
            }
        }

        ExtendedFloatingActionButton(
            onClick = onAdd,
            icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
            text = { Text("Novo hábito") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp),
        )
    }
}

@Composable
private fun SummaryCard(done: Int, total: Int, progress: Float) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    val message = when {
        total == 0 -> "Vamos criar seu primeiro hábito"
        done == total -> "Tudo feito por hoje!"
        done == 0 -> "Vamos começar?"
        else -> "${total - done} ${if (total - done == 1) "hábito restante" else "hábitos restantes"}"
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(primary, primary.copy(alpha = 0.72f)),
                )
            )
            .padding(horizontal = 18.dp, vertical = 18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            ProgressRing(
                progress = progress,
                modifier = Modifier.size(92.dp),
                strokeWidth = 10.dp,
                color = onPrimary,
                trackColor = onPrimary.copy(alpha = 0.25f),
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        "$done/$total",
                        style = MaterialTheme.typography.titleLarge,
                        color = onPrimary,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        "hoje",
                        style = MaterialTheme.typography.labelSmall,
                        color = onPrimary.copy(alpha = 0.8f),
                    )
                }
            }
            Spacer(Modifier.width(18.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (total > 0 && done == total) "Dia completo" else "Seu progresso",
                    style = MaterialTheme.typography.labelLarge,
                    color = onPrimary.copy(alpha = 0.85f),
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    message,
                    style = MaterialTheme.typography.titleLarge,
                    color = onPrimary,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(5.dp))
                Text(
                    if (total == 0) "Comece com algo pequeno." else "Continue assim, um passo por vez.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = onPrimary.copy(alpha = 0.8f),
                )
            }
        }
    }
}
