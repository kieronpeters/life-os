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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SyncProblem
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassDivider
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.core.design.StatusBanner
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.model.SyncOutcome
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.Chevron
import com.lifeos.hub.ui.components.CountBadge
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.vm.SyncState
import com.lifeos.hub.ui.vm.SyncViewModel
import java.time.Instant

@Composable
fun SyncScreen(
    container: AppContainer,
    messenger: Messenger,
    onOpenApprovals: () -> Unit,
) {
    val vm: SyncViewModel = lifeOsViewModel { SyncViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current

    LaunchedEffect(Unit) { vm.refresh() }
    LaunchedEffect(state.message) {
        state.message?.let {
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
                title = "Sync",
                subtitle = "Manual · local-first · no background jobs",
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Sync all",
                        size = 40.dp,
                        onClick = vm::syncAll,
                    )
                },
            )
        }

        if (state.offline) {
            item {
                StatusBanner(
                    text = "You are offline. Local changes are safe; network services will wait.",
                    icon = Icons.Rounded.WifiOff,
                )
            }
        }

        item { SyncHero(state, onSync = vm::syncAll) }

        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = onOpenApprovals,
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.CheckCircle, size = 38.dp, tint = colors.services)
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Approvals", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            if (state.pending.isEmpty()) {
                                "Nothing waiting — handoffs appear here for approval"
                            } else {
                                "${state.pending.size} change${if (state.pending.size == 1) "" else "s"} waiting for you"
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                    if (state.pending.isNotEmpty()) CountBadge(count = state.pending.size)
                    Spacer(Modifier.width(6.dp))
                    Chevron()
                }
            }
        }

        item { SectionHeader("Service status", actionLabel = "${state.connected} linked") }
        items(state.services.size, key = { "svc-${state.services[it].id}" }) { index ->
            val service = state.services[index]
            val outcome = service.lastOutcome?.let { SyncOutcome.fromKey(it) }
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                Row(verticalAlignment = Alignment.Top) {
                    Box(
                        modifier = Modifier
                            .padding(top = 6.dp)
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                when (outcome) {
                                    SyncOutcome.SUCCESS -> colors.success
                                    SyncOutcome.FAILED -> colors.danger
                                    SyncOutcome.SKIPPED_OFFLINE -> colors.warning
                                    SyncOutcome.NEEDS_ATTENTION -> colors.warning
                                    SyncOutcome.NOT_CONNECTED -> colors.textTertiary
                                    null -> colors.textTertiary
                                },
                            ),
                    )
                    Spacer(Modifier.width(11.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            service.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            service.lastMessage ?: service.detail,
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                outcome?.label ?: "Never synced",
                                style = MaterialTheme.typography.labelSmall,
                                color = when (outcome) {
                                    SyncOutcome.SUCCESS -> colors.success
                                    SyncOutcome.FAILED -> colors.danger
                                    null -> colors.textTertiary
                                    else -> colors.warning
                                },
                            )
                            if (service.lastSyncAt != null) {
                                Text(
                                    " · ${vm.timeLabel(service.lastSyncAt)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textTertiary,
                                )
                            }
                        }
                    }
                }
            }
        }

        item { SectionHeader("Run history") }
        if (state.runs.isEmpty()) {
            item {
                Text(
                    "No runs yet. Tap Sync to make the first pass.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary,
                )
            }
        } else {
            items(state.runs.size, key = { "run-${state.runs[it].id}" }) { index ->
                val run = state.runs[index]
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.History, size = 34.dp, tint = colors.services)
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                vm.timeLabel(run.finishedAt ?: run.startedAt),
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary,
                            )
                            Text(
                                run.summary.ifBlank { "No summary recorded" },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.textSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Text(
                            SyncOutcome.fromKey(run.outcome).label,
                            style = MaterialTheme.typography.labelSmall,
                            color = when (SyncOutcome.fromKey(run.outcome)) {
                                SyncOutcome.SUCCESS -> colors.success
                                SyncOutcome.FAILED -> colors.danger
                                else -> colors.warning
                            },
                        )
                    }
                }
            }
        }

        item { SectionHeader("Activity") }
        if (state.events.isEmpty()) {
            item {
                Text(
                    "The journal is empty. Every sync, approval and rejection is recorded here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textTertiary,
                )
            }
        } else {
            items(state.events.size, key = { "event-${state.events[it].id}" }) { index ->
                val event = state.events[index]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        Dates.timeLabel(Instant.ofEpochMilli(event.at), container.clock.zone),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                        modifier = Modifier.width(48.dp),
                    )
                    Text(
                        event.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (state.conflicts.isNotEmpty()) {
            item { SectionHeader("Conflicts") }
            items(state.conflicts.size, key = { "conflict-${state.conflicts[it].id}" }) { index ->
                val conflict = state.conflicts[index]
                StatusBanner(
                    text = "${conflict.entityType}: ${conflict.resolution}",
                    icon = Icons.Rounded.SyncProblem,
                    tone = colors.warning,
                )
            }
        }

        item {
            Text(
                "A sync pass never runs in the background. Network services are skipped while offline and reported here.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun SyncHero(state: SyncState, onSync: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    val outcome = state.latestRun?.outcome?.let { SyncOutcome.fromKey(it) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.primary.copy(alpha = 0.42f),
                        accent.secondary.copy(alpha = 0.22f),
                        colors.backdrop.last(),
                    ),
                ),
            )
            .border(1.dp, Brush.linearGradient(listOf(colors.strokeTop, colors.strokeBottom)), RoundedCornerShape(26.dp))
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Everything stays yours",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                    )
                    Text(
                        "One button. No polling, no surprise uploads.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.82f),
                    )
                }
                if (state.syncing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                } else {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                SyncMetric(
                    value = state.latestRun?.servicesSynced?.toString() ?: "0",
                    label = "services synced",
                )
                SyncMetric(
                    value = state.latestRun?.changes?.toString() ?: "0",
                    label = "changes applied",
                )
                SyncMetric(
                    value = state.latestRun?.finishedAt?.let { com.lifeos.hub.core.util.Dates.timeLabel(Instant.ofEpochMilli(it), containerZone()) } ?: "—",
                    label = "last run",
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    when (outcome) {
                        SyncOutcome.SUCCESS -> "Last run succeeded"
                        SyncOutcome.FAILED -> "Last run had failures"
                        SyncOutcome.SKIPPED_OFFLINE -> "Last run waited for network"
                        SyncOutcome.NEEDS_ATTENTION -> "Last run needs attention"
                        SyncOutcome.NOT_CONNECTED -> "Link a service first"
                        null -> "No sync has run yet"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White.copy(alpha = 0.86f),
                )
                Spacer(Modifier.weight(1f))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(100))
                        .background(Color.White.copy(alpha = 0.18f))
                        .clickable(enabled = !state.syncing, onClick = onSync)
                        .padding(horizontal = 18.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(
                        if (state.syncing) "Syncing…" else "Sync all",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

@Composable
private fun SyncMetric(value: String, label: String) {
    Column {
        Text(value, style = MaterialTheme.typography.titleLarge, color = Color.White)
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.7f))
    }
}

private fun containerZone(): java.time.ZoneId = java.time.ZoneId.systemDefault()

@Suppress("unused")
private fun SyncState.needsAttention(): Boolean =
    latestRun?.outcome == SyncOutcome.NEEDS_ATTENTION.key

@Suppress("unused")
private val unusedSyncIcons = listOf(Icons.Rounded.CloudOff, Icons.Rounded.ErrorOutline)
