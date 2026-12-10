package com.lifeos.hub.sync

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.lifeos.hub.data.local.LifeOsDatabase
import com.lifeos.hub.data.local.SeedData
import com.lifeos.hub.sync.backup.BackupCrypto
import com.lifeos.hub.sync.backup.BackupService
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BackupRestoreTest {

    private lateinit var db: LifeOsDatabase
    private val clock = Clock.fixed(Instant.parse("2026-12-10T10:15:00Z"), ZoneId.of("Europe/Lisbon"))
    private lateinit var backup: BackupService

    @Before
    fun setUp() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            LifeOsDatabase::class.java,
        ).allowMainThreadQueries().build()
        backup = BackupService(db, Gson(), clock)
    }

    @After
    fun tearDown() = db.close()

    @Test
    fun encryptedBackupRestoresEveryRecord() = runTest {
        SeedData.seedIfEmpty(db, clock)
        val tasksBefore = db.taskDao().count()
        val expensesBefore = db.expenseDao().count()
        val shoppingBefore = db.shoppingDao().count()
        val snapshotsBefore = db.portfolioDao().snapshotCount()
        val sessionsBefore = db.fitnessDao().sessionCount()

        val bytes = backup.buildBackupBytes(passphrase = "hunter2-lisbon", encrypt = true)
        assertThat(BackupCrypto.isEncrypted(bytes)).isTrue()

        // Remove everything the restore is expected to bring back.
        db.taskDao().clear()
        db.expenseDao().clearTransactions()
        db.shoppingDao().clear()
        db.portfolioDao().clearSnapshots()
        db.fitnessDao().clearSets()
        db.fitnessDao().clearSessions()
        assertThat(db.taskDao().count()).isEqualTo(0)

        val summary = backup.restore(bytes, "hunter2-lisbon")

        assertThat(summary.tasks).isEqualTo(tasksBefore)
        assertThat(summary.expenses).isEqualTo(expensesBefore)
        assertThat(summary.shopping).isEqualTo(shoppingBefore)
        assertThat(summary.snapshots).isEqualTo(snapshotsBefore)
        assertThat(summary.sessions).isEqualTo(sessionsBefore)
        assertThat(db.taskDao().count()).isEqualTo(tasksBefore)
        assertThat(db.expenseDao().count()).isEqualTo(expensesBefore)
        assertThat(db.shoppingDao().count()).isEqualTo(shoppingBefore)
        assertThat(db.portfolioDao().snapshotCount()).isEqualTo(snapshotsBefore)
        assertThat(db.fitnessDao().sessionCount()).isEqualTo(sessionsBefore)
    }

    @Test
    fun wrongPassphraseLeavesTheDatabaseUntouched() = runTest {
        SeedData.seedIfEmpty(db, clock)
        val bytes = backup.buildBackupBytes(passphrase = "correct", encrypt = true)
        db.taskDao().clear()

        assertThrows(Exception::class.java) {
            kotlinx.coroutines.runBlocking { backup.restore(bytes, "incorrect") }
        }
        assertThat(db.taskDao().count()).isEqualTo(0)
    }

    @Test
    fun plainBackupIsReadableAndImportable() = runTest {
        SeedData.seedIfEmpty(db, clock)
        val bytes = backup.buildBackupBytes(passphrase = null, encrypt = false)
        assertThat(BackupCrypto.isEncrypted(bytes)).isFalse()
        val summary = backup.restore(bytes, null)
        assertThat(summary.tasks).isEqualTo(9)
        assertThat(summary.notes).isEqualTo(3)
    }

    @Test
    fun notesExportProducesMarkdown() = runTest {
        SeedData.seedIfEmpty(db, clock)
        val markdown = backup.buildNotesMarkdown()
        assertThat(markdown).startsWith("# LifeOS notes")
        assertThat(markdown).contains("## LifeOS setup")
        assertThat(markdown).contains("## Trip planning")
    }

    @Test
    fun suggestedFileNamesCarryTimestampAndExtension() {
        assertThat(backup.suggestedFileName(encrypt = true))
            .endsWith(".json.enc")
        assertThat(backup.suggestedFileName(encrypt = false))
            .endsWith(".json")
        assertThat(backup.suggestedFileName(encrypt = true)).contains("lifeos-backup-")
    }

    @Test
    fun aForeignJsonDocumentIsRejected() = runTest {
        assertThrows(Exception::class.java) {
            kotlinx.coroutines.runBlocking {
                backup.restore("""{"format":"not-lifeos"}""".toByteArray(), null)
            }
        }
    }
}
