package com.lifeos.hub.sync.imports

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.lifeos.hub.data.model.Money
import com.lifeos.hub.data.model.ShoppingStatus
import com.lifeos.hub.domain.ExpenseCategories
import java.security.MessageDigest
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

data class ParsedExpense(
    val occurredAt: Long,
    val kind: String,
    val categoryKey: String,
    val amountCents: Long,
    val note: String,
    val externalId: String,
)

data class ParsedShoppingItem(
    val externalId: String?,
    val text: String,
    val quantity: Int,
    val status: String,
    val createdAt: Long?,
)

data class ParsedSet(
    val exerciseId: String,
    val setIndex: Int,
    val weightKg: Double,
    val reps: Int,
    val warmup: Boolean,
)

data class ParsedSession(
    val externalId: String,
    val name: String,
    val startedAt: Long,
    val finishedAt: Long?,
    val notes: String,
    val sets: List<ParsedSet>,
)

data class ParsedFitness(
    val profileName: String?,
    val sessions: List<ParsedSession>,
    val exerciseNames: Map<String, String>,
    val importedKinds: List<String>,
)

/**
 * Tolerant parsers for the export formats of the apps LifeOS grew from.
 *
 * They never throw on a single malformed row: unusable rows are skipped and
 * counted, so a partial import still brings in everything it can.
 */
object ImportParsers {

