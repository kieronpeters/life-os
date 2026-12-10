package com.lifeos.hub.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Money
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.VerifiedUser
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.EmptyGlassState
import com.lifeos.hub.core.design.GhostButton
import com.lifeos.hub.core.design.GlassCard
import com.lifeos.hub.core.design.GlassChip
import com.lifeos.hub.core.design.GlassDivider
import com.lifeos.hub.core.design.GradientButton
import com.lifeos.hub.core.design.LifeOsMark
import com.lifeos.hub.core.design.LocalLifeOsAccent
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.core.design.SectionHeader
import com.lifeos.hub.data.local.ServiceEntity
import com.lifeos.hub.data.model.ServiceStatus
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.Messenger
import com.lifeos.hub.ui.components.GlassTextField
import com.lifeos.hub.ui.components.IconTile
import com.lifeos.hub.ui.components.serviceIcon
import com.lifeos.hub.ui.components.serviceStatusLine
import com.lifeos.hub.ui.components.serviceTint
import com.lifeos.hub.ui.lifeOsViewModel
import com.lifeos.hub.ui.vm.ImportViewModel
import com.lifeos.hub.ui.vm.OnboardingState
import com.lifeos.hub.ui.vm.OnboardingViewModel

@Composable
fun OnboardingScreen(
    container: AppContainer,
    messenger: Messenger,
    onFinished: () -> Unit,
) {
    val vm: OnboardingViewModel = lifeOsViewModel { OnboardingViewModel(container) }
    val importVm: ImportViewModel = lifeOsViewModel { ImportViewModel(container) }
    val state by vm.state.collectAsStateWithLifecycle()
    val importState by importVm.state.collectAsStateWithLifecycle()
    val colors = LocalLifeOsColors.current

    LaunchedEffect(state.message) {
        state.message?.let {
            messenger.show(it)
            vm.clearMessage()
        }
    }
    LaunchedEffect(importState.message) {
        importState.message?.let {
            messenger.show(it)
            importVm.clearMessage()
        }
    }
    LaunchedEffect(state.finishing) {
        if (!state.finishing && container.settings.settings.value.onboardingComplete) onFinished()
    }

    val expensesPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(importVm::importExpenses)
    }
    val shoppingPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(importVm::importShopping)
    }
    val fitnessPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let(importVm::importFitness)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 22.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            LifeOsMark(size = 34.dp)
            Spacer(Modifier.width(10.dp))
            Text("LifeOS", style = MaterialTheme.typography.headlineSmall, color = colors.textPrimary)
            Spacer(Modifier.weight(1f))
            Text(
                "${state.step + 1} of 3",
                style = MaterialTheme.typography.labelLarge,
                color = colors.textTertiary,
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(3) { index ->
                Box(
                    modifier = Modifier
                        .height(4.dp)
                        .weight(1f)
                        .clip(RoundedCornerShape(100))
                        .background(
                            if (index <= state.step) {
                                Brush.horizontalGradient(
                                    listOf(LocalLifeOsAccent.current.primaryBright, LocalLifeOsAccent.current.primary),
                                )
                            } else {
                                Brush.horizontalGradient(listOf(colors.textPrimary.copy(alpha = 0.12f), colors.textPrimary.copy(alpha = 0.12f)))
                            },
                        ),
                )
            }
        }

        AnimatedContent(
            targetState = state.step,
            transitionSpec = {
                if (targetState > initialState) {
                    (slideInHorizontally { it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { -it / 4 } + fadeOut())
                } else {
                    (slideInHorizontally { -it / 4 } + fadeIn()) togetherWith
                        (slideOutHorizontally { it / 4 } + fadeOut())
                }
            },
            label = "onboarding-step",
            modifier = Modifier.weight(1f),
        ) { step ->
            when (step) {
                0 -> WelcomeStep(
                    state = state,
                    onNameChange = vm::setName,
                    onNext = vm::next,
                    onSkip = { vm.finish() },
                )
                1 -> ConnectStep(
                    state = state,
                    onToggle = vm::toggleLink,
                    onScan = vm::scan,
                    onSkip = vm::next,
                    onNext = vm::next,
                )

                else -> ImportStep(
                    reports = importState.reports,
                    onExpenses = { expensesPicker.launch(arrayOf("text/csv", "text/plain", "text/*")) },
                    onShopping = { shoppingPicker.launch(arrayOf("application/json", "text/*")) },
                    onFitness = { fitnessPicker.launch(arrayOf("application/json", "text/*")) },
                    onSkip = { vm.finish() },
                    onFinish = { vm.finish() },
                    finishing = state.finishing,
                )
            }
        }
    }
}

