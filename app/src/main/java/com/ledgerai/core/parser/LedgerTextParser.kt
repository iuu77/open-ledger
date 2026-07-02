package com.ledgerai.core.parser

import com.ledgerai.core.model.Category
import com.ledgerai.core.model.DefaultCategories
import com.ledgerai.core.model.TransactionType
import java.time.Clock
import java.time.DateTimeException
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.temporal.TemporalAdjusters
import kotlin.text.Regex

data class ParsedLedgerInput(
    val type: TransactionType,
    val amountCents: Long,
    val category: Category,
    val note: String,
    val occurredAtMillis: Long,
    val originalText: String,
)

sealed interface ParseResult {
    data class Success(val input: ParsedLedgerInput) : ParseResult
    data class Failure(val message: String) : ParseResult
}

class LedgerTextParser(
    private val clock: Clock = Clock.systemDefaultZone(),
) {
    private data class ParsedDateToken(
        val date: LocalDate,
        val range: IntRange,
    )

    private data class ParsedAmountToken(
        val cents: Long,
        val range: IntRange,
    )

    private val chineseUnitAmountRegex = Regex("""([零〇一二两三四五六七八九十百千万\d]+)\s*(毛|角|分)(?:钱)?""")
    private val decimalAmountRegex = Regex("""(?:¥|￥)?\s*(\d+(?:\.\d{1,2})?)\s*(?:元|块钱|块|rmb|RMB)?""")
    private val yuanJiaoRegex = Regex("""([零〇一二两三四五六七八九十百千万\d]+)\s*(?:元|块)(?:\s*([零〇一二两三四五六七八九\d])\s*(?:角|毛))?""")
    private val chineseAmountRegex = Regex("""([零〇一二两三四五六七八九十百千万]+)\s*(?:元|块钱|块)""")
    private val fullDateRegexes = listOf(
        Regex("""(?<!\d)(\d{4})\s*年\s*(\d{1,2})\s*月\s*(\d{1,2})\s*(?:日|号)?"""),
        Regex("""(?<!\d)(\d{4})[-/.](\d{1,2})[-/.](\d{1,2})(?!\d)"""),
    )
    private val monthDayRegexes = listOf(
        Regex("""(?<!\d)(\d{1,2})\s*月\s*(\d{1,2})\s*(?:日|号)?"""),
        Regex("""(?<!\d)(\d{1,2})[-/](\d{1,2})(?!\d)"""),
    )
    private val relativeDateKeywords = listOf(
        "前天" to -2L,
        "昨天" to -1L,
        "今日" to 0L,
        "今天" to 0L,
        "明天" to 1L,
    )
    private val fillerWords = listOf(
        "花了", "花掉", "花费", "消费", "支付", "付款", "付了", "付",
        "用了", "用掉", "买了", "买", "吃了",
        "收入", "到账", "入账", "收款", "收到", "发了", "发",
        "记一笔", "记账", "一笔",
    )

    fun parse(text: String, categories: List<Category> = DefaultCategories.all): ParseResult {
        val original = text.trim()
        if (original.isBlank()) return ParseResult.Failure("请输入一条记账内容")
        if (original.matches(Regex("""[¥￥]?\s*\d+(?:\.\d{1,2})?\s*"""))) {
            return ParseResult.Failure("还差用途。可以这样说：午饭 26、地铁 8，或者工资 12000。")
        }

        val dateToken = detectDateToken(original)
        val textWithoutDate = removeRanges(original, listOfNotNull(dateToken?.range))
        val amountToken = detectAmountToken(textWithoutDate)
            ?: return ParseResult.Failure("还差金额。可以这样说：午饭 26、地铁 8，或者工资 12000。")

        val amountCents = amountToken.cents
        if (amountCents <= 0) return ParseResult.Failure("金额需要大于 0")

        val semanticText = textWithoutDate
        val type = detectType(semanticText)
        val category = detectCategory(semanticText, type, categories)
        val date = dateToken?.date ?: LocalDate.now(clock)
        val note = buildNote(textWithoutDate, amountToken.range, category.name)

        return ParseResult.Success(
            ParsedLedgerInput(
                type = type,
                amountCents = amountCents,
                category = category,
                note = note.ifBlank { category.name },
                occurredAtMillis = LocalDateTime.of(date, LocalTime.now(clock).withSecond(0).withNano(0))
                    .atZone(ZoneId.systemDefault())
                    .toInstant()
                    .toEpochMilli(),
                originalText = original,
            ),
        )
    }

    private fun detectType(text: String): TransactionType {
        val incomeKeywords = listOf("工资", "薪资", "薪水", "收入", "奖金", "报销", "退款", "副业", "理财", "分红", "利息", "到账", "入账", "收款", "收到")
        val expenseKeywords = listOf("花了", "花", "消费", "支付", "付了", "买", "吃", "用了", "转账给", "给")
        return when {
            incomeKeywords.any { text.contains(it) } -> TransactionType.INCOME
            expenseKeywords.any { text.contains(it) } -> TransactionType.EXPENSE
            else -> TransactionType.EXPENSE
        }
    }

    private fun detectCategory(text: String, type: TransactionType, categories: List<Category>): Category {
        val typedCategories = (categories + DefaultCategories.all)
            .distinctBy { it.id }
            .filter { it.type == type }

        // 清理文本，去除金额、日期等干扰信息
        val cleanText = text.replace(Regex("""\d+(?:\.\d{1,2})?"""), "")
            .replace(Regex("""[¥￥]"""), "")
            .replace(Regex("""[分角毛块元]"""), "")
            .trim()

        // 调试输出
        println("=== detectCategory Debug ===")
        println("Original text: $text")
        println("Clean text: $cleanText")
        println("Type: $type")

        // 先尝试匹配分类——使用纯 contains 而非 \b 正则（\b 对中文字符不适用）
        val matchedCategories = typedCategories
            .filter { category ->
                // 跳过"无分类"和"其他"——它们只做兜底，不参与主动匹配
                if (category.name == "无分类" || category.name == "其他" || category.name == "其他收入") {
                    return@filter false
                }

                // 如果分类名称完全匹配（如文本中包含"餐饮"关键词）
                if (cleanText.contains(category.name)) {
                    println("Matched by category name: ${category.name}")
                    return@filter true
                }

                // 检查关键字匹配——用纯 contains 而非 \b（对中文可靠）
                val matchedKeywords = category.keywords.filter { keyword ->
                    cleanText.contains(keyword)
                }
                matchedKeywords.isNotEmpty()
            }

        println("Total matched categories: ${matchedCategories.size}")

        // 没有任何关键字匹配 → 直接返回"无分类"
        if (matchedCategories.isEmpty()) {
            val uncategorized = categories.firstOrNull { it.type == type && it.name == "无分类" }
                ?: DefaultCategories.all.firstOrNull { it.type == type && it.name == "无分类" }
            println("No keywords matched, falling back to: ${uncategorized?.name ?: "无分类"}")
            println("========================")
            return uncategorized ?: DefaultCategories.fallback(type)
        }

        val matchedCategory = matchedCategories
            .maxWithOrNull(
                compareBy<Category> { it.priority }
                    .thenBy { matchedKeywordLength(cleanText, it) }
                    .thenBy { -it.sortOrder },
            )

        // 如果没有匹配到任何分类，直接返回无分类
        val finalCategory = matchedCategory ?: categories.firstOrNull { it.type == type && it.name == "无分类" }
            ?: categories.firstOrNull { it.type == type && (it.name == "其他" || it.name == "其他收入") }
            ?: DefaultCategories.fallback(type)

        println("Final category: ${finalCategory.name}")
        println("========================")

        return finalCategory
    }

    private fun matchedKeywordLength(text: String, category: Category): Int =
        (category.keywords + category.name)
            .filter { text.contains(it) }
            .maxOfOrNull { it.length }
            ?: 0

    private fun detectDateToken(text: String): ParsedDateToken? {
        val today = LocalDate.now(clock)
        relativeDateKeywords.forEach { (keyword, offset) ->
            val index = text.indexOf(keyword)
            if (index >= 0) return ParsedDateToken(today.plusDays(offset), index until index + keyword.length)
        }
        detectWeekday(text, today)?.let { return it }
        fullDateRegexes.forEach { regex ->
            regex.find(text)?.let { match ->
                parseDate(
                    year = match.groupValues[1].toInt(),
                    month = match.groupValues[2].toInt(),
                    day = match.groupValues[3].toInt(),
                )?.let { return ParsedDateToken(it, match.range) }
            }
        }
        monthDayRegexes.forEach { regex ->
            regex.find(text)?.let { match ->
                parseDate(
                    year = today.year,
                    month = match.groupValues[1].toInt(),
                    day = match.groupValues[2].toInt(),
                )?.let { return ParsedDateToken(it, match.range) }
            }
        }
        return null
    }

    private fun detectWeekday(text: String, today: LocalDate): ParsedDateToken? {
        val regex = Regex("""(上周|本周|这周)?\s*(周|星期)([一二三四五六日天])""")
        val match = regex.find(text) ?: return null
        val prefix = match.groupValues[1]
        val weekday = when (match.groupValues[3]) {
            "一" -> DayOfWeek.MONDAY
            "二" -> DayOfWeek.TUESDAY
            "三" -> DayOfWeek.WEDNESDAY
            "四" -> DayOfWeek.THURSDAY
            "五" -> DayOfWeek.FRIDAY
            "六" -> DayOfWeek.SATURDAY
            else -> DayOfWeek.SUNDAY
        }
        val base = when (prefix) {
            "上周" -> today.minusWeeks(1)
            else -> today
        }
        val date = base.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
            .plusDays((weekday.value - DayOfWeek.MONDAY.value).toLong())
        return ParsedDateToken(date, match.range)
    }

    private fun parseDate(year: Int, month: Int, day: Int): LocalDate? =
        try {
            LocalDate.of(year, month, day)
        } catch (_: DateTimeException) {
            null
        }

    private fun detectAmountToken(text: String): ParsedAmountToken? {
        // 优先解析"一毛"、"一角"、"一分"等中文单位
        chineseUnitAmountRegex.find(text)?.let { match ->
            val number = parseFlexibleNumber(match.groupValues[1]) ?: return@let
            val unit = match.groupValues[2]
            val cents = when (unit) {
                "毛", "角" -> number * 10
                "分" -> number * 1
                else -> number * 100
            }
            if (cents > 0) {
                return ParsedAmountToken(cents, match.range)
            }
        }

        yuanJiaoRegex.find(text)?.let { match ->
            val yuan = parseFlexibleNumber(match.groupValues[1]) ?: return@let
            val jiaoStr = match.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }
            val jiao = if (jiaoStr != null) parseFlexibleNumber(jiaoStr) ?: 0L else 0L
            return ParsedAmountToken(yuan * 100 + jiao * 10, match.range)
        }
        decimalAmountRegex.findAll(text)
            .filterNot { looksLikeDateFragment(text, it.range) }
            .firstOrNull()
            ?.let { match ->
                return ParsedAmountToken(amountToCents(match.groupValues[1]), match.range)
            }
        chineseAmountRegex.find(text)?.let { match ->
            val yuan = parseChineseNumber(match.groupValues[1]) ?: return@let
            return ParsedAmountToken(yuan * 100, match.range)
        }
        return null
    }

    private fun looksLikeDateFragment(text: String, range: IntRange): Boolean {
        val before = text.getOrNull(range.first - 1)
        val after = text.getOrNull(range.last + 1)
        return after in setOf('年', '月', '日', '号') ||
            before in setOf('年', '月', '/', '-', '.') ||
            after in setOf('/', '-', '.')
    }

    private fun buildNote(textWithoutDate: String, amountRange: IntRange, fallback: String): String {
        val withoutAmount = removeRanges(textWithoutDate, listOf(amountRange))
        val cleaned = cleanupText(withoutAmount)
            .let { removeFillerWords(it) }
            .trimPunctuation()
        return cleaned.ifBlank { fallback }
    }

    private fun cleanupText(text: String): String =
        text
            .replace(Regex("""[，,。；;：:！!？?、]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun removeFillerWords(text: String): String =
        fillerWords.fold(text) { acc, word ->
            acc.replace(word, "")
        }
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trimPunctuation()

    private fun String.trimPunctuation(): String =
        trim()
            .trim('，', ',', '。', '；', ';', '：', ':', '！', '!', '？', '?', '、', '.', ' ')
            .replace(Regex("""\s+"""), " ")
            .trim()

    private fun removeRanges(text: String, ranges: List<IntRange>): String {
        if (ranges.isEmpty()) return text
        val removal = BooleanArray(text.length)
        ranges.forEach { range ->
            range.forEach { index ->
                if (index in removal.indices) removal[index] = true
            }
        }
        return buildString {
            text.forEachIndexed { index, char ->
                if (!removal[index]) append(char)
            }
        }
    }

    private fun amountToCents(value: String): Long {
        val parts = value.split(".")
        val yuan = parts.getOrNull(0)?.toLongOrNull() ?: 0L
        val cents = parts.getOrNull(1).orEmpty().padEnd(2, '0').take(2).toLongOrNull() ?: 0L
        return yuan * 100 + cents
    }

    private fun parseFlexibleNumber(value: String): Long? =
        value.toLongOrNull() ?: parseChineseNumber(value)

    private fun parseChineseNumber(value: String): Long? {
        if (value.isBlank()) return null
        value.toLongOrNull()?.let { return it }
        val digits = mapOf(
            '零' to 0L,
            '〇' to 0L,
            '一' to 1L,
            '二' to 2L,
            '两' to 2L,
            '三' to 3L,
            '四' to 4L,
            '五' to 5L,
            '六' to 6L,
            '七' to 7L,
            '八' to 8L,
            '九' to 9L,
        )
        val units = mapOf('十' to 10L, '百' to 100L, '千' to 1000L, '万' to 10000L)
        var total = 0L
        var section = 0L
        var number = 0L
        value.forEach { char ->
            when {
                char in digits -> number = digits.getValue(char)
                char in units -> {
                    val unit = units.getValue(char)
                    if (unit == 10000L) {
                        section = (section + number) * unit
                        total += section
                        section = 0L
                    } else {
                        section += (if (number == 0L) 1L else number) * unit
                    }
                    number = 0L
                }
                else -> return null
            }
        }
        return total + section + number
    }
}
