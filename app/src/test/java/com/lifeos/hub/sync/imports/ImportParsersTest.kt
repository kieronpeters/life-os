package com.lifeos.hub.sync.imports

import com.google.common.truth.Truth.assertThat
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Test

class ImportParsersTest {

    private val zone = ZoneId.of("Europe/Lisbon")

    @Test
    fun parsesExpensesCsvWithQuotedFieldsAndUsDates() {
        val csv = """
            Date,Type,Category,Amount,Currency,Note
            "Nov 20, 2026","EXPENSE","Groceries",96.40,EUR,"Weekly shop, bigger than usual"
            "Nov 21, 2026","INCOME","Salary","2500.00",EUR,""
        """.trimIndent()

        val (rows, skipped) = ImportParsers.parseExpensesCsv(csv, zone)

        assertThat(skipped).isEqualTo(0)
        assertThat(rows).hasSize(2)
        val grocery = rows.first()
        assertThat(grocery.categoryKey).isEqualTo("groceries")
        assertThat(grocery.amountCents).isEqualTo(9_640)
        assertThat(grocery.kind).isEqualTo("expense")
        assertThat(grocery.note).isEqualTo("Weekly shop, bigger than usual")
        assertThat(grocery.externalId).startsWith("csv-")
        assertThat(
            java.time.Instant.ofEpochMilli(grocery.occurredAt).atZone(zone).toLocalDate(),
        ).isEqualTo(LocalDate.of(2026, 11, 20))

        val salary = rows[1]
        assertThat(salary.kind).isEqualTo("income")
        assertThat(salary.categoryKey).isEqualTo("income")
        assertThat(salary.amountCents).isEqualTo(250_000)
    }

    @Test
    fun skipsMalformedRowsAndContinues() {
        val csv = """
            Date,Type,Category,Amount,Currency,Note
            nonsense
            "2026-11-22","EXPENSE","Transport","12,50",EUR,"Tram"
        """.trimIndent()
        val (rows, skipped) = ImportParsers.parseExpensesCsv(csv, zone)
        assertThat(skipped).isEqualTo(1)
        assertThat(rows).hasSize(1)
        assertThat(rows.first().amountCents).isEqualTo(1_250)
    }

    @Test
    fun mapsCompanionCategoryLabels() {
        assertThat(ImportParsers.mapCategory("Food & Dining", "expense")).isEqualTo("eating-out")
        assertThat(ImportParsers.mapCategory("Housing", "expense")).isEqualTo("home")
        assertThat(ImportParsers.mapCategory("Utilities", "expense")).isEqualTo("bills")
        assertThat(ImportParsers.mapCategory("Entertainment", "expense")).isEqualTo("fun")
        assertThat(ImportParsers.mapCategory("Travel", "expense")).isEqualTo("other")
        assertThat(ImportParsers.mapCategory("Groceries", "expense")).isEqualTo("groceries")
        assertThat(ImportParsers.mapCategory("Salary", "income")).isEqualTo("income")
    }

    @Test
    fun csvLineParserHandlesEscapedQuotes() {
        assertThat(ImportParsers.parseCsvLine("""a,"b,c","d""e""""))
            .containsExactly("a", "b,c", "d\"e")
            .inOrder()
    }

    @Test
    fun parsesShoppingListJsonAndNormalisesItems() {
        val json = """
            {"version":2,"items":[
              {"id":"a","text":"  Milk  ","qty":1,"status":"to-buy","createdAt":5},
              {"id":"b","text":"   ","qty":2},
              {"text":"Eggs","qty":500,"status":"bought"}
            ]}
        """.trimIndent()

        val (items, skipped) = ImportParsers.parseShoppingJson(json)

        assertThat(skipped).isEqualTo(1)
        assertThat(items).hasSize(2)
        assertThat(items.first().text).isEqualTo("Milk")
        assertThat(items.first().externalId).isEqualTo("a")
        assertThat(items.last().quantity).isEqualTo(99)
        assertThat(items.last().status).isEqualTo("bought")
    }

    @Test
    fun parsesShoppingListBareArray() {
        val json = """[{"text":"Coffee","qty":1,"status":"bought"}]"""
        val (items, skipped) = ImportParsers.parseShoppingJson(json)
        assertThat(skipped).isEqualTo(0)
        assertThat(items.single().text).isEqualTo("Coffee")
    }

    @Test
    fun parsesFitnessBackupSessionsAndSkipsIncompleteSets() {
        val json = """
            {
              "app": "form-fitness",
              "version": 1,
              "state": {
                "profile": {"name": "Alex Rivera"},
                "programs": [],
                "sessions": [
                  {
                    "id": "s1",
                    "name": "Upper Body",
                    "startedAt": "2026-12-08T17:30:00.000Z",
                    "completedAt": "2026-12-08T18:30:00.000Z",
                    "status": "completed",
                    "notes": "Felt strong",
                    "exercises": [
                      {
                        "exerciseId": "bench-press",
                        "sets": [
                          {"weightKg": 80, "reps": 8, "completed": true, "type": "normal"},
                          {"weightKg": 90, "reps": 9, "completed": true, "type": "normal"},
                          {"weightKg": 100, "reps": 10, "completed": false, "type": "normal"}
                        ]
                      }
                    ]
                  },
                  {
                    "id": "s2",
                    "name": "Active session",
                    "startedAt": "2026-12-09T17:30:00.000Z",
                    "status": "active",
                    "exercises": []
                  }
                ]
              }
            }
        """.trimIndent()

        val parsed = ImportParsers.parseFitnessJson(json)

        assertThat(parsed.profileName).isEqualTo("Alex Rivera")
        assertThat(parsed.sessions).hasSize(1)
        val session = parsed.sessions.single()
        assertThat(session.name).isEqualTo("Upper Body")
        assertThat(session.notes).isEqualTo("Felt strong")
        assertThat(session.sets).hasSize(2)
        assertThat(session.sets.map { it.reps }).containsExactly(8, 9).inOrder()
        assertThat(parsed.exerciseNames["bench-press"]).isEqualTo("Bench Press")
        assertThat(parsed.importedKinds).contains("programs")
    }

    @Test
    fun invalidDocumentsNeverThrow() {
        assertThat(ImportParsers.parseShoppingJson("not json").first).isEmpty()
        assertThat(ImportParsers.parseFitnessJson("{").sessions).isEmpty()
        assertThat(ImportParsers.parseExpensesCsv("", zone).first).isEmpty()
    }
}
