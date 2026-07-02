package com.ledgerai.core.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OneDriveBackupSyncTest {
    @Test
    fun unconfiguredConfigKeepsMinimalAppFolderSettings() {
        val config = OneDriveSyncConfig(clientId = "")

        assertFalse(config.configured)
        assertEquals("LedgerAI/ledgerai-current.ledgerai.json", config.currentBackupPath)
        assertTrue(config.scopes.contains("Files.ReadWrite.AppFolder"))
    }

    @Test
    fun configuredConfigUsesAppFolderPathsAndMinimalScopes() {
        val config = OneDriveSyncConfig(clientId = "client-id")

        assertTrue(config.configured)
        assertEquals("LedgerAI/ledgerai-current.ledgerai.json", config.currentBackupPath)
        assertEquals("LedgerAI/backups/", config.backupHistoryPath)
        assertEquals(
            listOf("User.Read", "Files.ReadWrite.AppFolder", "offline_access"),
            config.scopes,
        )
    }
}
