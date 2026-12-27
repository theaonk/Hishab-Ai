package com.example.core

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

enum class AppLanguage(val code: String, val labelBn: String, val labelEn: String) {
    BN("bn", "বাংলা", "Bangla"),
    EN("en", "English", "English");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: BN
    }
}

private val BANGLA_DIGITS = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

fun String.toBanglaDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        if (ch in '0'..'9') {
            sb.append(BANGLA_DIGITS[ch - '0'])
        } else {
            sb.append(ch)
        }
    }
    return sb.toString()
}

fun String.toEnglishDigits(): String {
    val sb = StringBuilder(length)
    for (ch in this) {
        val idx = BANGLA_DIGITS.indexOf(ch)
        if (idx >= 0) sb.append(('0'.code + idx).toChar()) else sb.append(ch)
    }
    return sb.toString()
}

fun parseLocalizedDouble(input: String): Double? {
    val normalized = input.trim().toEnglishDigits().replace(",", "").replace("৳", "").trim()
    return normalized.toDoubleOrNull()
}

fun formatTaka(amount: Double, language: AppLanguage, includeSign: Boolean = false): String {
    val absVal = abs(amount)
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = if (absVal % 1.0 == 0.0) 0 else 2
        minimumFractionDigits = 0
    }
    val formattedNum = nf.format(absVal)
    val prefix = when {
        amount < 0 -> "-৳"
        includeSign && amount > 0 -> "+৳"
        else -> "৳"
    }
    val raw = "$prefix$formattedNum"
    return if (language == AppLanguage.BN) raw.toBanglaDigits() else raw
}

fun formatNumber(value: Double, language: AppLanguage): String {
    val nf = NumberFormat.getNumberInstance(Locale("en", "IN")).apply {
        maximumFractionDigits = if (value % 1.0 == 0.0) 0 else 2
        minimumFractionDigits = 0
    }
    val raw = nf.format(value)
    return if (language == AppLanguage.BN) raw.toBanglaDigits() else raw
}

fun formatDate(millis: Long, language: AppLanguage): String {
    val locale = if (language == AppLanguage.BN) Locale("bn", "BD") else Locale.ENGLISH
    val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", locale)
    val formatted = sdf.format(Date(millis))
    return if (language == AppLanguage.BN) formatted.toBanglaDigits() else formatted
}

fun formatShortDate(millis: Long, language: AppLanguage): String {
    val locale = if (language == AppLanguage.BN) Locale("bn", "BD") else Locale.ENGLISH
    val sdf = SimpleDateFormat("dd MMM", locale)
    val formatted = sdf.format(Date(millis))
    return if (language == AppLanguage.BN) formatted.toBanglaDigits() else formatted
}

fun bi(bn: String, en: String, language: AppLanguage): String =
    if (language == AppLanguage.BN) bn else en
