package com.hzyyg.syxjzddk.splash.watermark

import java.util.Locale
import kotlin.math.abs

object AltitudeDisplayUtils {

    fun sanitize(raw: String?): String {
        return raw.orEmpty()
            .trim()
            .removePrefix("海拔：")
            .removePrefix("海拔:")
            .trim()
            .removeSuffix("米")
            .removeSuffix("m")
            .removeSuffix("M")
            .trim()
    }

    private fun formatTwoDecimals(value: Double): String {
        return String.format(Locale.US, "%.2f", value)
    }

    fun formatDisplay(raw: String?, emptyFallback: String = "0.00米"): String {
        val sanitized = sanitize(raw)
        return if (sanitized.isBlank()) {
            emptyFallback
        } else if (sanitized == "暂无") {
            sanitized
        } else {
            val number = sanitized.toDoubleOrNull()
            if (number != null) {
                "${formatTwoDecimals(number)}米"
            } else {
                "${sanitized}米"
            }
        }
    }

    fun formatNumber(raw: String?): String? {
        val sanitized = sanitize(raw)
        if (sanitized.isBlank() || sanitized == "暂无") return null
        val number = sanitized.toDoubleOrNull() ?: return null
        return formatTwoDecimals(number)
    }

    fun formatNumber(raw: Double?): String? {
        raw ?: return null
        if (raw.isNaN() || raw.isInfinite()) return null
        return formatTwoDecimals(raw)
    }

    fun isZeroLike(raw: String?): Boolean {
        val sanitized = sanitize(raw)
        if (sanitized.isBlank()) return true
        val number = sanitized.toDoubleOrNull()
        return if (number != null) {
            abs(number) < 1e-9
        } else {
            sanitized == "0" || sanitized == "0.0" || sanitized == "0.00"
        }
    }
}
