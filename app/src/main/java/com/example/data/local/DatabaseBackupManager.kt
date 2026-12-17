package com.example.data.local

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

data class DatabaseBackupPreview(
    val isValid: Boolean,
    val errorMessageTigrinya: String? = null,
    val groupCount: Int = 0,
    val memberCount: Int = 0,
    val ticketCount: Int = 0,
    val paymentCount: Int = 0,
    val winnerCount: Int = 0,
    val roundCount: Int = 0
)

sealed class BackupOperationResult {
    data class Success(val messageTigrinya: String) : BackupOperationResult()
    data class Error(val messageTigrinya: String) : BackupOperationResult()
}

class DatabaseBackupManager(private val context: Context) {

    suspend fun exportFullDatabase(uri: Uri, database: GojeyDatabase): BackupOperationResult =
        withContext(Dispatchers.IO) {
            try {
                database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c ->
                    while (c.moveToNext()) {}
                }
                val dbFile = context.getDatabasePath(GojeyDatabase.DATABASE_NAME)
                if (!dbFile.exists()) {
                    return@withContext BackupOperationResult.Error("ዳታቤዝ ፋይል ኣይተረኽበን")
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    FileInputStream(dbFile).use { input ->
                        input.copyTo(out)
                    }
                } ?: return@withContext BackupOperationResult.Error("ናብ ዝተመረፀ ፋይል ምፅሓፍ ኣይተኻእለን")

                BackupOperationResult.Success("ምሉእ SQLite ዳታቤዝ ባካፕ ብዓወት ተቀሚጡ")
            } catch (e: Exception) {
                BackupOperationResult.Error("ምውፃእ ባካፕ ኣይተዓወተን: ${e.localizedMessage ?: ""}")
            }
        }

    suspend fun inspectDatabaseBackup(uri: Uri): Pair<DatabaseBackupPreview, File?> =
        withContext(Dispatchers.IO) {
            val stagedFile = File(context.cacheDir, "staged_restore_${System.currentTimeMillis()}.db")
            try {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(stagedFile).use { out ->
                        input.copyTo(out)
                    }
                } ?: return@withContext DatabaseBackupPreview(
                    isValid = false,
                    errorMessageTigrinya = "ባካፕ ፋይል ምንባብ ኣይተኻእለን"
                ) to null

                if (!hasSqliteHeader(stagedFile)) {
                    stagedFile.delete()
                    return@withContext DatabaseBackupPreview(
                        isValid = false,
                        errorMessageTigrinya = "እዚ ፋይል ትኽክለኛ SQLite ዳታቤዝ ኣይኮነን"
                    ) to null
                }

                val preview = inspectSqliteFile(stagedFile)
                if (!preview.isValid) {
                    stagedFile.delete()
                    preview to null
                } else {
                    preview to stagedFile
                }
            } catch (e: Exception) {
                stagedFile.delete()
                DatabaseBackupPreview(
                    isValid = false,
                    errorMessageTigrinya = "ምርግጋፅ ባካፕ ኣይተዓወተን: ${e.localizedMessage ?: ""}"
                ) to null
            }
        }

    suspend fun restoreFullDatabase(
        stagedFile: File,
        currentDatabase: GojeyDatabase
    ): BackupOperationResult = withContext(Dispatchers.IO) {
        if (!stagedFile.exists() || !hasSqliteHeader(stagedFile)) {
            return@withContext BackupOperationResult.Error("ዝተመረፀ ባካፕ ፋይል ኣይተረኽበን ወይ ትኽክል ኣይኮነን")
        }

        val check = inspectSqliteFile(stagedFile)
        if (!check.isValid) {
            stagedFile.delete()
            return@withContext BackupOperationResult.Error(
                check.errorMessageTigrinya ?: "ጥዕና ባካፕ ዳታቤዝ ኣይተረጋገፀን"
            )
        }

        val dbFile = context.getDatabasePath(GojeyDatabase.DATABASE_NAME)
        val safetyBackup = File(context.filesDir, "gojey_db_pre_restore_safety.db")

        try {
            currentDatabase.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(TRUNCATE)").use { c ->
                while (c.moveToNext()) {}
            }
            if (dbFile.exists()) {
                FileInputStream(dbFile).use { input ->
                    FileOutputStream(safetyBackup).use { out ->
                        input.copyTo(out)
                    }
                }
            }

            GojeyDatabase.closeInstance()
            File("${dbFile.absolutePath}-wal").delete()
            File("${dbFile.absolutePath}-shm").delete()
            File("${dbFile.absolutePath}-journal").delete()

            dbFile.parentFile?.mkdirs()
            FileInputStream(stagedFile).use { input ->
                FileOutputStream(dbFile).use { out ->
                    input.copyTo(out)
                }
            }

            // Verify reopened Room database succeeds integrity check
            val reopened = GojeyDatabase.getInstance(context)
            reopened.openHelper.writableDatabase.query("PRAGMA integrity_check").use { c ->
                val ok = c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
                if (!ok) throw IllegalStateException("Integrity check failed after restore")
            }
            stagedFile.delete()
            BackupOperationResult.Success("ምሉእ SQLite ዳታቤዝ ብዓወት ተመሊሱ")
        } catch (_: Exception) {
            // Rollback from safety backup
            runCatching {
                GojeyDatabase.closeInstance()
                File("${dbFile.absolutePath}-wal").delete()
                File("${dbFile.absolutePath}-shm").delete()
                if (safetyBackup.exists()) {
                    FileInputStream(safetyBackup).use { input ->
                        FileOutputStream(dbFile).use { out ->
                            input.copyTo(out)
                        }
                    }
                }
                GojeyDatabase.getInstance(context)
            }
            stagedFile.delete()
            BackupOperationResult.Error("ምምላስ ዳታቤዝ ኣይተዓወተን፤ ናይ ቀደም ዳታኹም ተዓቂቡ እዩ")
        }
    }

    private fun hasSqliteHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 16L) return false
        val header = ByteArray(16)
        FileInputStream(file).use { input ->
            if (input.read(header) < 16) return false
        }
        return String(header, Charsets.US_ASCII) == "SQLite format 3\u0000"
    }

    private fun inspectSqliteFile(file: File): DatabaseBackupPreview {
        var sqliteDb: SQLiteDatabase? = null
        return try {
            sqliteDb = SQLiteDatabase.openDatabase(file.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val integrityOk = sqliteDb.rawQuery("PRAGMA integrity_check", null).use { c ->
                c.moveToFirst() && c.getString(0).equals("ok", ignoreCase = true)
            }
            if (!integrityOk) {
                return DatabaseBackupPreview(
                    isValid = false,
                    errorMessageTigrinya = "እዚ ዳታቤዝ ፋይል ተበላሽዩ እዩ (Integrity Check Failed)"
                )
            }

            val requiredTables = listOf("equb_groups", "members", "tickets", "payments", "winner_history")
            val existingTables = mutableSetOf<String>()
            sqliteDb.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { c ->
                while (c.moveToNext()) {
                    existingTables.add(c.getString(0))
                }
            }
            if (!existingTables.containsAll(requiredTables)) {
                return DatabaseBackupPreview(
                    isValid = false,
                    errorMessageTigrinya = "እዚ ፋይል ናይ ጎጀይ ዕቁብ ሰንጠረዣት የብሉን"
                )
            }

            fun countTable(table: String): Int {
                return if (table in existingTables) {
                    sqliteDb.rawQuery("SELECT COUNT(*) FROM $table", null).use { c ->
                        if (c.moveToFirst()) c.getInt(0) else 0
                    }
                } else 0
            }

            DatabaseBackupPreview(
                isValid = true,
                groupCount = countTable("equb_groups"),
                memberCount = countTable("members"),
                ticketCount = countTable("tickets"),
                paymentCount = countTable("payments"),
                winnerCount = countTable("winner_history"),
                roundCount = countTable("rounds")
            )
        } catch (e: Exception) {
            DatabaseBackupPreview(
                isValid = false,
                errorMessageTigrinya = "ዳታቤዝ ምፍታሽ ኣይተኻእለን: ${e.localizedMessage ?: ""}"
            )
        } finally {
            sqliteDb?.close()
        }
    }
}
