package com.ledgerai.core.model

import org.junit.Assert.assertEquals
import org.junit.Test

class CategoryRegistryTest {
    @Test
    fun transactionSnapshotFollowsCurrentCategoryDefinition() {
        val current = Category(
            id = 9L,
            name = "其他",
            type = TransactionType.EXPENSE,
            icon = "✨",
            color = 0xFF5394F5,
            sortOrder = 9,
            keywords = listOf("临时"),
            priority = 20,
        )
        val stale = LedgerTransaction(
            id = 1L,
            type = TransactionType.EXPENSE,
            amountCents = 1_000L,
            categoryId = 9L,
            categoryName = "其他",
            categoryIcon = "旧",
            categoryColor = 0xFFE78FA1,
            note = "临时支出",
            occurredAtMillis = 1L,
            createdAtMillis = 1L,
            updatedAtMillis = 1L,
        )

        val synced = stale.withCurrentCategory(listOf(current))

        assertEquals("✨", synced.categoryIcon)
        assertEquals(0xFF5394F5, synced.categoryColor)
    }

    @Test
    fun categorySummaryFollowsCurrentCategoryDefinition() {
        val current = Category(
            id = 9L,
            name = "其他",
            type = TransactionType.EXPENSE,
            icon = "✨",
            color = 0xFF5394F5,
            sortOrder = 9,
        )
        val stale = CategorySummary(
            categoryId = 9L,
            categoryName = "其他",
            categoryIcon = "旧",
            categoryColor = 0xFFE78FA1,
            amountCents = 2_000L,
        )

        val synced = stale.withCurrentCategory(listOf(current))

        assertEquals("✨", synced.categoryIcon)
        assertEquals(0xFF5394F5, synced.categoryColor)
    }
}
