package com.lifeos.hub.sync.backup

import com.google.gson.Gson
import androidx.room.withTransaction
import com.lifeos.hub.data.local.BudgetEntity
import com.lifeos.hub.data.local.ExpenseEntity
import com.lifeos.hub.data.local.HoldingEntity
import com.lifeos.hub.data.local.LifeOsDatabase
import com.lifeos.hub.data.local.NoteEntity
import com.lifeos.hub.data.local.PortfolioSnapshotEntity
import com.lifeos.hub.data.local.ShoppingItemEntity
import com.lifeos.hub.data.local.TaskEntity
import com.lifeos.hub.data.local.WorkoutSessionEntity
import com.lifeos.hub.data.local.WorkoutSetEntity
import java.security.SecureRandom
import java.time.Clock
import java.time.format.DateTimeFormatter
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/** Compact JSON envelope written into every LifeOS backup. */
data class BackupFile(
    val format: String = FORMAT,
    val version: Int = VERSION,
    val createdAt: Long = 0L,
    val appVersion: String = "1.0.0",
    val payload: BackupPayload = BackupPayload(),
) {
    companion object {
        const val FORMAT = "lifeos-backup"
        const val VERSION = 1
    }
}

data class BackupPayload(
    val tasks: List<TaskEntity> = emptyList(),
    val expenses: List<ExpenseEntity> = emptyList(),
    val budgets: List<BudgetEntity> = emptyList(),
    val shopping: List<ShoppingItemEntity> = emptyList(),
    val notes: List<NoteEntity> = emptyList(),
    val holdings: List<HoldingEntity> = emptyList(),
    val snapshots: List<PortfolioSnapshotEntity> = emptyList(),
    val sessions: List<WorkoutSessionEntity> = emptyList(),
    val sets: List<WorkoutSetEntity> = emptyList(),
)

data class RestoreSummary(
    val tasks: Int,
    val expenses: Int,
    val shopping: Int,
    val notes: Int,
    val holdings: Int,
    val snapshots: Int,
    val sessions: Int,
) {
    val total: Int get() = tasks + expenses + shopping + notes + holdings + snapshots + sessions
}

/**
 * AES-GCM encryption for cloud backups.
 *
 * Layout: magic(5) | salt(16) | iv(12) | ciphertext+tag. The key is derived with
 * PBKDF2-HMAC-SHA256 so the backup can be restored on any device that knows the
 * passphrase. Pure JVM code, exercised directly by unit tests.
 */
object BackupCrypto {

    private const val MAGIC = "LIOS1"
    private const val SALT_BYTES = 16
    private const val IV_BYTES = 12
    private const val KEY_BITS = 256
    private const val ITERATIONS = 120_000

    fun isEncrypted(bytes: ByteArray): Boolean =
        bytes.size > MAGIC.length &&
            String(bytes, 0, MAGIC.length, Charsets.US_ASCII) == MAGIC

    fun encrypt(plain: ByteArray, passphrase: String): ByteArray {
        require(passphrase.isNotEmpty()) { "A backup passphrase is required" }
        val random = SecureRandom()
        val salt = ByteArray(SALT_BYTES).also(random::nextBytes)
        val iv = ByteArray(IV_BYTES).also(random::nextBytes)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv))
        val cipherText = cipher.doFinal(plain)
        return MAGIC.toByteArray(Charsets.US_ASCII) + salt + iv + cipherText
    }

    fun decrypt(bytes: ByteArray, passphrase: String): ByteArray {
        require(isEncrypted(bytes)) { "Not a LifeOS encrypted backup" }
        require(passphrase.isNotEmpty()) { "A backup passphrase is required" }
        val saltStart = MAGIC.length
        val ivStart = saltStart + SALT_BYTES
        val dataStart = ivStart + IV_BYTES
        require(bytes.size > dataStart) { "Backup is truncated" }
        val salt = bytes.copyOfRange(saltStart, ivStart)
        val iv = bytes.copyOfRange(ivStart, dataStart)
        val cipherText = bytes.copyOfRange(dataStart, bytes.size)
        val key = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(cipherText)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val raw = factory.generateSecret(spec).encoded
        return SecretKeySpec(raw, "AES")
    }
}

/**
 * Builds and restores backup documents. File-system access (Drive/SD card) is
 * intentionally left to the caller, which keeps this class testable on a plain JVM.
 */
