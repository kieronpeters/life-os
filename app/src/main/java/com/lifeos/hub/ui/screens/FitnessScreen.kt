package com.lifeos.hub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.BarSeries
import com.lifeos.hub.core.design.EmptyGlassState
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.FitnessMath
import com.lifeos.hub.domain.PlannedExercise
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.sheets.LogSetSheet
import com.lifeos.hub.ui.vm.FitnessState
import com.lifeos.hub.ui.vm.FitnessViewModel

@Composable
fun FitnessScreen(
    container: AppContainer,
    messenger: Messenger,
    onBack: () -> Unit,
) {
    val vm: FitnessViewModel = lifeOsViewModel { FitnessViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current
    var loggingExercise by remember { mutableStateOf<PlannedExercise?>(null) }

    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(state.lastMessage) {
        state.lastMessage?.let {
            messenger.show(it)
            vm.clearMessage()
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = BottomNavSpace),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            ScreenHeader(
                title = "Fitness",
                subtitle = "Form Fitness · ${state.weekLabel}",
                onBack = onBack,
            )
        }

        item { WorkoutHero(state, onStart = { vm.startWorkout() }, onFinish = { vm.finishWorkout() }) }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("This week", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                        Text(
                            "${state.weekSessions} of ${state.weeklyTarget} sessions · ${FitnessMath.volumeLabel(state.weekVolumeKg)} lifted",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.fitness.copy(alpha = 0.16f))
                            .border(1.dp, colors.fitness.copy(alpha = 0.32f), CircleShape)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    ) {
                        Text(
                            "${(FitnessMath.weeklyFraction(state.weekSessions, state.weeklyTarget) * 100).toInt()}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.fitness,
                        )
                    }
                }
                val values = state.weekActivity.map { it.volumeKg.toFloat() }
                BarSeries(
                    values = if (values.isEmpty()) List(7) { 0f } else values,
                    modifier = Modifier.fillMaxWidth().height(70.dp),
                    barColor = colors.fitness,
                    highlightedIndex = state.weekActivity.indexOfFirst { it.isToday },
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    state.weekActivity.forEach { day ->
                        Text(
                            text = day.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (day.isToday) colors.fitness else colors.textTertiary,
                        )
                    }
                }
                Text(
                    "Grey bars are planned days with no session yet. Volume comes from logged sets.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary,
                )
            }
        }

        item { SectionHeader("Today's plan", actionLabel = state.todayWorkout?.let { "${it.exerciseCount} exercises" }) }

        if (state.todayWorkout == null) {
            item {
                EmptyGlassState(
                    title = "Rest day",
                    message = "No programme day for today. Recovery is part of the plan.",
                    icon = Icons.Rounded.FitnessCenter,
                )
            }
        } else {
            val workout = state.todayWorkout!!
            if (workout.planned.isEmpty()) {
                item {
                    EmptyGlassState(
                        title = "No exercises",
                        message = "This programme day has no exercises yet.",
                        icon = Icons.Rounded.FitnessCenter,
                    )
                }
            } else {
                items(workout.planned.size, key = { workout.planned[it].exerciseId }) { index ->
                    val exercise = workout.planned[index]
                    ExerciseRow(
                        exercise = exercise,
                        loggedSets = state.loggedSets[exercise.exerciseId] ?: 0,
                        active = state.activeSessionId != null,
                        onLog = {
                            if (state.activeSessionId == null) {
                                vm.startWorkout()
                                messenger.show("Workout started — log your first set")
                            }
                            loggingExercise = exercise
                        },
                    )
                }
            }
        }

        item { SectionHeader("Recent sessions") }
        if (state.recentSessions.isEmpty()) {
            item {
                Text(
                    "No sessions yet. Start today's workout to build your history.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary,
                )
            }
        } else {
            items(state.recentSessions.size, key = { state.recentSessions[it].id }) { index ->
                val session = state.recentSessions[index]
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.CheckCircle, size = 34.dp, tint = colors.fitness)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(session.title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                            Text(
                                buildString {
                                    append(
                                        Dates.relativeDayLabel(
                                            Dates.localDate(
                                                java.time.Instant.ofEpochMilli(session.startedAt),
                                                container.clock.zone,
                                            ),
                                            Dates.localDate(container.clock.instant(), container.clock.zone),
                                        ),
                                    )
                                    if (session.finishedAt == null) append(" · in progress")
                                    else append(
                                        " · ${session.totalSets} " +
                                            (if (session.totalSets == 1) "set" else "sets"),
                                    )
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                FitnessMath.volumeLabel(session.volumeKg),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.fitness,
                            )
                            Text("volume", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                        }
                    }
                }
            }
        }
    }

    loggingExercise?.let { exercise ->
        val (defaultWeight, defaultReps) = vm.defaultPrescription(exercise.exerciseId)
        LogSetSheet(
            exerciseName = exercise.name,
            defaultWeight = defaultWeight,
            defaultReps = defaultReps,
            onDismiss = { loggingExercise = null },
            onSave = { weight, reps ->
                val ok = vm.logSet(exercise.exerciseId, exercise.name, weight, reps)
                if (!ok) messenger.show("Enter a valid number of reps")
                ok
            },
        )
    }
}

