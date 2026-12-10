package com.lifeos.hub.ui.sheets

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.lifeos.hub.core.design.GhostButton
import com.lifeos.hub.core.design.GlassChip
import com.lifeos.hub.core.design.GlassDivider
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.LifeOsColors
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.data.model.TaskPriority
import com.lifeos.hub.domain.ExpenseCategories
import com.lifeos.hub.domain.ExpenseCategory
import com.lifeos.hub.ui.components.GlassTextField
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.components.LifeOsSwitch
import com.lifeos.hub.ui.components.PillTabs
import com.lifeos.hub.ui.vm.DuePreset
import java.time.LocalTime

/** Glass-styled modal sheet used by every editor in the app. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassSheet(
    title: String,
    onDismiss: () -> Unit,
    subtitle: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = LocalLifeOsColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        scrimColor = colors.scrim,
        dragHandle = null,
        contentColor = colors.textPrimary,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            if (colors.isDark) Color(0xFF161236) else Color(0xFFFBFAFF),
                            if (colors.isDark) Color(0xFF0C0A21) else Color(0xFFF1EEFF),
                        ),
                    ),
                    RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                )
                .border(
                    1.dp,
                    Brush.verticalGradient(listOf(colors.strokeTop, colors.strokeBottom)),
                    RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp),
                )
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .navigationBarsPadding(),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
                    if (subtitle != null) {
                        Text(
                            subtitle,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
                GlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    size = 36.dp,
                    onClick = onDismiss,
                )
            }
            Spacer(Modifier.height(16.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content,
            )
        }
    }
}

/** The Quick Actions menu shown from the dashboard's "More" tile. */
@Composable
fun QuickActionsSheet(
    pendingApprovals: Int,
    onDismiss: () -> Unit,
    onAddTask: () -> Unit,
    onAddExpense: () -> Unit,
    onAddItem: () -> Unit,
    onOpenWorkout: () -> Unit,
    onOpenPortfolio: () -> Unit,
    onSyncNow: () -> Unit,
    onScanServices: () -> Unit,
    onApprove: () -> Unit,
) {
    GlassSheet(
        title = "Quick actions",
        subtitle = "Everything one tap away",
        onDismiss = onDismiss,
    ) {
        QuickActionRow(
            icon = Icons.Rounded.Add,
            title = "Add a task or reminder",
            subtitle = "Due today, tomorrow or no date",
            onClick = onAddTask,
        )
        QuickActionRow(
            icon = Icons.Rounded.Payments,
            title = "Add an expense",
            subtitle = "Log it before the receipt disappears",
            onClick = onAddExpense,
        )
        QuickActionRow(
            icon = Icons.Rounded.AddShoppingCart,
            title = "Add a shopping-list item",
            subtitle = "Synced with My Shopping List",
            onClick = onAddItem,
        )
        QuickActionRow(
            icon = Icons.Rounded.FitnessCenter,
            title = "View today's workout",
            subtitle = "Open the Form Fitness plan",
            onClick = onOpenWorkout,
        )
        QuickActionRow(
            icon = Icons.Rounded.CalendarMonth,
            title = "View portfolio snapshot",
            subtitle = "XTB and Revolut in one view",
            onClick = onOpenPortfolio,
        )
        GlassDivider()
        QuickActionRow(
            icon = Icons.Rounded.Sync,
            title = "Sync all services",
            subtitle = "Manual sync — nothing runs in the background",
            onClick = onSyncNow,
        )
        QuickActionRow(
            icon = Icons.Rounded.Add,
            title = "Scan installed services",
            subtitle = "Detect the companion apps on this device",
            onClick = onScanServices,
        )
        QuickActionRow(
            icon = Icons.Rounded.Add,
            title = "Review approvals",
            subtitle = if (pendingApprovals > 0) {
                "$pendingApprovals update${if (pendingApprovals == 1) "" else "s"} waiting for you"
            } else {
                "Nothing waiting — everything is applied"
            },
            onClick = onApprove,
        )
        Spacer(Modifier.height(4.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            GlassChip(text = "AI assistant", icon = Icons.Rounded.Add, selected = false)
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Planned for a future release",
                style = MaterialTheme.typography.bodyMedium,
                color = LocalLifeOsColors.current.textTertiary,
            )
        }
    }
}

@Composable
private fun QuickActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.glassHighlight, RoundedCornerShape(18.dp))
            .border(1.dp, colors.strokeBottom, RoundedCornerShape(18.dp))
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(icon = icon, size = 40.dp)
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
        androidx.compose.material3.TextButton(onClick = onClick) {
            Text("Open", color = com.lifeos.hub.core.design.LocalLifeOsAccent.current.primary)
        }
    }
}

