package com.lifeos.hub.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FolderShared
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.BuildConfig
import com.lifeos.hub.core.design.AccentPalettes
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassChip
import com.lifeos.hub.core.design.GlassDivider
import com.lifeos.hub.core.design.GhostButton
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.LifeOsMark
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.ScreenHeader
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.model.AccentPalette
import com.lifeos.hub.data.model.AppearanceMode
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.Screen
import com.lifeos.hub.ui.components.ActionRow
import com.lifeos.hub.ui.components.BottomNavSpace
import com.lifeos.hub.ui.components.GlassTextField
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.components.LifeOsSwitch
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.sheets.BudgetSheet
import com.lifeos.hub.ui.sheets.PassphraseSheet
import com.lifeos.hub.ui.vm.SettingsState
import com.lifeos.hub.ui.vm.SettingsViewModel

@Composable
fun SettingsScreen(
    container: AppContainer,
    messenger: Messenger,
    onBack: () -> Unit,
    onOpenImport: () -> Unit,
    onOpenNotes: () -> Unit,
) {
    val vm: SettingsViewModel = lifeOsViewModel { SettingsViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current
    var name by remember(state.settings.userName) { mutableStateOf(state.settings.userName) }
    var passphraseDraft by remember { mutableStateOf("") }
    var showBudget by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<Uri?>(null) }
    var showPassphrase by remember { mutableStateOf(false) }
    val context = container.appContext

    LaunchedEffect(state.message) {
        state.message?.let {
            messenger.show(it)
            vm.clearMessage()
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree(),
    ) { uri ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            vm.setDriveTree(uri.toString())
            messenger.show("Backup folder linked")
        }
    }

    val restorePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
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
        item { ScreenHeader(title = "Settings", subtitle = "Personal and local by default", onBack = onBack) }

        item { SectionHeader("You") }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(LocalLifeOsAccent.current.primary, LocalLifeOsAccent.current.secondary),
                                ),
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            state.settings.firstName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Display name", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            "Used for the greeting across the dashboard",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
                GlassTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = "Name",
                    leadingIcon = Icons.Rounded.Person,
                )
                if (name.trim() != state.settings.userName) {
                    GhostButton(
                        text = "Save name",
                        onClick = {
                            vm.setUserName(name)
                            messenger.show("Name updated")
                        },
                    )
                }
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Text("Appearance", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AppearanceMode.entries.forEach { mode ->
                        GlassChip(
                            text = mode.label,
                            selected = state.settings.appearance == mode,
                            onClick = { vm.setAppearance(mode) },
                        )
                    }
                }
                GlassDivider()
                Text("Accent", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    AccentPalettes.forEach { palette ->
                        val selected = state.settings.palette == palette.key
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(palette.gradient))
                                    .border(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) Color.White else colors.strokeBottom,
                                        CircleShape,
                                    )
                                    .clickable { vm.setPalette(palette.key) },
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                palette.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) colors.textPrimary else colors.textTertiary,
                            )
                        }
                    }
                }
            }
        }

        item { SectionHeader("Rhythm") }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconTile(Icons.Rounded.Bolt, size = 36.dp, tint = colors.fitness)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Weekly workout target", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text("Drives the fitness ring and week card", style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        StepButton("−") { vm.setWeeklyTarget(state.settings.weeklyWorkoutTarget - 1) }
                        Text(
                            "${state.settings.weeklyWorkoutTarget}",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        )
                        StepButton("+") { vm.setWeeklyTarget(state.settings.weeklyWorkoutTarget + 1) }
                    }
                }
                GlassDivider()
                SwitchRow(
                    title = "Show completed reminders",
                    subtitle = "Completed items appear in their own section",
                    checked = state.settings.showCompletedTasks,
                    onCheckedChange = vm::setShowCompleted,
                    icon = Icons.Rounded.TaskAlt,
                )
                SwitchRow(
                    title = "Propose reminder handoffs",
                    subtitle = "Adds approvals for tasks you send to Todo Planner",
                    checked = state.settings.autoProposeReminders,
                    onCheckedChange = vm::setAutoPropose,
                    icon = Icons.Rounded.VerifiedUser,
                )
                SwitchRow(
                    title = "AI assistant",
                    subtitle = "Optional, off by default — planned for a future release",
                    checked = state.settings.aiEnabled,
                    onCheckedChange = {
                        vm.setAiEnabled(false)
                        messenger.show("The AI assistant is not part of this release")
                    },
                    icon = Icons.Rounded.AutoAwesome,
                    enabled = false,
                )
            }
        }

        item { SectionHeader("Money") }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                ActionRow(
                    title = "Monthly budget",
                    subtitle = if (state.budgetCents > 0) {
                        Money.formatEur(state.budgetCents) + " · tracked locally"
                    } else {
                        "No budget set"
                    },
                    icon = Icons.Rounded.Payments,
                    iconTint = colors.expenses,
                    onClick = { showBudget = true },
                    trailing = {
                        Text("Edit", style = MaterialTheme.typography.labelLarge, color = LocalLifeOsAccent.current.primary)
                    },
                )
                ActionRow(
                    title = "Notes",
                    subtitle = "Local notes, exportable as Markdown",
                    icon = Icons.Rounded.Lock,
                    onClick = onOpenNotes,
                    trailing = {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textTertiary)
                    },
                )
            }
        }

        item { SectionHeader("Backup & restore") }
        item { BackupCard(state, vm, onChooseFolder = { folderPicker.launch(null) }, messenger, container) }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Text(
                    "Backups are written to the folder you choose, inside a LifeOS subfolder. " +
                        "They contain your reminders, expenses, shopping list, notes, portfolio and workouts.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
                GlassTextField(
                    value = passphraseDraft,
                    onValueChange = { passphraseDraft = it },
                    label = if (state.settings.backupPassphrase != null) "Change passphrase" else "Backup passphrase",
                    leadingIcon = Icons.Rounded.Key,
                    keyboardType = KeyboardType.Password,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GhostButton(
                        text = "Save passphrase",
                        onClick = {
                            vm.setPassphrase(passphraseDraft)
                            passphraseDraft = ""
                            messenger.show("Passphrase updated")
                        },
                    )
                    if (state.settings.backupPassphrase != null) {
                        GhostButton(
                            text = "Clear",
                            onClick = {
                                vm.setPassphrase(null)
                                messenger.show("Passphrase cleared — exports will be plain JSON")
                            },
                        )
                    }
                }
                SwitchRow(
                    title = "Encrypt backups",
                    subtitle = "AES-GCM with PBKDF2 key derivation",
                    checked = state.settings.encryptBackups,
                    onCheckedChange = vm::setEncrypt,
                    icon = Icons.Rounded.Lock,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    GradientButton(
                        text = "Backup now",
                        icon = Icons.Rounded.CloudUpload,
                        modifier = Modifier.weight(1f),
                        enabled = !state.busy,
                        onClick = { vm.backupNow() },
                    )
                    GhostButton(
                        text = "Restore",
                        icon = Icons.Rounded.Restore,
                        onClick = { restorePicker.launch(arrayOf("*/*")) },
                    )
                }
                GhostButton(
                    text = "Export notes as Markdown",
                    icon = Icons.Rounded.FileDownload,
                    onClick = { vm.exportNotes() },
                )
            }
        }

        item { SectionHeader("Data") }
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                ActionRow(
                    title = "Import from your apps",
                    subtitle = "Form Fitness backup · Personal Expenses CSV · Shopping list JSON",
                    icon = Icons.Rounded.Backup,
                    onClick = onOpenImport,
                    trailing = {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = colors.textTertiary)
                    },
                )
                GlassDivider()
                Row(verticalAlignment = Alignment.CenterVertically) {
                    LifeOsMark(size = 26.dp)
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("LifeOS ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                        Text(
                            "Local-first · no account · no telemetry",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.textSecondary,
                        )
                    }
                }
            }
        }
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

    if (showPassphrase && pendingRestore != null) {
        PassphraseSheet(
            title = "Restore backup",
            subtitle = "Enter the passphrase, or leave blank for a plain backup",
            onDismiss = {
                showPassphrase = false
                pendingRestore = null
            },
            onConfirm = { passphrase ->
                val uri = pendingRestore
                if (uri != null) {
                    vm.restoreFrom(uri, passphrase.ifBlank { null })
                }
                pendingRestore = null
            },
        )
    }
}

