package com.lifeos.hub.di

import android.content.Context
import com.google.gson.Gson
import com.lifeos.hub.core.util.AndroidNetworkMonitor
import com.lifeos.hub.core.util.NetworkMonitor
import com.lifeos.hub.data.local.LifeOsDatabase
import com.lifeos.hub.data.local.SeedData
import com.lifeos.hub.data.repository.ExpenseRepository
import com.lifeos.hub.data.repository.FitnessRepository
import com.lifeos.hub.data.repository.NoteRepository
import com.lifeos.hub.data.repository.PortfolioRepository
import com.lifeos.hub.data.repository.ServiceRepository
import com.lifeos.hub.data.repository.ShoppingRepository
import com.lifeos.hub.data.repository.TaskRepository
import com.lifeos.hub.data.settings.AndroidSettingsStore
import com.lifeos.hub.data.settings.SettingsStore
import com.lifeos.hub.integration.AndroidCompanionBridge
import com.lifeos.hub.integration.CompanionBridge
import com.lifeos.hub.sync.BrokerConnector
import com.lifeos.hub.sync.DriveConnector
import com.lifeos.hub.sync.ExpensesConnector
import com.lifeos.hub.sync.FitnessConnector
import com.lifeos.hub.sync.GoogleConnector
import com.lifeos.hub.sync.RemindersConnector
import com.lifeos.hub.sync.RoomSyncLedger
import com.lifeos.hub.sync.ServiceCatalog
import com.lifeos.hub.sync.ShoppingConnector
import com.lifeos.hub.sync.SyncConnector
import com.lifeos.hub.sync.SyncEngine
import com.lifeos.hub.sync.ProposalService
import com.lifeos.hub.sync.backup.BackupService
import com.lifeos.hub.sync.backup.DriveBackupWriter
import com.lifeos.hub.sync.imports.ImportService
import java.time.Clock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * Manual dependency container. LifeOS is a single-module app, so a hand-wired
 * container keeps the graph explicit and avoids reflection-based DI.
 */
class AppContainer(private val context: Context) {

    val appContext: Context = context.applicationContext
    val clock: Clock = Clock.systemDefaultZone()
    val gson: Gson = Gson()
    val database: LifeOsDatabase = LifeOsDatabase.getInstance(context)
    val settings: SettingsStore = AndroidSettingsStore(context)
    val network: NetworkMonitor = AndroidNetworkMonitor(context)
    val bridge: CompanionBridge = AndroidCompanionBridge(context)
    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val tasks = TaskRepository(database.taskDao(), clock)
    val fitness = FitnessRepository(database.fitnessDao(), clock)
    val expenses = ExpenseRepository(database.expenseDao(), clock)
    val shopping = ShoppingRepository(database.shoppingDao(), clock)
    val portfolio = PortfolioRepository(database.portfolioDao(), clock)
    val services = ServiceRepository(database.serviceDao(), bridge, clock)
    val notes = NoteRepository(database.noteDao(), clock)
    val proposals = ProposalService(
        proposalDao = database.proposalDao(),
        syncDao = database.syncDao(),
        bridge = bridge,
        clock = clock,
        gson = gson,
    )
    val backup = BackupService(database, gson, clock)
    val driveWriter = DriveBackupWriter(context, backup)
    val imports = ImportService(database, clock)
    val history = com.lifeos.hub.data.repository.SyncHistoryRepository(database.syncDao())

    val connectors: List<SyncConnector> = listOf(
        RemindersConnector(tasks, bridge, clock),
        FitnessConnector(fitness, clock),
        ExpensesConnector(expenses, clock),
        ShoppingConnector(shopping),
        GoogleConnector(bridge),
        DriveConnector(driveWriter, settings, clock),
        BrokerConnector(ServiceCatalog.XTB, portfolio),
        BrokerConnector(ServiceCatalog.REVOLUT, portfolio),
    )

    val sync = SyncEngine(
        connectors = connectors,
        ledger = RoomSyncLedger(database.serviceDao(), database.syncDao()),
        network = network,
        clock = clock,
    )

    private val _ready = MutableStateFlow(false)
    val ready: StateFlow<Boolean> = _ready.asStateFlow()

    /** Seeds first-run content and reconciles the service catalogue once per process. */
    fun bootstrap() {
        scope.launch {
            runCatching {
                SeedData.seedIfEmpty(database, clock)
                services.ensureCatalog()
                if (settings.settings.value.firstLaunchAt == 0L) {
                    settings.update { it.copy(firstLaunchAt = clock.millis()) }
                }
                runCatching { services.scan() }
            }
            _ready.value = true
        }
    }
}