/** Adds a reminder, optionally proposing the same change to Todo Planner. */
@Composable
fun AddTaskSheet(
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        notes: String,
        preset: DuePreset,
        time: LocalTime?,
        priority: TaskPriority,
        listKey: String,
        propose: Boolean,
    ) -> Boolean,
) {
    val colors = LocalLifeOsColors.current
    var title by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }
    var preset by remember { mutableStateOf(DuePreset.TODAY) }
    var time by remember { mutableStateOf<LocalTime?>(null) }
    var priority by remember { mutableStateOf(TaskPriority.NORMAL) }
    var listKey by remember { mutableStateOf("personal") }
    var propose by remember { mutableStateOf(true) }
    val lists = listOf("personal" to "Personal", "work" to "Work", "fitness" to "Fitness", "health" to "Health")
    val times = listOf(
        null to "All day",
        LocalTime.of(9, 0) to "09:00",
        LocalTime.of(12, 0) to "12:00",
        LocalTime.of(16, 30) to "16:30",
        LocalTime.of(18, 0) to "18:00",
    )

    GlassSheet(
        title = "New reminder",
        subtitle = "Kept on this device until you approve a handoff",
        onDismiss = onDismiss,
    ) {
        GlassTextField(
            value = title,
            onValueChange = { title = it },
            label = "What needs doing?",
            placeholder = "Review project update",
            modifier = Modifier.testTag("task-title"),
        )
        GlassTextField(
            value = notes,
            onValueChange = { notes = it },
            label = "Notes",
            placeholder = "Optional context",
            singleLine = false,
            minLines = 2,
        )
        SectionHeader("When")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DuePreset.entries.forEach { option ->
                GlassChip(
                    text = option.label,
                    selected = preset == option,
                    onClick = { preset = option },
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            times.forEach { (value, label) ->
                GlassChip(
                    text = label,
                    selected = time == value,
                    onClick = { time = value },
                )
            }
        }
        SectionHeader("List")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            lists.forEach { (key, label) ->
                GlassChip(text = label, selected = listKey == key, onClick = { listKey = key })
            }
        }
        SectionHeader("Priority")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TaskPriority.entries.forEach { option ->
                GlassChip(
                    text = option.label,
                    selected = priority == option,
                    onClick = { priority = option },
                    accent = when (option) {
                        TaskPriority.HIGH -> colors.danger
                        TaskPriority.NORMAL -> colors.task
                        TaskPriority.LOW -> colors.textTertiary
                    },
                )
            }
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    "Send to Todo Planner after approval",
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                )
                Text(
                    "You will be asked before anything is shared",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            LifeOsSwitch(checked = propose, onCheckedChange = { propose = it })
        }
        Spacer(Modifier.height(4.dp))
        GradientButton(
            text = "Save reminder",
            icon = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth(),
            onClick = {
                if (onSave(title, notes, preset, time, priority, listKey, propose)) onDismiss()
            },
        )
    }
}

/** Adds a transaction with the same category set as the expenses app. */
@Composable
fun AddExpenseSheet(
    onDismiss: () -> Unit,
    onSave: (amount: String, categoryKey: String, note: String) -> Boolean,
) {
    val colors = LocalLifeOsColors.current
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("groceries") }

    GlassSheet(
        title = "New expense",
        subtitle = "Stored locally, no bank connection",
        onDismiss = onDismiss,
    ) {
        GlassTextField(
            value = amount,
            onValueChange = { amount = it },
            label = "Amount",
            placeholder = "24.90",
            keyboardType = KeyboardType.Decimal,
        )
        GlassTextField(
            value = note,
            onValueChange = { note = it },
            label = "Note",
            placeholder = "Coffee & pastries",
        )
        SectionHeader("Category")
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ExpenseCategories.all.chunked(3).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    row.forEach { categoryOption: ExpenseCategory ->
                        GlassChip(
                            text = categoryOption.label,
                            selected = category == categoryOption.key,
                            onClick = { category = categoryOption.key },
                            accent = colors.expenses,
                        )
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        GradientButton(
            text = "Add expense",
            icon = Icons.Rounded.Add,
            modifier = Modifier.fillMaxWidth(),
            onClick = { if (onSave(amount, category, note)) onDismiss() },
        )
    }
}

/** Adds one shopping-list item. */
@Composable
fun AddShoppingItemSheet(
    onDismiss: () -> Unit,
    onSave: (text: String, quantity: Int) -> Boolean,
) {
    val colors = LocalLifeOsColors.current
    var text by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("1") }
    GlassSheet(
        title = "Add to the list",
        subtitle = "Mirrored with My Shopping List",
        onDismiss = onDismiss,
    ) {
        GlassTextField(
            value = text,
            onValueChange = { text = it },
            label = "Item",
            placeholder = "Oat milk",
        )
        GlassTextField(
            value = quantity,
            onValueChange = { quantity = it.filter { ch -> ch.isDigit() }.take(2) },
            label = "Quantity",
            keyboardType = KeyboardType.Number,
        )
        Text(
            "Quantities are clamped to 1–99, exactly like the companion app.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textTertiary,
        )
        GradientButton(
            text = "Add item",
            icon = Icons.Rounded.AddShoppingCart,
            modifier = Modifier.fillMaxWidth(),
            onClick = { if (onSave(text, quantity.toIntOrNull() ?: 1)) onDismiss() },
        )
    }
}

