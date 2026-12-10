package com.lifeos.hub.domain

import com.lifeos.hub.data.local.CategoryTotal
import kotlin.math.roundToLong

/** Budget health for one category or for the whole month. */
data class BudgetHealth(
    val key: String,
    val label: String,
    val spentCents: Long,
    val limitCents: Long,
) {
    val remainingCents: Long get() = (limitCents - spentCents).coerceAtLeast(0L)
    val overspentCents: Long get() = (spentCents - limitCents).coerceAtLeast(0L)
    val fraction: Float
        get() = if (limitCents <= 0L) 0f else (spentCents.toDouble() / limitCents.toDouble()).toFloat()
    val isOver: Boolean get() = spentCents > limitCents
    val isNearLimit: Boolean get() = fraction >= 0.85f && !isOver
}

/**
 * Pure calculations behind the expenses screen. Kept separate from Room so the
 * numbers can be verified with plain JVM tests.
 */
object BudgetMath {

    fun health(
        spentCents: Long,
        limitCents: Long,
        key: String = "all",
        label: String = "This month",
    ): BudgetHealth = BudgetHealth(
        key = key,
        label = label,
        spentCents = spentCents,
        limitCents = limitCents,
    )

    fun remaining(spentCents: Long, limitCents: Long): Long =
        (limitCents - spentCents).coerceAtLeast(0L)

    fun categories(totals: List<CategoryTotal>, labels: Map<String, String>): List<BudgetHealth> =
        totals.map { total ->
            BudgetHealth(
                key = total.categoryKey,
                label = labels[total.categoryKey] ?: defaultLabel(total.categoryKey),
                spentCents = total.totalCents,
                limitCents = 0L,
            )
        }.sortedByDescending { it.spentCents }

    fun weeklyFraction(completedSessions: Int, target: Int): Float =
        if (target <= 0) 0f else (completedSessions.toDouble() / target.toDouble()).toFloat().coerceIn(0f, 1f)

    fun monthlyPace(dayOfMonth: Int, daysInMonth: Int, spentCents: Long, limitCents: Long): Float {
        if (daysInMonth <= 0 || limitCents <= 0L) return 0f
        val expected = limitCents.toDouble() * dayOfMonth / daysInMonth
        if (expected <= 0.0) return 0f
        return (spentCents / expected).toFloat()
    }

    fun percentOfBudget(spentCents: Long, limitCents: Long): Int =
        if (limitCents <= 0L) 0 else ((spentCents * 100.0) / limitCents).roundToLong().toInt()

    fun defaultLabel(key: String): String = when (key) {
        "all" -> "This month"
        "groceries" -> "Groceries"
        "eating-out" -> "Eating out"
        "transport" -> "Transport"
        "home" -> "Home"
        "bills" -> "Bills"
        "health" -> "Health & fitness"
        "fun" -> "Fun"
        "shopping" -> "Shopping"
        "income" -> "Income"
        "other" -> "Other"
        else -> key.replace('-', ' ').replaceFirstChar { it.uppercase() }
    }
}

/** Ordered category metadata shared by the expenses screen and the add sheet. */
data class ExpenseCategory(val key: String, val label: String, val emoji: String)

object ExpenseCategories {
    val all: List<ExpenseCategory> = listOf(
        ExpenseCategory("groceries", "Groceries", "🛒"),
        ExpenseCategory("eating-out", "Eating out", "🍜"),
        ExpenseCategory("transport", "Transport", "🚇"),
        ExpenseCategory("home", "Home", "🏠"),
        ExpenseCategory("bills", "Bills", "🧾"),
        ExpenseCategory("health", "Health & fitness", "💪"),
        ExpenseCategory("fun", "Fun", "🎬"),
        ExpenseCategory("shopping", "Shopping", "🛍️"),
        ExpenseCategory("other", "Other", "✨"),
    )

    fun label(key: String): String = all.firstOrNull { it.key == key }?.label ?: BudgetMath.defaultLabel(key)

    fun byKey(key: String): ExpenseCategory = all.firstOrNull { it.key == key } ?: all.last()
}
