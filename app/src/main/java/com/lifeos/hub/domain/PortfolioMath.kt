package com.lifeos.hub.domain

import com.lifeos.hub.data.local.HoldingEntity
import com.lifeos.hub.data.local.PortfolioSnapshotEntity
import kotlin.math.roundToLong

data class HoldingValue(
    val holding: HoldingEntity,
    val valueCents: Long,
)

data class PortfolioTotals(
    val totalCents: Long,
    val xtbCents: Long,
    val revolutCents: Long,
    val dayChangeCents: Long,
    val dayChangeFraction: Double,
)

/**
 * Portfolio maths. Value, day change and snapshot deltas are pure functions so the
 * numbers on the dashboard, the portfolio screen and sync all agree.
 */
object PortfolioMath {

    fun valueOf(holding: HoldingEntity): Long =
        (holding.quantity * holding.priceCents).roundToLong()

    fun totals(holdings: List<HoldingEntity>): PortfolioTotals {
        val total = holdings.sumOf { valueOf(it) }
        val xtb = holdings.filter { it.providerKey == "xtb" }.sumOf { valueOf(it) }
        val revolut = total - xtb
        val change = holdings.sumOf { holding ->
            (valueOf(holding).toDouble() * holding.dayChangeBp / 10_000.0).roundToLong()
        }
        val base = total - change
        val fraction = if (base <= 0L) 0.0 else change.toDouble() / base.toDouble()
        return PortfolioTotals(
            totalCents = total,
            xtbCents = xtb,
            revolutCents = revolut,
            dayChangeCents = change,
            dayChangeFraction = fraction,
        )
    }

    fun values(holdings: List<HoldingEntity>): List<HoldingValue> =
        holdings.map { HoldingValue(it, valueOf(it)) }
            .sortedByDescending { it.valueCents }

    fun series(snapshots: List<PortfolioSnapshotEntity>): List<Float> =
        snapshots.sortedBy { it.takenAt }.map { it.totalCents.toFloat() }

    /** Change from the first snapshot in the window to the latest. */
    fun windowDelta(snapshots: List<PortfolioSnapshotEntity>): Pair<Long, Double> {
        if (snapshots.size < 2) return 0L to 0.0
        val ordered = snapshots.sortedBy { it.takenAt }
        val first = ordered.first().totalCents
        val last = ordered.last().totalCents
        val change = last - first
        val fraction = if (first <= 0L) 0.0 else change.toDouble() / first.toDouble()
        return change to fraction
    }

    fun allocation(totals: PortfolioTotals): List<Pair<String, Float>> {
        if (totals.totalCents <= 0L) return emptyList()
        return listOf(
            "XTB" to (totals.xtbCents.toDouble() / totals.totalCents).toFloat(),
            "Revolut" to (totals.revolutCents.toDouble() / totals.totalCents).toFloat(),
        )
    }

    fun providerLabel(key: String): String = when (key) {
        "xtb" -> "XTB"
        "revolut" -> "Revolut"
        else -> key.replaceFirstChar { it.uppercase() }
    }
}
