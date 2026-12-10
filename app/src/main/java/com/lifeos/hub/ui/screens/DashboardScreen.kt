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
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.BarSeries
import com.lifeos.hub.core.design.DeltaPill
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassDivider
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.GradientProgress
import com.lifeos.hub.core.design.LifeOsMark
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.Sparkline
import com.lifeos.hub.core.design.StatusBanner
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.data.model.Percents
import com.lifeos.hub.data.model.ServiceStatus
import com.lifeos.hub.data.model.ShoppingStatus
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.ExpenseCategories
import com.lifeos.hub.domain.TaskGrouping
import com.lifeos.hub.ui.AppNavigator
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.RootTab
import com.lifeos.hub.ui.Screen
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.Chevron
import com.lifeos.hub.ui.components.CountBadge
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.components.RoundCheck
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.sheets.AddExpenseSheet
import com.lifeos.hub.ui.sheets.AddShoppingItemSheet
import com.lifeos.hub.ui.sheets.AddTaskSheet
import com.lifeos.hub.ui.sheets.QuickActionsSheet
import com.lifeos.hub.ui.vm.DashboardState
import com.lifeos.hub.ui.vm.DashboardViewModel

private enum class DashboardSheet { NONE, QUICK, TASK, EXPENSE, ITEM }

@Composable
fun DashboardScreen(
    container: AppContainer,
    navigator: AppNavigator,
    messenger: Messenger,
) {
    val vm: DashboardViewModel = lifeOsViewModel { DashboardViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    var sheet by remember { mutableStateOf(DashboardSheet.NONE) }
    val colors = LocalLifeOsColors.current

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
        item { DashboardTopBar(state, navigator) }

        item {
            Column {
                Text(
                    text = "${state.greeting},",
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.textPrimary,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = state.firstName,
                        style = MaterialTheme.typography.displayMedium.copy(
                            brush = Brush.horizontalGradient(
                                listOf(LocalLifeOsAccent.current.primaryBright, LocalLifeOsAccent.current.primary),
                            ),
                        ),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("👋", fontSize = 28.sp)
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (state.todayTasks.isEmpty()) {
                        "Nothing due today — here is the rest of your hub."
                    } else {
                        "Here's your day at a glance · ${state.dateLabel}"
                    },
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.textSecondary,
                )
            }
        }

        if (state.offline) {
            item {
                StatusBanner(
                    text = "Offline — every change is saved on this device and will sync when you ask",
                    icon = Icons.Rounded.Refresh,
                )
            }
        }

        if (state.pendingApprovals > 0) {
            item {
                StatusBanner(
                    text = "${state.pendingApprovals} cross-app update${if (state.pendingApprovals == 1) "" else "s"} waiting for your approval",
                    icon = Icons.Rounded.NotificationsActive,
                    actionLabel = "Review",
                    onAction = { navigator.open(Screen.Approvals) },
                )
            }
        }

        item { QuickActions(onAddTask = { sheet = DashboardSheet.TASK }, onMore = { sheet = DashboardSheet.QUICK }, onAddExpense = { sheet = DashboardSheet.EXPENSE }, onAddItem = { sheet = DashboardSheet.ITEM }, onWorkout = { navigator.open(Screen.Fitness) }) }

        item { MyDayCard(state, onToggle = vm::toggleTask, onOpen = { navigator.open(Screen.Day) }) }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                FitnessCard(state, modifier = Modifier.weight(1f), onClick = { navigator.open(Screen.Fitness) })
                PortfolioCard(state, modifier = Modifier.weight(1f), onClick = { navigator.open(Screen.Portfolio) })
            }
        }

        item {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ExpensesCard(state, modifier = Modifier.weight(1f), onClick = { navigator.open(Screen.Expenses) })
                ShoppingCard(
                    state = state,
                    modifier = Modifier.weight(1f),
                    onToggle = vm::toggleShopping,
                    onClick = { navigator.open(Screen.Shopping) },
                )
            }
        }

        item {
            SyncCard(
                state = state,
                onSync = vm::syncNow,
                onOpenSync = { navigator.selectTab(RootTab.SYNC) },
            )
        }

        item {
            ServicesCard(
                state = state,
                onClick = { navigator.selectTab(RootTab.SERVICES) },
            )
        }

        item {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Text(
                    "LifeOS · local-first · no account required",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
                Text(
                    "AI assistant is off and optional",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
        }
    }

    when (sheet) {
        DashboardSheet.NONE -> Unit
        DashboardSheet.QUICK -> QuickActionsSheet(
            pendingApprovals = state.pendingApprovals,
            onDismiss = { sheet = DashboardSheet.NONE },
            onAddTask = { sheet = DashboardSheet.TASK },
            onAddExpense = { sheet = DashboardSheet.EXPENSE },
            onAddItem = { sheet = DashboardSheet.ITEM },
            onOpenWorkout = {
                sheet = DashboardSheet.NONE
                navigator.open(Screen.Fitness)
            },
            onOpenPortfolio = {
                sheet = DashboardSheet.NONE
                navigator.open(Screen.Portfolio)
            },
            onSyncNow = {
                sheet = DashboardSheet.NONE
                vm.syncNow()
            },
            onScanServices = {
                sheet = DashboardSheet.NONE
                vm.scanServices()
            },
            onApprove = {
                sheet = DashboardSheet.NONE
                navigator.open(Screen.Approvals)
            },
        )

        DashboardSheet.TASK -> AddTaskSheet(
            onDismiss = { sheet = DashboardSheet.NONE },
            onSave = { title, notes, preset, time, priority, listKey, propose ->
                if (title.isBlank()) {
                    messenger.show("A reminder needs a title")
                    false
                } else {
                    val saved = saveTask(vm, title, notes, preset, time, priority, listKey, propose)
                    if (saved) messenger.show("Reminder saved")
                    saved
                }
            },
        )

        DashboardSheet.EXPENSE -> AddExpenseSheet(
            onDismiss = { sheet = DashboardSheet.NONE },
            onSave = { amount, category, note ->
                val ok = vm.addExpense(amount, category, note)
                messenger.show(if (ok) "Expense added" else "Enter a valid amount")
                ok
            },
        )

        DashboardSheet.ITEM -> AddShoppingItemSheet(
            onDismiss = { sheet = DashboardSheet.NONE },
            onSave = { text, quantity ->
                if (!vm.addShoppingItem(text)) {
                    messenger.show("That item needs a name")
                    false
                } else {
                    messenger.show("Added to your list")
                    true
                }
            },
        )
    }
}

