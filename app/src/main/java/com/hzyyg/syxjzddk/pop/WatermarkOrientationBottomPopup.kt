package com.hzyyg.syxjzddk.pop

import android.content.Context
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.hzyyg.syxjzddk.R
import com.lxj.xpopup.core.BottomPopupView

class WatermarkOrientationBottomPopup(
    context: Context,
    private val title: CharSequence,
    private val options: List<CharSequence>,
    checkedIndex: Int = 0,
    private val onConfirm: (index: Int, option: CharSequence) -> Unit
) : BottomPopupView(context) {

    private var selectedIndex: Int = checkedIndex.coerceIn(0, (options.size - 1).coerceAtLeast(0))
    private lateinit var container: LinearLayout

    override fun getImplLayoutId(): Int = R.layout.pop_watermark_orientation_bottom

    override fun onCreate() {
        super.onCreate()
        findViewById<TextView>(R.id.tvOrientationTitle).text = title
        findViewById<TextView>(R.id.tvOrientationCancel).setOnClickListener { dismiss() }
        findViewById<TextView>(R.id.tvOrientationConfirm).setOnClickListener {
            val option = options.getOrNull(selectedIndex) ?: return@setOnClickListener
            onConfirm.invoke(selectedIndex, option)
            dismiss()
        }
        container = findViewById(R.id.llOrientationOptions)
        renderOptions()
    }

    private fun renderOptions() {
        container.removeAllViews()
        options.forEachIndexed { index, option ->
            container.addView(createOptionView(index, option))
        }
    }

    private fun createOptionView(index: Int, option: CharSequence): View {
        val optionView = inflate(context, R.layout.item_watermark_orientation_option, null)
        val tvOption = optionView.findViewById<TextView>(R.id.tvOrientationOption)
        optionView.layoutParams = LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin =
                if (index == options.lastIndex) 0 else context.resources.getDimensionPixelSize(R.dimen.dp_14)
        }

        tvOption.text = option
        updateOptionState(optionView, tvOption, index == selectedIndex)
        optionView.setOnClickListener {
            if (selectedIndex != index) {
                selectedIndex = index
                renderOptions()
            }
        }
        return optionView
    }

    private fun updateOptionState(
        optionView: View,
        tvOption: TextView,
        isSelected: Boolean
    ) {
        optionView.background = ContextCompat.getDrawable(
            context,
            if (isSelected) R.drawable.bg_watermark_orientation_option_selected
            else R.drawable.bg_watermark_orientation_option_normal
        )
        tvOption.setTextColor(
            ContextCompat.getColor(
                context,
                if (isSelected) R.color.color_333333 else R.color.color_999999
            )
        )
    }

    override fun doAfterShow() {
        super.doAfterShow()
        hostWindow?.decorView?.apply {
            ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
                val system = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                this@WatermarkOrientationBottomPopup.setPadding(
                    system.left,
                    0,
                    system.right,
                    system.bottom
                )
                insets
            }
            requestApplyInsets()
        }
    }
}
