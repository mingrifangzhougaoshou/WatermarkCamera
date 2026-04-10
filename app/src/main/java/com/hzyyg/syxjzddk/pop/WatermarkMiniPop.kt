package com.hzyyg.syxjzddk.pop

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.text.InputFilter
import android.view.View
import android.view.WindowManager
import android.widget.EditText
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.utils.DataUtils
import com.hzyyg.syxjzddk.utils.MiniAntiFakeCodeHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.lxj.xpopup.core.BottomPopupView

class WatermarkMiniPop(
    context: Context,
    private val onConfigChanged: (() -> Unit)? = null
) : BottomPopupView(context) {

    companion object {
        private const val TAG = "WatermarkMiniPop"
        private const val MINI_OFFSET_MIN = 0
        private const val MINI_OFFSET_MAX = 300
        private const val MINI_POSITION_STEP = 10
        private const val MAX_RECENT_MINI_COUNT = 10
    }

    private data class MiniStyleItem(
        val styleIndex: Int,
        val previewRes: Int,
        val label: String
    )

    private val allMiniStyles = listOf(
        MiniStyleItem(styleIndex = 1, previewRes = R.drawable.icon_mini_1, label = "真实相机"),
        MiniStyleItem(styleIndex = 2, previewRes = R.drawable.icon_mini_2, label = "100%实拍"),
        MiniStyleItem(styleIndex = 3, previewRes = R.drawable.icon_mini_4, label = "实时时间"),
        MiniStyleItem(styleIndex = 4, previewRes = R.drawable.icon_mini_3, label = "水印相机")
    )

    private var isRecentMode: Boolean = false
    private var currentMiniStyleIndex: Int = 1
    private var slotItems: List<MiniStyleItem> = allMiniStyles

    private var tvTabAll: TextView? = null
    private var tvTabRecent: TextView? = null
    private var llCategoryTabs: View? = null
    private var tvCategoryWatermark: TextView? = null
    private var tvCategorySize: TextView? = null
    private var tvCategoryAntiFake: TextView? = null
    private var tvCategoryAlpha: TextView? = null
    private var tvCategoryPosition: TextView? = null
    private var layoutWatermark: View? = null
    private var layoutSize: View? = null
    private var layoutAntiFake: View? = null
    private var layoutAlpha: View? = null
    private var layoutPosition: View? = null
    private var selectedCategoryType: String = "watermark"
    private var slotCardViews: List<View?> = emptyList()
    private var slotImageViews: List<ImageView?> = emptyList()
    private var slotLabelViews: List<TextView?> = emptyList()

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
            LogUtil.d(TAG, "click iv_close dismiss popup and switch mini watermark to placeholder")
            MMKVUtils.put(DataUtils.RIGHT_LOGO, false)
            MMKVUtils.put(DataUtils.MINI_STYLE_SELECTED, false)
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
        llCategoryTabs = findViewById(R.id.llCategoryTabs)
        tvCategoryWatermark = findViewById(R.id.tvCategoryCommon)
        tvCategorySize = findViewById(R.id.tvCategorydx)
        tvCategoryAntiFake = findViewById(R.id.tvCategoryfw)
        tvCategoryAlpha = findViewById(R.id.tvCategorytm)
        tvCategoryPosition = findViewById(R.id.tvCategorywz)
        layoutWatermark = findViewById(R.id.layoutTabWatermark)
        layoutSize = findViewById(R.id.layoutTabSize)
        layoutAntiFake = findViewById(R.id.layoutTabAntiFake)
        layoutAlpha = findViewById(R.id.layoutTabAlpha)
        layoutPosition = findViewById(R.id.layoutTabPosition)

        tvCategoryWatermark?.setOnClickListener { selectCategoryTab("watermark") }
        tvCategorySize?.setOnClickListener { selectCategoryTab("size") }
        tvCategoryAntiFake?.setOnClickListener { selectCategoryTab("anti") }
        tvCategoryAlpha?.setOnClickListener { selectCategoryTab("alpha") }
        tvCategoryPosition?.setOnClickListener { selectCategoryTab("position") }

        selectCategoryTab("watermark")
    }

    private fun selectCategoryTab(type: String) {
        selectedCategoryType = type
        val selectedColor = ContextCompat.getColor(context, R.color.color_FFC13B)
        val normalColor = android.graphics.Color.parseColor("#555555")
        tvCategoryWatermark?.setTextColor(if (type == "watermark") selectedColor else normalColor)
        tvCategorySize?.setTextColor(if (type == "size") selectedColor else normalColor)
        tvCategoryAntiFake?.setTextColor(if (type == "anti") selectedColor else normalColor)
        tvCategoryAlpha?.setTextColor(if (type == "alpha") selectedColor else normalColor)
        tvCategoryPosition?.setTextColor(if (type == "position") selectedColor else normalColor)
        tvCategoryWatermark?.setBackgroundResource(if (type == "watermark") R.drawable.bg_mini_category_selected else android.R.color.transparent)
        tvCategorySize?.setBackgroundResource(if (type == "size") R.drawable.bg_mini_category_selected else android.R.color.transparent)
        tvCategoryAntiFake?.setBackgroundResource(if (type == "anti") R.drawable.bg_mini_category_selected else android.R.color.transparent)
        tvCategoryAlpha?.setBackgroundResource(if (type == "alpha") R.drawable.bg_mini_category_selected else android.R.color.transparent)
        tvCategoryPosition?.setBackgroundResource(if (type == "position") R.drawable.bg_mini_category_selected else android.R.color.transparent)

        layoutWatermark?.visibility = if (type == "watermark") View.VISIBLE else View.GONE
        layoutSize?.visibility = if (type == "size") View.VISIBLE else View.GONE
        layoutAntiFake?.visibility = if (type == "anti") View.VISIBLE else View.GONE
        layoutAlpha?.visibility = if (type == "alpha") View.VISIBLE else View.GONE
        layoutPosition?.visibility = if (type == "position") View.VISIBLE else View.GONE

        LogUtil.d(TAG, "selectCategoryTab type=$type")
    }

    /**
     * 水印样式选择tab，四个样式对应四个layout_mini
     */
    private fun initWatermarkTab() {
        tvTabAll = findViewById(R.id.tvTabAll)
        tvTabRecent = findViewById(R.id.tvTabRecent)
        val itemRealCamera = findViewById<View?>(R.id.itemWatermarkRealCamera)
        val itemRealShoot = findViewById<View?>(R.id.itemWatermarkRealShoot)
        val itemTodayTime = findViewById<View?>(R.id.itemWatermarkTodayTime)
        val itemCamera = findViewById<View?>(R.id.itemWatermarkCamera)
        val ivStylePreview1 = findViewById<ImageView?>(R.id.ivStylePreview1)
        val ivStylePreview2 = findViewById<ImageView?>(R.id.ivStylePreview2)
        val ivStylePreview3 = findViewById<ImageView?>(R.id.ivStylePreview3)
        val ivStylePreview4 = findViewById<ImageView?>(R.id.ivStylePreview4)
        val tvStyleLabel1 = findViewById<TextView?>(R.id.tvStyleLabel1)
        val tvStyleLabel2 = findViewById<TextView?>(R.id.tvStyleLabel2)
        val tvStyleLabel3 = findViewById<TextView?>(R.id.tvStyleLabel3)
        val tvStyleLabel4 = findViewById<TextView?>(R.id.tvStyleLabel4)

        slotCardViews = listOf(itemRealCamera, itemRealShoot, itemTodayTime, itemCamera)
        slotImageViews = listOf(ivStylePreview1, ivStylePreview2, ivStylePreview3, ivStylePreview4)
        slotLabelViews = listOf(tvStyleLabel1, tvStyleLabel2, tvStyleLabel3, tvStyleLabel4)

        currentMiniStyleIndex = MMKVUtils.getInt(DataUtils.MINI_STYLE_INDEX, 1).coerceIn(1, 4)
        MMKVUtils.put(DataUtils.MINI_STYLE_INDEX, currentMiniStyleIndex)

        slotCardViews.forEachIndexed { slotIndex, view ->
            view?.setOnClickListener {
                val targetStyle = slotItems.getOrNull(slotIndex)?.styleIndex ?: return@setOnClickListener
                updateSelectedStyle(targetStyle, recordRecent = true)
            }
        }

        tvTabAll?.setOnClickListener { switchTopTab(showAll = true) }
        tvTabRecent?.setOnClickListener { switchTopTab(showAll = false) }

        switchTopTab(showAll = true)
    }

    private fun switchTopTab(showAll: Boolean) {
        isRecentMode = !showAll
        val selectedColor = ContextCompat.getColor(context, R.color.color_333333)
        val normalColor = android.graphics.Color.parseColor("#A5A5A5")
        tvTabAll?.setTextColor(if (showAll) selectedColor else normalColor)
        tvTabRecent?.setTextColor(if (!showAll) selectedColor else normalColor)

        // 最近使用模式仅展示“最近使用水印列表”，不展示分类栏和其它配置面板
        llCategoryTabs?.visibility = if (showAll) View.VISIBLE else View.GONE
        if (showAll) {
            selectCategoryTab(selectedCategoryType)
        } else {
            selectCategoryTab("watermark")
        }

        slotItems = if (showAll) {
            allMiniStyles
        } else {
            loadRecentMiniStyles()
        }
        renderMiniStyleSlots()
        LogUtil.d(TAG, "switchTopTab showAll=$showAll recentCount=${slotItems.size}")
    }

    private fun renderMiniStyleSlots() {
        val selectedBg = R.drawable.bg_mini_card_selected
        val normalBg = R.drawable.bg_mini_card_normal
        val selectedColor = ContextCompat.getColor(context, R.color.color_FFC13B)
        val normalColor = ContextCompat.getColor(context, R.color.color_333333)

        slotCardViews.forEachIndexed { index, cardView ->
            val item = slotItems.getOrNull(index)
            val imageView = slotImageViews.getOrNull(index)
            val labelView = slotLabelViews.getOrNull(index)

            if (item == null) {
                cardView?.visibility = View.INVISIBLE
                cardView?.isClickable = false
                labelView?.text = ""
                labelView?.visibility = View.INVISIBLE
                return@forEachIndexed
            }

            cardView?.visibility = View.VISIBLE
            cardView?.isClickable = true
            imageView?.setImageResource(item.previewRes)
            labelView?.visibility = View.VISIBLE
            labelView?.text = item.label

            val isSelected = item.styleIndex == currentMiniStyleIndex
            cardView?.setBackgroundResource(if (isSelected) selectedBg else normalBg)
            labelView?.setTextColor(if (isSelected) selectedColor else normalColor)
        }
    }

    private fun updateSelectedStyle(styleIndex: Int, recordRecent: Boolean) {
        currentMiniStyleIndex = styleIndex.coerceIn(1, 4)
        MMKVUtils.put(DataUtils.MINI_STYLE_INDEX, currentMiniStyleIndex)
        MMKVUtils.put(DataUtils.RIGHT_LOGO, true)
        MMKVUtils.put(DataUtils.MINI_STYLE_SELECTED, true)
        if (recordRecent) {
            recordRecentMiniStyle(currentMiniStyleIndex)
            if (isRecentMode) {
                slotItems = loadRecentMiniStyles()
            }
        }
        renderMiniStyleSlots()
        LogUtil.d(
            TAG,
            "updateSelectedStyle styleIndex=$currentMiniStyleIndex isRecentMode=$isRecentMode recordRecent=$recordRecent"
        )
        onConfigChanged?.invoke()
    }

    private fun recordRecentMiniStyle(styleIndex: Int) {
        val recentList = loadRecentMiniStyleIndexList().toMutableList()
        recentList.remove(styleIndex)
        recentList.add(0, styleIndex)
        if (recentList.size > MAX_RECENT_MINI_COUNT) {
            recentList.subList(MAX_RECENT_MINI_COUNT, recentList.size).clear()
        }
        val json = GsonTools.toJson(recentList)
        MMKVUtils.put(SpContent.RECENT_MINI_WATERMARKS, json)
        LogUtil.d(TAG, "recordRecentMiniStyle styleIndex=$styleIndex recent=$json")
    }

    private fun loadRecentMiniStyles(): List<MiniStyleItem> {
        val styleIds = loadRecentMiniStyleIndexList()
        return styleIds.mapNotNull { styleId ->
            allMiniStyles.firstOrNull { it.styleIndex == styleId }
        }
    }

    private fun loadRecentMiniStyleIndexList(): List<Int> {
        val json = MMKVUtils.getString(SpContent.RECENT_MINI_WATERMARKS)
        if (json.isNullOrBlank()) {
            return emptyList()
        }
        return try {
            GsonTools.fromJson(json, Array<Int>::class.java)
                .toList()
                .filter { it in 1..4 }
                .distinct()
        } catch (e: Exception) {
            LogUtil.e(TAG, "loadRecentMiniStyleIndexList error=${e.message}")
            emptyList()
        }
    }

    /**
     * 大小tab：通过SeekBar控制mini水印缩放
     */
    private fun initSizeTab() {
        val seekBar = findViewById<SeekBar?>(R.id.seekWatermarkSize)
        val tvReset = findViewById<TextView?>(R.id.tvSizeReset)
        val tvMinLabel = findViewById<TextView?>(R.id.tvSizeMinLabel)
        val tvMaxLabel = findViewById<TextView?>(R.id.tvSizeMaxLabel)
        val defaultProgress = 50
        val savedProgress = MMKVUtils.getInt(DataUtils.MINI_SIZE_PROGRESS, defaultProgress)
        seekBar?.max = 100
        seekBar?.progress = savedProgress
        LogUtil.d(TAG, "initSizeTab savedProgress=$savedProgress")

        fun updateEdgeColor(progress: Int) {
            val gray = android.graphics.Color.parseColor("#8F8F8F")
            val black = ContextCompat.getColor(context, R.color.color_333333)
            tvMinLabel?.setTextColor(if (progress <= 0) gray else black)
            tvMaxLabel?.setTextColor(if (progress >= 100) gray else black)
        }
        updateEdgeColor(savedProgress)

        seekBar?.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                if (!fromUser) return
                MMKVUtils.put(DataUtils.MINI_SIZE_PROGRESS, progress)
                LogUtil.d(TAG, "seekWatermarkSize progress=$progress")
                updateEdgeColor(progress)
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
            updateEdgeColor(resetProgress)
            onConfigChanged?.invoke()
        }
    }

    /**
     * 防伪tab：设置防伪码数字以及开关
     */
    private fun initAntiFakeTab() {
        val etTitle = findViewById<EditText?>(R.id.etAntiFakeTitle)
        val etCode = findViewById<EditText?>(R.id.etAntiFakeCode)
        val switchEnable = findViewById<ImageView?>(R.id.switchAntiFakeEnable)
        val tvReset = findViewById<TextView?>(R.id.tvAntiFakeReset)
        val btnLeft = findViewById<View?>(R.id.btnAntiMoveLeft)
        val btnUp = findViewById<View?>(R.id.btnAntiMoveUp)
        val btnRight = findViewById<View?>(R.id.btnAntiMoveRight)
        val btnDown = findViewById<View?>(R.id.btnAntiMoveDown)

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
            MiniAntiFakeCodeHelper.normalize(rawCode).ifBlank { generateRandomAntiFakeCode() }
        }
        etCode?.setText(initCode)
        etCode?.setSelection(initCode.length)
        etCode?.filters = arrayOf(InputFilter.LengthFilter(10))
        MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, initCode)

        val savedEnable = MMKVUtils.getBoolean(DataUtils.MINI_ANTIFAKE_ENABLED, true)
        updateAntiFakeToggleIcon(switchEnable, savedEnable)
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
                val value = MiniAntiFakeCodeHelper.normalize(s?.toString().orEmpty())
                if (value != s?.toString().orEmpty()) {
                    etCode?.removeTextChangedListener(this)
                    etCode?.setText(value)
                    etCode?.setSelection(value.length)
                    etCode?.addTextChangedListener(this)
                }
                MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, value)
                LogUtil.d(TAG, "afterTextChanged antiFakeCode=$value")
                onConfigChanged?.invoke()
            }
        })

        switchEnable?.setOnClickListener {
            val isChecked = !MMKVUtils.getBoolean(DataUtils.MINI_ANTIFAKE_ENABLED, true)
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_ENABLED, isChecked)
            updateAntiFakeToggleIcon(switchEnable, isChecked)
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

        btnLeft?.setOnClickListener {
            adjustMiniAntiFakeOffset(leftDelta = MINI_POSITION_STEP, upDelta = 0)
        }
        btnRight?.setOnClickListener {
            adjustMiniAntiFakeOffset(leftDelta = -MINI_POSITION_STEP, upDelta = 0)
        }
        btnUp?.setOnClickListener {
            adjustMiniAntiFakeOffset(leftDelta = 0, upDelta = MINI_POSITION_STEP)
        }
        btnDown?.setOnClickListener {
            adjustMiniAntiFakeOffset(leftDelta = 0, upDelta = -MINI_POSITION_STEP)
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
        val tvReset = findViewById<TextView?>(R.id.tvPosReset)
        val btnDown = findViewById<View?>(R.id.btnPosUpDownDown)
        val btnUp = findViewById<View?>(R.id.btnPosUpDownUp)
        val btnLeft = findViewById<View?>(R.id.btnPosLeftRightLeft)
        val btnRight = findViewById<View?>(R.id.btnPosLeftRightRight)

        val step = MINI_POSITION_STEP

        fun clampAndSaveOffset(x: Int, y: Int) {
            val leftDistance = (-x).coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
            val upDistance = y.coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
            MMKVUtils.put(DataUtils.MINI_OFFSET_X, -leftDistance)
            MMKVUtils.put(DataUtils.MINI_OFFSET_Y, upDistance)
            LogUtil.d(
                TAG,
                "clampAndSaveOffset x=$x y=$y saveX=${-leftDistance} saveY=$upDistance"
            )
        }

        fun updateDisplay() {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
            val leftDistance = (-offsetX).coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
            val upDistance = offsetY.coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
            tvLeftRightValue?.text = leftDistance.toString()
            tvUpDownValue?.text = upDistance.toString()
            val edgeColor = android.graphics.Color.parseColor("#8F8F8F")
            val normalColor = ContextCompat.getColor(context, R.color.color_333333)
            tvLeftRightValue?.setTextColor(
                if (leftDistance == MINI_OFFSET_MIN || leftDistance == MINI_OFFSET_MAX) edgeColor else normalColor
            )
            tvUpDownValue?.setTextColor(
                if (upDistance == MINI_OFFSET_MIN || upDistance == MINI_OFFSET_MAX) edgeColor else normalColor
            )
            LogUtil.d(
                TAG,
                "updateMiniOffsetDisplay offsetX=$offsetX offsetY=$offsetY left=$leftDistance up=$upDistance"
            )
        }

        // 修正历史值：避免出现右/下方向偏移
        run {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
            val leftDistance = (-offsetX).coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
            val upDistance = offsetY.coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
            val normalizedX = -leftDistance
            val normalizedY = upDistance
            if (normalizedX != offsetX || normalizedY != offsetY) {
                clampAndSaveOffset(normalizedX, normalizedY)
            }
        }
        updateDisplay()

        btnDown?.setOnClickListener {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
            clampAndSaveOffset(offsetX, offsetY - step)
            updateDisplay()
            onConfigChanged?.invoke()
        }
        btnUp?.setOnClickListener {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
            clampAndSaveOffset(offsetX, offsetY + step)
            updateDisplay()
            onConfigChanged?.invoke()
        }
        btnLeft?.setOnClickListener {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
            clampAndSaveOffset(offsetX - step, offsetY)
            updateDisplay()
            onConfigChanged?.invoke()
        }
        btnRight?.setOnClickListener {
            val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
            clampAndSaveOffset(offsetX + step, offsetY)
            updateDisplay()
            onConfigChanged?.invoke()
        }

        tvReset?.setOnClickListener {
            clampAndSaveOffset(0, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_OFFSET_X, 0)
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_OFFSET_Y, 0)
            LogUtil.d(TAG, "click tvPosReset reset mini offset and anti-fake offset")
            updateDisplay()
            onConfigChanged?.invoke()
        }
    }

    private fun adjustMiniAntiFakeOffset(leftDelta: Int, upDelta: Int) {
        val currentX = MMKVUtils.getInt(DataUtils.MINI_ANTIFAKE_OFFSET_X, 0)
        val currentY = MMKVUtils.getInt(DataUtils.MINI_ANTIFAKE_OFFSET_Y, 0)
        val currentLeft = (-currentX).coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
        val currentUp = currentY.coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
        val nextLeft = (currentLeft + leftDelta).coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
        val nextUp = (currentUp + upDelta).coerceIn(MINI_OFFSET_MIN, MINI_OFFSET_MAX)
        MMKVUtils.put(DataUtils.MINI_ANTIFAKE_OFFSET_X, -nextLeft)
        MMKVUtils.put(DataUtils.MINI_ANTIFAKE_OFFSET_Y, nextUp)
        LogUtil.d(
            TAG,
            "adjustMiniAntiFakeOffset leftDelta=$leftDelta upDelta=$upDelta left=$nextLeft up=$nextUp"
        )
        onConfigChanged?.invoke()
    }

    /**
     * 生成随机 10 位大写字母+数字混合防伪码
     */
    private fun generateRandomAntiFakeCode(): String {
        val result = MiniAntiFakeCodeHelper.generate()
        LogUtil.d(TAG, "generateRandomAntiFakeCode result=$result")
        return result
    }

    private fun updateAntiFakeToggleIcon(view: ImageView?, enabled: Boolean) {
        view?.setImageResource(
            if (enabled) R.drawable.tab2_icon_select else R.drawable.tab2_icon_unselect
        )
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
