package com.hfgqzl.jrmfsyxjdk.pop

import android.content.Context
import com.hfgqzl.jrmfsyxjdk.R
import com.lxj.xpopup.core.BottomPopupView

class WatermarkMiniPop(context: Context):BottomPopupView(context) {
    override fun getImplLayoutId(): Int {
        return R.layout.layout_right_watermark
    }

    override fun onCreate() {
        super.onCreate()
    }
}