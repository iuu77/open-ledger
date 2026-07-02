package com.ledgerai.core.backup

import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.TransactionType
import org.junit.Assert.assertTrue
import org.junit.Test

class LedgerCsvExportTest {
    @Test
    fun exportTransactionsCreatesReadableExcelPackage() {
        val excel = LedgerExcelExport.encodeTransactions(
            listOf(
                LedgerTransaction(
                    id = 1L,
                    type = TransactionType.EXPENSE,
                    amountCents = 2_650L,
                    categoryId = 1L,
                    categoryName = "餐饮",
                    categoryIcon = "🍜",
                    categoryColor = 0xFFE78FA1,
                    note = "午饭, 加鸡腿 \"双份\"",
                    merchant = "楼下小店",
                    occurredAtMillis = 1_789_000_000_000L,
                    createdAtMillis = 1_789_000_000_000L,
                    updatedAtMillis = 1_789_000_000_000L,
                ),
            ),
        )

        val packageText = String(excel, Charsets.ISO_8859_1)
        assertTrue(packageText.startsWith("PK"))
        assertTrue(packageText.contains("xl/workbook.xml"))
        assertTrue(excel.size > 1_000)
    }
}
