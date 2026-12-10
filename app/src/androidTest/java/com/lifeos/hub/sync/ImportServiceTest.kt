package com.lifeos.hub.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.lifeos.hub.data.local.LifeOsDatabase
import com.lifeos.hub.sync.imports.ImportService
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ImportServiceTest {

    private lateinit var db: LifeOsDatabase
    private lateinit var imports: ImportService
    private val clock = Clock.fixed(Instant.parse("2026-12-10T10:15:00Z"), ZoneId.of("Europe/Lisbon"))

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            LifeOsDatabase::class.java,
        ).allowMainThreadQueries().build()
        imports = ImportService(db, clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun csvImportIsIdempotentAndKeepsCategories() = runTest {
        val csv = """
            Date,Type,Category,Amount,Currency,Note
            "Nov 20, 2026","EXPENSE","Groceries",96.40,EUR,"Weekly shop"
            "Nov 21, 2026","INCOME","Salary","2500.00",EUR,""
        """.trimIndent()

        val first = imports.importExpensesCsv(csv)
        assertThat(first.imported).isEqualTo(2)
        assertThat(first.skipped).isEqualTo(0)
        assertThat(db.expenseDao().count()).isEqualTo(2)

        val second = imports.importExpensesCsv(csv)
        assertThat(second.imported).isEqualTo(0)
        assertThat(second.skipped).isEqualTo(2)
        assertThat(db.expenseDao().count()).isEqualTo(2)

        val grocery = db.expenseDao().allOnce().first { it.kind == "expense" }
        assertThat(grocery.categoryKey).isEqualTo("groceries")
        assertThat(grocery.amountCents).isEqualTo(9_640)
        assertThat(grocery.origin).isEqualTo("imported")
    }

    @Test
    fun shoppingImportClampsAndDeduplicates() = runTest {
        val json = """
            {"version":2,"items":[
              {"id":"a","text":"Milk","qty":0,"status":"to-buy"},
              {"id":"b","text":"  Eggs ","qty":500,"status":"bought"}
            ]}
        """.trimIndent()

        val first = imports.importShoppingJson(json)
        assertThat(first.imported).isEqualTo(2)
        val items = db.shoppingDao().allOnce()
        assertThat(items.map { it.text }).containsExactly("Milk", "Eggs")
        assertThat(items.first { it.text == "Milk" }.quantity).isEqualTo(1)
        assertThat(items.first { it.text == "Eggs" }.quantity).isEqualTo(99)
        assertThat(items.first { it.text == "Eggs" }.status).isEqualTo("bought")

        val second = imports.importShoppingJson(json)
        assertThat(second.imported).isEqualTo(0)
        assertThat(db.shoppingDao().count()).isEqualTo(2)
    }

    @Test
    fun fitnessImportCreatesSessionsWithSetsAndSkipsAlreadyImported() = runTest {
        val json = """
            {
              "app": "form-fitness",
              "version": 1,
              "state": {
                "sessions": [
                  {
                    "id": "s1",
                    "name": "Upper Body",
                    "startedAt": "2026-12-08T17:30:00.000Z",
                    "completedAt": "2026-12-08T18:30:00.000Z",
                    "status": "completed",
                    "exercises": [
                      {"exerciseId": "bench-press", "sets": [
                        {"weightKg": 80, "reps": 8, "completed": true},
                        {"weightKg": 80, "reps": 9, "completed": true}
                      ]}
                    ]
                  }
                ]
              }
            }
        """.trimIndent()

        val first = imports.importFitnessJson(json)
        assertThat(first.imported).isEqualTo(1)
        assertThat(db.fitnessDao().sessionCount()).isEqualTo(1)
        val session = db.fitnessDao().sessionsOnce().single()
        assertThat(session.title).isEqualTo("Upper Body")
        assertThat(session.totalSets).isEqualTo(2)
        assertThat(session.totalReps).isEqualTo(17)
        assertThat(session.volumeKg).isWithin(0.001).of(1_360.0)
        assertThat(db.fitnessDao().setsForSession(session.id)).hasSize(2)

        val second = imports.importFitnessJson(json)
        assertThat(second.imported).isEqualTo(0)
        assertThat(second.skipped).isEqualTo(1)
        assertThat(db.fitnessDao().sessionCount()).isEqualTo(1)
    }
}
