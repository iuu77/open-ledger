package com.ledgerai.core.backup

import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.TransactionType
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object LedgerCsvExport {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    fun encodeTransactions(transactions: List<LedgerTransaction>): String {
        val rows = buildList {
            add(listOf("日期", "时间", "类型", "分类", "金额", "备注", "商户"))
            transactions
                .sortedByDescending { it.occurredAtMillis }
                .forEach { transaction ->
                    val dateTime = Instant.ofEpochMilli(transaction.occurredAtMillis).atZone(ZoneId.systemDefault())
                    add(
                        listOf(
                            dateFormatter.format(dateTime),
                            timeFormatter.format(dateTime),
                            if (transaction.type == TransactionType.EXPENSE) "支出" else "收入",
                            transaction.categoryName,
                            formatAmount(transaction.amountCents),
                            transaction.note,
                            transaction.merchant.orEmpty(),
                        ),
                    )
                }
        }
        return "\uFEFF" + rows.joinToString("\n") { row ->
            row.joinToString(",") { cell -> escapeCell(cell) }
        }
    }

    private fun formatAmount(amountCents: Long): String {
        val yuan = amountCents / 100.0
        return String.format(Locale.US, "%.2f", yuan)
    }

    private fun escapeCell(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return if (escaped.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) {
            "\"$escaped\""
        } else {
            escaped
        }
    }
}
