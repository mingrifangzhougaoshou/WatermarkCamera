package com.hfgqzl.jrmfsyxjdk.utils

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object WatermarkDateTimeUtils {

    data class DateWeek(
        val date: String,
        val week: String
    )

    /**
     * 兼容两种格式：
     * 1) yyyy-MM-dd
     * 2) yyyy-MM-dd E / yyyy-MM-dd 星期X（中间以空格分隔）
     */
    fun extractDateAndWeek(dateText: String): DateWeek {
        val trimmed = dateText.trim()
        if (trimmed.isBlank()) {
            return DateWeek("", "")
        }

        val parts = trimmed.split(Regex("\\s+"))
        if (parts.size >= 2) {
            val last = parts.last()
            val beforeLast = parts.dropLast(1).joinToString(" ")
            // 星期字段通常不含数字；如果包含数字则认为不是星期字段（避免误判“2026-03-04 12:00”等）
            val looksLikeWeek = last.isNotBlank() && last.none { it.isDigit() }
            if (beforeLast.isNotBlank() && looksLikeWeek) {
                return DateWeek(beforeLast.trim(), last.trim())
            }
        }

        return DateWeek(trimmed, "")
    }

    fun detectWeekPrefix(rawWeekText: CharSequence?): String {
        val text = rawWeekText?.toString().orEmpty()
        return if (text.trimStart().startsWith("/")) "/" else ""
    }

    fun formatDateWithWeek(date: String, week: String): String {
        val d = date.trim()
        val w = week.trim()
        return listOf(d, w).filter { it.isNotBlank() }.joinToString(" ")
    }

    fun normalizeDateAndWeek(
        dateText: String,
        weekText: String,
        locale: Locale = Locale.getDefault()
    ): DateWeek {
        val fromDate = extractDateAndWeek(dateText)
        val datePart = fromDate.date.trim()
        val weekPart = weekText.trim().ifBlank {
            fromDate.week.trim().ifBlank { computeWeekFromDatePart(datePart, locale) }
        }
        return DateWeek(datePart, weekPart)
    }

    fun nowTimeText(locale: Locale = Locale.getDefault()): String {
        return SimpleDateFormat("HH:mm", locale).format(Date(System.currentTimeMillis()))
    }

    fun nowDateText(locale: Locale = Locale.getDefault()): String {
        return SimpleDateFormat("yyyy-MM-dd", locale).format(Date(System.currentTimeMillis()))
    }

    fun nowWeekText(locale: Locale = Locale.getDefault()): String {
        return SimpleDateFormat("E", locale).format(Date(System.currentTimeMillis()))
    }

    private fun computeWeekFromDatePart(datePart: String, locale: Locale): String {
        val date = datePart.trim()
        if (date.isBlank()) {
            return ""
        }

        val patterns = listOf(
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "yyyy.MM.dd",
            "yyyy年MM月dd日"
        )
        for (pattern in patterns) {
            try {
                val parser = SimpleDateFormat(pattern, locale).apply { isLenient = false }
                val parsed = parser.parse(date) ?: continue
                return SimpleDateFormat("E", locale).format(parsed)
            } catch (_: Exception) {
            }
        }
        return ""
    }
}

