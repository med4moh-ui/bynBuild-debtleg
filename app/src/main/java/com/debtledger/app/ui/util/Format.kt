package com.debtledger.app.ui.util

import java.math.BigDecimal
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

fun formatAmount(value: Double): String =
    DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US)).format(value)

fun plainNumber(value: Double): String = BigDecimal.valueOf(value).stripTrailingZeros().toPlainString()

fun parseNumber(text: String): Double? {
    val sb = StringBuilder()
    for (c in text.trim()) {
        when {
            c in '\u0660'..'\u0669' -> sb.append('0' + (c - '\u0660'))
            c in '\u06F0'..'\u06F9' -> sb.append('0' + (c - '\u06F0'))
            c == '\u066B' || c == '.' -> sb.append('.')
            c == ',' || c == '\u066C' || c == ' ' -> Unit
            else -> sb.append(c)
        }
    }
    return sb.toString().toDoubleOrNull()?.takeIf { it.isFinite() }
}

fun formatDateTime(date: LocalDate, createdAt: Long): String {
    val time = Instant.ofEpochMilli(createdAt).atZone(ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
    return "$date $time"
}
