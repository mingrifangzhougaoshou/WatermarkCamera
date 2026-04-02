package com.hzyyg.syxjzddk.pop

import android.content.Context
import android.view.View
import android.widget.TextView
import com.hzyyg.syxjzddk.R
import com.lxj.xpopup.core.CenterPopupView

/**
 * 温馨提示公共弹窗（标题 + 文案 + 左右按钮）
 *
 * 设计参考：iOS 风格的双按钮确认弹窗。
 */
class WarmTipPopup(
    context: Context,
    private val title: CharSequence? = "温馨提示",
    private val message: CharSequence,
    private val cancelText: CharSequence? = "取消",
    private val confirmText: CharSequence = "确定",
    private val cancelTextColor: Int? = null,
    private val confirmTextColor: Int? = null,
    private val onCancel: (() -> Unit)? = null,
    private val onConfirm: (() -> Unit)? = null
) : CenterPopupView(context) {

    override fun getImplLayoutId(): Int = R.layout.pop_warm_tip

    override fun onCreate() {
        super.onCreate()
        val tvTitle = findViewById<TextView>(R.id.tvWarmTipTitle)
        val tvMessage = findViewById<TextView>(R.id.tvWarmTipMessage)
        val tvCancel = findViewById<TextView>(R.id.tvWarmTipCancel)
        val tvConfirm = findViewById<TextView>(R.id.tvWarmTipConfirm)
        val divider = findViewById<View>(R.id.viewWarmTipDivider)

        val showTitle = !title.isNullOrBlank()
        tvTitle.visibility = if (showTitle) View.VISIBLE else View.GONE
        tvTitle.text = title

        tvMessage.text = message

        val showCancel = !cancelText.isNullOrBlank()
        tvCancel.visibility = if (showCancel) View.VISIBLE else View.GONE
        divider.visibility = if (showCancel) View.VISIBLE else View.GONE
        tvCancel.text = cancelText

        tvConfirm.text = confirmText
        cancelTextColor?.let { tvCancel.setTextColor(it) }
        confirmTextColor?.let { tvConfirm.setTextColor(it) }

        tvCancel.setOnClickListener {
            onCancel?.invoke()
            dismiss()
        }
        tvConfirm.setOnClickListener {
            onConfirm?.invoke()
            dismiss()
        }
    }
}

