package com.ledgerai.core.backup

import com.ledgerai.core.model.Category
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.StoredChatMessage
import com.ledgerai.core.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject

data class LedgerBackup(
    val schemaVersion: Int = CURRENT_SCHEMA_VERSION,
    val backupVersion: Int = schemaVersion,
    val app: String = "LedgerAI",
    val appVersion: String = "0.1.0",
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val includedSections: Set<BackupSection> = BackupSection.entries.toSet(),
    val budget: BackupBudget,
    val categories: List<BackupCategory>,
    val transactions: List<BackupTransaction>,
    val chatMessages: List<BackupChatMessage>,
) {
    companion object {
        const val CURRENT_SCHEMA_VERSION = 1
    }
}

data class BackupBudget(
    val monthlyBudgetCents: Long,
)

enum class BackupSection(val label: String) {
    Categories("分类配置"),
    Budget("预算配置"),
    Transactions("账单数据"),
    Chat("聊天记录"),
    Preferences("偏好设置"),
}

data class BackupCategory(
    val id: Long,
    val name: String,
    val type: TransactionType,
    val icon: String,
    val color: Long,
    val sortOrder: Int,
    val isDefault: Boolean,
    val keywords: List<String>,
    val priority: Int,
)

data class BackupTransaction(
    val id: Long,
    val type: TransactionType,
    val amountCents: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Long,
    val note: String,
    val merchant: String?,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isPinned: Boolean,
)

data class BackupChatMessage(
    val id: Long,
    val text: String,
    val fromUser: Boolean,
    val createdAtMillis: Long,
    val transactionId: Long?,
    val kind: String?,
)

data class BackupImportOptions(
    val replaceSettings: Boolean = true,
    val replaceBudget: Boolean = replaceSettings,
    val replaceTransactions: Boolean = true,
    val replaceChat: Boolean = true,
)

data class BackupSummary(
    val categoryCount: Int,
    val transactionCount: Int,
    val chatMessageCount: Int,
    val monthlyBudgetCents: Long,
)

fun LedgerBackup.summary() = BackupSummary(
    categoryCount = categories.size,
    transactionCount = transactions.size,
    chatMessageCount = chatMessages.size,
    monthlyBudgetCents = budget.monthlyBudgetCents,
)

fun LedgerBackup.filtered(sections: Set<BackupSection>): LedgerBackup =
    copy(
        includedSections = sections,
        budget = if (BackupSection.Budget in sections || BackupSection.Preferences in sections) budget else BackupBudget(0L),
        categories = if (BackupSection.Categories in sections) categories else emptyList(),
        transactions = if (BackupSection.Transactions in sections) transactions else emptyList(),
        chatMessages = if (BackupSection.Chat in sections) chatMessages else emptyList(),
    )

fun Category.toBackup() = BackupCategory(
    id = id,
    name = name,
    type = type,
    icon = icon,
    color = color,
    sortOrder = sortOrder,
    isDefault = isDefault,
    keywords = keywords,
    priority = priority,
)

fun BackupCategory.toCategory() = Category(
    id = id,
    name = name,
    type = type,
    icon = icon,
    color = color,
    sortOrder = sortOrder,
    isDefault = isDefault,
    keywords = keywords,
    priority = priority,
)

fun LedgerTransaction.toBackup() = BackupTransaction(
    id = id,
    type = type,
    amountCents = amountCents,
    categoryId = categoryId,
    categoryName = categoryName,
    categoryIcon = categoryIcon,
    categoryColor = categoryColor,
    note = note,
    merchant = merchant,
    occurredAtMillis = occurredAtMillis,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
    isPinned = isPinned,
)

fun BackupTransaction.toTransaction() = LedgerTransaction(
    id = id,
    type = type,
    amountCents = amountCents,
    categoryId = categoryId,
    categoryName = categoryName,
    categoryIcon = categoryIcon,
    categoryColor = categoryColor,
    note = note,
    merchant = merchant,
    occurredAtMillis = occurredAtMillis,
    createdAtMillis = createdAtMillis,
    updatedAtMillis = updatedAtMillis,
    isPinned = isPinned,
)

fun StoredChatMessage.toBackup() = BackupChatMessage(
    id = id,
    text = text,
    fromUser = fromUser,
    createdAtMillis = createdAtMillis,
    transactionId = transactionId,
    kind = kind,
)

fun BackupChatMessage.toStoredChatMessage() = StoredChatMessage(
    id = id,
    text = text,
    fromUser = fromUser,
    createdAtMillis = createdAtMillis,
    transactionId = transactionId,
    kind = kind,
)

