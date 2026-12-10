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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Send
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.EmptyGlassState
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.data.local.TaskEntity
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.DayFilter
import com.lifeos.hub.domain.SectionKind
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.Chevron
import com.lifeos.hub.ui.components.PillTabs
import com.lifeos.hub.ui.components.RoundCheck
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.sheets.AddTaskSheet
import com.lifeos.hub.ui.vm.DayState
import com.lifeos.hub.ui.vm.DayViewModel

@Composable
fun MyDayScreen(
    container: AppContainer,
    messenger: Messenger,
    onOpenSettings: () -> Unit,
) {    val vm: DayViewModel = lifeOsViewModel { DayViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current
    var showSheet by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(state.filter) { vm.refresh() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = com.lifeos.hub.ui.components.BottomNavSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "My Day",
                subtitle = state.dateLabel,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "New reminder",
                        size = 42.dp,
                        onClick = { showSheet = true },
                    )
                },
            )
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DayStat("Open", state.openCount.toString(), colors.task, Modifier.weight(1f))
                DayStat("Today", state.todayCount.toString(), colors.fitness, Modifier.weight(1f))
                DayStat("Done today", state.completedToday.toString(), colors.success, Modifier.weight(1f))
            }
        }

        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                PillTabs(
                    options = DayFilter.entries,
                    selected = state.filter,
                    onSelect = vm::setFilter,
                    label = { it.label },
                )
                Spacer(Modifier.weight(1f))
            }
        }

        if (state.sections.isEmpty()) {
            item {
                EmptyGlassState(
                    title = "A clear day",
                    message = "Nothing matches this filter. Add a reminder or switch back to All.",
                    icon = Icons.Rounded.Add,
                    actionLabel = "New reminder",
                    onAction = { showSheet = true },
                )
            }
        }

        state.sections.forEach { section ->
            item(key = "header-${section.kind}-${section.date}") {
                SectionHeader(
                    title = section.title,
                    actionLabel = if (section.kind == SectionKind.COMPLETED) null else "${section.tasks.size}",
                )
            }
            items(section.tasks, key = { task -> "task-${task.id}" }) { task ->
                TaskRow(
                    task = task,
                    onToggle = { vm.toggle(task.id) },
                    onDelete = {
                        vm.delete(task.id)
                        messenger.show("Reminder deleted")
                    },
                    onPropose = {
                        vm.propose(task)
                        messenger.show("Sent to approvals")
                    },
                    onCalendar = if (task.dueAt != null && !task.isDone) {
                        {
                            vm.proposeCalendarEvent(task)
                            messenger.show("Calendar handoff sent to approvals")
                        }
                    } else {
                        null
                    },
                )
            }
        }

        item {
            GradientButton(
                text = "New reminder",
                icon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
                onClick = { showSheet = true },
            )
        }

        item {
            Text(
                "Reminders stay on this device. Handing one to Todo Planner always asks first.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 6.dp),
            )
        }
    }

    if (showSheet) {
        AddTaskSheet(
            onDismiss = { showSheet = false },
            onSave = { title, notes, preset, time, priority, listKey, propose ->
                if (title.isBlank()) {
                    messenger.show("A reminder needs a title")
                    false
                } else {
                    vm.addTask(title, notes, preset, time, priority, listKey, propose)
                    messenger.show("Reminder saved")
                    true
                }
            },
        )
    }
}

@Composable
private fun DayStat(label: String, value: String, tint: Color, modifier: Modifier = Modifier) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = modifier, contentPadding = PaddingValues(12.dp)) {
        Text(
            value,
            style = MaterialTheme.typography.headlineSmall,
            color = tint,
        )
        Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary, maxLines = 1)
    }
}

@Composable
private fun TaskRow(
    task: TaskEntity,
    onToggle: () -> Unit,
    onDelete: () -> Unit,
    onPropose: () -> Unit,
    onCalendar: (() -> Unit)?,
) {
    val colors = LocalLifeOsColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val priorityColor = when (task.priority) {
        "high" -> colors.danger
        "low" -> colors.textTertiary
        else -> colors.task
    }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundCheck(
                checked = task.isDone,
                onClick = onToggle,
                tint = priorityColor,
                size = 24.dp,
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = task.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (task.isDone) colors.textTertiary else colors.textPrimary,
                    textDecoration = if (task.isDone) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    val due = com.lifeos.hub.domain.TaskGrouping.dueLabel(
                        task,
                        java.time.Instant.now(),
                        java.time.ZoneId.systemDefault(),
                    )
                    if (due != null) {
                        Text(
                            due,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (task.dueAt != null &&
                                task.dueAt!! < System.currentTimeMillis() && !task.isDone
                            ) {
                                colors.danger
                            } else {
                                colors.textTertiary
                            },
                        )
                        Spacer(Modifier.width(8.dp))
                    }
                    if (task.sourceServiceId != null) {
                        Text(
                            "· ${task.sourceServiceId?.replaceFirstChar { it.uppercase() }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                        )
                    }
                }
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Reminder actions",
                        tint = colors.textTertiary,
                        modifier = Modifier.size(18.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    if (task.dueAt != null && !task.isDone) {
                        DropdownMenuItem(
                            text = { Text("Add to Google Calendar") },
                            leadingIcon = { Icon(Icons.Rounded.CalendarMonth, contentDescription = null) },
                            onClick = {
                                menuOpen = false
                                onCalendar?.invoke()
                            },
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Send to Todo Planner") },
                        leadingIcon = { Icon(Icons.Rounded.Send, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onPropose()
                        },
                    )
                    DropdownMenuItem(
                        text = { Text("Delete") },
                        leadingIcon = { Icon(Icons.Rounded.DeleteOutline, contentDescription = null) },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }
        if (task.notes.isNotBlank()) {
            Text(
                task.notes,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(start = 36.dp),
            )
        }
    }
}

@Suppress("unused")
private fun DayState.counts(): String = "$openCount open · $todayCount today"