/** The repository write is launched inside the view model; this only validates input. */
private fun saveTask(
    vm: DashboardViewModel,
    title: String,
    notes: String,
    preset: com.lifeos.hub.ui.vm.DuePreset,
    time: java.time.LocalTime?,
    priority: com.lifeos.hub.data.model.TaskPriority,
    listKey: String,
    propose: Boolean,
): Boolean {
    vm.addTaskDetailed(title, notes, preset, time, priority, listKey, propose)
    return true
}

@Composable
private fun DashboardTopBar(state: DashboardState, navigator: AppNavigator) {
    val colors = LocalLifeOsColors.current
    Row(verticalAlignment = Alignment.CenterVertically) {
        LifeOsMark(size = 30.dp)
        Spacer(Modifier.width(9.dp))
        Text(
            "LifeOS",
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
        )
        Spacer(Modifier.weight(1f))
        GlassIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "Settings",
            size = 38.dp,
            onClick = { navigator.open(Screen.Settings) },
        )
        Spacer(Modifier.width(8.dp))
        Box {
            GlassIconButton(
                icon = Icons.Rounded.NotificationsActive,
                contentDescription = "Approvals",
                size = 38.dp,
                onClick = { navigator.open(Screen.Approvals) },
            )
            if (state.pendingApprovals > 0) {
                CountBadge(
                    count = state.pendingApprovals,
                    modifier = Modifier.align(Alignment.TopEnd),
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(LocalLifeOsAccent.current.primary, LocalLifeOsAccent.current.secondary),
                    ),
                )
                .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = state.firstName.take(1).uppercase(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun QuickActions(
    onAddTask: () -> Unit,
    onAddExpense: () -> Unit,
    onAddItem: () -> Unit,
    onWorkout: () -> Unit,
    onMore: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), modifier = Modifier.fillMaxWidth()) {
        QuickActionTile(Icons.Rounded.Add, "Add task", colors.task, onAddTask, Modifier.weight(1f))
        QuickActionTile(Icons.Rounded.Payments, "Add expense", colors.expenses, onAddExpense, Modifier.weight(1f))
        QuickActionTile(Icons.Rounded.AddShoppingCart, "Add item", colors.shopping, onAddItem, Modifier.weight(1f))
        QuickActionTile(Icons.Rounded.FitnessCenter, "Workout", colors.fitness, onWorkout, Modifier.weight(1f))
        QuickActionTile(Icons.Rounded.MoreHoriz, "More", colors.services, onMore, Modifier.weight(1f))
    }
}

@Composable
private fun QuickActionTile(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifeOsColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(
                Brush.verticalGradient(
                    listOf(colors.glassTintStrong, colors.glassTint),
                ),
            )
            .border(1.dp, colors.strokeBottom, RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(21.dp),
        )
        Box(
            modifier = Modifier
                .height(26.dp)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 2,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                fontSize = 9.5.sp,
                lineHeight = 11.sp,
                modifier = Modifier.padding(horizontal = 2.dp),
            )
        }
    }
}

