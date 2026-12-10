package com.lifeos.hub.sync

import android.net.Uri
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.data.model.ShoppingStatus
import com.lifeos.hub.data.model.SyncOutcome
import com.lifeos.hub.data.repository.ExpenseRepository
import com.lifeos.hub.data.repository.FitnessRepository
import com.lifeos.hub.data.repository.PortfolioRepository
import com.lifeos.hub.data.repository.ShoppingRepository
import com.lifeos.hub.data.repository.TaskRepository
import com.lifeos.hub.data.settings.SettingsStore
import com.lifeos.hub.domain.PortfolioMath
import com.lifeos.hub.integration.CompanionBridge
import com.lifeos.hub.sync.backup.DriveBackupWriter
import java.time.Clock
import kotlinx.coroutines.flow.first

/**
 * The service-specific halves of a sync pass. Each connector is deliberately small
 * and does exactly one thing, so a failure in one integration cannot stop another.
 */

/** Reminders: verifies the local mirror and reports the day's load. */
class RemindersConnector(
    private val tasks: TaskRepository,
    private val bridge: CompanionBridge,
    private val clock: Clock,
) : SyncConnector {
    override val serviceId: String = ServiceCatalog.REMINDERS
    override val requiresNetwork: Boolean = false

    override suspend fun run(context: SyncContext): ConnectorOutcome {
        val all = tasks.all.first()
        val today = Dates.localDate(context.now, clock.zone)
        val dueToday = com.lifeos.hub.domain.TaskGrouping.todayTasks(all, today, clock.zone)
        val open = all.count { !it.isDone }
        val overdue = com.lifeos.hub.domain.TaskGrouping.overdue(all, today, clock.zone).size
        val app = ServiceCatalog.byId(serviceId)?.packageName
        val installed = app != null && bridge.isInstalled(app)
        val message = buildString {
            append("$open open reminders")
            if (dueToday.isNotEmpty()) append(" · ${dueToday.size} due today")
            if (overdue > 0) append(" · $overdue overdue")
            append(if (installed) " · app detected" else " · local mirror")
        }
        return ConnectorOutcome(SyncOutcome.SUCCESS, changes = 0, message = message)
    }
}

/** Fitness: reports the plan for today and repairs any session totals that drift. */
class FitnessConnector(
    private val fitness: FitnessRepository,
    private val clock: Clock,
) : SyncConnector {
    override val serviceId: String = ServiceCatalog.FITNESS
    override val requiresNetwork: Boolean = false

    override suspend fun run(context: SyncContext): ConnectorOutcome {
        val repaired = fitness.repairSessionTotals()
        val today = Dates.localDate(context.now, clock.zone)
        val weekStart = Dates.startOfWeek(today)
        val sessions = fitness.weekSessions(weekStart)
        val workout = fitness.todayWorkout(today)
        val message = buildString {
            if (workout != null) {
                append("${workout.name} planned")
                append(" · ${workout.exerciseCount} exercises")
            } else {
                append("Rest day")
            }
            append(" · ${sessions.size} sessions this week")
            if (repaired > 0) append(" · $repaired totals repaired")
        }
        return ConnectorOutcome(SyncOutcome.SUCCESS, changes = repaired, message = message)
    }
}

/** Expenses: refreshes the month totals shown across the app. */
class ExpensesConnector(
    private val expenses: ExpenseRepository,
    private val clock: Clock,
) : SyncConnector {
    override val serviceId: String = ServiceCatalog.EXPENSES
    override val requiresNetwork: Boolean = false

    override suspend fun run(context: SyncContext): ConnectorOutcome {
        val today = Dates.localDate(context.now, clock.zone)
        val spent = expenses.monthSpent(today)
        val budget = expenses.projectBudget()
        val message = if (budget > 0) {
            "${Money.formatEur(spent)} of ${Money.formatEur(budget)} this month"
        } else {
            "${Money.formatEur(spent)} tracked this month"
        }
        return ConnectorOutcome(SyncOutcome.SUCCESS, changes = 0, message = message)
    }
}

