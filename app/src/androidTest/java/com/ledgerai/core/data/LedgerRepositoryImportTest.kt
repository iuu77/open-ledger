package com.ledgerai.core.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.ledgerai.core.backup.BackupBudget
import com.ledgerai.core.backup.BackupCategory
import com.ledgerai.core.backup.BackupChatMessage
import com.ledgerai.core.backup.BackupImportOptions
import com.ledgerai.core.backup.BackupTransaction
import com.ledgerai.core.backup.LedgerBackup
import com.ledgerai.core.database.LedgerDatabase
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.StoredChatMessage
import com.ledgerai.core.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class LedgerRepositoryImportTest {
    private lateinit var database: LedgerDatabase
    private lateinit var repository: LedgerRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, LedgerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = LedgerRepository(database.ledgerDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun importSettingsOnlyKeepsTransactionsAndChat() = runTest {
        repository.initializeDefaults()
        val food = repository.categoriesOnce().first { it.name == "餐饮" }
        repository.addTransaction(sampleTransaction(food))
        repository.saveChatMessage(StoredChatMessage(1L, "午饭 26", true, 1_000L, null, null))

        repository.importBackup(
            sampleBackup(
                categories = listOf(
                    backupCategory(id = 900L, name = "自定义", icon = "✨", color = 0xFF5394F5),
                ),
                transactions = emptyList(),
                messages = emptyList(),
            ),
            BackupImportOptions(replaceSettings = true, replaceTransactions = false, replaceChat = false),
        )

        assertTrue(repository.categoriesOnce().any { it.name == "自定义" })
        assertEquals(1, repository.transactionsOnce().size)
        assertEquals(1, database.ledgerDao().chatMessagesOnce().size)
    }

    @Test
    fun importTransactionsOnlyFiltersInvalidAmountsAndKeepsChat() = runTest {
        repository.initializeDefaults()
        repository.saveChatMessage(StoredChatMessage(1L, "历史聊天", false, 1_000L, null, "notice"))
        val food = repository.categoriesOnce().first { it.name == "餐饮" }

        repository.importBackup(
            sampleBackup(
                transactions = listOf(
                    backupTransaction(id = 10L, amountCents = 2_600L, category = food),
                    backupTransaction(id = 11L, amountCents = 0L, category = food),
                    backupTransaction(id = 12L, amountCents = -1L, category = food),
                ),
            ),
            BackupImportOptions(replaceSettings = false, replaceTransactions = true, replaceChat = false),
        )

        assertEquals(listOf(2_600L), repository.transactionsOnce().map { it.amountCents })
        assertEquals(1, database.ledgerDao().chatMessagesOnce().size)
    }

    @Test
    fun importedUncategorizedIsNormalizedAndNotUserEditableShape() = runTest {
        repository.importBackup(
            sampleBackup(
                categories = listOf(
                    backupCategory(
                        id = 1000L,
                        name = "无分类",
                        icon = "乱",
                        color = 0xFF000000,
                        priority = 90,
                        keywords = listOf("不该有"),
                    ),
                ),
            ),
            BackupImportOptions(replaceSettings = true, replaceTransactions = false, replaceChat = false),
        )

        val uncategorized = repository.categoriesOnce().filter { it.name == "无分类" }

        assertTrue(uncategorized.isNotEmpty())
        assertTrue(uncategorized.all { it.icon == "❌" })
        assertTrue(uncategorized.all { it.keywords.isEmpty() })
        assertTrue(uncategorized.all { it.priority == Int.MIN_VALUE })
    }

    private fun sampleBackup(
        categories: List<BackupCategory> = emptyList(),
        transactions: List<BackupTransaction> = emptyList(),
        messages: List<BackupChatMessage> = emptyList(),
    ) = LedgerBackup(
        budget = BackupBudget(monthlyBudgetCents = 500_000L),
        categories = categories,
        transactions = transactions,
        chatMessages = messages,
    )

    private fun sampleTransaction(category: Category) = LedgerTransaction(
        id = 0L,
        type = category.type,
        amountCents = 2_600L,
        categoryId = category.id,
        categoryName = category.name,
        categoryIcon = category.icon,
        categoryColor = category.color,
        note = "午饭",
        occurredAtMillis = 1_000L,
        createdAtMillis = 1_000L,
        updatedAtMillis = 1_000L,
    )

    private fun backupCategory(
        id: Long,
        name: String,
        icon: String,
        color: Long,
        type: TransactionType = TransactionType.EXPENSE,
        priority: Int = 50,
        keywords: List<String> = emptyList(),
    ) = BackupCategory(
        id = id,
        name = name,
        type = type,
        icon = icon,
        color = color,
        sortOrder = 1,
        isDefault = false,
        keywords = keywords,
        priority = priority,
    )

    private fun backupTransaction(
        id: Long,
        amountCents: Long,
        category: Category,
    ) = BackupTransaction(
        id = id,
        type = category.type,
        amountCents = amountCents,
        categoryId = category.id,
        categoryName = category.name,
        categoryIcon = category.icon,
        categoryColor = category.color,
        note = "午饭",
        merchant = null,
        occurredAtMillis = 1_000L,
        createdAtMillis = 1_000L,
        updatedAtMillis = 1_000L,
        isPinned = false,
    )
}