    private val isoDate: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE
    private val usDate: DateTimeFormatter = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.US)
    private val euDate: DateTimeFormatter = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.US)

    // ------------------------------------------------------------------- CSV

    /** Parses a CSV document with `Date,Type,Category,Amount,Currency,Note`. */
    fun parseExpensesCsv(text: String, zone: ZoneId): Pair<List<ParsedExpense>, Int> {
        val rows = text.lineSequence()
            .map { it.trimEnd('\r') }
            .filter { it.isNotBlank() }
            .toList()
        if (rows.isEmpty()) return emptyList<ParsedExpense>() to 0

        val output = ArrayList<ParsedExpense>(rows.size)
        var skipped = 0
        var startIndex = 0
        val header = parseCsvLine(rows.first())
        if (header.firstOrNull()?.trim()?.equals("Date", ignoreCase = true) == true) {
            startIndex = 1
        }
        for (index in startIndex until rows.size) {
            val line = rows[index]
            val fields = parseCsvLine(line)
            if (fields.size < 4) {
                skipped++
                continue
            }
            val date = parseDate(fields[0], zone)
            val kind = if (fields[1].trim().equals("INCOME", ignoreCase = true)) "income" else "expense"
            val categoryLabel = fields[2].trim()
            val amount = parseAmount(fields[3])
            if (date == null || amount == null || amount <= 0L) {
                skipped++
                continue
            }
            val note = fields.getOrNull(5)?.trim().orEmpty()
            output += ParsedExpense(
                occurredAt = date,
                kind = kind,
                categoryKey = mapCategory(categoryLabel, kind),
                amountCents = amount,
                note = note,
                externalId = "csv-" + sha1(line),
            )
        }
        return output to skipped
    }

    fun parseCsvLine(line: String): List<String> {
        val fields = ArrayList<String>()
        val current = StringBuilder()
        var inQuotes = false
        var index = 0
        while (index < line.length) {
            val ch = line[index]
            when {
                inQuotes && ch == '"' && index + 1 < line.length && line[index + 1] == '"' -> {
                    current.append('"')
                    index++
                }

                ch == '"' -> inQuotes = !inQuotes
                ch == ',' && !inQuotes -> {
                    fields += current.toString()
                    current.setLength(0)
                }

                else -> current.append(ch)
            }
            index++
        }
        fields += current.toString()
        return fields
    }

    fun mapCategory(label: String, kind: String): String {
        if (kind == "income") return "income"
        val normalized = label.trim().lowercase(Locale.US)
        return when {
            normalized.contains("grocer") -> "groceries"
            normalized.contains("food") || normalized.contains("dining") || normalized.contains("restaurant") -> "eating-out"
            normalized.contains("transport") || normalized.contains("travel fare") -> "transport"
            normalized.contains("housing") || normalized.contains("rent") -> "home"
            normalized.contains("utilit") || normalized.contains("bill") -> "bills"
            normalized.contains("health") || normalized.contains("medical") -> "health"
            normalized.contains("entertain") || normalized.contains("fun") -> "fun"
            normalized.contains("shopping") -> "shopping"
            else -> ExpenseCategories.all.firstOrNull { it.label.equals(label.trim(), true) }?.key ?: "other"
        }
    }

    private fun parseAmount(raw: String): Long? {
        val cleaned = raw
            .replace("€", "")
            .replace("$", "")
            .replace("£", "")
            .replace(" ", "")
            .replace("\u00A0", "")
            .trim()
        if (cleaned.isEmpty()) return null
        val normalized = when {
            cleaned.contains(',') && cleaned.contains('.') -> cleaned.replace(",", "")
            cleaned.count { it == ',' } == 1 && cleaned.substringAfterLast(',').length <= 2 ->
                cleaned.replace(',', '.')

            cleaned.contains(',') -> cleaned.replace(",", "")
            else -> cleaned
        }
        return runCatching { Money.of(normalized.toDouble()) }.getOrNull()
    }

    private fun parseDate(raw: String, zone: ZoneId): Long? {
        val value = raw.trim().removeSurrounding("\"")
        if (value.isEmpty()) return null
        // ISO instant, ISO local date-time or ISO date.
        runCatching { return Instant.parse(value).toEpochMilli() }
        runCatching { return LocalDateTime.parse(value).atZone(zone).toInstant().toEpochMilli() }
        runCatching { return LocalDate.parse(value, isoDate).atStartOfDay(zone).toInstant().toEpochMilli() }
        runCatching { return LocalDate.parse(value, usDate).atStartOfDay(zone).toInstant().toEpochMilli() }
        runCatching { return LocalDate.parse(value, euDate).atStartOfDay(zone).toInstant().toEpochMilli() }
        // d/M/yyyy and dd.MM.yyyy fallbacks.
        val separators = listOf('/', '.', '-')
        separators.forEach { separator ->
            val parts = value.split(separator)
            if (parts.size == 3) {
                val first = parts[0].trim().toIntOrNull()
                val second = parts[1].trim().toIntOrNull()
                val third = parts[2].trim().toIntOrNull()
                if (first != null && second != null && third != null && third > 1000) {
                    val date = runCatching { LocalDate.of(third, second, first) }.getOrNull()
                    if (date != null) {
                        return date.atStartOfDay(zone).toInstant().toEpochMilli()
                    }
                }
            }
        }
        return null
    }

    // --------------------------------------------------------------- shopping

    /** Reads the My Shopping List schema v2 JSON (or a bare array of items). */
    fun parseShoppingJson(text: String): Pair<List<ParsedShoppingItem>, Int> {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return emptyList<ParsedShoppingItem>() to 0
        val root: JsonElement = runCatching { JsonParser.parseString(trimmed) }.getOrNull()
            ?: return emptyList<ParsedShoppingItem>() to 0
        val array: JsonArray = when {
            root.isJsonArray -> root.asJsonArray
            root.isJsonObject -> root.asJsonObject.getAsJsonArray("items")
                ?: JsonArray()
            else -> JsonArray()
        }
        val output = ArrayList<ParsedShoppingItem>(array.size())
        var skipped = 0
        array.forEach { element ->
            if (!element.isJsonObject) {
                skipped++
                return@forEach
            }
            val obj = element.asJsonObject
            val text = obj.stringOrNull("text") ?: obj.stringOrNull("name").orEmpty()
            val cleaned = text.trim()
            if (cleaned.isEmpty()) {
                skipped++
                return@forEach
            }
            val quantity = obj.intOrNull("qty") ?: obj.intOrNull("quantity") ?: 1
            val status = ShoppingStatus.fromKey(obj.stringOrNull("status")).key
            val created = obj.longOrNull("createdAt")
            output += ParsedShoppingItem(
                externalId = obj.stringOrNull("id"),
                text = cleaned,
                quantity = quantity.coerceIn(1, 99),
                status = status,
                createdAt = created,
            )
        }
        return output to skipped
    }

    // ---------------------------------------------------------------- fitness

    /**
     * Reads a Form Fitness backup bundle: `{ app, version, state: { profile,
     * programs, sessions, ... } }`. Only completed session history is imported;
     * the programme and settings stay in the fitness app.
     */
    fun parseFitnessJson(text: String): ParsedFitness {
        val root = runCatching { JsonParser.parseString(text.trim()) }.getOrNull() as? JsonObject
            ?: return ParsedFitness(null, emptyList(), emptyMap(), emptyList())
        val state = root.objectOrNull("state") ?: root
        val profileName = state.objectOrNull("profile")?.stringOrNull("name")
        val exerciseNames = HashMap<String, String>()
        val sessionsArray = state.getAsJsonArray("sessions") ?: JsonArray()
        val sessions = ArrayList<ParsedSession>(sessionsArray.size())
        val importedKinds = ArrayList<String>()

        sessionsArray.forEach { element ->
            val session = element as? JsonObject ?: return@forEach
            val started = session.stringOrNull("startedAt") ?: return@forEach
            val startedAt = parseIsoInstant(started) ?: return@forEach
            val finished = session.stringOrNull("completedAt")?.let(::parseIsoInstant)
            val status = session.stringOrNull("status") ?: "completed"
            if (status == "active") return@forEach
            val name = session.stringOrNull("name") ?: "Imported workout"
            val exerciseArray = session.getAsJsonArray("exercises") ?: JsonArray()
            val sets = ArrayList<ParsedSet>()
            exerciseArray.forEach { exerciseElement ->
                val exercise = exerciseElement as? JsonObject ?: return@forEach
                val exerciseId = exercise.stringOrNull("exerciseId") ?: return@forEach
                val label = exerciseId.split('-', '_')
                    .joinToString(" ") { token -> token.replaceFirstChar { it.uppercase() } }
                exerciseNames.putIfAbsent(exerciseId, label)
                val setsArray = exercise.getAsJsonArray("sets") ?: JsonArray()
                setsArray.forEachIndexed { setIndex, setElement ->
                    val set = setElement as? JsonObject ?: return@forEachIndexed
                    val completed = set.booleanOrNull("completed") ?: true
                    val weight = set.doubleOrNull("weightKg") ?: 0.0
                    val reps = set.intOrNull("reps") ?: 0
                    if (completed && reps > 0) {
                        sets += ParsedSet(
                            exerciseId = exerciseId,
                            setIndex = setIndex,
                            weightKg = weight,
                            reps = reps,
                            warmup = set.stringOrNull("type") == "warmup",
                        )
                    }
                }
            }
            sessions += ParsedSession(
                externalId = session.stringOrNull("id") ?: "session-${startedAt}",
                name = name,
                startedAt = startedAt,
                finishedAt = finished,
                notes = session.stringOrNull("notes").orEmpty(),
                sets = sets,
            )
        }
        if (state.getAsJsonArray("programs") != null) importedKinds += "programs"
        if (state.getAsJsonArray("bodyEntries") != null) importedKinds += "body"
        return ParsedFitness(
            profileName = profileName,
            sessions = sessions,
            exerciseNames = exerciseNames,
            importedKinds = importedKinds,
        )
    }

    private fun parseIsoInstant(value: String): Long? {
        runCatching { return Instant.parse(value).toEpochMilli() }
        runCatching { return LocalDateTime.parse(value).toInstant(java.time.ZoneOffset.UTC).toEpochMilli() }
        return null
    }

    private fun sha1(value: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(value.toByteArray(Charsets.UTF_8))
        return digest.take(8).joinToString("") { "%02x".format(it.toInt() and 0xFF) }
    }
}

// Small JSON helpers that keep the parsers readable.
private fun JsonObject.stringOrNull(key: String): String? =
    runCatching { if (has(key) && !get(key).isJsonNull) get(key).asString else null }.getOrNull()

private fun JsonObject.intOrNull(key: String): Int? =
    runCatching { if (has(key) && !get(key).isJsonNull) get(key).asInt else null }.getOrNull()

private fun JsonObject.longOrNull(key: String): Long? =
    runCatching { if (has(key) && !get(key).isJsonNull) get(key).asLong else null }.getOrNull()

private fun JsonObject.doubleOrNull(key: String): Double? =
    runCatching { if (has(key) && !get(key).isJsonNull) get(key).asDouble else null }.getOrNull()

private fun JsonObject.booleanOrNull(key: String): Boolean? =
    runCatching { if (has(key) && !get(key).isJsonNull) get(key).asBoolean else null }.getOrNull()

private fun JsonObject.objectOrNull(key: String): JsonObject? =
    runCatching { if (has(key) && get(key).isJsonObject) get(key).asJsonObject else null }.getOrNull()