@Composable
private fun StepButton(label: String, onClick: () -> Unit) {
    val colors = LocalLifeOsColors.current
    Box(
        modifier = Modifier
            .size(30.dp)
            .clip(CircleShape)
            .background(colors.glassHighlight)
            .border(1.dp, colors.strokeBottom, CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    enabled: Boolean = true,
) {
    val colors = LocalLifeOsColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 6.dp)) {
        IconTile(icon = icon, size = 34.dp, tint = if (enabled) colors.services else colors.textTertiary)
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, color = if (enabled) colors.textPrimary else colors.textSecondary)
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = colors.textTertiary)
        }
        LifeOsSwitch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun BackupCard(
    state: SettingsState,
    vm: SettingsViewModel,
    onChooseFolder: () -> Unit,
    messenger: Messenger,
    container: AppContainer,
) {
    val colors = LocalLifeOsColors.current
    GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconTile(Icons.Rounded.FolderShared, size = 38.dp, tint = colors.services)
            Spacer(Modifier.width(11.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text("Backup folder", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                Text(
                    if (state.settings.driveTreeUri != null) {
                        "Linked · LifeOS folder inside your selection"
                    } else {
                        "Not linked yet — pick a Drive or device folder"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.textSecondary,
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GradientButton(
                text = if (state.settings.driveTreeUri == null) "Choose folder" else "Change folder",
                icon = Icons.Rounded.FolderShared,
                onClick = onChooseFolder,
            )
            if (state.settings.lastBackupAt != null) {
                Column(modifier = Modifier.padding(top = 6.dp)) {
                    Text(
                        "Last backup",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textTertiary,
                    )
                    Text(
                        Dates.relativeDayLabel(
                            Dates.localDate(
                                java.time.Instant.ofEpochMilli(state.settings.lastBackupAt!!),
                                container.clock.zone,
                            ),
                            Dates.localDate(container.clock.instant(), container.clock.zone),
                        ),
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.textSecondary,
                    )
                }
            }
        }
    }
}
