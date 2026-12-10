package com.lifeos.hub.data.repository

import com.lifeos.hub.data.local.HoldingEntity
import com.lifeos.hub.data.local.PortfolioDao
import com.lifeos.hub.data.local.PortfolioSnapshotEntity
import com.lifeos.hub.domain.PortfolioMath
import com.lifeos.hub.domain.PortfolioTotals
import java.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine

/** Everything the portfolio card and screen need, computed from local rows only. */
data class PortfolioOverview(
    val totals: PortfolioTotals,
    val holdings: List<HoldingEntity>,
    val snapshots: List<PortfolioSnapshotEntity>,
    val windowDeltaCents: Long,
    val windowFraction: Double,
    val latestSnapshotAt: Long?,
)

class PortfolioRepository(
    private val dao: PortfolioDao,
    private val clock: Clock,
) {
    val overview: Flow<PortfolioOverview> = combine(
        dao.observeHoldings(),
        dao.observeSnapshots(),
    ) { holdings, snapshots ->
        val totals = PortfolioMath.totals(holdings)
        val (delta, fraction) = PortfolioMath.windowDelta(snapshots)
        PortfolioOverview(
            totals = totals,
            holdings = PortfolioMath.values(holdings).map { it.holding },
            snapshots = snapshots,
            windowDeltaCents = delta,
            windowFraction = fraction,
            latestSnapshotAt = snapshots.maxOfOrNull { it.takenAt },
        )
    }

    suspend fun holdings(): List<HoldingEntity> = dao.latestHoldings()

    /**
     * Writes a snapshot unless the newest one is recent and unchanged. Forcing is
     * used by an explicit "sync now" so the timestamp always reflects the action.
     */
    suspend fun takeSnapshot(force: Boolean = false, note: String = "Manual sync"): Boolean {
        val holdings = dao.latestHoldings()
        if (holdings.isEmpty()) return false
        val totals = PortfolioMath.totals(holdings)
        val latest = dao.latestSnapshot()
        val now = clock.millis()
        val unchanged = latest != null && latest.totalCents == totals.totalCents
        val recent = latest != null && now - latest.takenAt < RECENT_WINDOW_MS
        if (!force && unchanged && recent) return false
        dao.insertSnapshot(
            PortfolioSnapshotEntity(
                takenAt = now,
                totalCents = totals.totalCents,
                xtbCents = totals.xtbCents,
                revolutCents = totals.revolutCents,
                note = note,
            ),
        )
        return true
    }

    suspend fun snapshotCount(): Int = dao.snapshotCount()

    suspend fun addHolding(
        providerKey: String,
        symbol: String,
        name: String,
        quantity: Double,
        priceCents: Long,
        dayChangeBp: Int = 0,
    ) = dao.insertHoldings(
        listOf(
            HoldingEntity(
                providerKey = providerKey,
                symbol = symbol.uppercase().take(12),
                name = name.trim().take(80),
                quantity = quantity.coerceAtLeast(0.0),
                priceCents = priceCents.coerceAtLeast(0L),
                dayChangeBp = dayChangeBp,
            ),
        ),
    )

    companion object {
        private const val RECENT_WINDOW_MS = 30 * 60 * 1000L
    }
}