@Composable
private fun WelcomeStep(
    state: OnboardingState,
    onNameChange: (String) -> Unit,
    onNext: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(32.dp))
                .background(
                    Brush.linearGradient(
                        listOf(
                            LocalLifeOsAccent.current.primary.copy(alpha = 0.35f),
                            colors.fitness.copy(alpha = 0.16f),
                        ),
                    ),
                )
                .border(1.dp, colors.strokeTop, RoundedCornerShape(32.dp)),
            contentAlignment = Alignment.Center,
        ) {
            LifeOsMark(size = 62.dp)
        }
        Text(
            "Welcome to\nLifeOS",
            style = MaterialTheme.typography.displayMedium,
            color = colors.textPrimary,
            textAlign = TextAlign.Center,
        )
        Text(
            "Bring your apps, services and daily life together in one place.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
            textAlign = TextAlign.Center,
        )
        GlassTextField(
            value = state.name,
            onValueChange = onNameChange,
            label = "What should we call you?",
            placeholder = "Alex",
        )
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
            FeatureLine(Icons.Rounded.AutoAwesome, "A unified glass dashboard")
            FeatureLine(Icons.Rounded.Lock, "Local-first storage, offline by default")
            FeatureLine(Icons.Rounded.VerifiedUser, "Cross-app updates only with your approval")
        }
        GradientButton(
            text = "Get started",
            modifier = Modifier.fillMaxWidth(),
            onClick = onNext,
        )
        TextButtonRow("Skip setup and explore", onSkip)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ConnectStep(
    state: OnboardingState,
    onToggle: (ServiceEntity) -> Unit,
    onScan: () -> Unit,
    onSkip: () -> Unit,
    onNext: () -> Unit,
) {
    val colors = LocalLifeOsColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Connect a service", style = MaterialTheme.typography.displayMedium, color = colors.textPrimary)
        Text(
            "Link your accounts and apps. You can skip any step and add it later.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(2.dp))
        state.services.filter { it.id != "assistant" }.forEach { service ->
            ServiceToggleRow(service = service, onToggle = { onToggle(service) })
        }
        GhostButton(text = if (state.scanning) "Scanning…" else "Scan installed services", icon = Icons.Rounded.Refresh, onClick = onScan)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(text = "Skip", onClick = onSkip)
        }
        GradientButton(text = "Continue", modifier = Modifier.fillMaxWidth(), onClick = onNext)
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ServiceToggleRow(service: ServiceEntity, onToggle: () -> Unit) {
    val colors = LocalLifeOsColors.current
    val connected = ServiceStatus.fromKey(service.status) == ServiceStatus.CONNECTED
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(colors.glassHighlight)
            .border(1.dp, colors.strokeBottom, RoundedCornerShape(18.dp))
            .clickable(onClick = onToggle)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconTile(
            icon = serviceIcon(service.id),
            size = 36.dp,
            tint = serviceTint(service.id, colors),
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(service.name, style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
            Text(
                serviceStatusLine(service.id, service.detected, service.packageName),
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
            )
        }
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(if (connected) LocalLifeOsAccent.current.primary else Color.Transparent)
                .border(
                    1.5.dp,
                    if (connected) LocalLifeOsAccent.current.primary else colors.textTertiary,
                    CircleShape,
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (connected) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(15.dp))
            }
        }
    }
}

@Composable
private fun ImportStep(
    reports: List<com.lifeos.hub.sync.imports.ImportReport>,
    onExpenses: () -> Unit,
    onShopping: () -> Unit,
    onFitness: () -> Unit,
    onSkip: () -> Unit,
    onFinish: () -> Unit,
    finishing: Boolean,
) {
    val colors = LocalLifeOsColors.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Import data", style = MaterialTheme.typography.displayMedium, color = colors.textPrimary)
        Text(
            "Import your existing data from Form Fitness, or skip and add it later.",
            style = MaterialTheme.typography.bodyLarge,
            color = colors.textSecondary,
        )
        Spacer(Modifier.height(4.dp))
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(14.dp)) {
            ImportTickRow("Workouts and plans", Icons.Rounded.FitnessCenter, onFitness)
            GlassDivider()
            ImportTickRow("Recent activity and progress", Icons.Rounded.Money, onExpenses)
            GlassDivider()
            ImportTickRow("Exercise library and shopping list", Icons.Rounded.ShoppingCart, onShopping)
        }
        if (reports.isNotEmpty()) {
            SectionHeader("Imported so far")
            reports.forEach { report ->
                Text(
                    "· ${report.message}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.success,
                )
            }
        }
        Text(
            "Files are read where they are. Nothing is uploaded, and you can import again from Settings.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.textTertiary,
        )
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton(text = "Skip", onClick = onSkip)
            GradientButton(
                text = if (finishing) "Opening…" else "Import and continue",
                icon = Icons.Rounded.CloudUpload,
                modifier = Modifier.weight(1f),
                enabled = !finishing,
                onClick = onFinish,
            )
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun ImportTickRow(label: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = LocalLifeOsColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        IconTile(icon = icon, size = 32.dp, tint = colors.fitness)
        Spacer(Modifier.width(10.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = colors.textPrimary, modifier = Modifier.weight(1f))
        Text(
            "Choose file",
            style = MaterialTheme.typography.labelLarge,
            color = LocalLifeOsAccent.current.primary,
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .clickable(onClick = onClick)
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun FeatureLine(icon: ImageVector, text: String) {
    val colors = LocalLifeOsColors.current
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 3.dp)) {
        Icon(icon, contentDescription = null, tint = LocalLifeOsAccent.current.primary, modifier = Modifier.size(17.dp))
        Spacer(Modifier.width(9.dp))
        Text(text, style = MaterialTheme.typography.bodyMedium, color = colors.textSecondary)
    }
}

@Composable
private fun TextButtonRow(text: String, onClick: () -> Unit) {
    val colors = LocalLifeOsColors.current
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 6.dp),
    ) {
        Text(
            text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = colors.textTertiary,
            fontSize = 13.sp,
        )
    }
}
