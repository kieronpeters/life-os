package com.lifeos.hub.sync

import com.lifeos.hub.data.model.ServiceKind
import com.lifeos.hub.data.model.ServiceStatus

/**
 * A service LifeOS can link to. The catalogue is static because the integrations
 * themselves are compiled in; discovery only decides whether the companion app is
 * present on this device.
 */
data class ServiceDefinition(
    val id: String,
    val name: String,
    val kind: ServiceKind,
    val packageName: String?,
    val detail: String,
    val capabilities: List<String>,
    val defaultStatus: ServiceStatus,
    val position: Int,
    val accountLabel: String? = null,
    val requiresNetwork: Boolean = false,
) {
    val shortLabel: String
        get() = when (id) {
            "fitness" -> "Fitness"
            "expenses" -> "Expenses"
            "reminders" -> "Reminders"
            "shopping" -> "Shopping"
            "google" -> "Google"
            "drive" -> "Drive"
            "xtb" -> "XTB"
            "revolut" -> "Revolut"
            "assistant" -> "Assistant"
            else -> name
        }
}

/**
 * The services surfaced in the discovery screen and the sync engine.
 *
 * These mirror the projects LifeOS is built from: Form Fitness, Personal Expenses,
 * Todo Planner (Reminders), My Shopping List, plus the Google/Drive and broker
 * surfaces described in the product brief.
 */
object ServiceCatalog {

    const val FITNESS = "fitness"
    const val EXPENSES = "expenses"
    const val REMINDERS = "reminders"
    const val SHOPPING = "shopping"
    const val GOOGLE = "google"
    const val DRIVE = "drive"
    const val XTB = "xtb"
    const val REVOLUT = "revolut"
    const val ASSISTANT = "assistant"

    val all: List<ServiceDefinition> = listOf(
        ServiceDefinition(
            id = FITNESS,
            name = "Form Fitness",
            kind = ServiceKind.COMPANION_APP,
            packageName = "com.kieronpeters.form",
            detail = "Workouts, programmes and progress from your training app.",
            capabilities = listOf("Workout plans", "Session logs", "Progress"),
            defaultStatus = ServiceStatus.CONNECTED,
            position = 0,
        ),
        ServiceDefinition(
            id = EXPENSES,
            name = "Personal Expenses",
            kind = ServiceKind.COMPANION_APP,
            packageName = "com.personalexpenses.tracker",
            detail = "Transactions, categories and budgets, with CSV export.",
            capabilities = listOf("Transactions", "Budgets", "CSV import"),
            defaultStatus = ServiceStatus.CONNECTED,
            position = 1,
        ),
        ServiceDefinition(
            id = REMINDERS,
            name = "Todo Planner",
            kind = ServiceKind.COMPANION_APP,
            packageName = "com.todoplanner",
            detail = "Reminders with due dates, labels and attachments.",
            capabilities = listOf("Reminders", "Due dates", "Labels"),
            defaultStatus = ServiceStatus.CONNECTED,
            position = 2,
        ),
        ServiceDefinition(
            id = SHOPPING,
            name = "My Shopping List",
            kind = ServiceKind.COMPANION_APP,
            packageName = "io.github.kieronpeters.shoppinglist",
            detail = "An offline-first shopping list with quantities and statuses.",
            capabilities = listOf("List items", "Quantities", "Statuses"),
            defaultStatus = ServiceStatus.CONNECTED,
            position = 3,
        ),
        ServiceDefinition(
            id = GOOGLE,
            name = "Google services",
            kind = ServiceKind.GOOGLE,
            packageName = "com.google.android.calendar",
            detail = "Calendar events and Google account handoff. Read access is never assumed.",
            capabilities = listOf("Calendar handoff", "Account"),
            defaultStatus = ServiceStatus.CONNECTED,
            position = 4,
            accountLabel = "Calendar handoff",
            requiresNetwork = true,
        ),
        ServiceDefinition(
            id = DRIVE,
            name = "Google Drive",
            kind = ServiceKind.STORAGE,
            packageName = "com.google.android.apps.docs",
            detail = "Choose a LifeOS folder for encrypted backups and note exports.",
            capabilities = listOf("Encrypted backup", "Restore", "Notes export"),
            defaultStatus = ServiceStatus.DISCONNECTED,
            position = 5,
            requiresNetwork = true,
        ),
        ServiceDefinition(
            id = XTB,
            name = "XTB",
            kind = ServiceKind.BROKER,
            packageName = null,
            detail = "Portfolio positions and daily snapshots. Manual import, no trading.",
            capabilities = listOf("Positions", "Snapshots"),
            defaultStatus = ServiceStatus.CONNECTED,
            position = 6,
            accountLabel = "Invest account",
            requiresNetwork = true,
        ),
        ServiceDefinition(
            id = REVOLUT,
            name = "Revolut",
            kind = ServiceKind.BROKER,
            packageName = null,
            detail = "Cash, ETF and crypto balances rolled into the same portfolio view.",
            capabilities = listOf("Balances", "Snapshots"),
            defaultStatus = ServiceStatus.CONNECTED,
            position = 7,
            accountLabel = "Personal account",
            requiresNetwork = true,
        ),
        ServiceDefinition(
            id = ASSISTANT,
            name = "LifeOS assistant",
            kind = ServiceKind.AI,
            packageName = null,
            detail = "Optional AI helper. Off by default; planned for a future release.",
            capabilities = listOf("Future feature"),
            defaultStatus = ServiceStatus.UNAVAILABLE,
            position = 8,
        ),
    )

    fun byId(id: String): ServiceDefinition? = all.firstOrNull { it.id == id }
}
