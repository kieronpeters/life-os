package com.lifeos.hub.ui.vm

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.ConflictEntity
import com.lifeos.hub.data.local.ProposalEntity
import com.lifeos.hub.data.local.ServiceEntity
import com.lifeos.hub.data.local.SyncEventEntity
import com.lifeos.hub.data.local.SyncRunEntity
import com.lifeos.hub.data.model.ProposalStatus
import com.lifeos.hub.data.model.ServiceStatus
import com.lifeos.hub.data.model.SyncOutcome
import com.lifeos.hub.data.settings.AppSettings
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.BudgetMath
import com.lifeos.hub.sync.ProposalDecision
import com.lifeos.hub.sync.imports.ImportReport
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// --------------------------------------------------------------------- services

data class ServicesState(
    val loading: Boolean = true,
    val services: List<ServiceEntity> = emptyList(),
    val scanning: Boolean = false,
    val lastScanAt: Long? = null,
    val detected: Int = 0,
    val connected: Int = 0,
    val message: String? = null,
)

class ServicesViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(ServicesState())
    val state: StateFlow<ServicesState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val services = container.services.all.first()
            _state.value = _state.value.copy(
                loading = false,
                services = services,
                connected = services.count { it.status == ServiceStatus.CONNECTED.key },
                detected = services.count { it.detected },
            )
        }
    }

    fun scan() {
        viewModelScope.launch {
            _state.value = _state.value.copy(scanning = true)
            val report = runCatching { container.services.scan() }
            _state.value = _state.value.copy(
                scanning = false,
                lastScanAt = report.getOrNull()?.at ?: _state.value.lastScanAt,
                detected = report.getOrNull()?.detected ?: _state.value.detected,
                message = report.fold(
                    onSuccess = {
                        "Found ${it.detected} of ${it.total} services on this device"
                    },
                    onFailure = { it.message ?: "Discovery failed" },
                ),
            )
            refresh()
        }
    }

    fun toggleLink(service: ServiceEntity) {
        viewModelScope.launch {
            val connected = service.status == ServiceStatus.CONNECTED.key
            if (connected) {
                container.services.unlink(service.id)
                _state.value = _state.value.copy(
                    message = "${service.name} unlinked — data stays on this device",
                )
            } else {
                container.services.link(service.id)
                _state.value = _state.value.copy(message = "${service.name} linked")
            }
            refresh()
        }
    }

    fun launchApp(service: ServiceEntity) {
        val packageName = service.packageName ?: return
        val launched = container.bridge.launchApp(packageName)
        _state.value = _state.value.copy(
            message = if (launched) "Opening ${service.name}" else "${service.name} is not installed",
        )
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}

// ------------------------------------------------------------------------- sync

data class SyncState(
    val loading: Boolean = true,
    val syncing: Boolean = false,
    val latestRun: SyncRunEntity? = null,
    val runs: List<SyncRunEntity> = emptyList(),
    val events: List<SyncEventEntity> = emptyList(),
    val conflicts: List<ConflictEntity> = emptyList(),
    val pending: List<ProposalEntity> = emptyList(),
    val services: List<ServiceEntity> = emptyList(),
    val offline: Boolean = false,
    val connected: Int = 0,
    val message: String? = null,
)

class SyncViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SyncState())
    val state: StateFlow<SyncState> = _state.asStateFlow()

    init {
        refresh()
        viewModelScope.launch {
            container.network.online.collect { online ->
                _state.value = _state.value.copy(offline = !online)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val runs = container.history.runs.first()
            val events = container.history.events.first()
            val conflicts = container.history.conflicts.first()
            val pending = container.proposals.all.first().filter { it.status == ProposalStatus.PENDING.key }
            val services = container.services.all.first()
            _state.value = _state.value.copy(
                loading = false,
                latestRun = runs.firstOrNull(),
                runs = runs,
                events = events,
                conflicts = conflicts,
                pending = pending,
                services = services,
                offline = !container.network.isOnline(),
                connected = services.count { it.status == ServiceStatus.CONNECTED.key },
            )
        }
    }

    fun syncAll() = runSync(null)

    fun syncService(serviceId: String) = runSync(serviceId)

    private fun runSync(scope: String?) {
        if (_state.value.syncing) return
        viewModelScope.launch {
            _state.value = _state.value.copy(syncing = true)
            val result = runCatching {
                container.sync.run(scope ?: com.lifeos.hub.sync.SyncEngine.SCOPE_ALL)
            }
            val message = result.fold(
                onSuccess = { it.summary },
                onFailure = { it.message ?: "Sync failed" },
            )
            container.settings.update { it.copy(lastSyncAt = container.clock.millis()) }
            _state.value = _state.value.copy(syncing = false, message = message)
            refresh()
        }
    }

    fun approve(proposal: ProposalEntity) {
        viewModelScope.launch {
            val decision = container.proposals.approve(proposal.id)
            _state.value = _state.value.copy(message = decision.message)
            refresh()
        }
    }

    fun reject(proposal: ProposalEntity) {
        viewModelScope.launch {
            container.proposals.reject(proposal.id)
            _state.value = _state.value.copy(message = "Proposal dismissed")
            refresh()
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    fun outcomeLabel(outcome: String): String = SyncOutcome.fromKey(outcome).label

    fun timeLabel(millis: Long?): String {
        if (millis == null) return "Never"
        val zone = container.clock.zone
        val instant = java.time.Instant.ofEpochMilli(millis)
        val date = Dates.localDate(instant, zone)
        val today = Dates.localDate(container.clock.instant(), zone)
        return Dates.relativeDayLabel(date, today) + " · " + Dates.timeLabel(instant, zone)
    }
}

// --------------------------------------------------------------------- settings

data class SettingsState(
    val settings: AppSettings = AppSettings(),
    val budgetCents: Long = 0L,
    val budgetHealth: String = "",
    val busy: Boolean = false,
    val message: String? = null,
)

class SettingsViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(SettingsState())
    val state: StateFlow<SettingsState> = _state.asStateFlow()

    init {
        container.settings.settings
        refresh()
        viewModelScope.launch {
            container.settings.settings.collect { settings ->
                _state.value = _state.value.copy(settings = settings)
            }
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val budget = container.expenses.projectBudget()
            _state.value = _state.value.copy(
                budgetCents = budget,
                budgetHealth = BudgetMath.health(0, budget).label,
            )
        }
    }

    fun setUserName(name: String) = update { it.copy(userName = name.trim().ifBlank { "Alex" }) }

    fun setAppearance(mode: com.lifeos.hub.data.model.AppearanceMode) =
        update { it.copy(appearance = mode) }

    fun setPalette(palette: com.lifeos.hub.data.model.AccentPalette) =
        update { it.copy(palette = palette) }

    fun setWeeklyTarget(target: Int) =
        update { it.copy(weeklyWorkoutTarget = target.coerceIn(1, 7)) }

    fun setShowCompleted(show: Boolean) = update { it.copy(showCompletedTasks = show) }

    fun setAutoPropose(auto: Boolean) = update { it.copy(autoProposeReminders = auto) }

    fun setAiEnabled(enabled: Boolean) = update { it.copy(aiEnabled = false) }

    fun setDriveTree(uri: String?) {
        update { it.copy(driveTreeUri = uri) }
        viewModelScope.launch {
            if (uri == null) {
                container.services.unlink(com.lifeos.hub.sync.ServiceCatalog.DRIVE)
            } else {
                container.services.link(com.lifeos.hub.sync.ServiceCatalog.DRIVE)
            }
        }
    }

    fun setPassphrase(passphrase: String?) =
        update { it.copy(backupPassphrase = passphrase?.takeIf { value -> value.isNotBlank() }) }

    fun setEncrypt(encrypt: Boolean) = update { it.copy(encryptBackups = encrypt) }

    fun setMonthlyBudget(amountText: String): Boolean {
        val value = amountText.replace(',', '.').trim().toDoubleOrNull() ?: return false
        if (value < 0) return false
        viewModelScope.launch {
            container.expenses.setBudget("all", Math.round(value * 100.0))
            refresh()
            _state.value = _state.value.copy(message = "Monthly budget updated")
        }
        return true
    }

    fun backupNow(): Boolean {
        val tree = _state.value.settings.driveTreeUri ?: run {
            _state.value = _state.value.copy(message = "Choose a backup folder first")
            return false
        }
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val result = runCatching {
                container.driveWriter.write(
                    treeUri = Uri.parse(tree),
                    encrypt = _state.value.settings.encryptBackups,
                    passphrase = _state.value.settings.backupPassphrase,
                )
            }
            _state.value = _state.value.copy(
                busy = false,
                message = result.fold(
                    onSuccess = { "Backup written · ${it.fileName}" },
                    onFailure = { it.message ?: "Backup failed" },
                ),
            )
        }
        return true
    }

    fun restoreFrom(uri: Uri, passphrase: String?): Boolean {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val result = runCatching {
                val bytes = container.appContext.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() } ?: error("Could not read that file")
                container.backup.restore(bytes, passphrase)
            }
            _state.value = _state.value.copy(
                busy = false,
                message = result.fold(
                    onSuccess = { "Restored ${it.total} records" },
                    onFailure = { it.message ?: "Restore failed" },
                ),
            )
            refresh()
        }
        return true
    }

    fun exportNotes(): Boolean {
        val tree = _state.value.settings.driveTreeUri ?: run {
            _state.value = _state.value.copy(message = "Choose a backup folder first")
            return false
        }
        viewModelScope.launch {
            val result = runCatching {
                container.driveWriter.writeNotes(Uri.parse(tree), container.backup.buildNotesMarkdown())
            }
            _state.value = _state.value.copy(
                message = result.fold(
                    onSuccess = { "Notes exported · $it" },
                    onFailure = { it.message ?: "Export failed" },
                ),
            )
        }
        return true
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    private fun update(transform: (AppSettings) -> AppSettings) {
        container.settings.update(transform)
        refresh()
    }
}

