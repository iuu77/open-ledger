package com.ledgerai.core.database

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.ledgerai.core.model.Category
import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.StoredChatMessage
import com.ledgerai.core.model.TransactionType

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey val id: Long,
    val name: String,
    val type: TransactionType,
    val icon: String,
    val color: Long,
    val sortOrder: Int,
    val isDefault: Boolean,
    val keywords: String = "",
    val priority: Int = 0,
)

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["occurredAtMillis"]),
        Index(value = ["isPinned", "occurredAtMillis", "id"]),
        Index(value = ["categoryId", "occurredAtMillis"]),
    ],
)
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: TransactionType,
    val amountCents: Long,
    val categoryId: Long,
    val categoryName: String,
    val categoryIcon: String,
    val categoryColor: Long = 0xFFB8C2C8,
    val note: String,
    val merchant: String?,
    val occurredAtMillis: Long,
    val createdAtMillis: Long,
    val updatedAtMillis: Long,
    val isPinned: Boolean = false,
)

@Entity(
    tableName = "chat_messages",
    indices = [Index(value = ["createdAtMillis", "id"])],
)
data class ChatMessageEntity(
    @PrimaryKey val id: Long,
    val text: String,
    val fromUser: Boolean,
    val createdAtMillis: Long,
    val transactionId: Long?,
    val kind: String?,
)

fun CategoryEntity.asExternalModel() = Category(
    id = id,
    name = name,
    type = type,
    icon = icon,
    color = color,
    sortOrder = sortOrder,
    isDefault = isDefault,
    keywords = keywords.split("|").map { it.trim() }.filter { it.isNotBlank() },
    priority = priority,
)

fun Category.asEntity() = CategoryEntity(
    id = id,
    name = name,
    type = type,
    icon = icon,
    color = color,
    sortOrder = sortOrder,
    isDefault = isDefault,
    keywords = keywords.joinToString("|"),
    priority = priority,
)

fun TransactionEntity.asExternalModel() = LedgerTransaction(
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

fun LedgerTransaction.asEntity() = TransactionEntity(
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

fun ChatMessageEntity.asExternalModel() = StoredChatMessage(
    id = id,
    text = text,
    fromUser = fromUser,
    createdAtMillis = createdAtMillis,
    transactionId = transactionId,
    kind = kind,
)

fun StoredChatMessage.asEntity() = ChatMessageEntity(
    id = id,
    text = text,
    fromUser = fromUser,
    createdAtMillis = createdAtMillis,
    transactionId = transactionId,
    kind = kind,
)
