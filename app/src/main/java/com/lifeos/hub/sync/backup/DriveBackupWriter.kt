package com.lifeos.hub.sync.backup

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import java.io.IOException

data class BackupWriteResult(
    val fileName: String,
    val bytes: Int,
    val encrypted: Boolean,
    val uri: String,
)

/**
 * Writes backups into a folder the user picked with the system picker (the Drive
 * app exposes one, but any document provider works). No Drive SDK or OAuth token
 * is needed, which keeps LifeOS free of Google account permission prompts.
 */
class DriveBackupWriter(
    private val context: Context,
    private val backup: BackupService,
) {

    private val resolver get() = context.contentResolver

    suspend fun write(
        treeUri: Uri,
        encrypt: Boolean,
        passphrase: String?,
    ): BackupWriteResult {
        val tree = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IOException("The selected folder is no longer available")
        val folder = tree.findFile(FOLDER_NAME)?.takeIf { it.isDirectory }
            ?: tree.createDirectory(FOLDER_NAME)
            ?: tree
        val bytes = backup.buildBackupBytes(passphrase, encrypt)
        val name = backup.suggestedFileName(encrypt)
        val file = folder.findFile(name) ?: folder.createFile(mimeFor(encrypt), name)
            ?: throw IOException("Could not create the backup file")
        resolver.openOutputStream(file.uri)?.use { stream ->
            stream.write(bytes)
            stream.flush()
        } ?: throw IOException("Could not open the backup file for writing")
        return BackupWriteResult(
            fileName = file.name ?: name,
            bytes = bytes.size,
            encrypted = encrypt,
            uri = file.uri.toString(),
        )
    }

    fun listBackups(treeUri: Uri): List<DocumentFile> {
        val tree = DocumentFile.fromTreeUri(context, treeUri) ?: return emptyList()
        val folder = tree.findFile(FOLDER_NAME)?.takeIf { it.isDirectory } ?: return emptyList()
        return folder.listFiles()
            .filter { it.isFile && (it.name?.contains("lifeos-backup") == true) }
            .sortedByDescending { it.lastModified() }
    }

    suspend fun writeNotes(treeUri: Uri, markdown: String): String {
        val tree = DocumentFile.fromTreeUri(context, treeUri)
            ?: throw IOException("The selected folder is no longer available")
        val existing = tree.findFile("lifeos-notes.md")
        val file = existing ?: tree.createFile("text/markdown", "lifeos-notes.md")
            ?: throw IOException("Could not create the notes file")
        resolver.openOutputStream(file.uri)?.use { stream ->
            stream.write(markdown.toByteArray(Charsets.UTF_8))
        } ?: throw IOException("Could not open the notes file for writing")
        return file.name ?: "lifeos-notes.md"
    }

    private fun mimeFor(encrypt: Boolean): String =
        if (encrypt) "application/octet-stream" else "application/json"

    companion object {
        const val FOLDER_NAME = "LifeOS"
    }
}
