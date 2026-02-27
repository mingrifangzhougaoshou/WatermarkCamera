package com.hfgqzl.jrmfsyxjdk.pop

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.text.InputFilter
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.widget.SwitchCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.utils.DataUtils
import com.lxj.xpopup.core.BottomPopupView

class WatermarkMiniPop(
    context: Context,
    private val onConfigChanged: (() -> Unit)? = null
) : BottomPopupView(context) {

    companion object {
        private const val TAG = "WatermarkMiniPop"
    }

    override fun getImplLayoutId(): Int {
        return R.layout.layout_right_watermark
    }

    override fun onCreate() {
        super.onCreate()
        LogUtil.d(TAG, "onCreate init mini watermark popup")
        initTopActions()
        initCategoryTabs()
        initWatermarkTab()
        initSizeTab()
        initAntiFakeTab()
        initAlphaTab()
        initPositionTab()
    }

    override fun onDismiss() {
        super.onDismiss()
        LogUtil.d(TAG, "onDismiss trigger onConfigChanged")
        onConfigChanged?.invoke()
    }

    /**
     * 初始化关闭按钮等顶部操作
     */
    private fun initTopActions() {
        findViewById<View?>(R.id.iv_close)?.setOnClickListener {
            LogUtil.d(TAG, "click iv_close dismiss popup and disable mini watermark")
            MMKVUtils.put(DataUtils.RIGHT_LOGO, false)
            dismiss()
        }
        findViewById<View?>(R.id.iv_down_arrow)?.setOnClickListener {
            LogUtil.d(TAG, "click iv_down_arrow dismiss popup")
            dismiss()
        }
    }

    /**
     * 初始化分类tab：水印/大小/防伪/透明/位置
     */
    private fun initCategoryTabs() {
        val tvWatermark = findViewById<TextView?>(R.id.tvCategoryCommon)
        val tvSize = findViewById<TextView?>(R.id.tvCategorydx)
        val tvAntiFake = findViewById<TextView?>(R.id.tvCategoryfw)
        val tvAlpha = findViewById<TextView?>(R.id.tvCategorytm)
        val tvPosition = findViewById<TextView?>(R.id.tvCategorywz)
        val layoutWatermark = findViewById<View?>(R.id.layoutTabWatermark)
        val layoutSize = findViewById<View?>(R.id.layoutTabSize)
        val layoutAntiFake = findViewById<View?>(R.id.layoutTabAntiFake)
        val layoutAlpha = findViewById<View?>(R.id.layoutTabAlpha)
        val layoutPosition = findViewById<View?>(R.id.layoutTabPosition)

        fun selectTab(type: String) {
            val selectedColor = resources.getColor(R.color.color_288DFF)
            val normalColor = resources.getColor(R.color.color_999999)
            tvWatermark?.setTextColor(if (type == "watermark") selectedColor else normalColor)
            tvSize?.setTextColor(if (type == "size") selectedColor else normalColor)
            tvAntiFake?.setTextColor(if (type == "anti") selectedColor else normalColor)
            tvAlpha?.setTextColor(if (type == "alpha") selectedColor else normalColor)
            tvPosition?.setTextColor(if (type == "position") selectedColor else normalColor)

            layoutWatermark?.visibility = if (type == "watermark") View.VISIBLE else View.GONE
            layoutSize?.visibility = if (type == "size") View.VISIBLE else View.GONE
            layoutAntiFake?.visibility = if (type == "anti") View.VISIBLE else View.GONE
            layoutAlpha?.visibility = if (type == "alpha") View.VISIBLE else View.GONE
            layoutPosition?.visibility = if (type == "position") View.VISIBLE else View.GONE

            LogUtil.d(TAG, "selectTab type=$type")
        }

        tvWatermark?.setOnClickListener { selectTab("watermark") }
        tvSize?.setOnClickListener { selectTab("size") }
        tvAntiFake?.setOnClickListener { selectTab("anti") }
        tvAlpha?.setOnClickListener { selectTab("alpha") }
        tvPosition?.setOnClickListener { selectTab("position") }

        selectTab("watermark")
    }

    /**
     * 水印样式选择tab，四个样式对应四个layout_mini
     */
    private fun initWatermarkTab() {
        val itemRealCamera = findViewById<View?>(R.id.itemWatermarkRealCamera)
        val itemRealShoot = findViewById<View?>(R.id.itemWatermarkRealShoot)
        val itemTodayTime = findViewById<View?>(R.id.itemWatermarkTodayTime)
        val itemCamera = findViewById<View?>(R.id.itemWatermarkCamera)

        fun updateStyle(styleIndex: Int) {
            MMKVUtils.put(DataUtils.MINI_STYLE_INDEX, styleIndex)
            LogUtil.d(TAG, "updateStyle styleIndex=$styleIndex")
            val selectedBg = R.drawable.shape_blue_line_10
            val normalBg = 0
            itemRealCamera?.setBackgroundResource(if (styleIndex == 1) selectedBg else normalBg)
            itemRealShoot?.setBackgroundResource(if (styleIndex == 2) selectedBg else normalBg)
            itemTodayTime?.setBackgroundResource(if (styleIndex == 3) selectedBg else normalBg)
            itemCamera?.setBackgroundResource(if (styleIndex == 4) selectedBg else normalBg)
            onConfigChanged?.invoke()
        }

        val savedStyle = MMKVUtils.getInt(DataUtils.MINI_STYLE_INDEX, 1)
        updateStyle(savedStyle)

        itemRealCamera?.setOnClickListener { updateStyle(1) }
        itemRealShoot?.setOnClickListener { updateStyle(2) }
        itemTodayTime?.setOnClickListener { updateStyle(3) }
        itemCamera?.setOnClickListener { updateStyle(4) }
    }

    /**
     * 大小tab：通过SeekBar控制mini水印缩放
     */
    private fun initSizeTab() {
        val seekBar = findViewById<SeekBar?>(R.id.seekWatermarkSize)
        val tvReset = findViewById<TextView?>(R.id.tvSizeReset)
        val defaultProgress = 50
        val savedProgress = MMKVUtils.getInt(DataUtils.MINI_SIZE_PROGRESS, defaultProgress)
        seekBar?.max = 100
        seekBar?.progress = savedProgress
        LogUtil.d(TAG, "initSizeTab savedProgress=$savedProgress")

        seekBar?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                MMKVUtils.put(DataUtils.MINI_SIZE_PROGRESS, progress)
                LogUtil.d(TAG, "seekWatermarkSize progress=$progress")
                onConfigChanged?.invoke()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
            }
        })

        tvReset?.setOnClickListener {
            LogUtil.d(TAG, "click tvSizeReset")
            val resetProgress = defaultProgress
            seekBar?.progress = resetProgress
            MMKVUtils.put(DataUtils.MINI_SIZE_PROGRESS, resetProgress)
            onConfigChanged?.invoke()
        }
    }

    /**
     * 防伪tab：设置防伪码数字以及开关
     */
    private fun initAntiFakeTab() {
        val etTitle = findViewById<EditText?>(R.id.etAntiFakeTitle)
        val etCode = findViewById<EditText?>(R.id.etAntiFakeCode)
        val switchEnable = findViewById<SwitchCompat?>(R.id.switchAntiFakeEnable)
        val tvReset = findViewById<TextView?>(R.id.tvAntiFakeReset)

        val rawTitle = MMKVUtils.getString(DataUtils.MINI_ANTIFAKE_TITLE)
        val initTitle = if (rawTitle.isNullOrBlank()) "防伪" else rawTitle
        etTitle?.setText(initTitle)
        etTitle?.setSelection(initTitle.length)
        etTitle?.filters = arrayOf(InputFilter.LengthFilter(2))

        val rawCode = MMKVUtils.getString(DataUtils.MINI_ANTIFAKE_CODE)
        val initCode = if (rawCode.isNullOrBlank()) {
            val autoCode = generateRandomAntiFakeCode()
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, autoCode)
            autoCode
        } else {
            rawCode
        }
        etCode?.setText(initCode)
        etCode?.setSelection(initCode.length)

        val savedEnable = MMKVUtils.getBoolean(DataUtils.MINI_ANTIFAKE_ENABLED, true)
        switchEnable?.isChecked = savedEnable
        LogUtil.d(TAG, "initAntiFakeTab initTitle=$initTitle initCode=$initCode savedEnable=$savedEnable")

        if (rawTitle.isNullOrBlank()) {
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_TITLE, initTitle)
        }

        etTitle?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            }

            override fun afterTextChanged(s: Editable?) {
                val value = s?.toString()?.trim().orEmpty()
                MMKVUtils.put(DataUtils.MINI_ANTIFAKE_TITLE, value)
                LogUtil.d(TAG, "afterTextChanged antiFakeTitle=$value")
                onConfigChanged?.invoke()
            }
        })

        etCode?.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
            }

            override fun afterTextChanged(s: Editable?) {
                val value = s?.toString()?.trim().orEmpty()
                MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, value)
                LogUtil.d(TAG, "afterTextChanged antiFakeCode=$value")
                onConfigChanged?.invoke()
            }
        })

        switchEnable?.setOnCheckedChangeListener { _, isChecked ->
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_ENABLED, isChecked)
            LogUtil.d(TAG, "switchAntiFakeEnable checked=$isChecked")
            onConfigChanged?.invoke()
        }

        tvReset?.setOnClickListener {
            LogUtil.d(TAG, "click tvAntiFakeRefresh")
            val newCode = generateRandomAntiFakeCode()
            etCode?.setText(newCode)
            etCode?.setSelection(newCode.length)
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, newCode)
            onConfigChanged?.invoke()
        }
    }

    /**
     * 透明度tab：控制mini整体透明度
     */
    private fun initAlphaTab() {
        val seekBar = findViewById<SeekBar?>(R.id.seekWatermarkAlpha)
        val tvReset = findViewById<TextView?>(R.id.tvAlphaReset)
        val defaultProgress = 100
        val savedProgress = MMKVUtils.getInt(DataUtils.MINI_ALPHA_PROGRESS, defaultProgress)
        seekBar?.max = 100
        seekBar?.progress = savedProgress
        LogUtil.d(TAG, "initAlphaTab savedProgress=$savedProgress")

        seekBar?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                MMKVUtils.put(DataUtils.MINI_ALPHA_PROGRESS, progress)
                LogUtil.d(TAG, "seekWatermarkAlpha progress=$progress")
                onConfigChanged?.invoke()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
            }
        })

        tvReset?.setOnClickListener {
            LogUtil.d(TAG, "click tvAlphaReset")
            val resetProgress = defaultProgress
            seekBar?.progress = resetProgress
            MMKVUtils.put(DataUtils.MINI_ALPHA_PROGRESS, resetProgress)
            onConfigChanged?.invoke()
        }
    }

    /**
     * 位置tab：通过上下左右调整mini在页面中的偏移
     */
    private fun initPositionTab() {
        val tvUpDownValue = findViewById<TextView?>(R.id.etPosUpDownValue)
        val tvLeftRightValue = findViewById<TextView?>(R.id.etPosLeftRightValue)
        val btnDown = findViewById<TextView?>(R.id.btnPosUpDownDown)
        val btnUp = findViewById<TextView?>(R.id.btnPosUpDownUp)
        val btnLeft = findViewById<TextView?>(R.id.btnPosLeftRightLeft)
        val btnRight = findViewById<TextView?>(R.id.btnPosLeftRightRight)

        val step = 10

        fun clampAndSaveOffset(x: Int, y: Int) {
            // 以右下角为基点：只允许向左(x<=0)向上(y>=0)偏移；向右/向下按钮用于回退到 0
            val clampedX = x.coerceAtMost(0)
            val clampedY = y.coerceAtLeast(0)
            MMKVUtils.put(DataUtils.MINI_OFFSET_X, clampedX)
            MMKVUtils.put(DataUtils.MINI_OFFSET_Y, clampedY)
            LogUtil.d(TAG, "clampAndSaveOffset x=$x y=$y clampedX=$clampedX clampedY=$clampedY")
        }

        fun updateDisplay() {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, 0)
            val leftDistance = (-offsetX).coerceAtLeast(0)
            val upDistance = offsetY.coerceAtLeast(0)
            tvLeftRightValue?.text = leftDistance.toString()
            tvUpDownValue?.text = upDistance.toString()
            LogUtil.d(
                TAG,
                "updateMiniOffsetDisplay offsetX=$offsetX offsetY=$offsetY left=$leftDistance up=$upDistance"
            )
        }

        // 修正历史值：避免出现右/下方向偏移
        run {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, 0)
            val clampedX = offsetX.coerceAtMost(0)
            val clampedY = offsetY.coerceAtLeast(0)
            if (clampedX != offsetX || clampedY != offsetY) {
                clampAndSaveOffset(clampedX, clampedY)
            }
        }
        updateDisplay()

        btnDown?.setOnClickListener {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, 0)
            clampAndSaveOffset(offsetX, offsetY - step)
            updateDisplay()
            onConfigChanged?.invoke()
        }
        btnUp?.setOnClickListener {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, 0)
            clampAndSaveOffset(offsetX, offsetY + step)
            updateDisplay()
            onConfigChanged?.invoke()
        }
        btnLeft?.setOnClickListener {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, 0)
            clampAndSaveOffset(offsetX - step, offsetY)
            updateDisplay()
            onConfigChanged?.invoke()
        }
        btnRight?.setOnClickListener {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, 0)
            clampAndSaveOffset(offsetX + step, offsetY)
            updateDisplay()
            onConfigChanged?.invoke()
        }
    }

    /**
     * 生成随机 10 位数字防伪码
     */
    private fun generateRandomAntiFakeCode(): String {
        val builder = StringBuilder()
        for (i in 0 until 10) {
            val digit = (Math.random() * 10).toInt()
            builder.append(digit)
        }
        val result = builder.toString()
        LogUtil.d(TAG, "generateRandomAntiFakeCode result=$result")
        return result
    }

    override fun doAfterShow() {
        super.doAfterShow()
        hostWindow?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_HIDDEN)
        val decorView = this.hostWindow?.decorView
        decorView?.apply {
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                val system = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                this@WatermarkMiniPop.setPadding(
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
