package com.hfgqzl.jrmfsyxjdk.utils

import android.view.View
import com.dream.baselib.utils.GlideUtils
import com.dream.baselib.utils.GlobalUtils
import com.dream.baselib.utils.LogUtil

object ToolUtils {

    fun dpToPx(dp: Int): Int {
        val density = GlobalUtils.globalContext.resources.displayMetrics.density
        return (dp * density + 0.5f).toInt()
    }

    fun speedToWindLevel(speed: Double): Int {
        val v = speed
        return when {
            v < 0.3 -> 0
            v < 1.6 -> 1
            v < 3.4 -> 2
            v < 5.5 -> 3
            v < 8.0 -> 4
            v < 10.8 -> 5
            v < 13.9 -> 6
            v < 17.2 -> 7
            v < 20.8 -> 8
            v < 24.5 -> 9
            v < 28.5 -> 10
            v < 32.7 -> 11
            else -> 12
        }
    }

    fun String.apiTypeToTennkiStr(): String {
        return when (this) {
            "CLEAR_DAY", "CLEAR_NIGHT" -> "晴"
            "PARTLY_CLOUDY_DAY", "PARTLY_CLOUDY_NIGHT" -> "多云"
            "CLOUDY" -> "阴"
            "LIGHT_HAZE", "MODERATE_HAZE", "HEAVY_HAZE" -> "雾霾"
            "LIGHT_RAIN" -> "小雨"
            "MODERATE_RAIN" -> "中雨"
            "HEAVY_RAIN" -> "大雨"
            "STORM_RAIN" -> "暴雨"
            "FOG" -> "雾"
            "LIGHT_SNOW" -> "小雪"
            "MODERATE_SNOW" -> "中雪"
            "HEAVY_SNOW" -> "大雪"
            "STORM_SNOW" -> "暴雪"
            "DUST" -> "浮尘"
            "SAND" -> "沙尘"
            "WIND" -> "大风"
            else -> ""
        }
    }

    /**
     * 将风向角度转换为中文风向描述（如：东南、西北）
     */
    fun getWindDirectionText(direction: Double): String {
        // 归一化角度到 0~360 范围
        val normalized = ((direction % 360) + 360) % 360
        val directions = arrayOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
        val index = ((normalized + 22.5) / 45.0).toInt() % directions.size
        return directions[index]
    }

    /**
     * 应用统一的水印缩放逻辑：
     * - 进度区间 0~100，映射到缩放比例 0.8f ~ 1.3f
     * - 以视图中心作为缩放中心点，保证居中缩放
     * - 限制缩放后的宽度不超过屏幕宽度
     */
    fun applyWatermarkScale(view: View?, progress: Int, logTag: String = "WatermarkScale") {
        if (view == null) {
            LogUtil.d(logTag, "applyWatermarkScale view is null")
            return
        }
        val fraction = progress / 100f
        val minScale = 0.8f
        val maxScale = 1.3f
        val baseScale = minScale + (maxScale - minScale) * fraction
        var finalScale = baseScale
        val screenWidth = GlobalUtils.globalContext.resources.displayMetrics.widthPixels

        view.post {
            val currentWidth = view.width
            if (currentWidth > 0) {
                if (currentWidth * baseScale > screenWidth) {
                    finalScale = screenWidth.toFloat() / currentWidth
                    LogUtil.d(
                        logTag,
                        "applyWatermarkScale baseScale=$baseScale limited to $finalScale because width=$currentWidth exceeds screenWidth=$screenWidth"
                    )
                }
            }
            view.pivotX = view.width / 2f
            view.pivotY = view.height / 2f
            view.scaleX = finalScale
            view.scaleY = finalScale
            LogUtil.d(
                logTag,
                "applyWatermarkScale progress=$progress finalScale=$finalScale width=$currentWidth height=${view.height} pivotX=${view.pivotX} pivotY=${view.pivotY}"
            )
        }
    }
}
