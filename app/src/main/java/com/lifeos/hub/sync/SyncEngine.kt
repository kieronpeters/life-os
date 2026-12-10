package com.lifeos.hub.sync

import com.lifeos.hub.core.util.NetworkMonitor
import com.lifeos.hub.data.local.ServiceDao
import com.lifeos.hub.data.local.ServiceEntity
import com.lifeos.hub.data.local.SyncDao
import com.lifeos.hub.data.local.SyncEventEntity
import com.lifeos.hub.data.local.SyncRunEntity
import com.lifeos.hub.data.model.SyncOutcome
import java.time.Clock
import java.time.Instant

/** What a single connector reports after one pass. */
data class ConnectorOutcome(
    val outcome: SyncOutcome,
    val changes: Int = 0,
    val message: String,
)

/** Context handed to every connector; nothing else about the device leaks in. */
data class SyncContext(
    val now: Instant,
    val online: Boolean,
)

/** One service integration that can run a sync pass. */
interface SyncConnector {
    val serviceId: String
    val requiresNetwork: Boolean
    suspend fun run(context: SyncContext): ConnectorOutcome
}

data class ServiceSyncResult(
    val serviceId: String,
    val outcome: SyncOutcome,
    val changes: Int,
    val message: String,
)

data class SyncResult(
    val runId: Long,
    val outcome: SyncOutcome,
    val servicesSynced: Int,
    val changes: Int,
    val summary: String,
    val finishedAt: Long,
    val perService: List<ServiceSyncResult>,
) {
    val hasFailures: Boolean
        get() = perService.any { it.outcome == SyncOutcome.FAILED }
}

/** Persistence the engine needs; implemented by Room in the app, fake in tests. */
interface SyncLedger {
    suspend fun services(): List<ServiceEntity>
    suspend fun markService(serviceId: String, at: Long, outcome: SyncOutcome, message: String)
    suspend fun startRun(scope: String, trigger: String, at: Long): Long
    suspend fun finishRun(
        runId: Long,
        finishedAt: Long,
        outcome: SyncOutcome,
        servicesSynced: Int,
        changes: Int,
        summary: String,
    )
    suspend fun recordEvent(runId: Long, serviceId: String, action: String, summary: String, at: Long)
}

/** Room-backed ledger adapter. */
class RoomSyncLedger(
    private val serviceDao: ServiceDao,
    private val syncDao: SyncDao,
) : SyncLedger {

    override suspend fun services(): List<ServiceEntity> = serviceDao.all()

    override suspend fun markService(
        serviceId: String,
        at: Long,
        outcome: SyncOutcome,
        message: String,
    ) {
        serviceDao.updateSync(serviceId, at, outcome.key, message)
    }

    override suspend fun startRun(scope: String, trigger: String, at: Long): Long =
        syncDao.insertRun(
            SyncRunEntity(
                startedAt = at,
                trigger = trigger,
                scope = scope,
                outcome = SyncOutcome.SUCCESS.key,
            ),
        )

    override suspend fun finishRun(
        runId: Long,
        finishedAt: Long,
        outcome: SyncOutcome,
        servicesSynced: Int,
        changes: Int,
        summary: String,
    ) {
        val existing = syncDao.latestRun()
        val base = if (existing?.id == runId) existing else SyncRunEntity(
            id = runId,
            startedAt = finishedAt,
        )
        syncDao.updateRun(
            base.copy(
                finishedAt = finishedAt,
                outcome = outcome.key,
                servicesSynced = servicesSynced,
                changes = changes,
                summary = summary,
            ),
        )
    }

    override suspend fun recordEvent(
        runId: Long,
        serviceId: String,
        action: String,
        summary: String,
        at: Long,
    ) {
        syncDao.insertEvent(
            SyncEventEntity(
                runId = runId,
                serviceId = serviceId,
                action = action,
                summary = summary,
                at = at,
            ),
        )
    }
}

/**
 * Manual, all-local sync orchestration.
 *
 * There is no background scheduling by design: a sync only happens when the user
 * asks for it, and every pass is written to the run history with per-service
 * outcomes so a partial failure is always visible.
 */
