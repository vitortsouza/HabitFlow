package com.opencode.habitflow.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opencode.habitflow.data.BadHabitMath
import com.opencode.habitflow.data.CheckIn
import com.opencode.habitflow.data.Habit
import com.opencode.habitflow.data.HabitMath
import com.opencode.habitflow.ui.UiState
import com.opencode.habitflow.ui.components.EmptyCard
import com.opencode.habitflow.ui.components.Heatmap
import com.opencode.habitflow.ui.components.HeatmapLegend
import com.opencode.habitflow.ui.components.SectionTitle
import com.opencode.habitflow.ui.components.StatTile
import com.opencode.habitflow.ui.components.WeeklyBars
import com.opencode.habitflow.util.initials
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private data class HabitStat(
    val habit: Habit,
    val streak: Int,
    val best: Int,
    val rate30: Float,
    val total: Int,
)

@Composable
fun ProgressScreen(
    state: UiState,
    onHabitClick: (Long) -> Unit,
    onBadHabitClick: (Long) -> Unit,
    onAddHabit: () -> Unit,
) {
    val ciMap = remember(state.checkIns) {
        state.checkIns.associateBy { it.habitId to it.date }
    }
    val stats = remember(state.habits, state.checkIns, state.today) {
        state.habits.map { habit ->
            val byDate = state.checkIns.filter { it.habitId == habit.id }.associateBy { it.date }
            HabitStat(
                habit = habit,
                streak = HabitMath.currentStreak(habit, byDate, state.today),
                best = HabitMath.bestStreak(habit, byDate, state.today),
                rate30 = HabitMath.completionRate(habit, byDate, 30, state.today),
                total = HabitMath.totalCompletions(habit, state.checkIns),
            )
        }
    }

    val todayHabits = state.todayHabits()
    val doneToday = todayHabits.count { HabitMath.isCompleted(it, ciMap[it.id to state.today.toString()]) }
    val totalToday = todayHabits.size
    val todayPercent = if (totalToday == 0) 0 else (doneToday * 100 / totalToday)
    val bestCurrent = stats.maxOfOrNull { it.streak } ?: 0
    val totalCompletions = stats.sumOf { it.total }

    val dailyRatios = remember(state.habits, state.checkIns, state.today) {
        (6 downTo 0).map { back ->
            val date = state.today.minusDays(back.toLong())
            val scheduled = state.habits.filter { HabitMath.isScheduled(it, date) }
            if (scheduled.isEmpty()) 0f
            else {
                val done = scheduled.count {
                    HabitMath.isCompleted(it, state.checkIns.firstOrNull { c ->
                        c.habitId == it.id && c.date == date.toString()
                    })
                }
                done.toFloat() / scheduled.size.toFloat()
            }
        }
    }
    val labels = (6 downTo 0).map { back -> state.today.minusDays(back.toLong()).initials() }

    val now = System.currentTimeMillis()
    val badHabits = state.activeBadHabits()
    val badHabitIds = badHabits.map { it.id }.toSet()
    val badRelapses = state.relapses.filter { it.badHabitId in badHabitIds }
    val badUrges = state.urges.filter { it.badHabitId in badHabitIds }
    val bestBadStreak = badHabits.maxOfOrNull {
        BadHabitMath.bestDays(it, state.relapsesFor(it.id), now)
    } ?: 0
    val pattern = remember(badRelapses) {
        if (badRelapses.isEmpty()) null else {
            val zone = ZoneId.systemDefault()
            val byDay = badRelapses.groupBy {
                Instant.ofEpochMilli(it.occurredAt).atZone(zone).dayOfWeek
            }
            val topDay = byDay.maxByOrNull { it.value.size }?.key
            val dayLabel = topDay?.getDisplayName(TextStyle.FULL, Locale("pt", "BR"))
                ?.replaceFirstChar { it.uppercase() }
            val byPeriod = badRelapses.groupBy {
                when (Instant.ofEpochMilli(it.occurredAt).atZone(zone).hour) {
                    in 0..5 -> "madrugada"
                    in 6..11 -> "manhã"
                    in 12..17 -> "tarde"
                    else -> "noite"
                }
            }
            val topPeriod = byPeriod.maxByOrNull { it.value.size }?.key
            if (dayLabel != null && topPeriod != null) "$dayLabel pela $topPeriod" else null
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize().statusBarsPadding(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Column {
                Text("Progresso", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(2.dp))
                Text(
                    "Sua evolução, sem cobranças.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Hoje", "$todayPercent%", Modifier.weight(1f))
                StatTile("Sequência", "$bestCurrent", Modifier.weight(1f), MaterialTheme.colorScheme.secondary)
                StatTile("Conclusões", "$totalCompletions", Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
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
                        Text(
                            "Constância",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f),
                        )
                        Text(
                            "15 semanas",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Heatmap(weeks = 15, levelFor = { date ->
                        val scheduled = state.habits.filter { HabitMath.isScheduled(it, date) }
                        if (scheduled.isEmpty()) {
                            0
                        } else {
                            val done = scheduled.count {
                                HabitMath.isCompleted(it, ciMap[it.id to date.toString()])
                            }
                            if (done == 0) 0 else {
                                val ratio = done.toFloat() / scheduled.size.toFloat()
                                (ratio * 4f).toInt().coerceIn(1, 4)
                            }
                        }
                    })
                    Spacer(Modifier.height(12.dp))
                    HeatmapLegend()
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
                    Text("Últimos 7 dias", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(14.dp))
                    WeeklyBars(values = dailyRatios, labels = labels)
                }
            }
        }

        if (badHabits.isNotEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                "Metas para largar",
                                style = MaterialTheme.typography.titleMedium,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "${badHabits.size} ${if (badHabits.size == 1) "ativa" else "ativas"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatTile("Melhor seq.", "$bestBadStreak", Modifier.weight(1f), MaterialTheme.colorScheme.secondary)
                            StatTile("Recaídas", "${badRelapses.size}", Modifier.weight(1f))
                            StatTile("Vontades", "${badUrges.size}", Modifier.weight(1f), MaterialTheme.colorScheme.tertiary)
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            if (pattern != null) "Mais recaídas: $pattern."
                            else "Nenhuma recaída registrada. Continue assim!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        if (stats.isEmpty() && badHabits.isEmpty()) {
            item {
                EmptyCard(
                    emoji = "📊",
                    title = "Sem dados ainda",
                    text = "Crie um hábito e comece a registrar para ver seu progresso aqui.",
                    buttonText = "Criar hábito",
                    onClick = onAddHabit,
                )
            }
        } else {
            if (stats.isNotEmpty()) {
                item { SectionTitle("Por hábito") }
                items(stats, key = { it.habit.id }) { stat ->
                    HabitStatRow(stat = stat, onClick = { onHabitClick(stat.habit.id) })
                }
            }
            if (badHabits.isNotEmpty()) {
                item { SectionTitle("Acompanhamento das metas") }
                items(badHabits, key = { "bad-${it.id}" }) { habit ->
                    BadHabitStatRow(
                        habit = habit,
                        state = state,
                        onClick = { onBadHabitClick(habit.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun BadHabitStatRow(
    habit: com.opencode.habitflow.data.BadHabit,
    state: UiState,
    onClick: () -> Unit,
) {
    val now = System.currentTimeMillis()
    val relapses = state.relapsesFor(habit.id)
    val current = BadHabitMath.currentDays(habit, relapses, now)
    val goal = BadHabitMath.goalDays(habit, relapses, now)
    val best = BadHabitMath.bestDays(habit, relapses, now)
    val progress = BadHabitMath.progress(habit, relapses, now)
    val percent = (progress * 100).toInt()
    val accent = androidx.compose.ui.graphics.Color(habit.color)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(habit.emoji, fontSize = 21.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        habit.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "$percent%",
                        style = MaterialTheme.typography.labelLarge,
                        color = accent,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = accent,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Atual $current · Meta $goal · Recorde $best ${if (best == 1) "dia" else "dias"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun HabitStatRow(stat: HabitStat, onClick: () -> Unit) {
    val percent = (stat.rate30 * 100).toInt()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(androidx.compose.ui.graphics.Color(stat.habit.color).copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Text(stat.habit.emoji, fontSize = 21.sp)
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stat.habit.name,
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "$percent%",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                LinearProgressIndicator(
                    progress = { stat.rate30.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "🔥 ${stat.streak} atual · ${stat.total} ${if (stat.total == 1) "conclusão" else "conclusões"} · 30 dias",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