@Composable
private fun MyDayCard(state: DashboardState, onToggle: (Long) -> Unit, onOpen: () -> Unit) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onOpen, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon = Icons.Rounded.WbSunny, tint = colors.task, size = 38.dp)
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("My Day", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Text(
                    "${state.todayTasks.size} due today · ${state.openTaskCount} open · ${state.completedToday} done",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            Chevron()
        }
        if (state.todayTasks.isEmpty()) {
            Text(
                "Nothing scheduled today. Add a reminder and it will show up here.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
            )
        } else {
            state.todayTasks.take(3).forEach { task ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                ) {
                    RoundCheck(
                        checked = task.isDone,
                        onClick = { onToggle(task.id) },
                        tint = colors.task,
                        size = 22.dp,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = task.title,
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (task.isDone) colors.textTertiary else colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    val due = TaskGrouping.dueLabel(task, java.time.Instant.now(), java.time.ZoneId.systemDefault())
                    if (due != null) {
                        Text(due, style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                    }
                }
            }
        }
        GlassDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "Open My Day",
                style = MaterialTheme.typography.labelLarge,
                color = LocalLifeOsAccent.current.primary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "${state.completedToday}/${state.openTaskCount + state.completedToday} done today",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun FitnessCard(state: DashboardState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.FitnessCenter, size = 30.dp, tint = colors.fitness)
            Spacer(Modifier.width(8.dp))
            Text("Fitness", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        }
        Column {
            Text(
                state.workout?.name ?: "Rest day",
                style = MaterialTheme.typography.headlineSmall,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                state.workout?.focus ?: "Recovery and mobility",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        val volumes = state.weekActivity.map { it.volumeKg.toFloat() }
        BarSeries(
            values = if (volumes.isEmpty()) List(7) { 0f } else volumes,
            modifier = Modifier.fillMaxWidth().height(36.dp),
            barColor = colors.fitness,
            highlightedIndex = state.weekActivity.indexOfFirst { it.isToday },
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${state.weeklySessions}/${state.weeklyTarget}",
                style = MaterialTheme.typography.titleMedium,
                color = colors.fitness,
            )
            Spacer(Modifier.width(4.dp))
            Text("this week", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
        }
    }
}

@Composable
private fun PortfolioCard(state: DashboardState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val portfolio = state.portfolio
    GlassCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.ShowChart, size = 30.dp, tint = colors.portfolio)
            Spacer(Modifier.width(8.dp))
            Text("Portfolio", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        }
        Text(
            Money.formatEur(portfolio?.totals?.totalCents ?: 0L),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            val fraction = portfolio?.windowFraction ?: 0.0
            val delta = portfolio?.windowDeltaCents ?: 0L
            DeltaPill(text = Percents.signed(fraction), positive = fraction >= 0)
            Spacer(Modifier.width(6.dp))
            Text(
                Money.formatSigned(delta),
                style = MaterialTheme.typography.labelSmall,
                color = if (fraction >= 0) colors.success else colors.danger,
                maxLines = 1,
            )
            Spacer(Modifier.weight(1f))
            Text("30d", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
        }
        val series = portfolio?.snapshots?.map { it.totalCents.toFloat() }?.takeLast(24).orEmpty()
        if (series.size >= 2) {
            Sparkline(
                values = series,
                modifier = Modifier.fillMaxWidth().height(34.dp),
                colors = listOf(colors.portfolio.copy(alpha = 0.9f), colors.portfolio),
            )
        } else {
            Spacer(Modifier.height(34.dp))
        }
    }
}

@Composable
private fun ExpensesCard(state: DashboardState, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val fraction = if (state.monthBudget > 0L) {
        (state.monthSpent.toDouble() / state.monthBudget.toDouble()).toFloat()
    } else 0f
    val remaining = (state.monthBudget - state.monthSpent).coerceAtLeast(0L)
    GlassCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.Payments, size = 30.dp, tint = colors.expenses)
            Spacer(Modifier.width(8.dp))
            Text("Expenses", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        }
        Text(
            Money.formatEur(state.monthSpent),
            style = MaterialTheme.typography.headlineSmall,
            color = colors.textPrimary,
            maxLines = 1,
        )
        Text(
            "of ${Money.formatEur(state.monthBudget, withDecimals = false)} this month",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textTertiary,
            maxLines = 1,
        )
        GradientProgress(
            progress = fraction,
            colors = listOf(colors.expenses, LocalLifeOsAccent.current.primary),
            height = 7.dp,
        )
        Text(
            "${Money.formatEur(remaining)} left",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textSecondary,
        )
    }
}