class SyncEngine(
    private val connectors: List<SyncConnector>,
    private val ledger: SyncLedger,
    private val network: NetworkMonitor,
    private val clock: Clock,
) {

    suspend fun run(scope: String = SCOPE_ALL): SyncResult {
        val now = clock.millis()
        val online = network.isOnline()
        val services = ledger.services().associateBy { it.id }
        val selected = if (scope == SCOPE_ALL) {
            connectors.sortedBy { services[it.serviceId]?.position ?: Int.MAX_VALUE }
        } else {
            connectors.filter { it.serviceId == scope }
        }
        val connected = selected.filter { services[it.serviceId]?.status == "connected" }

        val runId = ledger.startRun(scope = scope, trigger = TRIGGER_MANUAL, at = now)
        val results = ArrayList<ServiceSyncResult>(selected.size)
        var changes = 0

        selected.forEach { connector ->
            val service = services[connector.serviceId]
            val result = when {
                service == null -> ServiceSyncResult(
                    connector.serviceId,
                    SyncOutcome.FAILED,
                    0,
                    "Service is not registered",
                )

                service.status != "connected" -> ServiceSyncResult(
                    connector.serviceId,
                    SyncOutcome.NOT_CONNECTED,
                    0,
                    "Not linked — link ${service.name} in Services to include it",
                )

                connector.requiresNetwork && !online -> ServiceSyncResult(
                    connector.serviceId,
                    SyncOutcome.SKIPPED_OFFLINE,
                    0,
                    "Waiting for a network connection — local changes are safe",
                )

                else -> runCatchingConnector(connector, SyncContext(Instant.ofEpochMilli(now), online))
            }
            if (result.outcome == SyncOutcome.SUCCESS) changes += result.changes
            results += result
            ledger.markService(connector.serviceId, clock.millis(), result.outcome, result.message)
            ledger.recordEvent(
                runId = runId,
                serviceId = connector.serviceId,
                action = actionFor(result.outcome),
                summary = result.message,
                at = clock.millis(),
            )
        }

        val outcome = aggregateOutcome(results)
        val summary = buildSummary(services, results, changes, online)
        val finishedAt = clock.millis()
        ledger.finishRun(
            runId = runId,
            finishedAt = finishedAt,
            outcome = outcome,
            servicesSynced = results.count { it.outcome == SyncOutcome.SUCCESS },
            changes = changes,
            summary = summary,
        )
        return SyncResult(
            runId = runId,
            outcome = outcome,
            servicesSynced = results.count { it.outcome == SyncOutcome.SUCCESS },
            changes = changes,
            summary = summary,
            finishedAt = finishedAt,
            perService = results,
        )
    }

    private suspend fun runCatchingConnector(
        connector: SyncConnector,
        context: SyncContext,
    ): ServiceSyncResult = try {
        val outcome = connector.run(context)
        ServiceSyncResult(connector.serviceId, outcome.outcome, outcome.changes, outcome.message)
    } catch (error: Exception) {
        ServiceSyncResult(
            connector.serviceId,
            SyncOutcome.FAILED,
            0,
            error.message ?: "Sync failed",
        )
    }

    private fun aggregateOutcome(results: List<ServiceSyncResult>): SyncOutcome {
        if (results.isEmpty()) return SyncOutcome.NEEDS_ATTENTION
        if (results.any { it.outcome == SyncOutcome.FAILED }) return SyncOutcome.FAILED
        if (results.any { it.outcome == SyncOutcome.SUCCESS }) return SyncOutcome.SUCCESS
        if (results.any { it.outcome == SyncOutcome.SKIPPED_OFFLINE }) return SyncOutcome.SKIPPED_OFFLINE
        if (results.all { it.outcome == SyncOutcome.NOT_CONNECTED }) return SyncOutcome.NOT_CONNECTED
        return SyncOutcome.NEEDS_ATTENTION
    }

    private fun buildSummary(
        services: Map<String, ServiceEntity>,
        results: List<ServiceSyncResult>,
        changes: Int,
        online: Boolean,
    ): String {
        val synced = results.count { it.outcome == SyncOutcome.SUCCESS }
        val failed = results.count { it.outcome == SyncOutcome.FAILED }
        val waiting = results.count { it.outcome == SyncOutcome.SKIPPED_OFFLINE }
        val parts = ArrayList<String>(4)
        parts += "Synced $synced of ${results.size} services"
        if (changes > 0) parts += "$changes change${if (changes == 1) "" else "s"} applied"
        if (waiting > 0) parts += "$waiting waiting for network"
        if (failed > 0) parts += "$failed failed"
        if (!online) parts += "offline mode"
        val connected = services.values.count { it.status == "connected" }
        if (connected == 0) parts += "nothing linked yet"
        return parts.joinToString(" · ")
    }

    private fun actionFor(outcome: SyncOutcome): String = when (outcome) {
        SyncOutcome.SUCCESS -> "sync"
        SyncOutcome.SKIPPED_OFFLINE -> "skip"
        SyncOutcome.NOT_CONNECTED -> "skip"
        SyncOutcome.NEEDS_ATTENTION -> "attention"
        SyncOutcome.FAILED -> "fail"
    }

    companion object {
        const val SCOPE_ALL = "all"
        const val TRIGGER_MANUAL = "manual"
    }
}
