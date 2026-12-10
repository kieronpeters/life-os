package com.lifeos.hub.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.HoldingEntity
import com.lifeos.hub.data.local.NoteEntity
import com.lifeos.hub.data.local.PortfolioSnapshotEntity
import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.data.model.ShoppingStatus
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.PortfolioMath
import com.lifeos.hub.domain.PortfolioTotals
import com.lifeos.hub.domain.ShoppingRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ShoppingState(
    val loading: Boolean = true,
    val items: List<ShoppingItemEntity> = emptyList(),
    val summary: ShoppingRules.Summary = ShoppingRules.Summary(0, 0, 0),
    val showResolved: Boolean = true,
)

class ShoppingViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(ShoppingState())
    val state: StateFlow<ShoppingState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val items = container.shopping.all.first()
            _state.value = ShoppingState(
                loading = false,
                items = items,
                summary = ShoppingRules.summary(items),
                showResolved = _state.value.showResolved,
            )
        }
    }

    fun add(text: String, quantity: Int = 1): Boolean {
        if (!ShoppingRules.isValidText(text)) return false
        viewModelScope.launch {
            container.shopping.add(text, quantity)
            refresh()
        }
        return true
    }

    fun toggle(id: Long) {
        viewModelScope.launch {
            container.shopping.toggle(id)
            refresh()
        }
    }

    fun setStatus(id: Long, status: ShoppingStatus) {
        viewModelScope.launch {
            container.shopping.setStatus(id, status)
            refresh()
        }
    }

    fun changeQuantity(id: Long, delta: Int) {
        viewModelScope.launch {
            val item = _state.value.items.firstOrNull { it.id == id } ?: return@launch
            container.shopping.updateQuantity(id, item.quantity + delta)
            refresh()
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            container.shopping.delete(id)
            refresh()
        }
    }

    fun clearResolved() {
        viewModelScope.launch {
            _state.value.items
                .filter { ShoppingStatus.fromKey(it.status).isResolved }
                .forEach { container.shopping.delete(it.id) }
            refresh()
        }
    }

    fun toggleShowResolved() {
        _state.value = _state.value.copy(showResolved = !_state.value.showResolved)
    }
}

data class PortfolioState(
    val loading: Boolean = true,
    val totals: PortfolioTotals = PortfolioTotals(0, 0, 0, 0, 0.0),
    val holdings: List<HoldingEntity> = emptyList(),
    val values: List<Pair<HoldingEntity, Long>> = emptyList(),
    val snapshots: List<PortfolioSnapshotEntity> = emptyList(),
    val series: List<Float> = emptyList(),
    val windowDelta: Long = 0L,
    val windowFraction: Double = 0.0,
    val latestSnapshotAt: Long? = null,
    val lastMessage: String? = null,
)

class PortfolioViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(PortfolioState())
    val state: StateFlow<PortfolioState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val overview = container.portfolio.overview.first()
            _state.value = PortfolioState(
                loading = false,
                totals = overview.totals,
                holdings = overview.holdings,
                values = PortfolioMath.values(overview.holdings).map { it.holding to it.valueCents },
                snapshots = overview.snapshots,
                series = PortfolioMath.series(overview.snapshots),
                windowDelta = overview.windowDeltaCents,
                windowFraction = overview.windowFraction,
                latestSnapshotAt = overview.latestSnapshotAt,
                lastMessage = _state.value.lastMessage,
            )
        }
    }

    fun takeSnapshot(force: Boolean = true): Boolean {
        viewModelScope.launch {
            val inserted = container.portfolio.takeSnapshot(force = force, note = "Manual snapshot")
            _state.value = _state.value.copy(
                lastMessage = if (inserted) {
                    "Snapshot saved · ${Money.formatEur(container.portfolio.overview.first().totals.totalCents)}"
                } else {
                    "Portfolio unchanged since the last snapshot"
                },
            )
            refresh()
        }
        return true
    }

    fun addHolding(
        providerKey: String,
        symbol: String,
        name: String,
        quantityText: String,
        priceText: String,
    ): Boolean {
        val quantity = quantityText.replace(',', '.').trim().toDoubleOrNull() ?: return false
        val price = priceText.replace(',', '.').trim().toDoubleOrNull() ?: return false
        if (quantity <= 0.0 || price < 0.0) return false
        viewModelScope.launch {
            container.portfolio.addHolding(
                providerKey = providerKey,
                symbol = symbol,
                name = name,
                quantity = quantity,
                priceCents = Math.round(price * 100.0),
            )
            _state.value = _state.value.copy(lastMessage = "Position added to $providerKey")
            refresh()
        }
        return true
    }

    fun clearMessage() {
        _state.value = _state.value.copy(lastMessage = null)
    }

    fun formattedDate(millis: Long): String {
        val instant = java.time.Instant.ofEpochMilli(millis)
        val zone = container.clock.zone
        return Dates.relativeDayLabel(
            Dates.localDate(instant, zone),
            Dates.localDate(container.clock.instant(), zone),
        ) + " · " + Dates.timeLabel(instant, zone)
    }
}

data class NotesState(
    val loading: Boolean = true,
    val notes: List<NoteEntity> = emptyList(),
    val editing: NoteEntity? = null,
    val query: String = "",
)

class NotesViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(NotesState())
    val state: StateFlow<NotesState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val notes = container.notes.all.first()
            val query = _state.value.query
            val filtered = if (query.isBlank()) {
                notes
            } else {
                notes.filter {
                    it.title.contains(query, true) || it.body.contains(query, true)
                }
            }
            _state.value = _state.value.copy(loading = false, notes = filtered)
        }
    }

    fun setQuery(query: String) {
        _state.value = _state.value.copy(query = query)
        refresh()
    }

    fun create(title: String, body: String): Boolean {
        if (title.isBlank()) return false
        viewModelScope.launch {
            container.notes.add(title, body)
            refresh()
        }
        return true
    }

    fun update(note: NoteEntity, title: String, body: String) {
        viewModelScope.launch {
            container.notes.update(note.copy(title = title.trim(), body = body))
            _state.value = _state.value.copy(editing = null)
            refresh()
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            container.notes.delete(id)
            _state.value = _state.value.copy(editing = null)
            refresh()
        }
    }

    fun togglePin(note: NoteEntity) {
        viewModelScope.launch {
            container.notes.togglePin(note)
            refresh()
        }
    }

    fun startEditing(note: NoteEntity) {
        _state.value = _state.value.copy(editing = note)
    }

    fun stopEditing() {
        _state.value = _state.value.copy(editing = null)
    }
}
