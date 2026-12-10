package com.lifeos.hub.data.repository

import com.lifeos.hub.data.local.ServiceDao
import com.lifeos.hub.data.local.ServiceEntity
import com.lifeos.hub.data.model.ServiceStatus
import com.lifeos.hub.data.model.SyncOutcome
import com.lifeos.hub.integration.CompanionBridge
import com.lifeos.hub.sync.DiscoveryEngine
import com.lifeos.hub.sync.DiscoveryFinding
import com.lifeos.hub.sync.ServiceCatalog
import java.time.Clock
import kotlinx.coroutines.flow.Flow

data class DiscoveryReport(
    val at: Long,
    val detected: Int,
    val total: Int,
    val findings: List<DiscoveryFinding>,
)

/** The service registry: what LifeOS can link to and what this device actually has. */
class ServiceRepository(
    private val dao: ServiceDao,
    private val bridge: CompanionBridge,
    private val clock: Clock,
) {
    val all: Flow<List<ServiceEntity>> = dao.observeAll()
    val connectedCount: Flow<Int> = dao.observeConnectedCount()

    suspend fun ensureCatalog() {
        ServiceCatalog.all.forEach { definition ->
            if (dao.findById(definition.id) == null) {
                dao.insertIfMissing(
                    listOf(
                        ServiceEntity(
                            id = definition.id,
                            name = definition.name,
                            kind = definition.kind.key,
                            status = definition.defaultStatus.key,
                            packageName = definition.packageName,
                            detail = definition.detail,
                            accountLabel = definition.accountLabel,
                            position = definition.position,
                        ),
                    ),
                )
            }
        }
    }

    suspend fun scan(): DiscoveryReport {
        ensureCatalog()
        val installed = bridge.installedApps()
        val findings = DiscoveryEngine.evaluate(ServiceCatalog.all, installed)
        val existing = dao.all().associateBy { it.id }
        var detected = 0
        findings.forEach { finding ->
            val service = existing[finding.serviceId] ?: return@forEach
            val definition = ServiceCatalog.byId(finding.serviceId) ?: return@forEach
            if (finding.detected) detected++
            dao.updateDetection(finding.serviceId, finding.detected, finding.versionName)
            val nextStatus = DiscoveryEngine.statusAfterScan(
                current = ServiceStatus.fromKey(service.status),
                definition = definition,
                finding = finding,
            )
            if (nextStatus.key != service.status ||
                service.lastMessage != finding.note
            ) {
                dao.updateStatus(finding.serviceId, nextStatus.key, definition.detail)
            }
        }
        return DiscoveryReport(
            at = clock.millis(),
            detected = detected,
            total = ServiceCatalog.all.size,
            findings = findings,
        )
    }

    suspend fun link(id: String): Boolean {
        val definition = ServiceCatalog.byId(id) ?: return false
        val detection = bridge.installedApps().firstOrNull { it.packageName == definition.packageName }
        dao.updateLink(
            id = id,
            status = if (definition.kind == com.lifeos.hub.data.model.ServiceKind.AI) {
                ServiceStatus.UNAVAILABLE.key
            } else {
                ServiceStatus.CONNECTED.key
            },
            accountLabel = definition.accountLabel,
            version = detection?.versionName,
        )
        return true
    }

    suspend fun unlink(id: String) {
        val definition = ServiceCatalog.byId(id) ?: return
        if (definition.kind == com.lifeos.hub.data.model.ServiceKind.AI) return
        dao.updateLink(id, ServiceStatus.DISCONNECTED.key, null, null)
    }

    suspend fun markSynced(id: String, outcome: SyncOutcome, message: String) {
        dao.updateSync(id, clock.millis(), outcome.key, message)
    }

    suspend fun find(id: String): ServiceEntity? = dao.findById(id)

    suspend fun installedPackages(): List<String> = bridge.installedApps().map { it.packageName }
}
