package com.lifeos.hub.domain

import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.data.local.HoldingEntity
import com.lifeos.hub.data.local.PortfolioSnapshotEntity
import org.junit.Test

class PortfolioMathTest {

    private fun holding(
        provider: String,
        quantity: Double,
        priceCents: Long,
        changeBp: Int = 0,
    ) = HoldingEntity(
        id = (provider.hashCode() + priceCents).toLong(),
        providerKey = provider,
        symbol = "TEST",
        name = "Test",
        quantity = quantity,
        priceCents = priceCents,
        dayChangeBp = changeBp,
    )

    @Test
    fun totalsSplitByProviderAndComputeDayChange() {
        val holdings = listOf(
            holding("xtb", 120.0, 13_240, changeBp = 268),
            holding("xtb", 10.0, 25_425, changeBp = 172),
            holding("revolut", 1.0, 100_000, changeBp = 0),
            holding("revolut", 30.0, 12_000, changeBp = 214),
        )
        val totals = PortfolioMath.totals(holdings)
        assertThat(totals.xtbCents).isEqualTo(1_843_050)
        assertThat(totals.revolutCents).isEqualTo(460_000)
        assertThat(totals.totalCents).isEqualTo(2_303_050)
        assertThat(totals.dayChangeCents).isGreaterThan(0)
        // The day-change fraction is measured against the previous value.
        val base = totals.totalCents - totals.dayChangeCents
        assertThat(totals.dayChangeFraction).isWithin(0.0001).of(
            totals.dayChangeCents.toDouble() / base.toDouble(),
        )
    }

    @Test
    fun totalsAreEmptySafe() {
        val totals = PortfolioMath.totals(emptyList())
        assertThat(totals.totalCents).isEqualTo(0)
        assertThat(totals.dayChangeFraction).isEqualTo(0.0)
        assertThat(PortfolioMath.series(emptyList())).isEmpty()
        assertThat(PortfolioMath.allocation(totals)).isEmpty()
    }

    @Test
    fun windowDeltaUsesFirstAndLastSnapshot() {
        val snapshots = listOf(
            PortfolioSnapshotEntity(id = 1, takenAt = 100, totalCents = 2_429_312, xtbCents = 0, revolutCents = 0),
            PortfolioSnapshotEntity(id = 2, takenAt = 200, totalCents = 2_486_032, xtbCents = 0, revolutCents = 0),
        )
        val (delta, fraction) = PortfolioMath.windowDelta(snapshots)
        assertThat(delta).isEqualTo(56_720)
        assertThat(fraction).isWithin(0.0001).of(56_720.0 / 2_429_312.0)
    }

    @Test
    fun seriesIsChronologicalAndAllocationAddsUp() {
        val snapshots = listOf(
            PortfolioSnapshotEntity(id = 2, takenAt = 200, totalCents = 120, xtbCents = 0, revolutCents = 0),
            PortfolioSnapshotEntity(id = 1, takenAt = 100, totalCents = 100, xtbCents = 0, revolutCents = 0),
        )
        assertThat(PortfolioMath.series(snapshots)).containsExactly(100f, 120f).inOrder()

        val totals = PortfolioMath.totals(
            listOf(holding("xtb", 1.0, 75_000), holding("revolut", 1.0, 25_000)),
        )
        val allocation = PortfolioMath.allocation(totals)
        assertThat(allocation.map { it.second }.sum()).isWithin(0.0001f).of(1f)
        assertThat(allocation.first().first).isEqualTo("XTB")
    }

    @Test
    fun valuesAreSortedByWorth() {
        val holdings = listOf(
            holding("xtb", 1.0, 1_000),
            holding("xtb", 1.0, 9_000),
        )
        val values = PortfolioMath.values(holdings)
        assertThat(values.first().valueCents).isEqualTo(9_000)
        assertThat(values.map { it.valueCents }).isEqualTo(listOf(9_000L, 1_000L))
    }
}
