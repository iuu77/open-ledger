package com.ledgerai.core.data

import com.ledgerai.core.backup.BackupBudget
import com.ledgerai.core.backup.BackupImportOptions
import com.ledgerai.core.backup.LedgerBackup
import com.ledgerai.core.backup.toBackup
import com.ledgerai.core.backup.toCategory
import com.ledgerai.core.backup.toStoredChatMessage
import com.ledgerai.core.backup.toTransaction
import com.ledgerai.core.database.LedgerDao
import com.ledgerai.core.database.asEntity
import com.ledgerai.core.database.asExternalModel
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.CategorySummary
import com.ledgerai.core.model.DailySummary
import com.ledgerai.core.model.DefaultCategories
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.MonthSummary
import com.ledgerai.core.model.StoredChatMessage
import com.ledgerai.core.model.TransactionType
import com.ledgerai.core.model.isSystemUncategorized
import com.ledgerai.core.model.uncategorizedColor
import com.ledgerai.core.model.uncategorizedIcon
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.YearMonth
import java.time.ZoneId

class LedgerRepository(private val dao: LedgerDao) {
    val categories: Flow<List<Category>> =
        dao.observeCategories().map { items -> items.map { it.asExternalModel() } }

    val transactions: Flow<List<LedgerTransaction>> =
        dao.observeTransactions().map { items -> items.map { it.asExternalModel() } }

    val chatMessages: Flow<List<StoredChatMessage>> =
        dao.observeChatMessages().map { items -> items.map { it.asExternalModel() } }

    val transactionChangeSignature: Flow<String> =
        dao.observeTransactionChangeSignature()

    val chatMessageChangeSignature: Flow<String> =
        dao.observeChatMessageChangeSignature()

    suspend fun initializeDefaults() {
        val existing = dao.categoriesOnce().map { it.asExternalModel() }
        if (existing.isEmpty()) {
            dao.insertCategories(DefaultCategories.all.map { it.asEntity() })
            return
        }
        val missingDefaults = DefaultCategories.all.filter { default ->
            existing.none { it.id == default.id || (it.type == default.type && it.name == default.name) }
        }
        if (missingDefaults.isNotEmpty()) {
            dao.insertCategories(missingDefaults.map { it.asEntity() })
        }
        ensureUncategorized(TransactionType.EXPENSE)
        ensureUncategorized(TransactionType.INCOME)
    }

    suspend fun categoriesOnce(): List<Category> =
        dao.categoriesOnce().map { it.asExternalModel() }

    fun observeMonthTransactions(month: YearMonth): Flow<List<LedgerTransaction>> {
        val (start, end) = monthBounds(month)
        return dao.observeTransactionsBetween(start, end).map { items -> items.map { it.asExternalModel() } }
    }

    fun observeRecentMonthTransactions(month: YearMonth, limit: Int): Flow<List<LedgerTransaction>> {
        val (start, end) = monthBounds(month)
        return dao.observeRecentTransactionsBetween(start, end, limit).map { items -> items.map { it.asExternalModel() } }
    }

    suspend fun monthTransactionsOnce(month: YearMonth): List<LedgerTransaction> {
        val (start, end) = monthBounds(month)
        return dao.transactionsBetween(start, end).map { it.asExternalModel() }
    }

    fun observeMonthSummary(month: YearMonth): Flow<MonthSummary> =
        monthBounds(month).let { (start, end) ->
            dao.observeTransactionSummaryBetween(start, end).map { summary ->
                MonthSummary(
                    expenseCents = summary.expenseCents,
                    incomeCents = summary.incomeCents,
                )
            }
        }

    fun observeMonthTransactionCount(month: YearMonth): Flow<Int> =
        monthBounds(month).let { (start, end) -> dao.observeTransactionCountBetween(start, end) }

