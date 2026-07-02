package com.ledgerai.core.model

fun LedgerTransaction.withCurrentCategory(categories: List<Category>): LedgerTransaction {
    val current = categories.firstOrNull { it.id == categoryId }
        ?: categories.firstOrNull { it.type == type && it.name == categoryName }
        ?: return this
    return copy(
        categoryId = current.id,
        categoryName = current.name,
        categoryIcon = current.icon,
        categoryColor = current.color,
    )
}

fun List<LedgerTransaction>.withCurrentCategories(categories: List<Category>): List<LedgerTransaction> =
    map { it.withCurrentCategory(categories) }

fun CategorySummary.withCurrentCategory(categories: List<Category>): CategorySummary {
    val current = categories.firstOrNull { it.id == categoryId }
        ?: categories.firstOrNull { it.name == categoryName }
        ?: return this
    return copy(
        categoryId = current.id,
        categoryName = current.name,
        categoryIcon = current.icon,
        categoryColor = current.color,
    )
}

fun List<CategorySummary>.withCurrentCategorySummaries(categories: List<Category>): List<CategorySummary> =
    map { it.withCurrentCategory(categories) }

fun Category.isSystemUncategorized(): Boolean = name == "无分类"

fun uncategorizedIcon(): String = "❌"

fun uncategorizedColor(type: TransactionType): Long =
    when (type) {
        TransactionType.EXPENSE -> 0xFFE78FA1
        TransactionType.INCOME -> 0xFF8DCDBB
    }
