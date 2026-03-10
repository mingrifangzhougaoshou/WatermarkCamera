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
        val weekPart = normalizeWeekText(weekText.trim().ifBlank {
            fromDate.week.trim().ifBlank { computeWeekFromDatePart(datePart, locale) }
        })
        return DateWeek(datePart, weekPart)
    }

    /**
     * 统一星期文案：将 “周X / 週X / 星期天” 规范为 “星期X”，兼容历史数据。
     *
     * 目标：主水印统一显示“星期几”（如：星期一）。
     */
    fun normalizeWeekText(weekText: String): String {
        val raw = weekText.trim()
        if (raw.isBlank()) {
            return ""
        }

        // 部分模板会用 “/星期X” 的样式；前缀由布局控制，这里只处理内容。
        val text = raw.trimStart().removePrefix("/").trimStart()

        // 兼容：周一/週一/星期一/星期天 等
        return when {
            text.startsWith("周") || text.startsWith("週") -> {
                val day = text.drop(1).trimStart().take(1)
                val normalizedDay = when (day) {
                    "天", "日" -> "日"
                    "一", "二", "三", "四", "五", "六" -> day
                    else -> day
                }
                "星期$normalizedDay"
            }

            text.startsWith("星期") -> {
                // 统一 “星期天” 为 “星期日”
                if (text == "星期天") "星期日" else text
            }

            text.startsWith("礼拜") -> {
                val day = text.removePrefix("礼拜").trimStart().take(1)
                val normalizedDay = when (day) {
                    "天", "日" -> "日"
                    "一", "二", "三", "四", "五", "六" -> day
                    else -> day
                }
                "星期$normalizedDay"
            }

            else -> text
        }.trim()
    }

    fun nowTimeText(locale: Locale = Locale.getDefault()): String {
        return SimpleDateFormat("HH:mm", locale).format(Date(System.currentTimeMillis()))
    }

    fun nowDateText(locale: Locale = Locale.getDefault()): String {
        return SimpleDateFormat("yyyy-MM-dd", locale).format(Date(System.currentTimeMillis()))
    }

    fun nowWeekText(locale: Locale = Locale.getDefault()): String {
        return SimpleDateFormat("EEEE", locale).format(Date(System.currentTimeMillis()))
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
                return SimpleDateFormat("EEEE", locale).format(parsed)
            } catch (_: Exception) {
            }
        }
        return ""
    }
}
