package com.lifeos.hub.sync

import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.core.util.NetworkMonitor
import com.lifeos.hub.data.local.ServiceEntity
import com.lifeos.hub.data.model.SyncOutcome
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

class SyncEngineTest {

    private val clock = Clock.fixed(Instant.parse("2026-12-10T10:15:00Z"), ZoneId.of("Europe/Lisbon"))

    @Test
    fun successfulRunAggregatesChangesAndRecordsEveryService() = runTest {
        val ledger = FakeLedger(connectedServices("fitness", "expenses"))
        val engine = SyncEngine(
            connectors = listOf(
                FakeConnector("fitness", outcome = ConnectorOutcome(SyncOutcome.SUCCESS, 2, "Upper Body planned")),
                FakeConnector("expenses", outcome = ConnectorOutcome(SyncOutcome.SUCCESS, 1, "€1,248.90 tracked")),
            ),
            ledger = ledger,
            network = FakeNetwork(online = true),
            clock = clock,
        )

        val result = engine.run()

        assertThat(result.outcome).isEqualTo(SyncOutcome.SUCCESS)
        assertThat(result.changes).isEqualTo(3)
        assertThat(result.servicesSynced).isEqualTo(2)
        assertThat(result.summary).contains("Synced 2 of 2 services")
        assertThat(ledger.finished?.outcome).isEqualTo(SyncOutcome.SUCCESS.key)
        assertThat(ledger.events).hasSize(2)
        assertThat(ledger.marks["fitness"]?.first).isEqualTo(SyncOutcome.SUCCESS.key)
        assertThat(ledger.marks["fitness"]?.second).isEqualTo("Upper Body planned")
    }

    @Test
    fun offlineSkipsNetworkServicesButKeepsLocalOnes() = runTest {
        val ledger = FakeLedger(connectedServices("fitness", "drive"))
        val engine = SyncEngine(
            connectors = listOf(
                FakeConnector("fitness", outcome = ConnectorOutcome(SyncOutcome.SUCCESS, 0, "Local mirror")),
                FakeConnector(
                    serviceId = "drive",
                    requiresNetwork = true,
                    outcome = ConnectorOutcome(SyncOutcome.SUCCESS, 1, "Backup written"),
                ),
            ),
            ledger = ledger,
            network = FakeNetwork(online = false),
            clock = clock,
        )

        val result = engine.run()

        assertThat(result.outcome).isEqualTo(SyncOutcome.SUCCESS)
        assertThat(result.perService.first { it.serviceId == "drive" }.outcome)
            .isEqualTo(SyncOutcome.SKIPPED_OFFLINE)
        assertThat(result.perService.first { it.serviceId == "drive" }.changes).isEqualTo(0)
        assertThat(result.summary).contains("waiting for network")
        assertThat(ledger.events.map { it.summary }).contains(
            "Waiting for a network connection — local changes are safe",
        )
    }

    @Test
    fun aThrowingConnectorFailsTheRunWithoutStoppingOthers() = runTest {
        val ledger = FakeLedger(connectedServices("fitness", "xtb"))
        val engine = SyncEngine(
            connectors = listOf(
                FakeConnector("fitness", outcome = ConnectorOutcome(SyncOutcome.SUCCESS, 0, "OK")),
                object : SyncConnector {
                    override val serviceId = "xtb"
                    override val requiresNetwork = false
                    override suspend fun run(context: SyncContext): ConnectorOutcome =
                        throw IllegalStateException("Broker snapshot exploded")
                },
            ),
            ledger = ledger,
            network = FakeNetwork(online = true),
            clock = clock,
        )

        val result = engine.run()

        assertThat(result.outcome).isEqualTo(SyncOutcome.FAILED)
        assertThat(result.servicesSynced).isEqualTo(1)
        assertThat(result.perService.first { it.serviceId == "xtb" }.message)
            .isEqualTo("Broker snapshot exploded")
        assertThat(result.summary).contains("1 failed")
        // The healthy service still ran and was recorded.
        assertThat(ledger.marks).containsKey("fitness")
        assertThat(ledger.marks).containsKey("xtb")
    }