// ----------------------------------------------------------------------- import

data class ImportState(
    val busy: Boolean = false,
    val reports: List<ImportReport> = emptyList(),
    val message: String? = null,
)

class ImportViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(ImportState())
    val state: StateFlow<ImportState> = _state.asStateFlow()

    fun importExpenses(uri: Uri) = readText(uri) { text ->
        container.imports.importExpensesCsv(text)
    }

    fun importShopping(uri: Uri) = readText(uri) { text ->
        container.imports.importShoppingJson(text)
    }

    fun importFitness(uri: Uri) = readText(uri) { text ->
        container.imports.importFitnessJson(text)
    }

    fun restoreBackup(uri: Uri, passphrase: String?) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val result = runCatching {
                val bytes = container.appContext.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() } ?: error("Could not read that file")
                container.backup.restore(bytes, passphrase)
            }
            _state.value = _state.value.copy(
                busy = false,
                message = result.fold(
                    onSuccess = { "Restored ${it.total} records from backup" },
                    onFailure = { it.message ?: "Restore failed" },
                ),
            )
        }
    }

    fun exportNotes() {
        val tree = container.settings.settings.value.driveTreeUri
        if (tree == null) {
            _state.value = _state.value.copy(message = "Choose a backup folder in Settings first")
            return
        }
        viewModelScope.launch {
            val result = runCatching {
                container.driveWriter.writeNotes(Uri.parse(tree), container.backup.buildNotesMarkdown())
            }
            _state.value = _state.value.copy(
                message = result.fold(
                    onSuccess = { "Notes exported · $it" },
                    onFailure = { it.message ?: "Export failed" },
                ),
            )
        }
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }

    private fun readText(uri: Uri, handler: suspend (String) -> ImportReport) {
        viewModelScope.launch {
            _state.value = _state.value.copy(busy = true)
            val result = runCatching {
                val text = container.appContext.contentResolver.openInputStream(uri)
                    ?.use { it.readBytes() }?.toString(Charsets.UTF_8)
                    ?: error("Could not read that file")
                handler(text)
            }
            val report = result.getOrNull()
            _state.value = _state.value.copy(
                busy = false,
                reports = if (report != null) _state.value.reports + report else _state.value.reports,
                message = result.fold(
                    onSuccess = { it.message },
                    onFailure = { it.message ?: "Import failed" },
                ),
            )
        }
    }
}

// ------------------------------------------------------------------- onboarding

data class OnboardingState(
    val step: Int = 0,
    val name: String = "",
    val services: List<ServiceEntity> = emptyList(),
    val connected: Int = 0,
    val scanning: Boolean = false,
    val detected: Int = 0,
    val message: String? = null,
    val finishing: Boolean = false,
)

class OnboardingViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(OnboardingState())
    val state: StateFlow<OnboardingState> = _state.asStateFlow()

    init {
        viewModelScope.launch {
            val settings = container.settings.settings.first()
            _state.value = _state.value.copy(name = settings.userName)
            refresh()
        }
    }

    fun refresh() {
        viewModelScope.launch {
            val services = container.services.all.first()
            _state.value = _state.value.copy(
                services = services,
                connected = services.count { it.status == ServiceStatus.CONNECTED.key },
                detected = services.count { it.detected },
            )
        }
    }

    fun setName(name: String) {
        _state.value = _state.value.copy(name = name)
    }

    fun scan() {
        viewModelScope.launch {
            _state.value = _state.value.copy(scanning = true)
            val report = runCatching { container.services.scan() }
            _state.value = _state.value.copy(
                scanning = false,
                message = report.fold(
                    onSuccess = { "Detected ${it.detected} services on this device" },
                    onFailure = { it.message ?: "Scan failed" },
                ),
            )
            refresh()
        }
    }

    fun toggleLink(service: ServiceEntity) {
        viewModelScope.launch {
            if (service.status == ServiceStatus.CONNECTED.key) {
                container.services.unlink(service.id)
            } else {
                container.services.link(service.id)
            }
            refresh()
        }
    }

    fun next() {
        _state.value = _state.value.copy(step = (_state.value.step + 1).coerceAtMost(2))
    }

    fun back() {
        _state.value = _state.value.copy(step = (_state.value.step - 1).coerceAtLeast(0))
    }

    fun finish() {
        viewModelScope.launch {
            _state.value = _state.value.copy(finishing = true)
            val name = _state.value.name.trim().ifBlank { "Alex" }
            container.settings.update {
                it.copy(onboardingComplete = true, userName = name)
            }
            _state.value = _state.value.copy(finishing = false)
        }
    }

    fun skipToFinish() {
        _state.value = _state.value.copy(step = 2)
    }

    fun clearMessage() {
        _state.value = _state.value.copy(message = null)
    }
}
