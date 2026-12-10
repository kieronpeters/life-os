package com.lifeos.hub.ui

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.lifeos.hub.core.design.AuroraBackdrop
import com.lifeos.hub.core.design.LifeOsMark
import com.lifeos.hub.core.design.LifeOsTheme
import com.lifeos.hub.core.design.LocalLifeOsColors
import com.lifeos.hub.data.model.AppearanceMode
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.ui.components.BottomGlassNav
import com.lifeos.hub.ui.screens.ApprovalsScreen
import com.lifeos.hub.ui.screens.DashboardScreen
import com.lifeos.hub.ui.screens.ExpensesScreen
import com.lifeos.hub.ui.screens.FitnessScreen
import com.lifeos.hub.ui.screens.ImportScreen
import com.lifeos.hub.ui.screens.MyDayScreen
import com.lifeos.hub.ui.screens.NotesScreen
import com.lifeos.hub.ui.screens.OnboardingScreen
import com.lifeos.hub.ui.screens.PortfolioScreen
import com.lifeos.hub.ui.screens.ServicesScreen
import com.lifeos.hub.ui.screens.SettingsScreen
import com.lifeos.hub.ui.screens.ShoppingScreen
import com.lifeos.hub.ui.screens.SyncScreen

@Composable
fun LifeOsRoot(container: AppContainer) {
    val settings by container.settings.settings.collectAsState()
    val ready by container.ready.collectAsState()
    val systemDark = isSystemInDarkTheme()
    val dark = when (settings.appearance) {
        AppearanceMode.DARK -> true
        AppearanceMode.LIGHT -> false
        AppearanceMode.SYSTEM -> systemDark
    }

    ApplySystemBarAppearance(dark = dark)

    LifeOsTheme(mode = settings.appearance, palette = settings.palette) {
        AuroraBackdrop {
            when {
                !ready -> BootScreen()
                !settings.onboardingComplete -> {
                    val messenger = remember { Messenger() }
                    Box(Modifier.fillMaxSize()) {
                        OnboardingScreen(
                            container = container,
                            messenger = messenger,
                            onFinished = { },
                        )
                        MessageHost(messenger = messenger, bottomPadding = 24.dp)
                    }
                }

                else -> AppShell(container = container)
            }
        }
    }
}

@Composable
private fun AppShell(container: AppContainer) {
    val navigator = remember { AppNavigator() }
    val messenger = remember { Messenger() }
    val pendingApprovals by container.proposals.pendingCount.collectAsState(initial = 0)
    val snackbarHost = remember { SnackbarHostState() }
    val colors = LocalLifeOsColors.current
    val showNav = tabFor(navigator.current) != null

    LaunchedEffect(messenger.id) {
        messenger.message?.let { message ->
            snackbarHost.showSnackbar(message)
            messenger.consume()
        }
    }

    BackHandler(enabled = navigator.canGoBack) { navigator.back() }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = navigator.current,
            transitionSpec = {
                fadeIn(tween(220)) togetherWith fadeOut(tween(160))
            },
            label = "screen",
        ) { screen ->
            when (screen) {
                Screen.Dashboard -> DashboardScreen(
                    container = container,
                    navigator = navigator,
                    messenger = messenger,
                )

                Screen.Day -> MyDayScreen(
                    container = container,
                    messenger = messenger,
                    onOpenSettings = { navigator.open(Screen.Settings) },
                )

                Screen.Services -> ServicesScreen(
                    container = container,
                    messenger = messenger,
                )

                Screen.Sync -> SyncScreen(
                    container = container,
                    messenger = messenger,
                    onOpenApprovals = { navigator.open(Screen.Approvals) },
                )

                Screen.Fitness -> FitnessScreen(
                    container = container,
                    messenger = messenger,
                    onBack = { navigator.back() },
                )

                Screen.Expenses -> ExpensesScreen(
                    container = container,
                    messenger = messenger,
                    onBack = { navigator.back() },
                )

                Screen.Shopping -> ShoppingScreen(
                    container = container,
                    messenger = messenger,
                    onBack = { navigator.back() },
                )

                Screen.Portfolio -> PortfolioScreen(
                    container = container,
                    messenger = messenger,
                    onBack = { navigator.back() },
                )

                Screen.Notes -> NotesScreen(
                    container = container,
                    messenger = messenger,
                    onBack = { navigator.back() },
                )

                Screen.Approvals -> ApprovalsScreen(
                    container = container,
                    messenger = messenger,
                    onBack = { navigator.back() },
                )

                Screen.Settings -> SettingsScreen(
                    container = container,
                    messenger = messenger,
                    onBack = { navigator.back() },
                    onOpenImport = { navigator.open(Screen.Import) },
                    onOpenNotes = { navigator.open(Screen.Notes) },
                )

                Screen.Import -> ImportScreen(
                    container = container,
                    messenger = messenger,
                    onBack = { navigator.back() },
                )
            }
        }

        if (showNav) {
            BottomGlassNav(
                active = navigator.activeTab,
                pendingApprovals = pendingApprovals,
                onSelect = navigator::selectTab,
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        SnackbarHost(
            hostState = snackbarHost,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (showNav) 96.dp else 24.dp, start = 18.dp, end = 18.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.navTint,
                contentColor = colors.textPrimary,
                actionColor = com.lifeos.hub.core.design.LocalLifeOsAccent.current.primary,
            )
        }
    }
}

@Composable
private fun MessageHost(messenger: Messenger, bottomPadding: androidx.compose.ui.unit.Dp) {
    val host = remember { SnackbarHostState() }
    val colors = LocalLifeOsColors.current
    LaunchedEffect(messenger.id) {
        messenger.message?.let {
            host.showSnackbar(it)
            messenger.consume()
        }
    }
    Box(Modifier.fillMaxSize()) {
        SnackbarHost(
            hostState = host,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = bottomPadding, start = 18.dp, end = 18.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RoundedCornerShape(18.dp),
                containerColor = colors.navTint,
                contentColor = colors.textPrimary,
            )
        }
    }
}

@Composable
private fun BootScreen() {
    val colors = LocalLifeOsColors.current
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(32.dp),
        ) {
            LifeOsMark(size = 64.dp)
            Spacer(Modifier.height(18.dp))
            Text(
                text = "LifeOS",
                style = MaterialTheme.typography.displayMedium,
                color = colors.textPrimary,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Bringing your day together",
                style = MaterialTheme.typography.bodyLarge,
                color = colors.textSecondary,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun ApplySystemBarAppearance(dark: Boolean) {
    val view = LocalView.current
    SideEffect {
        val window = (view.context as? Activity)?.window ?: return@SideEffect
        val controller = WindowCompat.getInsetsController(window, view)
        controller.isAppearanceLightStatusBars = !dark
        controller.isAppearanceLightNavigationBars = !dark
    }
}
