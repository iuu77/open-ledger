package com.ledgerai.core.backup

import com.ledgerai.core.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerBackupJsonTest {
    @Test
    fun encodeDecodeRoundTripKeepsReadableLedgerData() {
        val backup = LedgerBackup(
            exportedAtMillis = 123456789L,
            budget = BackupBudget(monthlyBudgetCents = 600_000L),
            categories = listOf(
                BackupCategory(
                    id = 1L,
                    name = "餐饮",
                    type = TransactionType.EXPENSE,
                    icon = "🍜",
                    color = 0xFFE78FA1,
                    sortOrder = 1,
                    isDefault = true,
                    keywords = listOf("午饭", "奶茶"),
                    priority = 80,
                ),
            ),
            transactions = listOf(
                BackupTransaction(
                    id = 10L,
                    type = TransactionType.EXPENSE,
                    amountCents = 2_600L,
                    categoryId = 1L,
                    categoryName = "餐饮",
                    categoryIcon = "🍜",
                    categoryColor = 0xFFE78FA1,
                    note = "午饭",
                    merchant = null,
                    occurredAtMillis = 123456000L,
                    createdAtMillis = 123456100L,
                    updatedAtMillis = 123456200L,
                    isPinned = false,
                ),
            ),
            chatMessages = listOf(
                BackupChatMessage(
                    id = 20L,
                    text = "午饭 26",
                    fromUser = true,
                    createdAtMillis = 123456300L,
                    transactionId = 10L,
                    kind = "recorded",
                ),
            ),
        )

        val json = LedgerBackupJson.encode(backup)
        val decoded = LedgerBackupJson.decode(json)

        assertTrue(json.contains("餐饮"))
        assertTrue(json.contains("午饭"))
        assertEquals(600_000L, decoded.budget.monthlyBudgetCents)
        assertEquals("🍜", decoded.categories.single().icon)
        assertEquals(listOf("午饭", "奶茶"), decoded.categories.single().keywords)
        assertEquals(2_600L, decoded.transactions.single().amountCents)
        assertEquals("recorded", decoded.chatMessages.single().kind)
    }
}