object LedgerBackupJson {
    fun encode(backup: LedgerBackup): String {
        val root = JSONObject()
            .put("schemaVersion", backup.schemaVersion)
            .put("backupVersion", backup.backupVersion)
            .put("app", backup.app)
            .put("appVersion", backup.appVersion)
            .put("exportedAtMillis", backup.exportedAtMillis)
            .put("createdAt", backup.exportedAtMillis)
            .put("includedSections", JSONArray().also { array ->
                backup.includedSections.forEach { section -> array.put(section.name) }
            })
            .put("budget", JSONObject().put("monthlyBudgetCents", backup.budget.monthlyBudgetCents))
            .put("categories", JSONArray().also { array ->
                backup.categories.forEach { item ->
                    array.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("name", item.name)
                            .put("type", item.type.name)
                            .put("icon", item.icon)
                            .put("color", item.color)
                            .put("sortOrder", item.sortOrder)
                            .put("isDefault", item.isDefault)
                            .put("keywords", JSONArray().also { keywords ->
                                item.keywords.forEach { keyword -> keywords.put(keyword) }
                            })
                            .put("priority", item.priority),
                    )
                }
            })
            .put("transactions", JSONArray().also { array ->
                backup.transactions.forEach { item ->
                    array.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("type", item.type.name)
                            .put("amountCents", item.amountCents)
                            .put("categoryId", item.categoryId)
                            .put("categoryName", item.categoryName)
                            .put("categoryIcon", item.categoryIcon)
                            .put("categoryColor", item.categoryColor)
                            .put("note", item.note)
                            .put("merchant", item.merchant)
                            .put("occurredAtMillis", item.occurredAtMillis)
                            .put("createdAtMillis", item.createdAtMillis)
                            .put("updatedAtMillis", item.updatedAtMillis)
                            .put("isPinned", item.isPinned),
                    )
                }
            })
            .put("chatMessages", JSONArray().also { array ->
                backup.chatMessages.forEach { item ->
                    array.put(
                        JSONObject()
                            .put("id", item.id)
                            .put("text", item.text)
                            .put("fromUser", item.fromUser)
                            .put("createdAtMillis", item.createdAtMillis)
                            .put("transactionId", item.transactionId)
                            .put("kind", item.kind),
                    )
                }
            })
        return root.toString(2)
    }

    fun decode(text: String): LedgerBackup {
        val root = JSONObject(text)
        val schemaVersion = root.optInt("schemaVersion", 0)
        require(schemaVersion == LedgerBackup.CURRENT_SCHEMA_VERSION) {
            "不支持的备份版本：$schemaVersion"
        }
        val budgetObject = root.getJSONObject("budget")
        return LedgerBackup(
            schemaVersion = schemaVersion,
            backupVersion = root.optInt("backupVersion", schemaVersion),
            app = root.optString("app", "LedgerAI"),
            appVersion = root.optString("appVersion", "0.1.0"),
            exportedAtMillis = root.optLong("exportedAtMillis", System.currentTimeMillis()),
            includedSections = root.optJSONArray("includedSections").toStringList()
                .mapNotNull { value -> BackupSection.entries.firstOrNull { it.name == value } }
                .toSet()
                .ifEmpty { inferSections(root) },
            budget = BackupBudget(
                monthlyBudgetCents = budgetObject.optLong("monthlyBudgetCents", 0L).coerceAtLeast(0L),
            ),
            categories = root.optJSONArray("categories").toList { item ->
                BackupCategory(
                    id = item.getLong("id"),
                    name = item.getString("name"),
                    type = TransactionType.valueOf(item.getString("type")),
                    icon = item.optString("icon"),
                    color = item.getLong("color"),
                    sortOrder = item.optInt("sortOrder"),
                    isDefault = item.optBoolean("isDefault"),
                    keywords = item.optJSONArray("keywords").toStringList(),
                    priority = item.optInt("priority").coerceIn(Int.MIN_VALUE, 100),
                )
            },
            transactions = root.optJSONArray("transactions").toList { item ->
                BackupTransaction(
                    id = item.getLong("id"),
                    type = TransactionType.valueOf(item.getString("type")),
                    amountCents = item.getLong("amountCents"),
                    categoryId = item.getLong("categoryId"),
                    categoryName = item.getString("categoryName"),
                    categoryIcon = item.optString("categoryIcon"),
                    categoryColor = item.optLong("categoryColor", 0xFFB8C2C8),
                    note = item.optString("note"),
                    merchant = item.optStringOrNull("merchant"),
                    occurredAtMillis = item.getLong("occurredAtMillis"),
                    createdAtMillis = item.optLong("createdAtMillis", item.getLong("occurredAtMillis")),
                    updatedAtMillis = item.optLong("updatedAtMillis", item.getLong("occurredAtMillis")),
                    isPinned = item.optBoolean("isPinned"),
                )
            },
            chatMessages = root.optJSONArray("chatMessages").toList { item ->
                BackupChatMessage(
                    id = item.getLong("id"),
                    text = item.getString("text"),
                    fromUser = item.getBoolean("fromUser"),
                    createdAtMillis = item.getLong("createdAtMillis"),
                    transactionId = item.optLongOrNull("transactionId"),
                    kind = item.optStringOrNull("kind"),
                )
            },
        )
    }
}

private fun inferSections(root: JSONObject): Set<BackupSection> = buildSet {
    if (root.has("categories")) add(BackupSection.Categories)
    if (root.has("budget")) add(BackupSection.Budget)
    if (root.has("transactions")) add(BackupSection.Transactions)
    if (root.has("chatMessages")) add(BackupSection.Chat)
}

private inline fun <T> JSONArray?.toList(mapper: (JSONObject) -> T): List<T> {
    if (this == null) return emptyList()
    return List(length()) { index -> mapper(getJSONObject(index)) }
}

private fun JSONArray?.toStringList(): List<String> {
    if (this == null) return emptyList()
    return List(length()) { index -> optString(index) }
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .distinct()
}

private fun JSONObject.optStringOrNull(name: String): String? {
    if (!has(name) || isNull(name)) return null
    return optString(name).takeIf { it.isNotBlank() }
}

private fun JSONObject.optLongOrNull(name: String): Long? {
    if (!has(name) || isNull(name)) return null
    return optLong(name)
}
