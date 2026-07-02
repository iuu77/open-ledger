package com.ledgerai.core.database

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerMigrationTest {
    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        LedgerDatabase::class.java,
        emptyList(),
        FrameworkSQLiteOpenHelperFactory(),
    )

    @Test
    fun migrate5To6KeepsDataAndCreatesIndexes() {
        helper.createDatabase(TEST_DB, 5).apply {
            execSQL(
                """
                CREATE TABLE IF NOT EXISTS categories (
                    id INTEGER NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    type TEXT NOT NULL,
                    icon TEXT NOT NULL,
                    color INTEGER NOT NULL,
                    sortOrder INTEGER NOT NULL,
                    isDefault INTEGER NOT NULL,
                    keywords TEXT NOT NULL DEFAULT '',
                    priority INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            execSQL(
                """
                CREATE TABLE IF NOT EXISTS transactions (
                    id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                    type TEXT NOT NULL,
                    amountCents INTEGER NOT NULL,
                    categoryId INTEGER NOT NULL,
                    categoryName TEXT NOT NULL,
                    categoryIcon TEXT NOT NULL,
                    categoryColor INTEGER NOT NULL DEFAULT 4290298568,
                    note TEXT NOT NULL,
                    merchant TEXT,
                    occurredAtMillis INTEGER NOT NULL,
                    createdAtMillis INTEGER NOT NULL,
                    updatedAtMillis INTEGER NOT NULL,
                    isPinned INTEGER NOT NULL DEFAULT 0
                )
                """.trimIndent(),
            )
            execSQL(
                """
                CREATE TABLE IF NOT EXISTS chat_messages (
                    id INTEGER NOT NULL PRIMARY KEY,
                    text TEXT NOT NULL,
                    fromUser INTEGER NOT NULL,
                    createdAtMillis INTEGER NOT NULL,
                    transactionId INTEGER,
                    kind TEXT
                )
                """.trimIndent(),
            )
            execSQL(
                "INSERT INTO transactions (id, type, amountCents, categoryId, categoryName, categoryIcon, categoryColor, note, merchant, occurredAtMillis, createdAtMillis, updatedAtMillis, isPinned) VALUES (1, 'EXPENSE', 2600, 1, '餐饮', '🍜', 4293361569, '午饭', NULL, 1000, 1000, 1000, 0)",
            )
            close()
        }

        val db = helper.runMigrationsAndValidate(TEST_DB, 6, true, LedgerMigrations.MIGRATION_5_6)

        db.query("SELECT COUNT(*) FROM transactions").use { cursor ->
            assertTrue(cursor.moveToFirst())
            assertEquals(1, cursor.getInt(0))
        }
        db.query("PRAGMA index_list('transactions')").use { cursor ->
            val indexes = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                indexes += cursor.getString(1)
            }
            assertTrue(indexes.contains("index_transactions_occurredAtMillis"))
            assertTrue(indexes.contains("index_transactions_isPinned_occurredAtMillis_id"))
            assertTrue(indexes.contains("index_transactions_categoryId_occurredAtMillis"))
        }
        db.query("PRAGMA index_list('chat_messages')").use { cursor ->
            val indexes = mutableSetOf<String>()
            while (cursor.moveToNext()) {
                indexes += cursor.getString(1)
            }
            assertTrue(indexes.contains("index_chat_messages_createdAtMillis_id"))
        }
    }

    companion object {
        private const val TEST_DB = "ledger-migration-test"
    }
}
