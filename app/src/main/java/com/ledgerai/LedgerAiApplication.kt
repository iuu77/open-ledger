package com.ledgerai

import android.app.Application
import androidx.room.Room
import com.ledgerai.core.backup.BackupFileStore
import com.ledgerai.core.backup.OneDriveBackupSync
import com.ledgerai.core.backup.WebDavBackupSync
import com.ledgerai.core.backup.WebDavPreferences
import com.ledgerai.core.data.BudgetPreferences
import com.ledgerai.core.data.LedgerRepository
import com.ledgerai.core.database.LedgerDatabase
import com.ledgerai.core.database.LedgerMigrations
import com.ledgerai.core.parser.LedgerTextParser

class LedgerAiApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        val database = Room.databaseBuilder(
            this,
            LedgerDatabase::class.java,
            "ledgerai.db",
        )
            .addMigrations(*LedgerMigrations.ALL)
            .createFromAsset("databases/ledgerai.db")
            .build()
        val appContext = this
        container = AppContainer(
            repository = LedgerRepository(database.ledgerDao()),
            budgetPreferences = BudgetPreferences(this),
            backupFileStore = BackupFileStore(this),
            oneDriveBackupSyncProvider = { OneDriveBackupSync(appContext) },
            webDavBackupSyncProvider = { WebDavBackupSync(WebDavPreferences(appContext)) },
            parser = LedgerTextParser(),
        )
    }

}

data class AppContainer(
    val repository: LedgerRepository,
    val budgetPreferences: BudgetPreferences,
    val backupFileStore: BackupFileStore,
    private val oneDriveBackupSyncProvider: () -> OneDriveBackupSync,
    private val webDavBackupSyncProvider: () -> WebDavBackupSync,
    val parser: LedgerTextParser,
) {
    val oneDriveBackupSync: OneDriveBackupSync by lazy(LazyThreadSafetyMode.NONE) { oneDriveBackupSyncProvider() }
    val webDavBackupSync: WebDavBackupSync by lazy(LazyThreadSafetyMode.NONE) { webDavBackupSyncProvider() }
}