    @Test
    fun unlinkedServicesAreReportedAsNotConnected() = runTest {
        val ledger = FakeLedger(
            listOf(
                ServiceEntity(id = "fitness", name = "Form Fitness", kind = "companion", status = "connected"),
                ServiceEntity(id = "drive", name = "Google Drive", kind = "storage", status = "disconnected"),
            ),
        )
        var driveRan = false
        val engine = SyncEngine(
            connectors = listOf(
                FakeConnector("fitness", outcome = ConnectorOutcome(SyncOutcome.SUCCESS, 0, "ok")),
                object : SyncConnector {
                    override val serviceId = "drive"
                    override val requiresNetwork = true
                    override suspend fun run(context: SyncContext): ConnectorOutcome {
                        driveRan = true
                        return ConnectorOutcome(SyncOutcome.SUCCESS, 1, "written")
                    }
                },
            ),
            ledger = ledger,
            network = FakeNetwork(online = true),
            clock = clock,
        )

        val result = engine.run()

        assertThat(result.perService.first { it.serviceId == "drive" }.outcome)
            .isEqualTo(SyncOutcome.NOT_CONNECTED)
        assertThat(driveRan).isFalse()
        assertThat(result.perService.first { it.serviceId == "drive" }.message)
            .contains("Not linked")
    }

    @Test
    fun scopedRunOnlyTouchesTheRequestedService() = runTest {
        val ledger = FakeLedger(connectedServices("fitness", "expenses"))
        var fitnessRuns = 0
        var expensesRuns = 0
        val engine = SyncEngine(
            connectors = listOf(
                object : SyncConnector {
                    override val serviceId = "fitness"
                    override val requiresNetwork = false
                    override suspend fun run(context: SyncContext): ConnectorOutcome {
                        fitnessRuns++
                        return ConnectorOutcome(SyncOutcome.SUCCESS, 0, "fitness")
                    }
                },
                object : SyncConnector {
                    override val serviceId = "expenses"
                    override val requiresNetwork = false
                    override suspend fun run(context: SyncContext): ConnectorOutcome {
                        expensesRuns++
                        return ConnectorOutcome(SyncOutcome.SUCCESS, 0, "expenses")
                    }
                },
            ),
            ledger = ledger,
            network = FakeNetwork(online = true),
            clock = clock,
        )

        val result = engine.run(scope = "expenses")

        assertThat(fitnessRuns).isEqualTo(0)
        assertThat(expensesRuns).isEqualTo(1)
        assertThat(result.perService).hasSize(1)
        assertThat(ledger.startedScope).isEqualTo("expenses")
    }

    @Test
    fun anEmptySelectionReportsNeedsAttention() = runTest {
        val engine = SyncEngine(
            connectors = emptyList(),
            ledger = FakeLedger(connectedServices()),
            network = FakeNetwork(online = true),
            clock = clock,
        )
        assertThat(engine.run().outcome).isEqualTo(SyncOutcome.NEEDS_ATTENTION)
    }

    private fun connectedServices(vararg ids: String): List<ServiceEntity> = ids.mapIndexed { index, id ->
        ServiceEntity(
            id = id,
            name = id.replaceFirstChar { it.uppercase() },
            kind = "companion",
            status = "connected",
            position = index,
        )
    }

    private class FakeConnector(
        override val serviceId: String,
        override val requiresNetwork: Boolean = false,
        private val outcome: ConnectorOutcome,
    ) : SyncConnector {
        override suspend fun run(context: SyncContext): ConnectorOutcome = outcome
    }

    private class FakeNetwork(online: Boolean) : NetworkMonitor {
        private val state = MutableStateFlow(online)
        override val online: StateFlow<Boolean> = state
        override fun isOnline(): Boolean = state.value
    }

    private class FakeLedger(private val services: List<ServiceEntity>) : SyncLedger {
        val marks = mutableMapOf<String, Pair<String, String>>()
        val events = mutableListOf<Event>()
        var finished: Finished? = null
        var startedScope: String? = null
        private var nextRunId = 1L

        data class Event(val runId: Long, val serviceId: String, val action: String, val summary: String)
        data class Finished(
            val runId: Long,
            val finishedAt: Long,
            val outcome: String,
            val servicesSynced: Int,
            val changes: Int,
            val summary: String,
        )

        override suspend fun services(): List<ServiceEntity> = services

        override suspend fun markService(
            serviceId: String,
            at: Long,
            outcome: SyncOutcome,
            message: String,
        ) {
            marks[serviceId] = outcome.key to message
        }

        override suspend fun startRun(scope: String, trigger: String, at: Long): Long {
            startedScope = scope
            return nextRunId++
        }

        override suspend fun finishRun(
            runId: Long,
            finishedAt: Long,
            outcome: SyncOutcome,
            servicesSynced: Int,
            changes: Int,
            summary: String,
        ) {
            finished = Finished(runId, finishedAt, outcome.key, servicesSynced, changes, summary)
        }

        override suspend fun recordEvent(
            runId: Long,
            serviceId: String,
            action: String,
            summary: String,
            at: Long,
        ) {
            events.add(Event(runId, serviceId, action, summary))
        }
    }
}