/** Shopping: mirrors the list state and reports what is still to buy. */
class ShoppingConnector(
    private val shopping: ShoppingRepository,
) : SyncConnector {
    override val serviceId: String = ServiceCatalog.SHOPPING
    override val requiresNetwork: Boolean = false

    override suspend fun run(context: SyncContext): ConnectorOutcome {
        val items = shopping.all.first()
        val open = items.count { ShoppingStatus.fromKey(it.status) == ShoppingStatus.TO_BUY }
        val message = if (items.isEmpty()) {
            "List is empty"
        } else {
            "${items.size} items · $open to buy"
        }
        return ConnectorOutcome(SyncOutcome.SUCCESS, changes = 0, message = message)
    }
}

/** Brokers: takes a fresh valuation snapshot so the trend chart stays current. */
class BrokerConnector(
    private val serviceIdOverride: String,
    private val portfolio: PortfolioRepository,
) : SyncConnector {
    override val serviceId: String = serviceIdOverride
    override val requiresNetwork: Boolean = false

    override suspend fun run(context: SyncContext): ConnectorOutcome {
        val holdings = portfolio.holdings()
        val totals = PortfolioMath.totals(holdings)
        val inserted = portfolio.takeSnapshot(force = true, note = "Sync snapshot")
        val message = if (holdings.isEmpty()) {
            "No positions yet — import a snapshot from the broker app"
        } else {
            "${HoldingsSummary.describe(holdings)} · ${Money.formatEur(totals.totalCents)} snapshot" +
                if (inserted) " taken" else " unchanged"
        }
        return ConnectorOutcome(SyncOutcome.SUCCESS, changes = if (inserted) 1 else 0, message = message)
    }
}

/** Google: confirms the calendar handoff is available. */
class GoogleConnector(
    private val bridge: CompanionBridge,
) : SyncConnector {
    override val serviceId: String = ServiceCatalog.GOOGLE
    override val requiresNetwork: Boolean = true

    override suspend fun run(context: SyncContext): ConnectorOutcome {
        val installed = bridge.isInstalled("com.google.android.calendar")
        return if (installed) {
            ConnectorOutcome(SyncOutcome.SUCCESS, 0, "Calendar handoff ready")
        } else {
            ConnectorOutcome(
                SyncOutcome.NEEDS_ATTENTION,
                0,
                "No calendar app installed — approved events stay queued",
            )
        }
    }
}

/** Drive: writes the encrypted backup into the folder the user picked. */
class DriveConnector(
    private val writer: DriveBackupWriter,
    private val settings: SettingsStore,
    private val clock: Clock,
) : SyncConnector {
    override val serviceId: String = ServiceCatalog.DRIVE
    override val requiresNetwork: Boolean = true

    override suspend fun run(context: SyncContext): ConnectorOutcome {
        val current = settings.settings.value
        val tree = current.driveTreeUri?.takeIf { it.isNotBlank() }
            ?: return ConnectorOutcome(
                SyncOutcome.NEEDS_ATTENTION,
                0,
                "Choose a backup folder in Settings to enable Drive backups",
            )
        val encrypt = current.encryptBackups
        if (encrypt && current.backupPassphrase.isNullOrBlank()) {
            return ConnectorOutcome(
                SyncOutcome.NEEDS_ATTENTION,
                0,
                "Set a backup passphrase in Settings to encrypt Drive backups",
            )
        }
        val result = writer.write(
            treeUri = Uri.parse(tree),
            encrypt = encrypt,
            passphrase = current.backupPassphrase,
        )
        settings.update { it.copy(lastBackupAt = clock.millis()) }
        return ConnectorOutcome(
            SyncOutcome.SUCCESS,
            changes = 1,
            message = "${if (result.encrypted) "Encrypted" else "Plain"} backup written · ${result.bytes / 1024} KB",
        )
    }
}

private object HoldingsSummary {
    fun describe(holdings: List<com.lifeos.hub.data.local.HoldingEntity>): String {
        val providers = holdings.map { PortfolioMath.providerLabel(it.providerKey) }.distinct()
        return providers.joinToString(" + ")
    }
}
