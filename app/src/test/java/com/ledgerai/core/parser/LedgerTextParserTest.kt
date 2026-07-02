package com.ledgerai.core.parser

import com.ledgerai.core.model.TransactionType
import com.ledgerai.core.model.DefaultCategories
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class LedgerTextParserTest {
    private val zone = ZoneId.of("Asia/Shanghai")
    private val parser = LedgerTextParser(
        Clock.fixed(Instant.parse("2026-03-25T04:00:00Z"), zone),
    )

    @Test
    fun parseLunchExpense() {
        val result = parser.parse("午饭 22") as ParseResult.Success

        assertEquals(TransactionType.EXPENSE, result.input.type)
        assertEquals("餐饮", result.input.category.name)
        assertEquals(2_200L, result.input.amountCents)
    }

    @Test
    fun parseYesterdayTaxiExpense() {
        val result = parser.parse("昨天打车 31.5") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals(TransactionType.EXPENSE, result.input.type)
        assertEquals("交通", result.input.category.name)
        assertEquals(3_150L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 3, 24), date)
    }

    @Test
    fun parseSalaryIncome() {
        val result = parser.parse("工资 12000") as ParseResult.Success

        assertEquals(TransactionType.INCOME, result.input.type)
        assertEquals("工资", result.input.category.name)
        assertEquals(1_200_000L, result.input.amountCents)
    }

    @Test
    fun parseGirlfriendTransferExpense() {
        val result = parser.parse("给女朋友转账 520") as ParseResult.Success

        assertEquals(TransactionType.EXPENSE, result.input.type)
        assertEquals("伴侣", result.input.category.name)
        assertEquals(52_000L, result.input.amountCents)
        assertEquals("给女朋友转账", result.input.note)
    }

    @Test
    fun parseDadTransferAsFamilyExpense() {
        val result = parser.parse("给爸爸转账 1000") as ParseResult.Success

        assertEquals(TransactionType.EXPENSE, result.input.type)
        assertEquals("家庭", result.input.category.name)
        assertEquals(100_000L, result.input.amountCents)
    }

    @Test
    fun parseDadRedEnvelopeAsFamilyByPriority() {
        val result = parser.parse("给爸爸发红包 1000") as ParseResult.Success

        assertEquals(TransactionType.EXPENSE, result.input.type)
        assertEquals("家庭", result.input.category.name)
    }

    @Test
    fun parseGiftOnlyAsSocialExpense() {
        val result = parser.parse("红包 100") as ParseResult.Success

        assertEquals(TransactionType.EXPENSE, result.input.type)
        assertEquals("人情往来", result.input.category.name)
    }

    @Test
    fun customKeywordRemovalOverridesDefaultKeywords() {
        val categories = DefaultCategories.all.map { category ->
            if (category.name == "家庭") category.copy(keywords = category.keywords - "奶奶") else category
        }
        val result = parser.parse("给奶奶 100", categories) as ParseResult.Success

        assertEquals(TransactionType.EXPENSE, result.input.type)
        assertEquals("无分类", result.input.category.name)
    }

    @Test
    fun parseFullChineseDateBeforeExpense() {
        val result = parser.parse("2026年7月12日，吃饭花了1元") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals(TransactionType.EXPENSE, result.input.type)
        assertEquals("餐饮", result.input.category.name)
        assertEquals(100L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 7, 12), date)
        assertEquals("吃饭", result.input.note)
    }

    @Test
    fun parseReorderedDateAndAmount() {
        val result = parser.parse("吃饭，2026年7月12日，1元") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals("餐饮", result.input.category.name)
        assertEquals(100L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 7, 12), date)
        assertEquals("吃饭", result.input.note)
    }

    @Test
    fun parseAmountFirstMonthDayExpense() {
        val result = parser.parse("1元吃饭，7月12日") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals("餐饮", result.input.category.name)
        assertEquals(100L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 7, 12), date)
    }

    @Test
    fun parseYesterdayCoffeeAmountWithoutUnit() {
        val result = parser.parse("昨天晚上咖啡12") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals("餐饮", result.input.category.name)
        assertEquals(1_200L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 3, 24), date)
        assertEquals("晚上咖啡", result.input.note)
    }

    @Test
    fun parseSalaryIncomeWithDateAtEnd() {
        val result = parser.parse("工资12000今天到账") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals(TransactionType.INCOME, result.input.type)
        assertEquals("工资", result.input.category.name)
        assertEquals(1_200_000L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 3, 25), date)
        assertEquals("工资", result.input.note)
    }

    @Test
    fun parseReimbursementWithMonthDay() {
        val result = parser.parse("报销156 6月10日") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals(TransactionType.INCOME, result.input.type)
        assertEquals("报销", result.input.category.name)
        assertEquals(15_600L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 6, 10), date)
        assertEquals("报销", result.input.note)
    }

    @Test
    fun parseIsoDateAndDecimalAmount() {
        val result = parser.parse("2026-07-12 咖啡 12.5") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals("餐饮", result.input.category.name)
        assertEquals(1_250L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 7, 12), date)
        assertEquals("咖啡", result.input.note)
    }

    @Test
    fun parseSlashDateAndChineseAmount() {
        val result = parser.parse("7/12 买早餐一块") as ParseResult.Success
        val date = Instant.ofEpochMilli(result.input.occurredAtMillis).atZone(zone).toLocalDate()

        assertEquals("餐饮", result.input.category.name)
        assertEquals(100L, result.input.amountCents)
        assertEquals(LocalDate.of(2026, 7, 12), date)
        assertEquals("早餐", result.input.note)
    }

    @Test
    fun failWhenMissingAmount() {
        val result = parser.parse("奶茶")

        assertTrue(result is ParseResult.Failure)
    }
}
