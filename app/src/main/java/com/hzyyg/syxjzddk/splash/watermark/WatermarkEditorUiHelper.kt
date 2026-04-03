package com.hzyyg.syxjzddk.splash.watermark

import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.CompoundButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.hzyyg.syxjzddk.R

object WatermarkEditorUiHelper {

    fun decorateCoreRows(
        context: Context,
        itemShootTime: LinearLayout,
        tvModifyTimeValue: TextView?,
        tvWeatherValue: TextView?,
        tvLocationValue: TextView?,
        shootIconView: View?,
        weatherIconView: View?,
        locationIconView: View?,
    ) {
        applyLockedIcon(shootIconView)
        applyLockedIcon(weatherIconView)
        applyLockedIcon(locationIconView)

        applyDetailDrawable(tvModifyTimeValue)
        applyDetailDrawable(tvWeatherValue)
        applyDetailDrawable(tvLocationValue)
        ensureShootTimeRealTag(context, itemShootTime)
    }

    private fun applyLockedIcon(view: View?) {
        when (view) {
            is ImageView -> {
                view.setImageResource(R.drawable.tab2_icon_cantselect)
                view.isEnabled = false
            }

            is CompoundButton -> {
                view.buttonDrawable = ContextCompat.getDrawable(view.context, R.drawable.tab2_icon_cantselect)
                view.isChecked = true
                view.isEnabled = false
            }
        }
    }

    private fun applyDetailDrawable(textView: TextView?) {
        if (textView == null) return
        textView.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.tab_icon_detail, 0)
        textView.compoundDrawablePadding =
            TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                6f,
                textView.resources.displayMetrics
            ).toInt()
    }

    private fun ensureShootTimeRealTag(context: Context, itemShootTime: LinearLayout) {
        val exist = itemShootTime.findViewById<TextView?>(R.id.tvShootTimeReal)
        if (exist != null) return

        val tag = TextView(context).apply {
            id = R.id.tvShootTimeReal
            text = "真实"
            setTextColor(ContextCompat.getColor(context, android.R.color.white))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f)
            gravity = Gravity.CENTER
            background = ContextCompat.getDrawable(context, R.drawable.bg_shoot_time_real_tag)
            minWidth = dp(context, 20f)
            setPadding(dp(context, 3f), 0, dp(context, 3f), 0)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                dp(context, 15f)
            ).apply {
                marginStart = dp(context, 4f)
            }
        }
        itemShootTime.addView(tag)
    }

    private fun dp(context: Context, value: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value,
            context.resources.displayMetrics
        ).toInt()
    }
}