@Composable
private fun WorkoutHero(state: FitnessState, onStart: () -> Unit, onFinish: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    val workout = state.todayWorkout
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.primary.copy(alpha = 0.55f),
                        colors.fitness.copy(alpha = 0.32f),
                        colors.backdrop.last(),
                    ),
                ),
            )
            .border(1.dp, Brush.linearGradient(listOf(colors.strokeTop, colors.strokeBottom)), RoundedCornerShape(28.dp))
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100))
                        .background(androidx.compose.ui.graphics.Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    Text(
                        if (state.activeSessionId != null) "In progress" else "Today",
                        style = MaterialTheme.typography.labelSmall,
                        color = androidx.compose.ui.graphics.Color.White,
                    )
                }
                Spacer(Modifier.weight(1f))
                Icon(
                    Icons.Rounded.Timer,
                    contentDescription = null,
                    tint = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.75f),
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    Dates.timeLabel(containerNow(), java.time.ZoneId.systemDefault()),
                    style = MaterialTheme.typography.labelLarge,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
                )
            }
            Text(
                workout?.name ?: "Rest day",
                style = MaterialTheme.typography.displayMedium,
                color = androidx.compose.ui.graphics.Color.White,
            )
            Text(
                workout?.focus ?: "Recovery and mobility — no session scheduled",
                style = MaterialTheme.typography.bodyLarge,
                color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.85f),
            )
            if (workout != null) {
                Text(
                    "${workout.exerciseCount} exercises · ${workout.setCount} sets planned",
                    style = MaterialTheme.typography.bodyMedium,
                    color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.75f),
                )
            }
            Spacer(Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (state.activeSessionId == null) {
                    GradientButton(
                        text = "Start workout",
                        icon = Icons.Rounded.PlayArrow,
                        onClick = onStart,
                    )
                } else {
                    GradientButton(
                        text = when (state.activeSetCount) {
                            0 -> "Finish workout"
                            1 -> "Finish · 1 set"
                            else -> "Finish · ${state.activeSetCount} sets"
                        },
                        icon = Icons.Rounded.CheckCircle,
                        onClick = onFinish,
                    )
                    Column(modifier = Modifier.padding(top = 6.dp)) {
                        Text(
                            FitnessMath.volumeLabel(state.activeVolumeKg),
                            style = MaterialTheme.typography.titleMedium,
                            color = androidx.compose.ui.graphics.Color.White,
                        )
                        Text(
                            "logged today",
                            style = MaterialTheme.typography.labelSmall,
                            color = androidx.compose.ui.graphics.Color.White.copy(alpha = 0.75f),
                        )
                    }
                }
            }
        }
    }
}

private fun containerNow(): java.time.Instant = java.time.Instant.now()

@Composable
private fun ExerciseRow(
    exercise: PlannedExercise,
    loggedSets: Int,
    active: Boolean,
    onLog: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.fitness.copy(alpha = 0.14f))
                    .border(1.dp, colors.fitness.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${loggedSets}/${exercise.sets}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.fitness,
                )
            }
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    exercise.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${exercise.prescription} · ${exercise.primaryMuscle.replace('_', ' ')}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                if (exercise.cues.isNotBlank()) {
                    Text(
                        exercise.cues.split('·').firstOrNull()?.trim().orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(colors.fitness.copy(alpha = if (active) 0.20f else 0.10f))
                    .border(1.dp, colors.fitness.copy(alpha = 0.3f), CircleShape)
                    .clickable(onClick = onLog),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.Add,
                    contentDescription = "Log a set of ${exercise.name}",
                    tint = colors.fitness,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
