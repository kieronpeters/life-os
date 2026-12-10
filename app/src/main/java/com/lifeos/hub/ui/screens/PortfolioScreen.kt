package com.lifeos.hub.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.ShowChart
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
import com.lifeos.hub.core.design.DeltaPill
import com.lifeos.hub.core.design.EmptyGlassState
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.GradientProgress
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.core.design.Sparkline
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.data.model.Percents
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.PortfolioMath
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.Chevron
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.sheets.AddHoldingSheet
import com.lifeos.hub.ui.vm.PortfolioState
import com.lifeos.hub.ui.vm.PortfolioViewModel
import java.time.Instant

@Composable
fun PortfolioScreen(
    container: AppContainer,
    messenger: Messenger,
    onBack: () -> Unit,
) {
    val vm: PortfolioViewModel = lifeOsViewModel { PortfolioViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current
    var showAdd by remember { mutableStateOf(false) }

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
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Portfolio",
                subtitle = "XTB + Revolut · manual import only",
                onBack = onBack,
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Camera,
                        contentDescription = "Take snapshot",
                        size = 40.dp,
                        onClick = { vm.takeSnapshot() },
                    )
                    GlassIconButton(
                        icon = Icons.Rounded.Add,
                        contentDescription = "Add position",
                        size = 40.dp,
                        onClick = { showAdd = true },
                    )
                },
            )
        }

        item { PortfolioHero(state, onSnapshot = { vm.takeSnapshot() }) }

        item { SectionHeader("Allocation") }
        item { AllocationCard(state) }

        item { SectionHeader("Positions", actionLabel = "${state.holdings.size}") }

        if (state.holdings.isEmpty()) {
            item {
                EmptyGlassState(
                    title = "No positions yet",
                    message = "Add a position manually or import a broker snapshot. LifeOS never places trades.",
                    icon = Icons.Rounded.ShowChart,
                    actionLabel = "Add position",
                    onAction = { showAdd = true },
                )
            }
        } else {
            val grouped = state.values.groupBy { it.first.providerKey }
            grouped.forEach { (provider, rows) ->
                item(key = "provider-$provider") {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            PortfolioMath.providerLabel(provider),
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textTertiary,
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            Money.formatEur(rows.sumOf { it.second }),
                            style = MaterialTheme.typography.labelLarge,
                            color = colors.textSecondary,
                        )
                    }
                }
                items(rows.size, key = { "holding-${rows[it].first.id}" }) { index ->
                    val (holding, value) = rows[index]
                    HoldingRow(
                        provider = PortfolioMath.providerLabel(holding.providerKey),
                        symbol = holding.symbol,
                        name = holding.name,
                        quantity = holding.quantity,
                        priceCents = holding.priceCents,
                        valueCents = value,
                        dayChangeBp = holding.dayChangeBp,
                    )
                }
            }
        }

        item {
            GradientButton(
                text = "Take snapshot",
                icon = Icons.Rounded.Camera,
                modifier = Modifier.fillMaxWidth(),
                onClick = { vm.takeSnapshot() },
            )
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.Camera, size = 34.dp, tint = colors.portfolio)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Snapshot history", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            "${state.snapshots.size} snapshots · ${formatSnapshotTime(state.latestSnapshotAt)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                    Chevron()
                }
                val series = state.series.takeLast(40)
                if (series.size >= 2) {
                    Sparkline(
                        values = series,
                        modifier = Modifier.fillMaxWidth().height(64.dp),
                        colors = listOf(colors.portfolio.copy(alpha = 0.9f), colors.portfolio),
                    )
                }
                Text(
                    "Snapshots are taken when you ask for a sync or tap the camera button. No background polling.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary,
                )
            }
        }

        item {
            Text(
                "Positions are read-only mirrors. XTB and Revolut integrations are import-based; LifeOS requests no trading permissions.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }

    if (showAdd) {
        AddHoldingSheet(
            onDismiss = { showAdd = false },
            onSave = { provider, symbol, name, quantity, price ->
                val ok = vm.addHolding(provider, symbol, name, quantity, price)
                messenger.show(if (ok) "Position added" else "Check the quantity and price")
                ok
            },
        )
    }
}

@Composable
private fun PortfolioHero(state: PortfolioState, onSnapshot: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        colors.portfolio.copy(alpha = 0.30f),
                        accent.primary.copy(alpha = 0.24f),
                        colors.backdrop.last(),
                    ),
                ),
            )
            .border(1.dp, Brush.linearGradient(listOf(colors.strokeTop, colors.strokeBottom)), RoundedCornerShape(28.dp))
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Total portfolio", style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
            Text(
                Money.formatEur(state.totals.totalCents),
                style = MaterialTheme.typography.displayLarge,
                color = colors.textPrimary,
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                DeltaPill(
                    text = Percents.signed(state.totals.dayChangeFraction),
                    positive = state.totals.dayChangeFraction >= 0,
                )
                Text(
                    "${Money.formatSigned(state.totals.dayChangeCents)} today",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (state.totals.dayChangeFraction >= 0) colors.success else colors.danger,
                )
                Spacer(Modifier.weight(1f))
                Text(
                    "${state.snapshots.size}-day trend",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
            val series = state.series.takeLast(40)
            if (series.size >= 2) {
                Sparkline(
                    values = series,
                    modifier = Modifier.fillMaxWidth().height(96.dp),
                    colors = listOf(colors.portfolio, colors.fitness),
                    lineWidth = 2.4.dp,
                )
            } else {
                Spacer(Modifier.height(96.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "30-day change",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                    Text(
                        "${Money.formatSigned(state.windowDelta)} · ${Percents.signed(state.windowFraction)}",
                        style = MaterialTheme.typography.titleMedium,
                        color = if (state.windowFraction >= 0) colors.success else colors.danger,
                    )
                }
                DeltaPill(
                    text = "Snapshot",
                    positive = true,
                    tone = accent.primary,
                )
            }
        }
    }
}

