package com.lifeos.hub.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector

/** Every destination in the app. Root tabs are also reachable as screens. */
sealed interface Screen {
    data object Dashboard : Screen
    data object Day : Screen
    data object Services : Screen
    data object Sync : Screen
    data object Fitness : Screen
    data object Expenses : Screen
    data object Shopping : Screen
    data object Portfolio : Screen
    data object Notes : Screen
    data object Approvals : Screen
    data object Settings : Screen
    data object Import : Screen
}

enum class RootTab(
    val label: String,
    val icon: ImageVector,
    val screen: Screen,
) {
    DASHBOARD("Dashboard", Icons.Rounded.Home, Screen.Dashboard),
    DAY("My Day", Icons.Rounded.CalendarMonth, Screen.Day),
    SERVICES("Services", Icons.Rounded.GridView, Screen.Services),
    SYNC("Sync", Icons.Rounded.Sync, Screen.Sync),
}

/** Tab of the current screen, or null when the screen is a pushed detail. */
fun tabFor(screen: Screen): RootTab? =
    RootTab.entries.firstOrNull { it.screen == screen }

/**
 * A compact back-stack navigator. Only one screen is visible at a time; opening a
 * detail pushes it, back pops it, and choosing a tab resets the stack to that root.
 */
@Stable
class AppNavigator(initial: Screen = Screen.Dashboard) {

    var current: Screen by mutableStateOf(initial)
        private set

    var activeTab: RootTab by mutableStateOf(tabFor(initial) ?: RootTab.DASHBOARD)
        private set

    private val history = mutableStateListOf<Screen>()

    val canGoBack: Boolean get() = history.isNotEmpty()

    fun open(screen: Screen) {
        if (screen == current) return
        history.add(current)
        current = screen
        tabFor(screen)?.let { activeTab = it }
    }

    fun selectTab(tab: RootTab) {
        if (tab.screen == current) {
            history.clear()
            return
        }
        history.clear()
        current = tab.screen
        activeTab = tab
    }

    fun back(): Boolean {
        if (history.isEmpty()) return false
        current = history.removeAt(history.lastIndex)
        tabFor(current)?.let { activeTab = it }
        return true
    }

    fun resetTo(screen: Screen) {
        history.clear()
        current = screen
        tabFor(screen)?.let { activeTab = it }
    }
}

/** Lightweight message channel used in place of toasts. */
@Stable
class Messenger {
    var message: String? by mutableStateOf(null)
        private set
    var id: Int by mutableStateOf(0)
        private set

    fun show(text: String) {
        message = text
        id++
    }

    fun consume() {
        message = null
    }
}

/** Convenience for screens that need to open a detail destination. */
fun interface OpenScreen {
    fun invoke(screen: Screen)
}

@Composable
fun rememberNavigator(): AppNavigator = androidx.compose.runtime.remember { AppNavigator() }
