package com.ledgerai.core.backup

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

class BackupFileStore(context: Context) {
    private val backupDir = File(context.filesDir, "ledgerai_backups")
    private val currentFile = File(backupDir, CURRENT_FILE_NAME)
    private val fileNameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss")
        .withZone(ZoneId.systemDefault())

    suspend fun saveCurrent(json: String): File = withContext(Dispatchers.IO) {
        backupDir.mkdirs()
        currentFile.writeText(json, Charsets.UTF_8)
        val snapshot = File(backupDir, "LedgerAI-backup-${fileNameFormatter.format(Instant.now())}.ledgerai.json")
        snapshot.writeText(json, Charsets.UTF_8)
        trimHistory()
        currentFile
    }

    suspend fun saveTransactionsExcel(bytes: ByteArray): File = withContext(Dispatchers.IO) {
        backupDir.mkdirs()
        val export = File(backupDir, "LedgerAI-transactions-${fileNameFormatter.format(Instant.now())}.xlsx")
        export.writeBytes(bytes)
        export
    }

    suspend fun readCurrent(): String? = withContext(Dispatchers.IO) {
        currentFile.takeIf { it.exists() }?.readText(Charsets.UTF_8)
    }

    suspend fun latestFileName(): String? = withContext(Dispatchers.IO) {
        currentFile.takeIf { it.exists() }?.name
    }

    suspend fun listBackups(): List<File> = withContext(Dispatchers.IO) {
        backupDir.listFiles { file -> file.extension == "json" }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
    }

    private fun trimHistory(maxSnapshots: Int = 10) {
        backupDir.listFiles { file ->
            file.name.startsWith("LedgerAI-backup-") && file.extension == "json"
        }
            .orEmpty()
            .sortedByDescending { it.lastModified() }
            .drop(maxSnapshots)
            .forEach { it.delete() }
    }

    companion object {
        const val CURRENT_FILE_NAME = "ledgerai-current.ledgerai.json"
    }
}
