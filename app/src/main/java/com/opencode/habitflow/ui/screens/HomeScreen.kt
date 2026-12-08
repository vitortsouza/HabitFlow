package com.opencode.habitflow.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.opencode.habitflow.data.BadHabit
import com.opencode.habitflow.data.BadHabitMath
import com.opencode.habitflow.ui.UiState
import com.opencode.habitflow.ui.components.EmptyCard
import com.opencode.habitflow.ui.components.ProgressRing
import com.opencode.habitflow.ui.components.SectionTitle
import com.opencode.habitflow.util.fullLabel
import kotlinx.coroutines.launch
import androidx.compose.runtime.rememberCoroutineScope
import java.lang.System

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun HomeScreen(
    state: UiState,
    appEmoji: String,
    onToggle: (Long) -> Unit,
    onAddHabit: () -> Unit,
    onOpenHabit: (Long) -> Unit,
    onOpenBadHabit: (Long) -> Unit,
    onAddBadHabit: () -> Unit,
    onMoveHabitUp: ((Long) -> Unit)? = null,
    onMoveHabitDown: ((Long) -> Unit)? = null,
    onMoveHabitToTop: ((Long) -> Unit)? = null,
    onMoveHabitToBottom: ((Long) -> Unit)? = null,
) {
    var selected by rememberSaveable { mutableIntStateOf(0) }
    val pagerState = rememberPagerState(initialPage = selected) { 2 }
    val scope = rememberCoroutineScope()

    LaunchedEffect(pagerState.currentPage) {
        selected = pagerState.currentPage
    }

    Column(modifier = Modifier.fillMaxSize().statusBarsPadding()) {
        Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)) {
            Text(
                state.today.fullLabel(),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(10.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selected == 0,
                    onClick = {
                        selected = 0
                        scope.launch { pagerState.animateScrollToPage(0) }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                ) {
                    Text("Construir", fontWeight = FontWeight.SemiBold)
                }
                SegmentedButton(
                    selected = selected == 1,
                    onClick = {
                        selected = 1
                        scope.launch { pagerState.animateScrollToPage(1) }
                    },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                ) {
                    Text("Largar", fontWeight = FontWeight.SemiBold)
                }
            }
        }
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            when (page) {
                0 -> TodayScreen(
                    state = state,
                    appEmoji = appEmoji,
                    onToggle = onToggle,
                    onAdd = onAddHabit,
                    onOpen = onOpenHabit,
                    onMoveUp = onMoveHabitUp,
                    onMoveDown = onMoveHabitDown,
                    onMoveToTop = onMoveHabitToTop,
                    onMoveToBottom = onMoveHabitToBottom,
                )
                else -> BadHabitsPage(
                    state = state,
                    onOpen = onOpenBadHabit,
                    onAdd = onAddBadHabit,
                )
            }
        }
    }
}

@Composable
private fun BadHabitsPage(
    state: UiState,
    onOpen: (Long) -> Unit,
    onAdd: () -> Unit,
) {
    val actives = state.activeBadHabits()
    val now = System.currentTimeMillis()
    val bestRecord = actives.maxOfOrNull { BadHabitMath.bestDays(it, state.relapsesFor(it.id), now) } ?: 0

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .padding(0.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.Shield,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(34.dp),
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                if (actives.isEmpty()) "Um dia de cada vez"
                                else "${actives.size} ${if (actives.size == 1) "meta em acompanhamento" else "metas em acompanhamento"}",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                            )
                            Text(
                                if (actives.isEmpty()) "Registre o que quer largar e acompanhe seus dias limpos."
                                else "Recorde atual: $bestRecord ${if (bestRecord == 1) "dia" else "dias"}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                            )
                        }
                    }
                }
            }

            if (actives.isEmpty()) {
                item {
                    EmptyCard(
                        emoji = "🛡️",
                        title = "Comece a largar",
                        text = "Escolha um hábito que não te faz bem e acompanhe o tempo sem recair.",
                        buttonText = "Criar primeira meta",
                        onClick = onAdd,
                    )
                }
            } else {
                item { SectionTitle("Em acompanhamento") }
                items(actives, key = { it.id }) { habit ->
                    BadHabitCard(
                        habit = habit,
                        relapses = state.relapsesFor(habit.id),
                        onClick = { onOpen(habit.id) },
                    )
                }
                item {
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "Recaídas fazem parte. O importante é recomeçar.",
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
            text = { Text("Nova meta") },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 20.dp),
        )
    }
}

@Composable
private fun BadHabitCard(
    habit: BadHabit,
    relapses: List<com.opencode.habitflow.data.Relapse>,
    onClick: () -> Unit,
) {
    val now = System.currentTimeMillis()
    val currentDays = BadHabitMath.currentDays(habit, relapses, now)
    val goal = BadHabitMath.goalDays(habit, relapses, now)
    val progress = BadHabitMath.progress(habit, relapses, now)
    val attempts = BadHabitMath.attempts(relapses)
    val best = BadHabitMath.bestDays(habit, relapses, now)
    val accent = Color(habit.color)

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ProgressRing(
                progress = progress,
                modifier = Modifier.size(64.dp),
                strokeWidth = 7.dp,
                color = accent,
                trackColor = accent.copy(alpha = 0.16f),
            ) {
                Text(habit.emoji, fontSize = 24.sp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    habit.name,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    "Meta ${goal} ${if (goal == 1) "dia" else "dias"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    "Tentativa $attempts · Recorde $best ${if (best == 1) "dia" else "dias"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    currentDays.toString(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = accent,
                )
                Text(
                    if (currentDays == 1) "dia" else "dias",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
