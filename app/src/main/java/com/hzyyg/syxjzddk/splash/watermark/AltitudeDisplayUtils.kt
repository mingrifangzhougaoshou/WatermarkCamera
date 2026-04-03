package com.hzyyg.syxjzddk.splash.watermark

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

    fun formatDisplay(raw: String?, emptyFallback: String = "0米"): String {
        val sanitized = sanitize(raw)
        return if (sanitized.isBlank()) {
            emptyFallback
        } else {
            "${sanitized}米"
        }
    }

    fun isZeroLike(raw: String?): Boolean {
        val sanitized = sanitize(raw)
        return sanitized.isBlank() || sanitized == "0" || sanitized == "0.0"
    }
}
