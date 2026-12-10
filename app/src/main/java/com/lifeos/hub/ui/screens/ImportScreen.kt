package com.lifeos.hub.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Money
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ShoppingCart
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.GhostButton
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.sheets.PassphraseSheet
import com.lifeos.hub.ui.vm.ImportViewModel

@Composable
fun ImportScreen(
    container: AppContainer,
    messenger: Messenger,
    onBack: () -> Unit,
) {
    val vm: ImportViewModel = lifeOsViewModel { ImportViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    var showPassphrase by remember { mutableStateOf(false) }

    LaunchedEffect(state.message) {
        state.message?.let {
            messenger.show(it)
            vm.clearMessage()
        }
    }

    val expensesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importExpenses)
    }
    val shoppingPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importShopping)
    }
    val fitnessPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(vm::importFitness)
    }
    val restorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            pendingRestore = uri
            showPassphrase = true
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 8.dp, bottom = BottomNavSpace),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { ScreenHeader(title = "Import", subtitle = "Bring existing data into LifeOS", onBack = onBack) }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Text("Your apps keep their own data", style = MaterialTheme.typography.titleLarge, color = colors.textPrimary)
                Text(
                    "LifeOS reads the export files you pick and imports them into the local mirror. " +
                        "Nothing is uploaded and the original apps are untouched.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }

        item { SectionHeader("Sources") }

        item {
            ImportSourceCard(
                icon = Icons.Rounded.Money,
                title = "Personal Expenses CSV",
                detail = "Export from Personal Expenses → Settings → Export. Date, type, category, amount and note are imported.",
                actionLabel = "Choose CSV",
                onClick = { expensesPicker.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain")) },
            )
        }

        item {
            ImportSourceCard(
                icon = Icons.Rounded.ShoppingCart,
                title = "My Shopping List JSON",
                detail = "Use the list's export file. Quantities clamp to 1–99 and duplicates are skipped.",
                actionLabel = "Choose JSON",
                onClick = { shoppingPicker.launch(arrayOf("application/json", "text/plain", "text/*")) },
            )
        }

        item {
            ImportSourceCard(
                icon = Icons.Rounded.FitnessCenter,
                title = "Form Fitness backup",
                detail = "Profile → Export backup. Completed sessions and their sets become your workout history.",
                actionLabel = "Choose backup",
                onClick = { fitnessPicker.launch(arrayOf("application/json", "text/plain", "text/*")) },
            )
        }

        item { SectionHeader("Restore") }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.Restore, size = 38.dp, tint = colors.services)
                    Spacer(Modifier.weight(1f))
                }
                Text("Restore a LifeOS backup", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    "Restoring replaces reminders, expenses, shopping items, notes, portfolio positions and workout sessions " +
                        "with the backup's contents. Backups are encrypted with your passphrase when that option is on.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientButton(
                        text = "Restore backup",
                        icon = Icons.Rounded.Restore,
                        modifier = Modifier.weight(1f),
                        onClick = { restorePicker.launch(arrayOf("*/*")) },
                    )
                    GhostButton(text = "Export notes", onClick = { vm.exportNotes() })
                }
            }
        }

        if (state.reports.isNotEmpty()) {
            item { SectionHeader("This session") }
            items(state.reports.size, key = { "report-${state.reports[it].source}-${it}" }) { index ->
                val report = state.reports[index]
                GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconTile(Icons.Rounded.CheckCircle, size = 30.dp, tint = colors.success)
                        Spacer(Modifier.weight(1f))
                    }
                    Text(
                        report.source,
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                    )
                    Text(
                        "${report.imported} imported · ${report.skipped} skipped",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary,
                    )
                }
            }
        }

        item {
            Text(
                "Imports are idempotent: running the same file twice will not duplicate rows.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textTertiary,
                modifier = Modifier.padding(bottom = 4.dp),
            )
        }
    }

    if (showPassphrase && pendingRestore != null) {
        PassphraseSheet(
            title = "Restore backup",
            subtitle = "Passphrase for an encrypted backup, or leave blank for plain JSON",
            onDismiss = {
                showPassphrase = false
                pendingRestore = null
            },
            onConfirm = { passphrase ->
                pendingRestore?.let { vm.restoreBackup(it, passphrase.ifBlank { null }) }
                pendingRestore = null
            },
        )
    }
}

@Composable
private fun ImportSourceCard(
    icon: ImageVector,
    title: String,
    detail: String,
    actionLabel: String,
    onClick: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(icon = icon, size = 40.dp)
            Spacer(Modifier.weight(1f))
        }
        Text(title, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
        Text(detail, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
        GhostButton(text = actionLabel, icon = Icons.Rounded.FileDownload, onClick = onClick)
    }
}
