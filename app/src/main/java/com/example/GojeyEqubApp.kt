package com.example

import android.app.Application
import com.example.data.excel.EqubExcelManager
import com.example.data.local.DatabaseBackupManager
import com.example.data.local.GojeyDatabase
import com.example.data.repository.EqubRepository
import com.example.security.SecurityManager

class GojeyEqubApp : Application() {
    val database: GojeyDatabase by lazy { GojeyDatabase.getInstance(this) }
    val securityManager: SecurityManager by lazy { SecurityManager(this) }
    val repository: EqubRepository by lazy { EqubRepository(database) }
    val excelManager: EqubExcelManager by lazy { EqubExcelManager(this) }
    val backupManager: DatabaseBackupManager by lazy { DatabaseBackupManager(this) }
}
