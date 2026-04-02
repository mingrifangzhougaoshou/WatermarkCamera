package com.hzyyg.syxjzddk.pop

import android.content.Context
import android.graphics.Color
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.hzyyg.syxjzddk.R
import com.lxj.xpopup.core.CenterPopupView

/**
 * iOS 风格的单选弹窗：标题 + 多个选项 + 取消
 */
class IosChoicePopup(
    context: Context,
    private val title: CharSequence,
    private val options: List<CharSequence>,
    private val checkedIndex: Int = -1,
    private val cancelText: CharSequence = "取消",
    private val onSelected: (index: Int, option: CharSequence) -> Unit
) : CenterPopupView(context) {

    override fun getImplLayoutId(): Int = R.layout.pop_ios_choice

    override fun onCreate() {
        super.onCreate()
        val tvTitle = findViewById<TextView>(R.id.tvIosChoiceTitle)
        val container = findViewById<LinearLayout>(R.id.llIosChoiceContainer)
        val tvCancel = findViewById<TextView>(R.id.tvIosChoiceCancel)

        tvTitle.text = title

        container.removeAllViews()
        val rowHeight = context.resources.getDimensionPixelSize(R.dimen.dp_46)
        val dividerHeight = context.resources.getDimensionPixelSize(R.dimen.dp_0_5)
        val dividerColor = ContextCompat.getColor(context, R.color.color_E6E6E6)
        val normalColor = ContextCompat.getColor(context, R.color.color_333333)
        val selectedColor = Color.parseColor("#FFFFC13B")
        val selectableBg = resolveSelectableItemBackground()

        options.forEachIndexed { index, option ->
            if (index > 0) {
                val divider = View(context).apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        dividerHeight
                    )
                    setBackgroundColor(dividerColor)
                }
                container.addView(divider)
            }

            val tv = TextView(context).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    rowHeight
                )
                text = option
                gravity = Gravity.CENTER
                setTextSize(TypedValue.COMPLEX_UNIT_PX, context.resources.getDimension(R.dimen.sp_16))
                setTextColor(if (index == checkedIndex) selectedColor else normalColor)
                if (selectableBg != 0) {
                    setBackgroundResource(selectableBg)
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    onSelected(index, option)
                    dismiss()
                }
            }
            container.addView(tv)
        }

        tvCancel.text = cancelText
        tvCancel.setOnClickListener { dismiss() }
    }

    private fun resolveSelectableItemBackground(): Int {
        val outValue = TypedValue()
        return if (context.theme.resolveAttribute(android.R.attr.selectableItemBackground, outValue, true)) {
            outValue.resourceId
        } else {
            0
        }
    }
}

