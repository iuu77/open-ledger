package com.ledgerai.core.model

import java.time.LocalDate
import java.time.YearMonth

enum class TransactionType {
    EXPENSE,
    INCOME,
}

data class Category(
    val id: Long,
    val name: String,
    val type: TransactionType,
    val icon: String,
    val color: Long,
    val sortOrder: Int,
    val isDefault: Boolean = true,
    val keywords: List<String> = emptyList(),
    val priority: Int = 0,
)

data class LedgerTransaction(
    val id: Long = 0,
    val type: TransactionType,
    val amountCents: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Long,
    val note: String,
    val merchant: String? = null,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isPinned: Boolean = false,
)

data class Budget(
    val month: YearMonth,
    val amountCents: Long,
    val warningRatio: Float,
)

data class MonthSummary(
    val expenseCents: Long = 0,
    val incomeCents: Long = 0,
) {
    val balanceCents: Long = incomeCents - expenseCents
}

data class CategorySummary(
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val amountCents: Long,
    val categoryColor: Long = 0xFFB8C2C8,
)

data class DailySummary(
    val date: LocalDate,
    val expenseCents: Long,
    val incomeCents: Long,
)

data class StoredChatMessage(
    val id: Long,
    val text: String,
    val fromUser: Boolean,
    val createdAtMillis: Long,
    val transactionId: Long? = null,
    val kind: String? = null,
)
