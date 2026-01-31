package com.hfgqzl.jrmfsyxjdk.utils

import com.dream.baselib.utils.GlideUtils
import com.dream.baselib.utils.GlobalUtils

object ToolUtils {

    fun dpToPx(dp: Int): Int {
        val density = GlobalUtils.globalContext.resources.displayMetrics.density
        return (dp * density + 0.5f).toInt()
    }
}