    private fun monthBounds(month: YearMonth): Pair<Long, Long> {
        val zone = ZoneId.systemDefault()
        val start = month.atDay(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val end = month.plusMonths(1).atDay(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        return start to end
    }

    fun observeCategorySummary(month: YearMonth, type: TransactionType): Flow<List<CategorySummary>> =
        monthBounds(month).let { (start, end) ->
            dao.observeCategorySummaryBetween(start, end, type).map { rows ->
                rows.map { row ->
                    CategorySummary(
                        categoryId = row.categoryId,
                        categoryName = row.categoryName,
                        categoryIcon = row.categoryIcon,
                        categoryColor = row.categoryColor,
                        amountCents = row.amountCents,
                    )
                }
            }
        }

    fun observeDailySummary(month: YearMonth): Flow<List<DailySummary>> =
        monthBounds(month).let { (start, end) ->
            val zone = ZoneId.systemDefault()
            dao.observeDailySummaryBetween(start, end, timezoneOffsetMillis(month, zone)).map { rows ->
                rows.map { row ->
                    DailySummary(
                        date = Instant.ofEpochMilli(row.dayStartMillis).atZone(zone).toLocalDate(),
                        expenseCents = row.expenseCents,
                        incomeCents = row.incomeCents,
                    )
                }
            }
        }

    private fun timezoneOffsetMillis(month: YearMonth, zone: ZoneId): Long {
        val offset = zone.rules.getOffset(LocalDateTime.of(month.atDay(1), LocalTime.NOON))
        return offset.totalSeconds * 1_000L
    }

    fun observeDayTransactions(date: LocalDate): Flow<List<LedgerTransaction>> {
        val zone = ZoneId.systemDefault()
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - 1
        return dao.observeTransactionsBetween(start, end).map { items -> items.map { it.asExternalModel() } }
    }

    suspend fun findAssignableCategory(type: TransactionType, categoryName: String): Category? {
        val categories = categoriesOnce()
        // 如果指定了"无分类"/"其他"，直接返回——它们是合法的兜底分类，不应降级
        val exactMatch = categories.firstOrNull { it.type == type && it.name == categoryName }
        if (exactMatch != null) return exactMatch
        // 非兜底分类名才跳过"无分类"去猜
        return categories.firstOrNull { it.type == type && it.name == categoryName && !it.isSystemUncategorized() }
            ?: categories.firstOrNull { it.type == type && !it.isSystemUncategorized() }
            ?: DefaultCategories.all.firstOrNull { it.type == type && !it.isSystemUncategorized() }
    }

    suspend fun addValidatedTransaction(
        type: TransactionType,
        amountCents: Long,
        categoryName: String,
        note: String,
        occurredAtMillis: Long,
        merchant: String? = null,
        createdAtMillis: Long = System.currentTimeMillis(),
    ): Long {
        require(amountCents > 0L) { "账单金额必须大于 0" }
        val category = findAssignableCategory(type, categoryName)
            ?: error("没有可用分类")
        val transaction = LedgerTransaction(
            type = type,
            amountCents = amountCents,
            categoryId = category.id,
            categoryName = category.name,
            categoryIcon = category.icon,
            categoryColor = category.color,
            note = note.ifBlank { category.name },
            merchant = merchant,
            occurredAtMillis = occurredAtMillis,
            createdAtMillis = createdAtMillis,
            updatedAtMillis = createdAtMillis,
        )
        return dao.insertTransaction(transaction.asEntity())
    }

    suspend fun updateValidatedTransaction(
        original: LedgerTransaction,
        type: TransactionType,
        amountCents: Long,
        categoryName: String,
        note: String,
        occurredAtMillis: Long,
        merchant: String? = original.merchant,
        updatedAtMillis: Long = System.currentTimeMillis(),
    ) {
        require(original.id > 0L) { "账单 id 无效" }
        require(amountCents > 0L) { "账单金额必须大于 0" }
        val category = findAssignableCategory(type, categoryName)
            ?: error("没有可用分类")
        dao.updateTransaction(
            original.copy(
                type = type,
                amountCents = amountCents,
                categoryId = category.id,
                categoryName = category.name,
                categoryIcon = category.icon,
                categoryColor = category.color,
                note = note.ifBlank { category.name },
                merchant = merchant,
                occurredAtMillis = occurredAtMillis,
                updatedAtMillis = updatedAtMillis,
            ).asEntity(),
        )
    }

    suspend fun addTransaction(transaction: LedgerTransaction): Long =
        dao.insertTransaction(requireValidTransaction(transaction).asEntity())

    suspend fun addTransactions(transactions: List<LedgerTransaction>) {
        dao.insertTransactions(transactions.mapNotNull { transaction -> transaction.takeIf { it.amountCents > 0L }?.asEntity() })
    }

    suspend fun transactionsOnce(): List<LedgerTransaction> =
        dao.transactionsOnce().map { it.asExternalModel() }

    suspend fun updateTransaction(transaction: LedgerTransaction) {
        dao.updateTransaction(requireValidTransaction(transaction).asEntity())
    }

    suspend fun updateTransactions(transactions: List<LedgerTransaction>) {
        if (transactions.isNotEmpty()) {
            dao.updateTransactions(transactions.mapNotNull { transaction -> transaction.takeIf { it.amountCents > 0L }?.asEntity() })
        }
    }

    suspend fun recentTransactions(limit: Int = 20): List<LedgerTransaction> =
        dao.recentTransactions(limit).map { it.asExternalModel() }

    suspend fun recentTransactionsSince(startDate: LocalDate, limit: Int = 20): List<LedgerTransaction> {
        val zone = ZoneId.systemDefault()
        val start = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        return dao.recentTransactionsSince(start, limit).map { it.asExternalModel() }
    }

    fun observeTransactionsSince(startDate: LocalDate): Flow<List<LedgerTransaction>> {
        val zone = ZoneId.systemDefault()
        val start = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        return dao.observeTransactionsSince(start).map { items -> items.map { it.asExternalModel() } }
    }

    fun observeRecentTransactionsSince(startDate: LocalDate, limit: Int = 20): Flow<List<LedgerTransaction>> {
        val zone = ZoneId.systemDefault()
        val start = startDate.atStartOfDay(zone).toInstant().toEpochMilli()
        return dao.observeRecentTransactionsSince(start, limit).map { items -> items.map { it.asExternalModel() } }
    }

    suspend fun transactionCount(): Int = dao.transactionCount()

    suspend fun deleteTransaction(id: Long) {
        dao.deleteTransactionById(id)
    }

    suspend fun saveCategory(category: Category) {
        dao.upsertCategory(category.asEntity())
    }

    suspend fun saveCategoryAndUpdateTransactions(category: Category) {
        dao.upsertCategory(category.asEntity())
        dao.updateTransactionsCategorySnapshot(
            categoryId = category.id,
            categoryName = category.name,
            categoryIcon = category.icon,
            categoryColor = category.color,
            updatedAtMillis = System.currentTimeMillis(),
        )
    }

    suspend fun deleteCategory(id: Long) {
        dao.deleteCategoryById(id)
    }

    suspend fun deleteCategoryOnly(category: Category) {
        dao.deleteCategoryById(category.id)
    }

    suspend fun ensureUncategorized(type: TransactionType): Category {
        val categories = dao.categoriesOnce().map { it.asExternalModel() }
        categories.firstOrNull { it.type == type && it.name == "无分类" }?.let {
            val normalized = it.copy(
                icon = uncategorizedIcon(),
                color = uncategorizedColor(type),
                priority = Int.MIN_VALUE,
            )
            if (normalized != it) {
                dao.upsertCategory(normalized.asEntity())
                dao.updateTransactionsCategorySnapshot(
                    categoryId = normalized.id,
                    categoryName = normalized.name,
                    categoryIcon = normalized.icon,
                    categoryColor = normalized.color,
                    updatedAtMillis = System.currentTimeMillis(),
                )
            }
            return normalized
        }
        val maxSort = categories.filter { it.type == type }.maxOfOrNull { it.sortOrder } ?: 0
        val category = Category(
            id = System.currentTimeMillis() + if (type == TransactionType.INCOME) 1 else 0,
            name = "无分类",
            type = type,
            icon = uncategorizedIcon(),
            color = uncategorizedColor(type),
            sortOrder = maxSort + 1,
            isDefault = false,
            keywords = emptyList(),
            priority = Int.MIN_VALUE,
        )
        dao.upsertCategory(category.asEntity())
        return category
    }

    suspend fun clearTransactions() {
        dao.clearTransactions()
    }

    suspend fun replaceTransactions(transactions: List<LedgerTransaction>) {
        dao.replaceTransactions(transactions.mapNotNull { transaction -> transaction.takeIf { it.amountCents > 0L }?.asEntity() })
    }

    suspend fun chatMessageCount(): Int = dao.chatMessageCount()

    suspend fun saveChatMessage(message: StoredChatMessage) {
        dao.upsertChatMessage(message.asEntity())
    }

    suspend fun saveChatMessages(messages: List<StoredChatMessage>) {
        dao.upsertChatMessages(messages.map { it.asEntity() })
    }

    suspend fun deleteChatMessage(id: Long) {
        dao.deleteChatMessageById(id)
    }

    private fun requireValidTransaction(transaction: LedgerTransaction): LedgerTransaction {
        require(transaction.amountCents > 0L) { "账单金额必须大于 0" }
        require(transaction.occurredAtMillis > 0L) { "账单时间无效" }
        require(transaction.categoryId != 0L) { "账单分类无效" }
        return transaction
    }

    suspend fun exportBackup(monthlyBudgetCents: Long): LedgerBackup =
        LedgerBackup(
            budget = BackupBudget(monthlyBudgetCents = monthlyBudgetCents.coerceAtLeast(0L)),
            categories = dao.categoriesOnce().map { it.asExternalModel().toBackup() },
            transactions = dao.transactionsOnce().map { it.asExternalModel().toBackup() },
            chatMessages = dao.chatMessagesOnce().map { it.asExternalModel().toBackup() },
        )

    suspend fun importBackup(backup: LedgerBackup, options: BackupImportOptions) {
        val categories = backup.categories
            .map { it.toCategory() }
            .filter { it.name.isNotBlank() }
            .distinctBy { it.id }
            .map { category ->
                category.copy(
                    priority = if (category.name == "无分类") Int.MIN_VALUE else category.priority.coerceIn(0, 100),
                    keywords = if (category.name == "无分类") emptyList() else category.keywords,
                )
            }
        val categoryById = categories.associateBy { it.id }
        val transactions = backup.transactions
            .map { it.toTransaction() }
            .filter { it.amountCents > 0L }
            .map { transaction ->
                val category = categoryById[transaction.categoryId]
                if (category == null) {
                    transaction
                } else {
                    transaction.copy(
                        categoryName = category.name,
                        categoryIcon = category.icon,
                        categoryColor = category.color,
                    )
                }
            }
        val messages = backup.chatMessages
            .map { it.toStoredChatMessage() }
            .filter { it.text.isNotBlank() }
            .distinctBy { it.id }

        dao.replaceLedgerData(
            replaceCategories = options.replaceSettings,
            categories = categories.map { it.asEntity() },
            replaceTransactions = options.replaceTransactions,
            transactions = transactions.map { it.asEntity() },
            replaceChat = options.replaceChat,
            messages = messages.map { it.asEntity() },
        )
        initializeDefaults()
    }
}
