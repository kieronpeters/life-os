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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.EmptyGlassState
import com.lifeos.hub.core.design.GhostButton
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassChip
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.GradientProgress
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.model.ShoppingStatus
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.Chevron
import com.lifeos.hub.ui.components.RoundCheck
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.sheets.AddShoppingItemSheet
import com.lifeos.hub.ui.vm.ShoppingState
import com.lifeos.hub.ui.vm.ShoppingViewModel

@Composable
fun ShoppingScreen(
    container: AppContainer,
    messenger: Messenger,
    onBack: () -> Unit,
) {
    val vm: ShoppingViewModel = lifeOsViewModel { ShoppingViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current
    var showAdd by remember { mutableStateOf(false) }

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
                title = "Shopping",
                subtitle = "Mirror of My Shopping List",
                onBack = onBack,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Share,
                        contentDescription = "Share list",
                        size = 40.dp,
                        onClick = {
                            val open = state.items.filter {
                                ShoppingStatus.fromKey(it.status) == ShoppingStatus.TO_BUY
                            }
                            if (open.isEmpty()) {
                                messenger.show("Nothing to share — the list is clear")
                            } else {
                                val text = buildString {
                                    appendLine("Shopping list (${open.size} items)")
                                    open.forEach { appendLine("• ${it.text} ×${it.quantity}") }
                                    appendLine()
                                    appendLine("Shared from LifeOS")
                                }
                                val shared = container.bridge.shareTo(null, "Shopping list", text)
                                messenger.show(
                                    if (shared) "Shopping list shared" else "No app accepted the list",
                                )
                            }
                        },
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add item",
                        size = 40.dp,
                        onClick = { showAdd = true },
                    )
                },
            )
        }

        item { ShoppingHero(state, onClear = { vm.clearResolved() }, onToggleAll = { }) }

        item {
            SectionHeader(
                title = "To buy",
                actionLabel = "${state.summary.open}",
            )
        }
        if (state.items.none { ShoppingStatus.fromKey(it.status) == ShoppingStatus.TO_BUY }) {
            item {
                EmptyGlassState(
                    title = "List is clear",
                    message = "Everything is bought. Add what you need next.",
                    icon = Icons.Rounded.AddShoppingCart,
                    actionLabel = "Add item",
                    onAction = { showAdd = true },
                )
            }
        } else {
            items(
                state.items.filter { ShoppingStatus.fromKey(it.status) == ShoppingStatus.TO_BUY },
                key = { "open-${it.id}" },
            ) { item ->
                ShoppingRow(
                    item = item,
                    onToggle = { vm.toggle(item.id) },
                    onStatus = { status -> vm.setStatus(item.id, status) },
                    onQuantity = { delta -> vm.changeQuantity(item.id, delta) },
                    onDelete = {
                        vm.delete(item.id)
                        messenger.show("Item removed")
                    },
                )
            }
        }

        if (state.items.any { ShoppingStatus.fromKey(it.status).isResolved }) {
            item { SectionHeader("Done", actionLabel = "${state.summary.resolved}") }
            items(
                state.items.filter { ShoppingStatus.fromKey(it.status).isResolved },
                key = { "done-${it.id}" },
            ) { item ->
                ShoppingRow(
                    item = item,
                    onToggle = { vm.toggle(item.id) },
                    onStatus = { status -> vm.setStatus(item.id, status) },
                    onQuantity = { delta -> vm.changeQuantity(item.id, delta) },
                    onDelete = {
                        vm.delete(item.id)
                        messenger.show("Item removed")
                    },
                )
            }
        }

        item {
            GradientButton(
                text = "Add item",
                icon = Icons.Rounded.Add,
                modifier = Modifier.fillMaxWidth(),
                onClick = { showAdd = true },
            )
        }

        item {
            Text(
                "Quantities clamp to 1–99 and items keep their order, matching the companion app's v2 schema.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }

    if (showAdd) {
        AddShoppingItemSheet(
            onDismiss = { showAdd = false },
            onSave = { text, quantity ->
                val ok = vm.add(text, quantity)
                messenger.show(if (ok) "Added to your list" else "That item needs a name")
                ok
            },
        )
    }
}

@Composable
private fun ShoppingHero(state: ShoppingState, onClear: () -> Unit, onToggleAll: () -> Unit) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(18.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Shopping list", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
                Text(
                    "${state.summary.open} to buy",
                    style = MaterialTheme.typography.displayMedium,
                    color = colors.textPrimary,
                )
                Text(
                    "${state.summary.resolved} of ${state.summary.total} collected",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(colors.shopping.copy(alpha = 0.14f))
                    .border(1.dp, colors.shopping.copy(alpha = 0.28f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = "${(state.summary.fraction * 100).toInt()}%",
                    style = MaterialTheme.typography.titleLarge,
                    color = colors.shopping,
                )
            }
        }
        GradientProgress(
            progress = state.summary.fraction,
            colors = listOf(colors.shopping, com.lifeos.hub.core.design.LocalLifeOsAccent.current.primary),
        )
        if (state.summary.resolved > 0) {
            GhostButton(text = "Clear collected items", onClick = onClear)
        }
    }
}

@Composable
private fun ShoppingRow(
    item: ShoppingItemEntity,
    onToggle: () -> Unit,
    onStatus: (ShoppingStatus) -> Unit,
    onQuantity: (Int) -> Unit,
    onDelete: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    val status = ShoppingStatus.fromKey(item.status)
    var menuOpen by remember { mutableStateOf(false) }
    GlassCard(
        modifier = Modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            RoundCheck(
                checked = status.isResolved,
                onClick = onToggle,
                tint = colors.shopping,
                size = 24.dp,
            )
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    item.text,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (status.isResolved) colors.textTertiary else colors.textPrimary,
                    textDecoration = if (status.isResolved) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Qty ${item.quantity}",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                    if (status != ShoppingStatus.TO_BUY) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            status.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = when (status) {
                                ShoppingStatus.BOUGHT -> colors.success
                                ShoppingStatus.SUBSTITUTED -> colors.warning
                                else -> colors.textTertiary
                            },
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.glassHighlight)
                        .clickable { onQuantity(-1) },
                    contentAlignment = Alignment.Center,
                ) { Text("−", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary) }
                Spacer(Modifier.width(6.dp))
                Text(
                    "${item.quantity}",
                    style = MaterialTheme.typography.labelLarge,
                    color = colors.textPrimary,
                )
                Spacer(Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(colors.glassHighlight)
                        .clickable { onQuantity(1) },
                    contentAlignment = Alignment.Center,
                ) { Text("+", style = MaterialTheme.typography.labelLarge, color = colors.textSecondary) }
            }
            Box {
                IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = "Item status",
                        tint = colors.textTertiary,
                        modifier = Modifier.size(17.dp),
                    )
                }
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    ShoppingStatus.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            onClick = {
                                menuOpen = false
                                onStatus(option)
                            },
                        )
                    }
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
