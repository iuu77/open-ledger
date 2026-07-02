package com.ledgerai.core.ui

import java.text.NumberFormat
import java.util.Locale
import kotlin.math.absoluteValue

fun formatMoney(cents: Long, withSign: Boolean = false): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale.CHINA)
    val amount = cents.absoluteValue / 100.0
    val sign = when {
        !withSign -> ""
        cents < 0 -> "-"
        else -> ""
    }
    return sign + formatter.format(amount)
}

fun formatWholeMoney(cents: Long): String {
    val formatter = NumberFormat.getCurrencyInstance(Locale.CHINA).apply {
        maximumFractionDigits = 0
        minimumFractionDigits = 0
    }
    val sign = if (cents < 0) "-" else ""
    return sign + formatter.format(cents.absoluteValue / 100)
}

fun yuanToCents(yuan: String): Long {
    val clean = yuan.trim().removePrefix("¥")
    val parts = clean.split(".")
    val whole = parts.getOrNull(0)?.filter { it.isDigit() }?.toLongOrNull() ?: 0L
    val fraction = parts.getOrNull(1).orEmpty().filter { it.isDigit() }.padEnd(2, '0').take(2)
    return whole * 100 + (fraction.toLongOrNull() ?: 0L)
}
