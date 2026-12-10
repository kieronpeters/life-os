package com.lifeos.hub.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.lifeos.hub.data.local.LifeOsDatabase
import com.lifeos.hub.data.local.SeedData
import com.lifeos.hub.data.model.ProposalStatus
import com.lifeos.hub.integration.CompanionBridge
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ProposalApprovalTest {

    private lateinit var db: LifeOsDatabase
    private val clock = Clock.fixed(Instant.parse("2026-12-10T10:15:00Z"), ZoneId.of("Europe/Lisbon"))

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            LifeOsDatabase::class.java,
        ).allowMainThreadQueries().build()
    }

    @After
    fun tearDown() = db.close()

    private fun service(
        installed: Boolean,
        shareWorks: Boolean,
        copyWorks: Boolean = true,
    ) = ProposalService(
        proposalDao = db.proposalDao(),
        syncDao = db.syncDao(),
        bridge = FakeBridge(installed, shareWorks, copyWorks),
        clock = clock,
        gson = Gson(),
    )

    @Test
    fun approvingAReminderOffersItToTheCompanionApp() = runTest {
        val service = service(installed = true, shareWorks = true)
        val id = service.proposeReminder(title = "Review project update", notes = "Q4")
        assertThat(db.proposalDao().observePendingCount().first()).isEqualTo(1)

        val decision = service.approve(id)

        assertThat(decision.status).isEqualTo(ProposalStatus.APPLIED)
        assertThat(decision.message).contains("Todo Planner")
        val stored = db.proposalDao().findById(id)!!
        assertThat(stored.status).isEqualTo("applied")
        assertThat(stored.decidedAt).isNotNull()
        assertThat(stored.appliedAt).isNotNull()
        assertThat(db.syncDao().recentEvents(5).first().action).isEqualTo("approve")
    }

    @Test
    fun approvingKeepsTheLocalCopyWhenTheAppIsMissing() = runTest {
        val service = service(installed = false, shareWorks = false)
        val id = service.proposeReminder(title = "Book dentist")

        val decision = service.approve(id)

        assertThat(decision.status).isEqualTo(ProposalStatus.APPLIED)
        assertThat(decision.message).contains("not installed")
    }

    @Test
    fun aFailedHandoffIsRecordedAsFailed() = runTest {
        val service = service(installed = true, shareWorks = false, copyWorks = false)
        val id = service.proposeReminder(title = "Renew membership")

        val decision = service.approve(id)

        assertThat(decision.status).isEqualTo(ProposalStatus.FAILED)
        assertThat(db.proposalDao().findById(id)!!.status).isEqualTo("failed")
    }

    @Test
    fun clipboardFallbackIsUsedWhenSharingIsUnsupported() = runTest {
        val service = service(installed = true, shareWorks = false, copyWorks = true)
        val id = service.proposeReminder(title = "Pick up parcel")

        val decision = service.approve(id)

        assertThat(decision.status).isEqualTo(ProposalStatus.APPLIED)
        assertThat(decision.message).contains("clipboard")
    }

    @Test
    fun rejectingNeverSharesAnything() = runTest {
        val service = service(installed = true, shareWorks = true)
        val id = service.proposeReminder(title = "Plan weekend hike")

        val decision = service.reject(id)

        assertThat(decision.status).isEqualTo(ProposalStatus.REJECTED)
        assertThat(decision.message).contains("Dismissed")
        val stored = db.proposalDao().findById(id)!!
        assertThat(stored.status).isEqualTo("rejected")
        assertThat(stored.appliedAt).isNull()
    }

    @Test
    fun approvingTwiceDoesNotReprocess() = runTest {
        val service = service(installed = true, shareWorks = true)
        val id = service.proposeReminder(title = "Team meeting")
        service.approve(id)
        val second = service.approve(id)
        assertThat(second.message).contains("Already")
        assertThat(db.proposalDao().findById(id)!!.status).isEqualTo("applied")
    }

    @Test
    fun calendarProposalsUseTheCalendarComposer() = runTest {
        val service = service(installed = true, shareWorks = true)
        val id = service.proposeCalendarEvent(
            title = "Team meeting",
            description = "Weekly sync",
            beginMillis = clock.millis(),
            endMillis = clock.millis() + 3_600_000,
        )
        val decision = service.approve(id)
        assertThat(decision.status).isEqualTo(ProposalStatus.APPLIED)
        assertThat(decision.message).contains("Calendar")
    }

    @Test
    fun proposalsSurviveASeededDatabase() = runTest {
        SeedData.seedIfEmpty(db, clock)
        val service = service(installed = true, shareWorks = true)
        val id = service.proposeShoppingItem(text = "Oat milk", quantity = 2)
        assertThat(service.pending.first().single().title).isEqualTo("Oat milk")
        assertThat(service.approve(id).status).isEqualTo(ProposalStatus.APPLIED)
    }

    private class FakeBridge(
        private val installed: Boolean,
        private val shareWorks: Boolean,
        private val copyWorks: Boolean,
    ) : CompanionBridge {
        override fun installedApps(): List<InstalledApp> = if (installed) {
            listOf(InstalledApp("com.todoplanner", "Todo Planner", "1.0"))
        } else {
            emptyList()
        }

        override fun isInstalled(packageName: String): Boolean = installed
        override fun launchApp(packageName: String): Boolean = installed
        override fun shareTo(packageName: String?, subject: String, text: String): Boolean = shareWorks
        override fun copyToClipboard(text: String): Boolean = copyWorks
        override fun insertCalendarEvent(
            title: String,
            description: String,
            beginMillis: Long,
            endMillis: Long,
        ): Boolean = installed
    }
}