/** Logs one set for the active workout. */
@Composable
fun LogSetSheet(
    exerciseName: String,
    defaultWeight: String,
    defaultReps: String,
    onDismiss: () -> Unit,
    onSave: (weight: String, reps: String) -> Boolean,
) {
    var weight by remember { mutableStateOf(defaultWeight) }
    var reps by remember { mutableStateOf(defaultReps) }
    GlassSheet(
        title = "Log a set",
        subtitle = exerciseName,
        onDismiss = onDismiss,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassTextField(
                value = weight,
                onValueChange = { weight = it },
                label = "Weight (kg)",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            GlassTextField(
                value = reps,
                onValueChange = { reps = it.filter { ch -> ch.isDigit() }.take(2) },
                label = "Reps",
                keyboardType = KeyboardType.Number,
                modifier = Modifier.weight(1f),
            )
        }
        Text(
            "Volume is weight × reps. Bodyweight sets log at 0 kg and still count as reps.",
            style = MaterialTheme.typography.bodyMedium,
            color = LocalLifeOsColors.current.textTertiary,
        )
        GradientButton(
            text = "Log set",
            modifier = Modifier.fillMaxWidth(),
            onClick = { if (onSave(weight, reps)) onDismiss() },
        )
    }
}

/** Adds a manual broker position. */
@Composable
fun AddHoldingSheet(
    onDismiss: () -> Unit,
    onSave: (provider: String, symbol: String, name: String, quantity: String, price: String) -> Boolean,
) {
    var provider by remember { mutableStateOf("xtb") }
    var symbol by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("") }
    var price by remember { mutableStateOf("") }
    GlassSheet(
        title = "Add a position",
        subtitle = "Manual import only — no trading access",
        onDismiss = onDismiss,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            GlassChip(text = "XTB", selected = provider == "xtb", onClick = { provider = "xtb" })
            GlassChip(text = "Revolut", selected = provider == "revolut", onClick = { provider = "revolut" })
        }
        GlassTextField(
            value = symbol,
            onValueChange = { symbol = it.uppercase() },
            label = "Symbol",
            placeholder = "VWCE",
        )
        GlassTextField(
            value = name,
            onValueChange = { name = it },
            label = "Name",
            placeholder = "Vanguard FTSE All-World",
        )
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            GlassTextField(
                value = quantity,
                onValueChange = { quantity = it },
                label = "Quantity",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
            GlassTextField(
                value = price,
                onValueChange = { price = it },
                label = "Price (€)",
                keyboardType = KeyboardType.Decimal,
                modifier = Modifier.weight(1f),
            )
        }
        GradientButton(
            text = "Add position",
            modifier = Modifier.fillMaxWidth(),
            onClick = { if (onSave(provider, symbol, name, quantity, price)) onDismiss() },
        )
    }
}

/** Monthly budget editor. */
@Composable
fun BudgetSheet(
    currentCents: Long,
    onDismiss: () -> Unit,
    onSave: (String) -> Boolean,
) {
    var amount by remember {
        mutableStateOf(if (currentCents > 0) String.format(java.util.Locale.US, "%.2f", currentCents / 100.0) else "")
    }
    GlassSheet(
        title = "Monthly budget",
        subtitle = "Used by the expenses card and the pace check",
        onDismiss = onDismiss,
    ) {
        GlassTextField(
            value = amount,
            onValueChange = { amount = it },
            label = "Budget (€)",
            keyboardType = KeyboardType.Decimal,
        )
        GradientButton(
            text = "Save budget",
            modifier = Modifier.fillMaxWidth(),
            onClick = { if (onSave(amount)) onDismiss() },
        )
    }
}

/** Ask for the backup passphrase before an encrypted restore. */
@Composable
fun PassphraseSheet(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var passphrase by remember { mutableStateOf("") }
    GlassSheet(title = title, subtitle = subtitle, onDismiss = onDismiss) {
        GlassTextField(
            value = passphrase,
            onValueChange = { passphrase = it },
            label = "Passphrase",
            keyboardType = KeyboardType.Password,
            leadingIcon = Icons.Rounded.Key,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(text = "Cancel", modifier = Modifier.weight(1f), onClick = onDismiss)
            GradientButton(
                text = "Continue",
                modifier = Modifier.weight(1f),
                onClick = {
                    onConfirm(passphrase)
                    onDismiss()
                },
            )
        }
    }
}

/** Confirmation for destructive actions. */
@Composable
fun ConfirmSheet(
    title: String,
    message: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    GlassSheet(title = title, onDismiss = onDismiss) {
        Text(message, style = MaterialTheme.typography.bodyLarge, color = colors.textSecondary)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(text = "Cancel", modifier = Modifier.weight(1f), onClick = onDismiss)
            GradientButton(
                text = confirmLabel,
                modifier = Modifier.weight(1f),
                onClick = {
                    onConfirm()
                    onDismiss()
                },
            )
        }
    }
}
