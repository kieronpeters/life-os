package com.lifeos.hub.sync

import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.data.model.ServiceKind
import com.lifeos.hub.data.model.ServiceStatus
import org.junit.Test

class DiscoveryEngineTest {

    private val companionIds = listOf("fitness", "expenses", "reminders", "shopping")

    @Test
    fun companionAppsAreDetectedByPackageName() {
        val findings = DiscoveryEngine.evaluate(
            catalog = ServiceCatalog.all,
            installed = listOf(
                InstalledApp("com.kieronpeters.form", "Form Fitness", "1.1.0"),
                InstalledApp("com.todoplanner", "Todo Planner", "1.0.0"),
            ),
        )
        val byId = findings.associateBy { it.serviceId }
        assertThat(byId.getValue("fitness").detected).isTrue()
        assertThat(byId.getValue("fitness").versionName).isEqualTo("1.1.0")
        assertThat(byId.getValue("reminders").detected).isTrue()
        assertThat(byId.getValue("expenses").detected).isFalse()
        assertThat(byId.getValue("shopping").detected).isFalse()
        assertThat(byId.getValue("expenses").note).contains("local mirror")
    }

    @Test
    fun googleIsDetectedThroughAnyKnownPackage() {
        val withCalendar = DiscoveryEngine.evaluate(
            ServiceCatalog.all,
            listOf(InstalledApp("com.google.android.calendar")),
        ).associateBy { it.serviceId }
        assertThat(withCalendar.getValue("google").detected).isTrue()
        assertThat(withCalendar.getValue("google").note).isEqualTo("Calendar detected")

        val withGmsOnly = DiscoveryEngine.evaluate(
            ServiceCatalog.all,
            listOf(InstalledApp("com.google.android.gms")),
        ).associateBy { it.serviceId }
        assertThat(withGmsOnly.getValue("google").detected).isTrue()
        assertThat(withGmsOnly.getValue("google").note).contains("Play services")

        val none = DiscoveryEngine.evaluate(ServiceCatalog.all, emptyList()).associateBy { it.serviceId }
        assertThat(none.getValue("google").detected).isFalse()
    }

    @Test
    fun driveIsReportedButNeverAssumed() {
        val findings = DiscoveryEngine.evaluate(
            ServiceCatalog.all,
            listOf(InstalledApp("com.google.android.apps.docs")),
        ).associateBy { it.serviceId }
        assertThat(findings.getValue("drive").detected).isTrue()
        assertThat(findings.getValue("drive").note).contains("choose a folder")
    }

    @Test
    fun brokersAreManualAndAssistantIsUnavailable() {
        val findings = DiscoveryEngine.evaluate(ServiceCatalog.all, emptyList()).associateBy { it.serviceId }
        // A broker is a manual import, not a package on the device.
        assertThat(findings.getValue("xtb").detected).isFalse()
        assertThat(findings.getValue("xtb").note).contains("Manual import")
        assertThat(findings.getValue("assistant").detected).isFalse()
        assertThat(findings.getValue("assistant").note).contains("future")
    }

    @Test
    fun everyCatalogEntryProducesExactlyOneFinding() {
        val findings = DiscoveryEngine.evaluate(ServiceCatalog.all, emptyList())
        assertThat(findings).hasSize(ServiceCatalog.all.size)
        assertThat(findings.map { it.serviceId }).containsNoDuplicates()
    }

    @Test
    fun scanPreservesUserLinksAndClearsStaleDetections() {
        val fitness = ServiceCatalog.byId("fitness")!!
        val detected = DiscoveryFinding("fitness", true, "1.1.0", "")
        val missing = DiscoveryFinding("fitness", false, null, "")

        assertThat(
            DiscoveryEngine.statusAfterScan(ServiceStatus.CONNECTED, fitness, missing),
        ).isEqualTo(ServiceStatus.CONNECTED)
        assertThat(
            DiscoveryEngine.statusAfterScan(ServiceStatus.DISCOVERED, fitness, missing),
        ).isEqualTo(ServiceStatus.DISCONNECTED)
        assertThat(
            DiscoveryEngine.statusAfterScan(ServiceStatus.DISCONNECTED, fitness, detected),
        ).isEqualTo(ServiceStatus.DISCOVERED)
    }

    @Test
    fun assistantStaysUnavailableEvenIfSomeoneLinksIt() {
        val assistant = ServiceCatalog.byId("assistant")!!
        assertThat(assistant.kind).isEqualTo(ServiceKind.AI)
        assertThat(
            DiscoveryEngine.statusAfterScan(
                ServiceStatus.CONNECTED,
                assistant,
                DiscoveryFinding("assistant", false, null, ""),
            ),
        ).isEqualTo(ServiceStatus.UNAVAILABLE)
    }

    @Test
    fun companionIdsAreTheFourAppsLifeOsIntegrates() {
        assertThat(companionIds).containsExactly("fitness", "expenses", "reminders", "shopping")
        companionIds.forEach { id ->
            val definition = ServiceCatalog.byId(id)
            assertThat(definition).isNotNull()
            assertThat(definition!!.kind).isEqualTo(ServiceKind.COMPANION_APP)
            assertThat(definition.packageName).isNotEmpty()
        }
    }
}