@Composable
private fun ShoppingCard(
    state: DashboardState,
    modifier: Modifier = Modifier,
    onToggle: (Long) -> Unit,
    onClick: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    val pending = state.shopping.filter { ShoppingStatus.fromKey(it.status) == ShoppingStatus.TO_BUY }
    GlassCard(modifier = modifier, onClick = onClick, contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.AddShoppingCart, size = 30.dp, tint = colors.shopping)
            Spacer(Modifier.width(8.dp))
            Text("Shopping", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Spacer(Modifier.weight(1f))
            Text(
                "${state.shopping.size}",
                style = MaterialTheme.typography.titleMedium,
                color = colors.shopping,
            )
        }
        if (pending.isEmpty()) {
            Text(
                "All done — clear the list and start again.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
            )
        } else {
            pending.take(3).forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                    RoundCheck(
                        checked = false,
                        onClick = { onToggle(item.id) },
                        tint = colors.shopping,
                        size = 18.dp,
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        item.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
            if (pending.size > 3) {
                Text(
                    "+${pending.size - 3} more to buy",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
        }
        Text(
            "${state.shoppingSummary.open} to buy · ${state.shoppingSummary.resolved} done",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun SyncCard(state: DashboardState, onSync: () -> Unit, onOpenSync: () -> Unit) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon = Icons.Rounded.Refresh, size = 38.dp, tint = LocalLifeOsAccent.current.primary)
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (state.syncing) "Syncing…" else "Manual sync",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    if (state.lastSyncAt != null) {
                        "Last sync ${lastSyncLabel(state.lastSyncAt)}"
                    } else {
                        "Nothing has been synced yet"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            if (state.syncing) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp,
                    color = LocalLifeOsAccent.current.primary,
                )
            } else {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100))
                        .background(LocalLifeOsAccent.current.primary.copy(alpha = 0.18f))
                        .clickable(onClick = onSync)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = LocalLifeOsAccent.current.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        "Sync",
                        style = MaterialTheme.typography.labelLarge,
                        color = LocalLifeOsAccent.current.primary,
                    )
                }
            }
        }
        GlassDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${state.connectedServices} of ${state.serviceTotal} services linked",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
            Spacer(Modifier.weight(1f))
            Text(
                "Open sync centre",
                style = MaterialTheme.typography.labelLarge,
                color = LocalLifeOsAccent.current.primary,
                modifier = Modifier.clickable(onClick = onOpenSync),
            )
        }
    }
}

@Composable
private fun ServicesCard(state: DashboardState, onClick: () -> Unit) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = Modifier.fillMaxWidth(), onClick = onClick, contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = Icons.Rounded.GridView,
                size = 38.dp,
                tint = colors.services,
            )
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Connected services", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    if (state.serviceNames.isEmpty()) {
                        "No services linked yet — open the registry to scan"
                    } else {
                        state.serviceNames.take(6).joinToString(" · ")
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Chevron()
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            state.serviceNames.take(4).forEach { name ->
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100))
                        .background(colors.glassHighlight)
                        .border(1.dp, colors.strokeBottom, RoundedCornerShape(100))
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(name, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
                }
            }
        }
    }
}

private fun lastSyncLabel(millis: Long?): String {
    if (millis == null) return "never"
    val instant = java.time.Instant.ofEpochMilli(millis)
    val zone = java.time.ZoneId.systemDefault()
    val date = com.lifeos.hub.core.util.Dates.localDate(instant, zone)
    val today = com.lifeos.hub.core.util.Dates.localDate(java.time.Instant.now(), zone)
    return com.lifeos.hub.core.util.Dates.relativeDayLabel(date, today) + " · " +
        com.lifeos.hub.core.util.Dates.timeLabel(instant, zone)
}
