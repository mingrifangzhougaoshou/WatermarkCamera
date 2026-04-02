package com.hzyyg.syxjzddk.pop

import android.content.Context
import android.widget.TextView
import com.hzyyg.syxjzddk.R
import com.lxj.xpopup.core.CenterPopupView

/**
 * 简单的加载弹窗（旋转进度 + 文案）
 */
class LoadingTipPopup(
    context: Context,
    private val message: CharSequence = "加载中..."
) : CenterPopupView(context) {

    override fun getImplLayoutId(): Int = R.layout.pop_loading_tip

    override fun onCreate() {
        super.onCreate()
        findViewById<TextView>(R.id.tvLoadingText).text = message
    }
}

