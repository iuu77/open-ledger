package com.ledgerai.core.database

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

object LedgerMigrations {
    val MIGRATION_1_2 = object : Migration(1, 2) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE categories ADD COLUMN keywords TEXT NOT NULL DEFAULT ''")
            db.execSQL("ALTER TABLE categories ADD COLUMN priority INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_2_3 = object : Migration(2, 3) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN isPinned INTEGER NOT NULL DEFAULT 0")
        }
    }

    val MIGRATION_3_4 = object : Migration(3, 4) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL(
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
        }
    }

    val MIGRATION_4_5 = object : Migration(4, 5) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("ALTER TABLE transactions ADD COLUMN categoryColor INTEGER NOT NULL DEFAULT 4290298568")
            db.execSQL(
                """
                UPDATE transactions
                SET categoryColor = COALESCE(
                    (SELECT color FROM categories WHERE categories.id = transactions.categoryId),
                    4290298568
                )
                """.trimIndent(),
            )
        }
    }

    val MIGRATION_5_6 = object : Migration(5, 6) {
        override fun migrate(db: SupportSQLiteDatabase) {
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_occurredAtMillis ON transactions(occurredAtMillis)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_isPinned_occurredAtMillis_id ON transactions(isPinned, occurredAtMillis, id)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_categoryId_occurredAtMillis ON transactions(categoryId, occurredAtMillis)")
            db.execSQL("CREATE INDEX IF NOT EXISTS index_chat_messages_createdAtMillis_id ON chat_messages(createdAtMillis, id)")
        }
    }

    val ALL = arrayOf(
        MIGRATION_1_2,
        MIGRATION_2_3,
        MIGRATION_3_4,
        MIGRATION_4_5,
        MIGRATION_5_6,
    )
}
