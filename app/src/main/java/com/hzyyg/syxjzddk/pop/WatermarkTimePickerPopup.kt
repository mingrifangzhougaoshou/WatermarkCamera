package com.hzyyg.syxjzddk.pop

import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.NumberPicker
import android.widget.TextView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.hzyyg.syxjzddk.R
import com.lxj.xpopup.core.BottomPopupView
import java.lang.reflect.Field
import java.util.Calendar
import java.util.Locale

class WatermarkTimePickerPopup(
    context: Context,
    private val initialCalendar: Calendar = Calendar.getInstance(),
    private val onConfirm: (year: Int, month: Int, day: Int, hour: Int, minute: Int, second: Int) -> Unit
) : BottomPopupView(context) {

    private lateinit var tvTabDate: TextView
    private lateinit var tvTabTime: TextView
    private lateinit var tvClose: TextView
    private lateinit var tvConfirm: TextView
    private lateinit var llDatePickers: View
    private lateinit var llTimePickers: View

    private lateinit var npYear: NumberPicker
    private lateinit var npMonth: NumberPicker
    private lateinit var npDay: NumberPicker
    private lateinit var npHour: NumberPicker
    private lateinit var npMinute: NumberPicker
    private lateinit var npSecond: NumberPicker

    private var isDateTab: Boolean = true

    override fun getImplLayoutId(): Int = R.layout.pop_watermark_time_picker

    override fun onCreate() {
        super.onCreate()
        bindViews()
        setupPickers()
        setupTabs()
        tvClose.setOnClickListener { dismiss() }
        tvConfirm.setOnClickListener {
            onConfirm.invoke(
                npYear.value,
                npMonth.value,
                npDay.value,
                npHour.value,
                npMinute.value,
                npSecond.value
            )
            dismiss()
        }
        renderTabState()
    }

    private fun bindViews() {
        tvTabDate = findViewById(R.id.tvTabDate)
        tvTabTime = findViewById(R.id.tvTabTime)
        tvClose = findViewById(R.id.tvPickerClose)
        tvConfirm = findViewById(R.id.tvPickerConfirm)
        llDatePickers = findViewById(R.id.llDatePickers)
        llTimePickers = findViewById(R.id.llTimePickers)
        npYear = findViewById(R.id.npYear)
        npMonth = findViewById(R.id.npMonth)
        npDay = findViewById(R.id.npDay)
        npHour = findViewById(R.id.npHour)
        npMinute = findViewById(R.id.npMinute)
        npSecond = findViewById(R.id.npSecond)
    }

    private fun setupPickers() {
        setupNumberPicker(npYear, 2000, 2099, initialCalendar.get(Calendar.YEAR)) { value ->
            String.format(Locale.getDefault(), "%d年", value)
        }
        setupNumberPicker(npMonth, 1, 12, initialCalendar.get(Calendar.MONTH) + 1) { value ->
            String.format(Locale.getDefault(), "%d月", value)
        }
        setupNumberPicker(npDay, 1, 31, initialCalendar.get(Calendar.DAY_OF_MONTH)) { value ->
            String.format(Locale.getDefault(), "%d日", value)
        }
        setupNumberPicker(npHour, 0, 23, initialCalendar.get(Calendar.HOUR_OF_DAY)) { value ->
            String.format(Locale.getDefault(), "%02d时", value)
        }
        setupNumberPicker(npMinute, 0, 59, initialCalendar.get(Calendar.MINUTE)) { value ->
            String.format(Locale.getDefault(), "%02d分", value)
        }
        setupNumberPicker(npSecond, 0, 59, initialCalendar.get(Calendar.SECOND)) { value ->
            String.format(Locale.getDefault(), "%02d秒", value)
        }

        val refreshDayRange = {
            val maxDay = getMaxDayOfMonth(npYear.value, npMonth.value)
            val target = npDay.value.coerceAtMost(maxDay)
            setupNumberPicker(npDay, 1, maxDay, target) { value ->
                String.format(Locale.getDefault(), "%d日", value)
            }
        }
        npYear.setOnValueChangedListener { _, _, _ -> refreshDayRange.invoke() }
        npMonth.setOnValueChangedListener { _, _, _ -> refreshDayRange.invoke() }
    }

    private fun setupTabs() {
        tvTabDate.setOnClickListener {
            isDateTab = true
            renderTabState()
        }
        tvTabTime.setOnClickListener {
            isDateTab = false
            renderTabState()
        }
    }

    private fun renderTabState() {
        if (isDateTab) {
            tvTabDate.setBackgroundResource(R.drawable.bg_picker_tab_left_selected)
            tvTabTime.setBackgroundColor(Color.TRANSPARENT)
            tvTabDate.setTextColor(Color.parseColor("#666666"))
            tvTabTime.setTextColor(Color.parseColor("#999999"))
            llDatePickers.visibility = View.VISIBLE
            llTimePickers.visibility = View.GONE
        } else {
            tvTabDate.setBackgroundColor(Color.TRANSPARENT)
            tvTabTime.setBackgroundResource(R.drawable.bg_picker_tab_right_selected)
            tvTabDate.setTextColor(Color.parseColor("#999999"))
            tvTabTime.setTextColor(Color.parseColor("#666666"))
            llDatePickers.visibility = View.GONE
            llTimePickers.visibility = View.VISIBLE
        }
    }

    private fun setupNumberPicker(
        picker: NumberPicker,
        min: Int,
        max: Int,
        current: Int,
        formatter: (Int) -> String
    ) {
        val values = Array(max - min + 1) { index -> formatter(min + index) }
        // 关键顺序：必须先置空 displayedValues，再更新 min/max，
        // 否则在动态切换天数范围（如 30->31）时会触发 NumberPicker 内部数组越界。
        picker.displayedValues = null
        picker.minValue = min
        picker.maxValue = max
        picker.value = current.coerceIn(min, max)
        picker.displayedValues = values
        picker.wrapSelectorWheel = true
        picker.descendantFocusability = NumberPicker.FOCUS_BLOCK_DESCENDANTS
        styleNumberPickerText(picker)
        setPickerDividerTransparent(picker)
    }

    private fun getMaxDayOfMonth(year: Int, month: Int): Int {
        val calendar = Calendar.getInstance()
        calendar.set(Calendar.YEAR, year)
        calendar.set(Calendar.MONTH, month - 1)
        return calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
    }

    private fun setPickerDividerTransparent(picker: NumberPicker) {
        runCatching {
            val field: Field = NumberPicker::class.java.getDeclaredField("mSelectionDivider")
            field.isAccessible = true
            field.set(picker, null)
        }
    }

    private fun styleNumberPickerText(picker: NumberPicker) {
        runCatching {
            val paintField = NumberPicker::class.java.getDeclaredField("mSelectorWheelPaint")
            paintField.isAccessible = true
            val paint = paintField.get(picker) as? android.graphics.Paint
            paint?.color = Color.parseColor("#333333")
            paint?.textSize = 44f
        }
        for (i in 0 until picker.childCount) {
            val child = picker.getChildAt(i)
            if (child is EditText) {
                child.setTextColor(Color.parseColor("#333333"))
                child.textSize = 18f
            }
        }
        picker.invalidate()
    }

    override fun doAfterShow() {
        super.doAfterShow()
        hostWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        val decorView = hostWindow?.decorView
        decorView?.apply {
            ViewCompat.setOnApplyWindowInsetsListener(this) { _, insets ->
                val system = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                this@WatermarkTimePickerPopup.setPadding(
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
