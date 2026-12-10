package com.lifeos.hub.domain

import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.data.local.CategoryTotal
import org.junit.Test

class BudgetMathTest {

    @Test
    fun healthTracksRemainingAndFraction() {
        val health = BudgetMath.health(spentCents = 124_890, limitCents = 200_000)
        assertThat(health.remainingCents).isEqualTo(75_110)
        assertThat(health.overspentCents).isEqualTo(0)
        assertThat(health.fraction).isWithin(0.0001f).of(0.62445f)
        assertThat(health.isOver).isFalse()
        assertThat(health.isNearLimit).isFalse()
    }

    @Test
    fun overspendIsReportedSeparatelyFromRemaining() {
        val health = BudgetMath.health(spentCents = 250_000, limitCents = 200_000)
        assertThat(health.remainingCents).isEqualTo(0)
        assertThat(health.overspentCents).isEqualTo(50_000)
        assertThat(health.isOver).isTrue()
    }

    @Test
    fun nearLimitStartsAtEightyFivePercent() {
        assertThat(BudgetMath.health(84_999, 100_000).isNearLimit).isFalse()
        assertThat(BudgetMath.health(85_000, 100_000).isNearLimit).isTrue()
    }

    @Test
    fun zeroBudgetNeverDividesByZero() {
        val health = BudgetMath.health(spentCents = 100, limitCents = 0)
        assertThat(health.fraction).isEqualTo(0f)
        assertThat(health.remainingCents).isEqualTo(0)
        assertThat(BudgetMath.percentOfBudget(500, 0)).isEqualTo(0)
        assertThat(BudgetMath.monthlyPace(10, 30, 500, 0)).isEqualTo(0f)
    }

    @Test
    fun categoriesAreSortedBySpend() {
        val totals = listOf(
            CategoryTotal("groceries", 10_000),
            CategoryTotal("home", 72_530),
            CategoryTotal("fun", 3_890),
        )
        val rows = BudgetMath.categories(totals, mapOf("groceries" to "Groceries"))
        assertThat(rows.map { it.key }).containsExactly("home", "groceries", "fun").inOrder()
        assertThat(rows.first { it.key == "groceries" }.label).isEqualTo("Groceries")
        assertThat(rows.first { it.key == "home" }.label).isEqualTo("Home")
    }

    @Test
    fun paceComparesSpendToTheLinearBudgetForTheDay() {
        // Halfway through the month with 40% spent is under pace.
        assertThat(BudgetMath.monthlyPace(15, 30, 80_000, 200_000)).isWithin(0.0001f).of(0.8f)
        // A third of the month with 60% spent is over pace.
        assertThat(BudgetMath.monthlyPace(10, 30, 120_000, 200_000)).isWithin(0.0001f).of(1.8f)
    }

    @Test
    fun weeklyFractionIsClamped() {
        assertThat(BudgetMath.weeklyFraction(3, 5)).isWithin(0.0001f).of(0.6f)
        assertThat(BudgetMath.weeklyFraction(9, 5)).isEqualTo(1f)
        assertThat(BudgetMath.weeklyFraction(2, 0)).isEqualTo(0f)
    }

    @Test
    fun categoryLabelsFallBackToAHumanisedKey() {
        assertThat(BudgetMath.defaultLabel("eating-out")).isEqualTo("Eating out")
        assertThat(BudgetMath.defaultLabel("pet-care")).isEqualTo("Pet care")
    }
}
