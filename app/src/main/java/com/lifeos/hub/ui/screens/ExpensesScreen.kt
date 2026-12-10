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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Tune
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.EmptyGlassState
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.GradientProgress
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.ExpenseEntity
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.data.model.TransactionKind
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.ExpenseCategories
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.sheets.AddExpenseSheet
import com.lifeos.hub.ui.sheets.BudgetSheet
import com.lifeos.hub.ui.vm.ExpensesState
import com.lifeos.hub.ui.vm.ExpensesViewModel
import java.time.Instant
import java.time.LocalDate

@Composable
fun ExpensesScreen(
    container: AppContainer,
    messenger: Messenger,
    onBack: () -> Unit,
) {
    val vm: ExpensesViewModel = lifeOsViewModel { ExpensesViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current
    var showAdd by remember { mutableStateOf(false) }
    var showBudget by remember { mutableStateOf(false) }
    val zone = container.clock.zone
    val groupedTransactions = remember(state.transactions) { groupByDay(state.transactions, zone) }

    LaunchedEffect(Unit) { vm.refresh() }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = BottomNavSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Expenses",
                subtitle = state.monthLabel,
                onBack = onBack,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Tune,
                        contentDescription = "Budget",
                        size = 40.dp,
                        onClick = { showBudget = true },
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add expense",
                        size = 40.dp,
                        onClick = { showAdd = true },
                    )
                },
            )
        }

        item { SpendHero(state, onClickBudget = { showBudget = true }) }

        item { SectionHeader("By category", actionLabel = state.monthLabel) }

        if (state.categoryTotals.isEmpty()) {
            item {
                EmptyGlassState(
                    title = "No spending yet",
                    message = "Add the first expense of the month and the breakdown will appear here.",
                    icon = Icons.Rounded.Payments,
                    actionLabel = "Add expense",
                    onAction = { showAdd = true },
                )
            }
        } else {
            items(state.categoryTotals.size, key = { state.categoryTotals[it].categoryKey }) { index ->
                val total = state.categoryTotals[index]
                val budget = state.budgets.firstOrNull { it.categoryKey == total.categoryKey }?.limitCents ?: 0L
                CategoryRow(
                    label = ExpenseCategories.label(total.categoryKey),
                    totalCents = total.totalCents,
                    limitCents = budget,
                    fractionOfMonth = if (state.spentCents > 0) {
                        total.totalCents.toFloat() / state.spentCents
                    } else 0f,
                )
            }
        }

        item { SectionHeader("Transactions", actionLabel = "${state.transactions.size}") }

        if (state.transactions.isEmpty()) {
            item {
                Text(
                    "Nothing logged this month.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary,
                )
            }
        } else {
            groupedTransactions.forEach { (day, transactions) ->
                item(key = "day-$day") {
                    Text(
                        text = Dates.relativeDayLabel(day, LocalDate.now(zone)),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
                items(transactions, key = { it.id }) { transaction ->
                    TransactionRow(
                        transaction = transaction,
                        onDelete = {
                            vm.delete(transaction.id)
                            messenger.show("Transaction deleted")
                        },
                    )
                }
            }
        }

        item {
            GradientButton(
                text = "Add expense",
                icon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
                onClick = { showAdd = true },
            )
        }

        item {
            Text(
                "Amounts are stored as minor units, so no floating-point rounding can drift.\n" +
                    "Import a CSV from Personal Expenses in Settings → Import.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }

    if (showAdd) {
        AddExpenseSheet(
            onDismiss = { showAdd = false },
            onSave = { amount, category, note ->
                val ok = vm.addExpense(amount, category, note)
                messenger.show(if (ok) "Expense added" else "Enter a valid amount")
                ok
            },
        )
    }

    if (showBudget) {
        BudgetSheet(
            currentCents = state.budgetCents,
            onDismiss = { showBudget = false },
            onSave = { amount ->
                val ok = vm.setMonthlyBudget(amount)
                messenger.show(if (ok) "Budget updated" else "Enter a valid amount")
                ok
            },
        )
    }
}

@Composable
private fun SpendHero(state: ExpensesState, onClickBudget: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    val health = state.health
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Spent this month", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Text(
                    Money.formatEur(state.spentCents),
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.textPrimary,
                )
            }
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(16.dp))
                    .background(accent.primary.copy(alpha = 0.14f))
                    .border(1.dp, accent.primary.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                    .clickable(onClick = onClickBudget)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        if (state.budgetCents > 0) Money.formatEur(state.budgetCents, withDecimals = false) else "Set",
                        style = MaterialTheme.typography.titleMedium,
                        color = accent.primary,
                    )
                    Text("budget", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "of ${if (state.budgetCents > 0) Money.formatEur(state.budgetCents) else "no budget set"}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${(health.fraction * 100).toInt()}% used",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (health.isOver) colors.danger else if (health.isNearLimit) colors.warning else colors.success,
                )
            }
            GradientProgress(
                progress = health.fraction,
                colors = if (health.isOver) {
                    listOf(colors.danger, colors.expenses)
                } else {
                    listOf(colors.expenses, accent.primary)
                },
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    if (health.isOver) {
                        "Over budget by ${Money.formatEur(health.overspentCents)}"
                    } else {
                        "${Money.formatEur(health.remainingCents)} left"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (health.isOver) colors.danger else colors.textSecondary,
                )
                Spacer(Modifier.weight(1f))
                if (state.incomeCents > 0) {
                    Text(
                        "+${Money.formatEur(state.incomeCents)} income",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.success,
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryRow(
    label: String,
    totalCents: Long,
    limitCents: Long,
    fractionOfMonth: Float,
) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.expenses.copy(alpha = 0.14f))
                    .border(1.dp, colors.expenses.copy(alpha = 0.24f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    ExpenseCategories.all.firstOrNull { it.label == label }?.emoji ?: "✨",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Spacer(Modifier.weight(1f))
                    Text(
                        Money.formatEur(totalCents),
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                }
                GradientProgress(
                    progress = if (limitCents > 0) {
                        (totalCents.toFloat() / limitCents.toFloat()).coerceIn(0f, 1f)
                    } else {
                        fractionOfMonth
                    },
                    colors = listOf(colors.expenses, LocalLifeOsAccent.current.primary),
                    height = 5.dp,
                )
                Text(
                    if (limitCents > 0) {
                        "${Money.formatEur(limitCents - totalCents)} left of ${Money.formatEur(limitCents)}"
                    } else {
                        "${(fractionOfMonth * 100).toInt()}% of this month's spending"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
        }
    }
}

@Composable
private fun TransactionRow(transaction: ExpenseEntity, onDelete: () -> Unit) {
    val colors = LocalLifeOsColors.current
    var menuOpen by remember { mutableStateOf(false) }
    val isIncome = TransactionKind.fromKey(transaction.kind) == TransactionKind.INCOME
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(
                icon = if (isIncome) Icons.Rounded.Payments else Icons.Rounded.Payments,
                size = 34.dp,
                tint = if (isIncome) colors.success else colors.expenses,
            )
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    transaction.note.ifBlank { ExpenseCategories.label(transaction.categoryKey) },
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    ExpenseCategories.label(transaction.categoryKey) +
                        " · " + Dates.timeLabel(Instant.ofEpochMilli(transaction.occurredAt), java.time.ZoneId.systemDefault()),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
            Text(
                (if (isIncome) "+" else "−") + Money.formatEur(transaction.amountCents),
                style = MaterialTheme.typography.titleMedium,
                color = if (isIncome) colors.success else colors.textPrimary,
            )
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Transaction actions",
                        tint = colors.textTertiary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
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
    }
}

private fun groupByDay(
    transactions: List<ExpenseEntity>,
    zone: java.time.ZoneId,
): List<Pair<LocalDate, List<ExpenseEntity>>> {
    val sorted = transactions.sortedByDescending { it.occurredAt }
    val output = LinkedHashMap<LocalDate, MutableList<ExpenseEntity>>()
    sorted.forEach { transaction ->
        val date = Dates.localDate(Instant.ofEpochMilli(transaction.occurredAt), zone)
        output.getOrPut(date) { mutableListOf() }.add(transaction)
    }
    return output.map { it.key to it.value.toList() }
}