@Composable
private fun AllocationCard(state: PortfolioState) {
    val colors = LocalLifeOsColors.current
    val totals = state.totals
    val xtbFraction = if (totals.totalCents > 0) totals.xtbCents.toFloat() / totals.totalCents else 0f
    val xtbPercent = Math.round(xtbFraction * 100).coerceIn(0, 100)
    val revolutPercent = 100 - xtbPercent
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AllocationCell(
                label = "XTB",
                value = Money.formatEur(totals.xtbCents),
                fraction = xtbPercent / 100f,
                tint = colors.portfolio,
                modifier = Modifier.weight(1f),
            )
            AllocationCell(
                label = "Revolut",
                value = Money.formatEur(totals.revolutCents),
                fraction = revolutPercent / 100f,
                tint = colors.services,
                modifier = Modifier.weight(1f),
            )
        }
        GradientProgress(
            progress = xtbFraction,
            colors = listOf(LocalLifeOsAccent.current.primary, colors.portfolio),
            height = 8.dp,
        )
        Row {
            Text("XTB $xtbPercent%", style = MaterialTheme.typography.labelSmall, color = colors.textTertiary)
            Spacer(Modifier.weight(1f))
            Text(
                "Revolut $revolutPercent%",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
            )
        }
    }
}

@Composable
private fun AllocationCell(
    label: String,
    value: String,
    fraction: Float,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    val colors = LocalLifeOsColors.current
    Column(modifier = modifier) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(tint),
            )
            Spacer(Modifier.width(6.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.textSecondary)
        }
        Text(value, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1)
        Text(
            "${(fraction * 100).toInt()}% of total",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textTertiary,
        )
    }
}

@Composable
private fun HoldingRow(
    provider: String,
    symbol: String,
    name: String,
    quantity: Double,
    priceCents: Long,
    valueCents: Long,
    dayChangeBp: Int,
) {
    val colors = LocalLifeOsColors.current
    val positive = dayChangeBp >= 0
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 11.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(colors.portfolio.copy(alpha = 0.14f))
                    .border(1.dp, colors.portfolio.copy(alpha = 0.22f), RoundedCornerShape(12.dp)),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    symbol.take(4),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.portfolio,
                )
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    "$provider · ${trimQuantity(quantity)} × ${Money.formatEur(priceCents)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(Money.formatEur(valueCents), style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    Percents.signed(dayChangeBp / 10_000.0),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (positive) colors.success else colors.danger,
                )
            }
        }
    }
}

private fun trimQuantity(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString()
    else String.format(java.util.Locale.US, "%.4f", value).trimEnd('0').trimEnd('.')

private fun formatSnapshotTime(millis: Long?): String {
    if (millis == null) return "no snapshots yet"
    val zone = java.time.ZoneId.systemDefault()
    val instant = Instant.ofEpochMilli(millis)
    val date = Dates.localDate(instant, zone)
    val today = Dates.localDate(Instant.now(), zone)
    return Dates.relativeDayLabel(date, today) + " " + Dates.timeLabel(instant, zone)
}
