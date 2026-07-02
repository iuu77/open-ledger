package com.ledgerai.core.backup

import com.ledgerai.core.model.LedgerTransaction
import com.ledgerai.core.model.TransactionType
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.YearMonth
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

object LedgerExcelExport {
    private val dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")

    fun encodeTransactions(transactions: List<LedgerTransaction>): ByteArray {
        val zone = ZoneId.systemDefault()
        val byMonth = transactions
            .sortedBy { it.occurredAtMillis }
            .groupBy { YearMonth.from(Instant.ofEpochMilli(it.occurredAtMillis).atZone(zone)) }
            .toSortedMap()
        val months = byMonth.keys.toList().ifEmpty { listOf(YearMonth.now()) }
        return ByteArrayOutputStream().use { output ->
            ZipOutputStream(output).use { zip ->
                zip.text("[Content_Types].xml", contentTypesXml(months))
                zip.text("_rels/.rels", relsXml())
                zip.text("xl/workbook.xml", workbookXml(months))
                zip.text("xl/_rels/workbook.xml.rels", workbookRelsXml(months))
                zip.text("xl/styles.xml", stylesXml())
                months.forEachIndexed { index, month ->
                    zip.text("xl/worksheets/sheet${index + 1}.xml", sheetXml(month, byMonth[month].orEmpty(), zone))
                }
                zip.text("docProps/core.xml", coreXml())
                zip.text("docProps/app.xml", appXml(months.size))
            }
            output.toByteArray()
        }
    }

    private fun sheetXml(month: YearMonth, transactions: List<LedgerTransaction>, zone: ZoneId): String {
        val incomes = transactions.filter { it.type == TransactionType.INCOME }
        val expenses = transactions.filter { it.type == TransactionType.EXPENSE }
        val incomeCents = incomes.sumOf { it.amountCents }
        val expenseCents = expenses.sumOf { it.amountCents }
        val balanceCents = incomeCents - expenseCents
        val rows = mutableListOf<String>()
        var row = 1
        fun cells(vararg values: Any?): String {
            val body = values.mapIndexed { index, value -> cell(columnName(index + 1), row, value) }.joinToString("")
            return """<row r="$row">$body</row>""".also { row++ }
        }
        rows += cells("${month.year}年${month.monthValue}月")
        rows += cells("收入", centsToYuan(incomeCents), "支出", centsToYuan(expenseCents), "结余", centsToYuan(balanceCents))
        rows += cells(null)
        rows += cells("收入项目", "金额")
        incomes.forEach { tx ->
            rows += cells(tx.note.ifBlank { tx.categoryName }, centsToYuan(tx.amountCents))
        }
        rows += cells(null)
        rows += cells("项目", "日期", "支出", "备注")
        expenses.forEach { tx ->
            val date = Instant.ofEpochMilli(tx.occurredAtMillis).atZone(zone).format(dateFormatter)
            rows += cells(tx.categoryName, date, centsToYuan(tx.amountCents), tx.note)
        }
        val dimension = "A1:F${row.coerceAtLeast(1)}"
        return """
            <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
            <worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
              <dimension ref="$dimension"/>
              <cols><col min="1" max="1" width="16"/><col min="2" max="2" width="14"/><col min="3" max="3" width="12"/><col min="4" max="4" width="28"/><col min="5" max="6" width="12"/></cols>
              <sheetData>${rows.joinToString("")}</sheetData>
            </worksheet>
        """.trimIndent()
    }

    private fun cell(column: String, row: Int, value: Any?): String {
        val ref = "$column$row"
        return when (value) {
            null -> """<c r="$ref"/>"""
            is Number -> """<c r="$ref" s="1"><v>${value}</v></c>"""
            else -> """<c r="$ref" t="inlineStr"><is><t>${escapeXml(value.toString())}</t></is></c>"""
        }
    }

    private fun centsToYuan(cents: Long): Double = String.format(Locale.US, "%.2f", cents / 100.0).toDouble()

    private fun columnName(index: Int): String {
        var value = index
        val result = StringBuilder()
        while (value > 0) {
            value--
            result.insert(0, ('A'.code + value % 26).toChar())
            value /= 26
        }
        return result.toString()
    }

    private fun workbookXml(months: List<YearMonth>): String =
        """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">
          <sheets>${months.mapIndexed { index, month -> """<sheet name="${month.year}-${month.monthValue.toString().padStart(2, '0')}" sheetId="${index + 1}" r:id="rId${index + 1}"/>""" }.joinToString("")}</sheets>
        </workbook>
        """.trimIndent()

    private fun workbookRelsXml(months: List<YearMonth>): String =
        """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          ${months.mapIndexed { index, _ -> """<Relationship Id="rId${index + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${index + 1}.xml"/>""" }.joinToString("")}
          <Relationship Id="rId${months.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>
        </Relationships>
        """.trimIndent()

    private fun contentTypesXml(months: List<YearMonth>): String =
        """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
          <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
          <Default Extension="xml" ContentType="application/xml"/>
          <Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>
          ${months.mapIndexed { index, _ -> """<Override PartName="/xl/worksheets/sheet${index + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""" }.joinToString("")}
          <Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>
          <Override PartName="/docProps/core.xml" ContentType="application/vnd.openxmlformats-package.core-properties+xml"/>
          <Override PartName="/docProps/app.xml" ContentType="application/vnd.openxmlformats-officedocument.extended-properties+xml"/>
        </Types>
        """.trimIndent()

    private fun relsXml(): String =
        """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
          <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
          <Relationship Id="rId2" Type="http://schemas.openxmlformats.org/package/2006/relationships/metadata/core-properties" Target="docProps/core.xml"/>
          <Relationship Id="rId3" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/extended-properties" Target="docProps/app.xml"/>
        </Relationships>
        """.trimIndent()

    private fun stylesXml(): String =
        """
        <?xml version="1.0" encoding="UTF-8" standalone="yes"?>
        <styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
          <fonts count="1"><font><sz val="11"/><name val="Arial"/></font></fonts>
          <fills count="1"><fill><patternFill patternType="none"/></fill></fills>
          <borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
          <cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
          <cellXfs count="2"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/><xf numFmtId="2" fontId="0" fillId="0" borderId="0" applyNumberFormat="1"/></cellXfs>
          <cellStyles count="1"><cellStyle name="Normal" xfId="0" builtinId="0"/></cellStyles>
        </styleSheet>
        """.trimIndent()

    private fun coreXml(): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><cp:coreProperties xmlns:cp="http://schemas.openxmlformats.org/package/2006/metadata/core-properties" xmlns:dc="http://purl.org/dc/elements/1.1/"><dc:creator>LedgerAI</dc:creator></cp:coreProperties>"""

    private fun appXml(sheetCount: Int): String =
        """<?xml version="1.0" encoding="UTF-8" standalone="yes"?><Properties xmlns="http://schemas.openxmlformats.org/officeDocument/2006/extended-properties"><Application>LedgerAI</Application><DocSecurity>0</DocSecurity><ScaleCrop>false</ScaleCrop><HeadingPairs><vt:vector xmlns:vt="http://schemas.openxmlformats.org/officeDocument/2006/docPropsVTypes" size="2" baseType="variant"><vt:variant><vt:lpstr>Worksheets</vt:lpstr></vt:variant><vt:variant><vt:i4>$sheetCount</vt:i4></vt:variant></vt:vector></HeadingPairs></Properties>"""

    private fun escapeXml(value: String): String =
        value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun ZipOutputStream.text(name: String, text: String) {
        putNextEntry(ZipEntry(name))
        write(text.toByteArray(Charsets.UTF_8))
        closeEntry()
    }
}
