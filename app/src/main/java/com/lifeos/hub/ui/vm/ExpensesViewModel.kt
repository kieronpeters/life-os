package com.lifeos.hub.ui.vm

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.BudgetEntity
import com.lifeos.hub.data.local.CategoryTotal
import com.lifeos.hub.data.local.ExpenseEntity
import com.lifeos.hub.di.AppContainer
import com.lifeos.hub.domain.BudgetHealth
import com.lifeos.hub.domain.BudgetMath
import com.lifeos.hub.domain.ExpenseCategories
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ExpensesState(
    val loading: Boolean = true,
    val monthLabel: String = "",
    val spentCents: Long = 0L,
    val incomeCents: Long = 0L,
    val budgetCents: Long = 0L,
    val health: BudgetHealth = BudgetHealth("all", "This month", 0, 0),
    val transactions: List<ExpenseEntity> = emptyList(),
    val categoryTotals: List<CategoryTotal> = emptyList(),
    val categoryBudgets: List<BudgetHealth> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val selectedCategory: String? = null,
)

class ExpensesViewModel(private val container: AppContainer) : ViewModel() {

    private val _state = MutableStateFlow(ExpensesState())
    val state: StateFlow<ExpensesState> = _state.asStateFlow()

    init {
        refresh()
    }

    fun refresh() {
        viewModelScope.launch {
            val clock = container.clock
            val today: LocalDate = Dates.localDate(clock.instant(), clock.zone)
            val transactions = container.expenses.observeMonth(today).first()
            val categoryTotals = container.expenses.observeCategoryTotals(today).first()
            val budgets = container.expenses.budgets.first()
            val budget = budgets.firstOrNull { it.categoryKey == "all" }?.limitCents ?: 0L
            val spent = transactions.filter { it.kind == "expense" }.sumOf { it.amountCents }
            val income = transactions.filter { it.kind == "income" }.sumOf { it.amountCents }
            val selected = _state.value.selectedCategory
            val visibleTotals = if (selected == null) {
                categoryTotals
            } else {
                categoryTotals.filter { it.categoryKey == selected }
            }
            val categoryBudgets = visibleTotals.map { total ->
                val limit = budgets.firstOrNull { it.categoryKey == total.categoryKey }?.limitCents ?: 0L
                BudgetHealth(
                    key = total.categoryKey,
                    label = ExpenseCategories.label(total.categoryKey),
                    spentCents = total.totalCents,
                    limitCents = limit,
                )
            }
            _state.value = ExpensesState(
                loading = false,
                monthLabel = today.format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale.getDefault())),
                spentCents = spent,
                incomeCents = income,
                budgetCents = budget,
                health = BudgetMath.health(spent, budget),
                transactions = if (selected == null) transactions
                else transactions.filter { it.categoryKey == selected },
                categoryTotals = visibleTotals,
                categoryBudgets = categoryBudgets,
                budgets = budgets,
                selectedCategory = selected,
            )
        }
    }

    fun selectCategory(key: String?) {
        _state.value = _state.value.copy(selectedCategory = key)
        refresh()
    }

    fun addExpense(
        amountText: String,
        categoryKey: String,
        note: String,
        kind: String = "expense",
    ): Boolean {
        val cents = parseAmount(amountText) ?: return false
        viewModelScope.launch {
            container.expenses.add(
                amountCents = cents,
                categoryKey = categoryKey,
                note = note,
                occurredAt = container.clock.millis(),
                kind = kind,
            )
            refresh()
        }
        return true
    }

    fun delete(id: Long) {
        viewModelScope.launch {
            container.expenses.delete(id)
            refresh()
        }
    }

    fun setMonthlyBudget(amountText: String): Boolean {
        val cents = parseAmount(amountText) ?: return false
        viewModelScope.launch {
            container.expenses.setBudget("all", cents)
            refresh()
        }
        return true
    }

    fun setCategoryBudget(categoryKey: String, amountText: String): Boolean {
        val cents = parseAmount(amountText) ?: return false
        viewModelScope.launch {
            container.expenses.setBudget(categoryKey, cents)
            refresh()
        }
        return true
    }

    private fun parseAmount(text: String): Long? {
        val cleaned = text.replace(',', '.').replace("€", "").trim()
        if (cleaned.isEmpty()) return null
        val value = cleaned.toDoubleOrNull() ?: return null
        if (value <= 0.0) return null
        return Math.round(value * 100.0)
    }
}
