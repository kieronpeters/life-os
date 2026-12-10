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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddShoppingCart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.VerifiedUser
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
import com.lifeos.hub.core.design.GhostButton
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassChip
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.ProposalEntity
import com.lifeos.hub.data.model.ProposalKind
import com.lifeos.hub.data.model.ProposalStatus
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.vm.SyncViewModel
import java.time.Instant

@Composable
fun ApprovalsScreen(
    container: AppContainer,
    messenger: Messenger,
    onBack: () -> Unit,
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

    val pending = state.pending

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = BottomNavSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            ScreenHeader(
                title = "Approvals",
                subtitle = "Nothing leaves LifeOS without you",
                onBack = onBack,
            )
        }

        item { ApprovalsHero(pending.size) }

        if (pending.isEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(20.dp)) {
                    Text(
                        "All clear",
                        style = MaterialTheme.typography.headlineSmall,
                        color = colors.textPrimary,
                    )
                    Text(
                        "There is nothing waiting for approval. Reminders you chose to share, calendar events " +
                            "and shopping handoffs will appear here first.",
                        style = MaterialTheme.typography.bodyLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        } else {
            item { SectionHeader("Waiting for you", actionLabel = "${pending.size} pending") }
            items(pending.size, key = { "proposal-${pending[it].id}" }) { index ->
                ProposalCard(
                    proposal = pending[index],
                    onApprove = { vm.approve(pending[index]) },
                    onReject = { vm.reject(pending[index]) },
                    timeLabel = vm.timeLabel(pending[index].createdAt),
                )
            }
        }

        item { SectionHeader("How this works") }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                ApprovalExplainerRow(
                    "1",
                    "You create the change in LifeOS",
                    "It is saved locally straight away — approvals never block your own data.",
                )
                ApprovalExplainerRow(
                    "2",
                    "LifeOS proposes the handoff",
                    "The proposal says exactly which app receives what, and when.",
                )
                ApprovalExplainerRow(
                    "3",
                    "You approve or dismiss",
                    "Approved changes are handed over; dismissed ones are recorded and dropped.",
                )
            }
        }

        item {
            Text(
                "Approvals are one-way handoffs. LifeOS does not read the other app's private storage, so it cannot " +
                    "silently change anything there.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun ApprovalsHero(pendingCount: Int) {
    val colors = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.primary.copy(alpha = 0.40f),
                        colors.services.copy(alpha = 0.20f),
                        colors.backdrop.last(),
                    ),
                ),
            )
            .border(1.dp, Brush.linearGradient(listOf(colors.strokeTop, colors.strokeBottom)), RoundedCornerShape(26.dp))
            .padding(18.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.VerifiedUser, size = 46.dp, tint = Color.White)
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    if (pendingCount == 0) "Nothing waiting" else "$pendingCount waiting",
                    style = MaterialTheme.typography.headlineSmall,
                    color = Color.White,
                )
                Text(
                    "Approved updates only. You stay in control of every handoff.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
        }
    }
}

@Composable
private fun ProposalCard(
    proposal: ProposalEntity,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    timeLabel: String,
) {
    val colors = LocalLifeOsColors.current
    val kind = ProposalKind.fromKey(proposal.kind)
    val icon = when (kind) {
        ProposalKind.TASK -> Icons.Rounded.TaskAlt
        ProposalKind.EXPENSE -> Icons.Rounded.Payments
        ProposalKind.SHOPPING -> Icons.Rounded.AddShoppingCart
        ProposalKind.CALENDAR_EVENT -> Icons.Rounded.CalendarMonth
        ProposalKind.NOTE -> Icons.Rounded.StickyNote2
    }
    val tint = when (kind) {
        ProposalKind.TASK -> colors.task
        ProposalKind.EXPENSE -> colors.expenses
        ProposalKind.SHOPPING -> colors.shopping
        ProposalKind.CALENDAR_EVENT -> colors.services
        ProposalKind.NOTE -> colors.portfolio
    }
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon = icon, size = 38.dp, tint = tint)
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    proposal.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    proposal.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "Proposed $timeLabel",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            GlassChip(text = kind.label, selected = false, icon = icon)
            Spacer(Modifier.weight(1f))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100))
                    .background(colors.danger.copy(alpha = 0.14f))
                    .border(1.dp, colors.danger.copy(alpha = 0.28f), RoundedCornerShape(100))
                    .clickable(onClick = onReject)
                    .padding(horizontal = 14.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Close,
                    contentDescription = null,
                    tint = colors.danger,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Dismiss", style = MaterialTheme.typography.labelLarge, color = colors.danger)
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(100))
                    .background(LocalLifeOsAccent.current.primary)
                    .clickable(onClick = onApprove)
                    .padding(horizontal = 16.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.Check,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text("Approve", style = MaterialTheme.typography.labelLarge, color = Color.White)
            }
        }
    }
}

@Composable
private fun ApprovalExplainerRow(step: String, title: String, detail: String) {
    val colors = LocalLifeOsColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
        Box(
            modifier = Modifier
                .size(30.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(LocalLifeOsAccent.current.primary.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center,
        ) {
            Text(step, style = MaterialTheme.typography.labelLarge, color = LocalLifeOsAccent.current.primary)
        }
        Spacer(Modifier.width(11.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        }
    }
}
