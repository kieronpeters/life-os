package com.lifeos.hub.sync

import com.lifeos.hub.data.model.ServiceKind
import com.lifeos.hub.data.model.ServiceStatus

/** A package found on the device, as reported by the package manager. */
data class InstalledApp(
    val packageName: String,
    val label: String? = null,
    val versionName: String? = null,
)

/** Discovery result for one catalogue entry. */
data class DiscoveryFinding(
    val serviceId: String,
    val detected: Boolean,
    val versionName: String?,
    val note: String,
)

/**
 * decides which catalogue services are present on this device.
 *
 * The engine is a pure function of the catalogue and the installed packages, which
 * makes it fully unit-testable without Android.
 */
object DiscoveryEngine {

    fun evaluate(
        catalog: List<ServiceDefinition>,
        installed: List<InstalledApp>,
    ): List<DiscoveryFinding> {
        val packages = installed.map { it.packageName }.toSet()
        return catalog.map { definition ->
            when (definition.kind) {
                ServiceKind.COMPANION_APP -> {
                    val match = installed.firstOrNull { it.packageName == definition.packageName }
                    DiscoveryFinding(
                        serviceId = definition.id,
                        detected = match != null,
                        versionName = match?.versionName,
                        note = when {
                            match == null -> "App not installed — LifeOS keeps the local mirror"
                            match.versionName != null -> "App detected · v${match.versionName}"
                            else -> "App detected"
                        },
                    )
                }

                ServiceKind.GOOGLE -> {
                    val googlePackages = listOf(
                        "com.google.android.calendar",
                        "com.google.android.gms",
                        "com.google.android.googlequicksearchbox",
                    )
                    val found = googlePackages.filter { it in packages }
                    DiscoveryFinding(
                        serviceId = definition.id,
                        detected = found.isNotEmpty(),
                        versionName = null,
                        note = when {
                            found.isEmpty() -> "No Google services detected"
                            found.contains("com.google.android.calendar") -> "Calendar detected"
                            else -> "Google Play services detected"
                        },
                    )
                }

                ServiceKind.STORAGE -> {
                    val found = "com.google.android.apps.docs" in packages
                    DiscoveryFinding(
                        serviceId = definition.id,
                        detected = found,
                        versionName = null,
                        note = if (found) {
                            "Drive app detected — choose a folder to enable backups"
                        } else {
                            "No Drive app detected — choose a folder when you are ready"
                        },
                    )
                }

                ServiceKind.BROKER -> DiscoveryFinding(
                    serviceId = definition.id,
                    detected = false,
                    versionName = null,
                    note = "Manual import — no trading permissions requested",
                )

                ServiceKind.AI -> DiscoveryFinding(
                    serviceId = definition.id,
                    detected = false,
                    versionName = null,
                    note = "Planned for a future release",
                )
            }
        }
    }

    /** Effective status after a scan, preserving an explicit user link. */
    fun statusAfterScan(
        current: ServiceStatus,
        definition: ServiceDefinition,
        finding: DiscoveryFinding,
    ): ServiceStatus = when (definition.kind) {
        ServiceKind.AI -> ServiceStatus.UNAVAILABLE
        else -> when {
            current == ServiceStatus.CONNECTED -> ServiceStatus.CONNECTED
            current == ServiceStatus.DISCOVERED &&
                definition.kind == ServiceKind.COMPANION_APP &&
                !finding.detected -> ServiceStatus.DISCONNECTED
            finding.detected && definition.kind == ServiceKind.COMPANION_APP -> ServiceStatus.DISCOVERED
            else -> current
        }
    }
}