class BackupService(
    private val db: LifeOsDatabase,
    private val gson: Gson,
    private val clock: Clock,
) {

    suspend fun buildBackupJson(): String {
        val file = BackupFile(
            createdAt = clock.millis(),
            payload = BackupPayload(
                tasks = db.taskDao().allOnce(),
                expenses = db.expenseDao().allOnce(),
                budgets = db.expenseDao().budgetsOnce(),
                shopping = db.shoppingDao().allOnce(),
                notes = db.noteDao().allOnce(),
                holdings = db.portfolioDao().holdingsOnce(),
                snapshots = db.portfolioDao().snapshotsOnce(),
                sessions = db.fitnessDao().sessionsOnce(),
                sets = db.fitnessDao().allSetsOnce(),
            ),
        )
        return gson.toJson(file)
    }

    /** Serialises the whole database, optionally encrypted with [passphrase]. */
    suspend fun buildBackupBytes(passphrase: String?, encrypt: Boolean): ByteArray {
        val json = buildBackupJson()
        return if (encrypt) {
            BackupCrypto.encrypt(json.toByteArray(Charsets.UTF_8), passphrase.orEmpty())
        } else {
            json.toByteArray(Charsets.UTF_8)
        }
    }

    /**
     * Replaces local content with the backup. Returns the number of rows restored.
     * Throws when the payload is encrypted and no/correct passphrase is supplied.
     */
    suspend fun restore(bytes: ByteArray, passphrase: String?): RestoreSummary {
        val json = if (BackupCrypto.isEncrypted(bytes)) {
            String(BackupCrypto.decrypt(bytes, passphrase.orEmpty()), Charsets.UTF_8)
        } else {
            String(bytes, Charsets.UTF_8)
        }
        val file = gson.fromJson(json, BackupFile::class.java)
            ?: throw IllegalArgumentException("Backup file is empty")
        require(file.format == BackupFile.FORMAT) { "Not a LifeOS backup" }
        val raw = file.payload ?: BackupPayload()
        // Gson leaves absent fields null; normalise once so the restore path is safe.
        val payload = raw.copy(
            tasks = raw.tasks ?: emptyList(),
            expenses = raw.expenses ?: emptyList(),
            budgets = raw.budgets ?: emptyList(),
            shopping = raw.shopping ?: emptyList(),
            notes = raw.notes ?: emptyList(),
            holdings = raw.holdings ?: emptyList(),
            snapshots = raw.snapshots ?: emptyList(),
            sessions = raw.sessions ?: emptyList(),
            sets = raw.sets ?: emptyList(),
        )

        db.withTransaction {
            db.taskDao().clear()
            db.expenseDao().clearTransactions()
            db.expenseDao().clearBudgets()
            db.shoppingDao().clear()
            db.noteDao().clear()
            db.portfolioDao().clearHoldings()
            db.portfolioDao().clearSnapshots()
            db.fitnessDao().clearSets()
            db.fitnessDao().clearSessions()

            db.taskDao().insertAll(payload.tasks)
            db.expenseDao().insertAll(payload.expenses)
            payload.budgets.forEach { db.expenseDao().upsertBudget(it) }
            db.shoppingDao().insertAll(payload.shopping)
            payload.notes.forEach { db.noteDao().insert(it) }
            if (payload.holdings.isNotEmpty()) db.portfolioDao().insertHoldings(payload.holdings)
            payload.snapshots.forEach { db.portfolioDao().insertSnapshot(it) }
            payload.sessions.forEach { session ->
                val id = db.fitnessDao().insertSession(session.copy(id = 0L))
                val related = payload.sets.filter { it.sessionId == session.id }
                if (related.isNotEmpty()) {
                    db.fitnessDao().insertSets(related.map { it.copy(id = 0L, sessionId = id) })
                }
            }
        }
        return RestoreSummary(
            tasks = payload.tasks.size,
            expenses = payload.expenses.size,
            shopping = payload.shopping.size,
            notes = payload.notes.size,
            holdings = payload.holdings.size,
            snapshots = payload.snapshots.size,
            sessions = payload.sessions.size,
        )
    }

    /** Plain-text notes export, useful for the Drive folder overflow. */
    suspend fun buildNotesMarkdown(): String {
        val notes = db.noteDao().allOnce()
        val stamp = clock.instant().atZone(clock.zone)
            .format(DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm"))
        return buildString {
            appendLine("# LifeOS notes")
            appendLine()
            appendLine("Exported $stamp")
            appendLine()
            notes.forEach { note ->
                appendLine("## ${note.title}")
                appendLine()
                appendLine(note.body.ifBlank { "_(empty note)_" })
                appendLine()
            }
        }
    }

    fun suggestedFileName(encrypt: Boolean): String {
        val stamp = clock.instant().atZone(clock.zone)
            .format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmm"))
        val suffix = if (encrypt) ".json.enc" else ".json"
        return "lifeos-backup-$stamp$suffix"
    }
}
