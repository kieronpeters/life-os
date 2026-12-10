package com.lifeos.hub.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.core.util.Dates
import com.lifeos.hub.data.local.ExpenseEntity
import com.lifeos.hub.data.local.LifeOsDatabase
import com.lifeos.hub.data.local.SeedData
import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.local.TaskEntity
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LifeOsDatabaseTest {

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
    fun tearDown() {
        db.close()
    }

    @Test
    fun seedCreatesACompleteFirstRun() = runTest {
        SeedData.seedIfEmpty(db, clock)

        assertThat(db.taskDao().count()).isEqualTo(9)
        assertThat(db.expenseDao().count()).isEqualTo(10)
        assertThat(db.shoppingDao().count()).isEqualTo(5)
        assertThat(db.portfolioDao().holdingCount()).isEqualTo(6)
        assertThat(db.portfolioDao().snapshotCount()).isEqualTo(30)
        assertThat(db.noteDao().count()).isEqualTo(3)
        assertThat(db.proposalDao().count()).isEqualTo(0)
        assertThat(db.serviceDao().all()).hasSize(9)

        val days = db.fitnessDao().daysOnce()
        assertThat(days).hasSize(5)
        assertThat(days.map { it.name })
            .containsExactly("Push", "Pull", "Legs", "Upper Body", "Lower Body")
            .inOrder()
        assertThat(db.fitnessDao().exercisesOnce()).hasSize(24)
        assertThat(db.fitnessDao().sessionCount()).isEqualTo(3)
    }

    @Test
    fun seedingIsIdempotent() = runTest {
        SeedData.seedIfEmpty(db, clock)
        val firstCount = db.taskDao().count()
        SeedData.seedIfEmpty(db, clock)
        assertThat(db.taskDao().count()).isEqualTo(firstCount)
    }

    @Test
    fun taskQueriesReflectDoneStateAndOrdering() = runTest {
        val now = clock.millis()
        val open = db.taskDao().insert(TaskEntity(title = "Open", dueAt = now, createdAt = 1))
        val later = db.taskDao().insert(TaskEntity(title = "Later", dueAt = now + 60_000, createdAt = 2))
        val done = db.taskDao().insert(TaskEntity(title = "Done", isDone = true, completedAt = now))

        val all = db.taskDao().observeAll().first()
        assertThat(all.first().id).isEqualTo(open)
        assertThat(all.map { it.id }).containsExactly(open, later, done).inOrder()

        db.taskDao().setDone(open, true, now, now + 10)
        val openAfter = db.taskDao().observeOpenCount().first()
        assertThat(openAfter).isEqualTo(1)
        assertThat(db.taskDao().findById(open)!!.isDone).isTrue()
    }

    @Test
    fun expenseSumsRespectTheMonthWindow() = runTest {
        val zone = clock.zone
        val decemberStart = Dates.at(LocalDate.of(2026, 12, 1), java.time.LocalTime.of(9, 0), zone).toEpochMilli()
        val november = Dates.at(LocalDate.of(2026, 11, 30), java.time.LocalTime.of(9, 0), zone).toEpochMilli()
        db.expenseDao().insert(ExpenseEntity(amountCents = 5_000, categoryKey = "groceries", occurredAt = decemberStart))
        db.expenseDao().insert(ExpenseEntity(amountCents = 9_000, categoryKey = "groceries", occurredAt = november))
        db.expenseDao().insert(
            ExpenseEntity(
                amountCents = 2_000,
                kind = "income",
                categoryKey = "income",
                occurredAt = decemberStart,
            ),
        )

        val range = Dates.monthRange(LocalDate.of(2026, 12, 10), zone)
        assertThat(db.expenseDao().sum("expense", range.first, range.last + 1)).isEqualTo(5_000)
        assertThat(db.expenseDao().sum("income", range.first, range.last + 1)).isEqualTo(2_000)

        val categories = db.expenseDao().observeByCategory(range.first, range.last + 1).first()
        assertThat(categories.map { it.categoryKey }).containsExactly("groceries")
        assertThat(categories.single().totalCents).isEqualTo(5_000)
    }

    @Test
    fun shoppingStatusUpdatesAndOrderingPutOpenItemsFirst() = runTest {
        val now = clock.millis()
        db.shoppingDao().insert(ShoppingItemEntity(text = "Bought", status = "bought", createdAt = now - 100))
        db.shoppingDao().insert(ShoppingItemEntity(text = "Open", status = "to-buy", createdAt = now))
        val items = db.shoppingDao().observeAll().first()
        assertThat(items.map { it.text }).containsExactly("Open", "Bought").inOrder()
        assertThat(db.shoppingDao().observeOpenCount().first()).isEqualTo(1)
    }

    @Test
    fun servicesRoundTripLinksAndSyncMetadata() = runTest {
        SeedData.seedIfEmpty(db, clock)
        val before = db.serviceDao().findById("drive")!!
        assertThat(before.status).isEqualTo("disconnected")

        db.serviceDao().updateLink("drive", "connected", "LifeOS folder", null)
        db.serviceDao().updateDetection("drive", true, "24.01")
        db.serviceDao().updateSync("drive", 1234L, "success", "Backup written")

        val after = db.serviceDao().findById("drive")!!
        assertThat(after.status).isEqualTo("connected")
        assertThat(after.detected).isTrue()
        assertThat(after.discoveredVersion).isEqualTo("24.01")
        assertThat(after.lastSyncAt).isEqualTo(1234L)
        assertThat(after.lastMessage).isEqualTo("Backup written")
    }

    @Test
    fun proposalLifecyclePersistsDecisions() = runTest {
        val id = db.proposalDao().insert(
            com.lifeos.hub.data.local.ProposalEntity(
                kind = "task",
                title = "Send invoice",
                detail = "Todo Planner",
                payloadJson = "{}",
                targetServiceId = "reminders",
            ),
        )
        assertThat(db.proposalDao().observePendingCount().first()).isEqualTo(1)
        db.proposalDao().setStatus(id, "applied", 10L, 10L, "Offered to Todo Planner")
        assertThat(db.proposalDao().observePendingCount().first()).isEqualTo(0)
        val stored = db.proposalDao().findById(id)!!
        assertThat(stored.status).isEqualTo("applied")
        assertThat(stored.resultMessage).isEqualTo("Offered to Todo Planner")
    }
}
