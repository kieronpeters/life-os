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
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.AutoAwesome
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassChip
import com.lifeos.hub.core.design.GlassDivider
import com.lifeos.hub.core.design.GlassIconButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.LifeOsMark
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.core.design.StatusBanner
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.ServiceEntity
import com.lifeos.hub.data.model.ServiceKind
import com.lifeos.hub.data.model.ServiceStatus
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.Chevron
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.components.serviceIcon
import com.lifeos.hub.ui.components.serviceTint
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.vm.ServicesState
import com.lifeos.hub.ui.vm.ServicesViewModel
import java.time.Instant

@Composable
fun ServicesScreen(
    container: AppContainer,
    messenger: Messenger,
) {
    val vm: ServicesViewModel = lifeOsViewModel { ServicesViewModel(container) }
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
                title = "Services",
                subtitle = "${state.connected} linked · ${state.detected} detected on this device",
                actions = {
                    GlassIconButton(
                        icon = Icons.Rounded.Refresh,
                        contentDescription = "Scan installed services",
                        size = 40.dp,
                        onClick = vm::scan,
                    )
                },
            )
        }

        item { DiscoveryHero(state, onScan = vm::scan) }

        if (state.lastScanAt != null) {
            item {
                Text(
                    "Last scan ${relativeTime(state.lastScanAt ?: 0L)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
        }

        ServiceKind.entries.forEach { kind ->
            val services = state.services.filter { it.kind == kind.key }
            if (services.isEmpty()) return@forEach
            item(key = "kind-${kind.key}") {
                SectionHeader(
                    title = when (kind) {
                        ServiceKind.COMPANION_APP -> "Your apps"
                        ServiceKind.GOOGLE -> "Google"
                        ServiceKind.STORAGE -> "Storage"
                        ServiceKind.BROKER -> "Brokers"
                        ServiceKind.AI -> "Optional"
                    },
                )
            }
            items(services.size, key = { "service-${services[it].id}" }) { index ->
                ServiceRow(
                    service = services[index],
                    onToggleLink = { vm.toggleLink(services[index]) },
                    onOpen = { vm.launchApp(services[index]) },
                )
            }
        }

        item {
            StatusBanner(
                text = "Service discovery only inspects installed packages. LifeOS never reads another app's private data.",
                icon = Icons.Rounded.Link,
                tone = colors.services,
            )
        }

        item {
            Text(
                "Companion apps share data through exports and explicit handoffs. Everything else stays in the LifeOS database.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }
}

@Composable
private fun DiscoveryHero(state: ServicesState, onScan: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val accent = LocalLifeOsAccent.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.primary.copy(alpha = 0.38f),
                        colors.auroraC.copy(alpha = 0.16f),
                        colors.backdrop.last(),
                    ),
                ),
            )
            .border(1.dp, Brush.linearGradient(listOf(colors.strokeTop, colors.strokeBottom)), RoundedCornerShape(26.dp))
            .padding(18.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                LifeOsMark(size = 30.dp)
                Spacer(Modifier.width(10.dp))
                Text("Service discovery", style = MaterialTheme.typography.titleLarge, color = Color.White)
                Spacer(Modifier.weight(1f))
                if (state.scanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = Color.White,
                    )
                }
            }
            Text(
                "${state.detected} of ${state.services.size} services are present on this device. Linking is always your choice.",
                style = MaterialTheme.typography.bodyMedium,
                color = Color.White.copy(alpha = 0.86f),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("Fitness", "Expenses", "Reminders", "Shopping").forEach { label ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(100))
                            .background(Color.White.copy(alpha = 0.16f))
                            .padding(horizontal = 9.dp, vertical = 4.dp),
                    ) {
                        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
                    }
                }
            }
            GradientButton(text = "Scan installed services", icon = Icons.Rounded.Refresh, onClick = onScan)
        }
    }
}

@Composable
private fun ServiceRow(service: ServiceEntity, onToggleLink: () -> Unit, onOpen: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val status = ServiceStatus.fromKey(service.status)
    val connected = status == ServiceStatus.CONNECTED
    val icon = serviceIcon(service.id)
    val tint = serviceTint(service.id, colors)
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon = icon, size = 40.dp, tint = tint)
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        service.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(7.dp))
                    if (service.detected) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(colors.success),
                        )
                    }
                }
                Text(
                    service.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    GlassChip(
                        text = when {
                            status == ServiceStatus.UNAVAILABLE -> "Unavailable"
                            connected -> "Linked"
                            service.detected -> "Detected"
                            else -> "Not linked"
                        },
                        selected = connected,
                        accent = tint,
                        icon = if (connected) Icons.Rounded.CheckCircle else Icons.Rounded.LinkOff,
                    )
                    if (service.detected && service.discoveredVersion != null) {
                        GlassChip(text = "v${service.discoveredVersion}", selected = false)
                    }
                }
            }
        }
        GlassDivider()
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (service.packageName != null && service.detected) {
                Row(
                    modifier = Modifier.clickableRow(onOpen),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        Icons.Rounded.OpenInNew,
                        contentDescription = null,
                        tint = LocalLifeOsAccent.current.primary,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(Modifier.width(5.dp))
                    Text(
                        "Open app",
                        style = MaterialTheme.typography.labelLarge,
                        color = LocalLifeOsAccent.current.primary,
                    )
                }
                Spacer(Modifier.width(16.dp))
            }
            Spacer(Modifier.weight(1f))
            if (service.kind != ServiceKind.AI.key) {
                Text(
                    text = if (connected) "Unlink" else "Link",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (connected) colors.textSecondary else LocalLifeOsAccent.current.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickableRow(onToggleLink)
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
            } else {
                Text(
                    "Future release",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textTertiary,
                )
            }
        }
        if (service.lastSyncAt != null) {
            Text(
                "Last synced ${relativeTime(service.lastSyncAt)} · ${service.lastMessage ?: ""}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textTertiary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private fun Modifier.clickableRow(onClick: () -> Unit): Modifier =
    this
        .clip(RoundedCornerShape(10.dp))
        .clickable(onClick = onClick)

private fun relativeTime(millis: Long): String {
    val zone = java.time.ZoneId.systemDefault()
    val instant = Instant.ofEpochMilli(millis)
    val date = Dates.localDate(instant, zone)
    val today = Dates.localDate(Instant.now(), zone)
    return Dates.relativeDayLabel(date, today) + " · " + Dates.timeLabel(instant, zone)
}
