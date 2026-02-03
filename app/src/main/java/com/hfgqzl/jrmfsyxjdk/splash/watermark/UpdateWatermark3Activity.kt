package com.hfgqzl.jrmfsyxjdk.splash.watermark

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityWatermark3Binding
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.SimpleMarkRntry
import com.lxj.xpopup.XPopup

class UpdateWatermark3Activity : BaseActivity<ActivityWatermark3Binding>() {

    companion object {
        private const val TAG = "WatermarkActivity"
        const val EXTRA_WATERMARK_MODE = "extra_watermark_mode"
    }

    // 当前编辑的水印样式模式 id
    private var currentWatermarkMode: Int = 1

    // 动态水印预览视图
    private var dynamicWatermarkView: View? = null
    private var dynamicTimeView: TextView? = null
    private var dynamicDateView: TextView? = null
    private var dynamicLocationView: TextView? = null
    private var dynamicWeatherView: TextView? = null
    private var dynamicLatLngView: TextView? = null
    private var dynamicAltitudeView: TextView? = null
    private var dynamicRemarkView: TextView? = null
    private var dynamicRepairPersonView: TextView? = null
    private var dynamicRepairProjectView: TextView? = null
    private var dynamicPropertyUnitView: TextView? = null
    private var dynamicOtherContainer: View? = null
    private var dynamicLatLngContainer: View? = null
    private var dynamicAltitudeContainer: View? = null
    private var dynamicRemarkContainer: View? = null

    // 当前示例时间和物业字段文案
    private var previewTimeText: String = ""
    private var previewDateText: String = ""
    private var previewRepairPersonText: String = ""
    private var previewRepairProjectText: String = ""
    private var previewPropertyUnitText: String = ""

    // 物业字段是否在预览中展示
    private var isRepairPersonEnabled: Boolean = false
    private var isRepairProjectEnabled: Boolean = false
    private var isPropertyUnitEnabled: Boolean = false

    // 样式编辑相关状态
    private var currentScaleProgress: Int = 50
    private var currentTextColor: Int = 0
    private var isStyleTab: Boolean = false

    override fun outNavigationBars(): View? {
        return binding.root
    }

    /**
     * 初始化水印编辑页面视图
     */
    override fun initView() {
        LogUtil.d(TAG, "initView start")
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        LogUtil.d(TAG, "initView currentWatermarkMode=$currentWatermarkMode")
        initPreviewSample()
        inflatePreviewWatermark()
        initOptionSample()
        restoreSimpleMarkStyle()
        initStylePanel()
    }

    /**
     * 根据水印模式计算对应布局
     */
    private fun getLayoutResIdForWatermarkMode(mode: Int): Int {
        val templateIndex = when {
            mode in 1..8 -> mode
            mode in 9..14 -> mode - 8
            mode in 15..20 -> mode - 14
            mode in 21..26 -> mode - 20
            else -> 1
        }
        return when {
            mode in 21..26 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_3_1
                    2 -> R.layout.layout_watermark_3_2
                    3 -> R.layout.layout_watermark_3_3
                    4 -> R.layout.layout_watermark_3_4
                    5 -> R.layout.layout_watermark_3_5
                    6 -> R.layout.layout_watermark_3_6
                    else -> R.layout.layout_watermark_3_1
                }
            }
            else -> R.layout.layout_watermark_3_1
        }
    }

    /**
     * 加载当前样式对应的水印布局到预览区域
     */
    private fun inflatePreviewWatermark() {
        val layoutResId = getLayoutResIdForWatermarkMode(currentWatermarkMode)
        LogUtil.d(TAG, "inflatePreviewWatermark mode=$currentWatermarkMode layoutResId=$layoutResId")
        val container = binding.flDynamicWatermark
        container.removeAllViews()
        val view = layoutInflater.inflate(layoutResId, container, false)
        val layoutParams = android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER
        }
        container.addView(view, layoutParams)

        dynamicWatermarkView = view
        dynamicTimeView = view.findViewById(R.id.tvPreviewTime)
        dynamicDateView = view.findViewById(R.id.tvPreviewDate)
        dynamicLocationView = view.findViewById(R.id.tvPreviewLocation)
        dynamicWeatherView = view.findViewById(R.id.tvPreviewWeather)
        dynamicLatLngView = view.findViewById(R.id.tv_jw)
        dynamicAltitudeView = view.findViewById(R.id.tv_hb)
        dynamicRemarkView = view.findViewById(R.id.tvPreviewRemark)
        dynamicRepairPersonView = view.findViewById(R.id.tvPreviewContent)
        dynamicRepairProjectView = view.findViewById(R.id.tvPreviewExtra)
        dynamicPropertyUnitView = view.findViewById(R.id.tvFootTitle)
        dynamicOtherContainer = view.findViewById(R.id.ll_other)
        dynamicLatLngContainer = view.findViewById(R.id.ll_jwd)
        dynamicAltitudeContainer = view.findViewById(R.id.ll_hb)
        dynamicRemarkContainer = view.findViewById(R.id.ll_bz)

        dynamicTimeView?.text = previewTimeText
        dynamicDateView?.text = previewDateText

        LogUtil.d(
            TAG,
            "inflatePreviewWatermark bindViews hasOther=${dynamicOtherContainer != null} " +
                    "latLngView=${dynamicLatLngView != null} altitudeView=${dynamicAltitudeView != null} " +
                    "remarkView=${dynamicRemarkView != null} repairPersonView=${dynamicRepairPersonView != null} " +
                    "repairProjectView=${dynamicRepairProjectView != null} propertyUnitView=${dynamicPropertyUnitView != null}"
        )

        updatePreviewVisibility()
    }

    /**
     * 初始化示例时间和物业字段默认值
     */
    private fun initPreviewSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        val date = java.text.SimpleDateFormat("yyyy-MM-dd E", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        previewTimeText = time
        previewDateText = date
        previewRepairPersonText = ""
        previewRepairProjectText = ""
        previewPropertyUnitText = ""
        LogUtil.d(TAG, "initPreviewSample time=$time date=$date")
    }

    /**
     * 初始化选项区域示例数据
     */
    private fun initOptionSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val dateTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))

        binding.itemWeather.isEnabled = false
        binding.itemLocation.isEnabled = false

        binding.ivLatLngIcon.isChecked = false
        binding.ivAltitudeIcon.isChecked = false
        binding.ivRemarkIcon.isChecked = false

        isRepairPersonEnabled = false
        isRepairProjectEnabled = false
        isPropertyUnitEnabled = false
        binding.ivProjectContentIcon.isChecked = false
        binding.ivProjectAreaIcon.isChecked = false
        binding.ivLeaderIcon.isChecked = false
        binding.ivSupervisorIcon.isChecked = false
        binding.ivBuildUnitIcon.isChecked = false
        binding.ivMonitorUnitIcon.isChecked = false
        binding.ivDesignUnitIcon.isChecked = false

        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime
        LogUtil.d(TAG, "initOptionSample dateTime=$dateTime")

        restoreWatermarkConfig()
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    /**
     * 设置界面点击事件
     */
    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack finish Watermark3Activity")
            finish()
        }

        binding.tvTabContent.setOnClickListener {
            LogUtil.d(TAG, "click tvTabContent")
            switchToContentTab()
        }

        binding.tvTabStyle.setOnClickListener {
            LogUtil.d(TAG, "click tvTabStyle")
            switchToStyleTab()
        }

        binding.tvModifyRefresh.setOnClickListener {
            val currentTimeMillis = System.currentTimeMillis()
            val dateTime =
                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(currentTimeMillis))
            binding.tvModifyTimeValue.text = dateTime
            LogUtil.d(TAG, "click tvModifyRefresh newTime=$dateTime")
        }

        binding.itemWeather.setOnClickListener {
            LogUtil.d(TAG, "click itemWeather ignore, fixed enabled")
        }

        binding.itemLocation.setOnClickListener {
            LogUtil.d(TAG, "click itemLocation ignore, fixed enabled")
        }

        binding.ivLatLngIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivLatLngIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }

        binding.ivAltitudeIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivAltitudeIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }

        binding.ivRemarkIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivRemarkIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }

        binding.ivProjectAreaIcon.setOnCheckedChangeListener { _, isChecked ->
            isRepairPersonEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectAreaIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemProjectArea.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectArea")
            val current = binding.tvProjectAreaValue.text?.toString().orEmpty()
            showPropertyFieldInputDialog("维修人", current) { value ->
                previewRepairPersonText = value
                binding.tvProjectAreaValue.text = if (value.isBlank()) "点击添加" else value
                applyRepairPersonToPreview()
            }
        }

        binding.ivLeaderIcon.setOnCheckedChangeListener { _, isChecked ->
            isRepairProjectEnabled = isChecked
            LogUtil.d(TAG, "check ivLeaderIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemLeader.setOnClickListener {
            LogUtil.d(TAG, "click itemLeader")
            val current = binding.tvLeaderValue.text?.toString().orEmpty()
            showPropertyFieldInputDialog("维修项目", current) { value ->
                previewRepairProjectText = value
                binding.tvLeaderValue.text = if (value.isBlank()) "点击添加" else value
                applyRepairProjectToPreview()
            }
        }

        binding.ivBuildUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isPropertyUnitEnabled = isChecked
            LogUtil.d(TAG, "check ivBuildUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemBuildUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemBuildUnit")
            val current = binding.tvBuildUnitValue.text?.toString().orEmpty()
            showPropertyFieldInputDialog("物业单位", current) { value ->
                previewPropertyUnitText = value
                binding.tvBuildUnitValue.text = if (value.isBlank()) "点击添加" else value
                applyPropertyUnitToPreview()
            }
        }

        binding.seekWatermarkScale.setOnSeekBarChangeListener(object :
            SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                currentScaleProgress = progress
                applyScaleToPreview(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                LogUtil.d(TAG, "seekWatermarkScale stop progress=$currentScaleProgress")
                saveSimpleMarkStyle()
            }
        })

        binding.viewColorWhite.setOnClickListener {
            val color = ContextCompat.getColor(this, android.R.color.white)
            LogUtil.d(TAG, "click viewColorWhite")
            applyTextColorToPreview(color)
            saveSimpleMarkStyle()
        }

        binding.viewColorBlack.setOnClickListener {
            val color = ContextCompat.getColor(this, android.R.color.black)
            LogUtil.d(TAG, "click viewColorBlack")
            applyTextColorToPreview(color)
            saveSimpleMarkStyle()
        }

        binding.viewColorBlue.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_288DFF)
            LogUtil.d(TAG, "click viewColorBlue")
            applyTextColorToPreview(color)
            saveSimpleMarkStyle()
        }

        binding.viewColorYellow.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_FF8C2A)
            LogUtil.d(TAG, "click viewColorYellow")
            applyTextColorToPreview(color)
            saveSimpleMarkStyle()
        }

        binding.viewColorGreen.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.teal_700)
            LogUtil.d(TAG, "click viewColorGreen")
            applyTextColorToPreview(color)
            saveSimpleMarkStyle()
        }

        binding.viewColorRed.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.purple_500)
            LogUtil.d(TAG, "click viewColorRed")
            applyTextColorToPreview(color)
            saveSimpleMarkStyle()
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    /**
     * 同步预览布局显隐与文案
     */
    private fun updatePreviewVisibility() {
        val showLatLng = binding.ivLatLngIcon.isChecked
        val showAltitude = binding.ivAltitudeIcon.isChecked
        val showRemark = binding.ivRemarkIcon.isChecked
        val showRepairPerson = isRepairPersonEnabled
        val showRepairProject = isRepairProjectEnabled
        val showPropertyUnit = isPropertyUnitEnabled

        val locationText = binding.tvLocationValue.text?.toString().orEmpty()
        val latLngText = binding.tvLatLngValue.text?.toString().orEmpty()
        val altitudeText = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remarkText = binding.tvRemarkValue.text?.toString().orEmpty()

        dynamicLocationView?.text = locationText
        dynamicLatLngView?.text = latLngText
        dynamicAltitudeView?.text = altitudeText
        dynamicRemarkView?.text = remarkText

        dynamicTimeView?.visibility = View.VISIBLE
        dynamicDateView?.visibility = View.VISIBLE

        applyRepairPersonToPreview()
        applyRepairProjectToPreview()
        applyPropertyUnitToPreview()

        dynamicLocationView?.visibility = View.VISIBLE
        dynamicLatLngView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        dynamicLatLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        dynamicRepairPersonView?.visibility =
            if (showRepairPerson && dynamicRepairPersonView != null) View.VISIBLE else View.GONE
        dynamicRepairProjectView?.visibility =
            if (showRepairProject && dynamicRepairProjectView != null) View.VISIBLE else View.GONE
        dynamicPropertyUnitView?.visibility =
            if (showPropertyUnit && dynamicPropertyUnitView != null) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        dynamicOtherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "updatePreviewVisibility latlng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "repairPerson=$showRepairPerson repairProject=$showRepairProject propertyUnit=$showPropertyUnit anyExtraVisible=$anyExtraVisible"
        )

        saveWatermarkConfig()
    }

    // 初始化样式面板默认值
    private fun initStylePanel() {
        if (currentScaleProgress <= 0) {
            currentScaleProgress = 50
        }
        binding.seekWatermarkScale.progress = currentScaleProgress
        applyCurrentStyleToPreview()
    }

    // 将当前样式状态应用到预览
    private fun applyCurrentStyleToPreview() {
        applyScaleToPreview(currentScaleProgress)
        applyTextColorToPreview(currentTextColor)
    }

    // 根据进度条缩放水印整体
    private fun applyScaleToPreview(progress: Int) {
        val fraction = progress / 100f
        val minScale = 0.8f
        val maxScale = 1.3f
        val baseScale = minScale + (maxScale - minScale) * fraction
        var finalScale = baseScale
        val screenWidth = resources.displayMetrics.widthPixels

        dynamicWatermarkView?.apply {
            // 使用 post 确保能够获取到正确的宽高
            post {
                val currentWidth = width
                if (currentWidth > 0) {
                    // 限制缩放后的宽度不得超过屏幕宽度
                    if (currentWidth * baseScale > screenWidth) {
                        finalScale = screenWidth.toFloat() / currentWidth
                        LogUtil.d(TAG, "applyScaleToPreview baseScale=$baseScale limited to $finalScale because width=$currentWidth exceeds screenWidth=$screenWidth")
                    }
                }
                
                // 设置缩放中心点为中心
                pivotX = width / 2f
                pivotY = height / 2f
                scaleX = finalScale
                scaleY = finalScale
                
                LogUtil.d(TAG, "applyScaleToPreview progress=$progress finalScale=$finalScale width=$currentWidth height=$height pivotX=$pivotX pivotY=$pivotY")
            }
        }
    }

    // 应用文本颜色到预览中的所有文本
    private fun applyTextColorToPreview(color: Int) {
        if (color == 0) {
            return
        }
        currentTextColor = color
        dynamicTimeView?.setTextColor(color)
        dynamicDateView?.setTextColor(color)
        dynamicLocationView?.setTextColor(color)
        dynamicWeatherView?.setTextColor(color)
        dynamicLatLngView?.setTextColor(color)
        dynamicAltitudeView?.setTextColor(color)
        dynamicRemarkView?.setTextColor(color)
        dynamicRepairPersonView?.setTextColor(color)
        dynamicRepairProjectView?.setTextColor(color)
        dynamicPropertyUnitView?.setTextColor(color)
        setTextColorForAllTextViews(dynamicWatermarkView, color)
        LogUtil.d(TAG, "applyTextColorToPreview color=$color")
    }

    // 递归设置布局中所有 TextView 的颜色
    private fun setTextColorForAllTextViews(root: View?, color: Int) {
        if (root == null || color == 0) {
            return
        }
        if (root is TextView) {
            root.setTextColor(color)
            return
        }
        if (root is ViewGroup) {
            val childCount = root.childCount
            for (i in 0 until childCount) {
                setTextColorForAllTextViews(root.getChildAt(i), color)
            }
        }
    }

    // 切换到“编辑内容”标签
    private fun switchToContentTab() {
        if (!isStyleTab) {
            return
        }
        isStyleTab = false
        val selectedColor = ContextCompat.getColor(this, R.color.color_288DFF)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabContent.setTextColor(selectedColor)
        binding.tvTabStyle.setTextColor(normalColor)
        binding.optionsContainer.visibility = View.VISIBLE
        binding.styleOptionsContainer.visibility = View.GONE
        LogUtil.d(TAG, "switchToContentTab")
    }

    // 切换到“水印样式”标签
    private fun switchToStyleTab() {
        if (isStyleTab) {
            return
        }
        isStyleTab = true
        val selectedColor = ContextCompat.getColor(this, R.color.color_288DFF)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabContent.setTextColor(normalColor)
        binding.tvTabStyle.setTextColor(selectedColor)
        binding.optionsContainer.visibility = View.GONE
        binding.styleOptionsContainer.visibility = View.VISIBLE
        LogUtil.d(TAG, "switchToStyleTab")
    }

    // 生成当前模式对应的样式缓存 key
    private fun getSimpleMarkKey(): String {
        return "simple_mark_entry_$currentWatermarkMode"
    }

    // 恢复简单水印样式配置
    private fun restoreSimpleMarkStyle() {
        val json = MMKVUtils.getString(getSimpleMarkKey())
        if (json.isNullOrBlank()) {
            LogUtil.d(TAG, "restoreSimpleMarkStyle no data for mode=$currentWatermarkMode")
            return
        }
        try {
            val entry = GsonTools.fromJson(json, SimpleMarkRntry::class.java)
            if (entry == null) {
                LogUtil.d(TAG, "restoreSimpleMarkStyle parse null mode=$currentWatermarkMode")
                return
            }
            val savedScale = entry.weight
            val savedColor = entry.colorS
            try {
                if (!savedScale.isNullOrBlank()) {
                    currentScaleProgress = savedScale.toInt()
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "restoreSimpleMarkStyle parse weight exception=${e.message}")
            }
            try {
                if (!savedColor.isNullOrBlank()) {
                    currentTextColor = savedColor.toInt()
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "restoreSimpleMarkStyle parse colorS exception=${e.message}")
            }
            LogUtil.d(
                TAG,
                "restoreSimpleMarkStyle success mode=$currentWatermarkMode scale=$currentScaleProgress color=$currentTextColor"
            )
        } catch (e: Exception) {
            LogUtil.e(TAG, "restoreSimpleMarkStyle exception=${e.message}")
            e.printStackTrace()
        }
    }

    // 保存简单水印样式配置
    private fun saveSimpleMarkStyle() {
        val key = getSimpleMarkKey()
        val weight = currentScaleProgress.toString()
        val colorS = currentTextColor.toString()
        val existingJson = MMKVUtils.getString(key)
        if (existingJson.isNullOrBlank()) {
            val entry = SimpleMarkRntry(
                id = currentWatermarkMode,
                data = "",
                time = "",
                week = "",
                weather = "",
                address = "",
                lat = "",
                isLatShow = false,
                elevation = "",
                isShowElevation = false,
                remark = "",
                isShowRemark = false,
                weight = weight,
                colorS = colorS
            )
            val json = GsonTools.toJson(entry)
            MMKVUtils.put(key, json)
            LogUtil.d(TAG, "saveSimpleMarkStyle create mode=$currentWatermarkMode json=$json")
            return
        }
        try {
            val entry = GsonTools.fromJson(existingJson, SimpleMarkRntry::class.java)
            if (entry == null) {
                LogUtil.d(TAG, "saveSimpleMarkStyle existing parse null, recreate")
                val newEntry = SimpleMarkRntry(
                    id = currentWatermarkMode,
                    data = "",
                    time = "",
                    week = "",
                    weather = "",
                    address = "",
                    lat = "",
                    isLatShow = false,
                    elevation = "",
                    isShowElevation = false,
                    remark = "",
                    isShowRemark = false,
                    weight = weight,
                    colorS = colorS
                )
                val json = GsonTools.toJson(newEntry)
                MMKVUtils.put(key, json)
                LogUtil.d(TAG, "saveSimpleMarkStyle recreate mode=$currentWatermarkMode json=$json")
                return
            }
            entry.weight = weight
            entry.colorS = colorS
            val json = GsonTools.toJson(entry)
            MMKVUtils.put(key, json)
            LogUtil.d(TAG, "saveSimpleMarkStyle update mode=$currentWatermarkMode json=$json")
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveSimpleMarkStyle exception=${e.message}")
            e.printStackTrace()
        }
    }

    /**
     * 弹出输入框编辑物业字段
     */
    private fun showPropertyFieldInputDialog(
        title: String,
        current: String,
        onConfirm: (String) -> Unit
    ) {
        XPopup.Builder(this)
            .autoOpenSoftInput(true)
            .dismissOnBackPressed(true)
            .dismissOnTouchOutside(true)
            .asInputConfirm(title, current) { text ->
                val value = text.trim()
                LogUtil.d(TAG, "showPropertyFieldInputDialog title=$title value=$value")
                if (value.isEmpty()) {
                    return@asInputConfirm
                }
                onConfirm(value)
                updatePreviewVisibility()
            }
            .show()
    }

    private fun saveWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"
        MMKVUtils.put("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        MMKVUtils.put("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        MMKVUtils.put("${prefix}show_remark", binding.ivRemarkIcon.isChecked)
        MMKVUtils.put("${prefix}enable_repair_person", isRepairPersonEnabled)
        MMKVUtils.put("${prefix}enable_repair_project", isRepairProjectEnabled)
        MMKVUtils.put("${prefix}enable_property_unit", isPropertyUnitEnabled)
        MMKVUtils.put("${prefix}repair_person", previewRepairPersonText)
        MMKVUtils.put("${prefix}repair_project", previewRepairProjectText)
        MMKVUtils.put("${prefix}property_unit", previewPropertyUnitText)
        LogUtil.d(TAG, "saveWatermarkConfig mode=$currentWatermarkMode")
    }

    private fun restoreWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"

        val savedShowLatLng =
            MMKVUtils.getBoolean("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        val savedShowAltitude =
            MMKVUtils.getBoolean("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        val savedShowRemark =
            MMKVUtils.getBoolean("${prefix}show_remark", binding.ivRemarkIcon.isChecked)

        binding.ivLatLngIcon.isChecked = savedShowLatLng
        binding.ivAltitudeIcon.isChecked = savedShowAltitude
        binding.ivRemarkIcon.isChecked = savedShowRemark

        val savedRepairPersonEnabled =
            MMKVUtils.getBoolean("${prefix}enable_repair_person", isRepairPersonEnabled)
        val savedRepairProjectEnabled =
            MMKVUtils.getBoolean("${prefix}enable_repair_project", isRepairProjectEnabled)
        val savedPropertyUnitEnabled =
            MMKVUtils.getBoolean("${prefix}enable_property_unit", isPropertyUnitEnabled)

        isRepairPersonEnabled = savedRepairPersonEnabled
        isRepairProjectEnabled = savedRepairProjectEnabled
        isPropertyUnitEnabled = savedPropertyUnitEnabled
        binding.ivProjectAreaIcon.isChecked = savedRepairPersonEnabled
        binding.ivLeaderIcon.isChecked = savedRepairProjectEnabled
        binding.ivBuildUnitIcon.isChecked = savedPropertyUnitEnabled

        MMKVUtils.getString("${prefix}repair_person")?.let { value ->
            if (value.isNotBlank()) {
                previewRepairPersonText = value
                binding.tvProjectAreaValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}repair_project")?.let { value ->
            if (value.isNotBlank()) {
                previewRepairProjectText = value
                binding.tvLeaderValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}property_unit")?.let { value ->
            if (value.isNotBlank()) {
                previewPropertyUnitText = value
                binding.tvBuildUnitValue.text = value
            }
        }

        LogUtil.d(
            TAG,
            "restoreWatermarkConfig mode=$currentWatermarkMode showLatLng=$savedShowLatLng " +
                    "showAltitude=$savedShowAltitude showRemark=$savedShowRemark " +
                    "repairPersonEnabled=$savedRepairPersonEnabled repairProjectEnabled=$savedRepairProjectEnabled propertyUnitEnabled=$savedPropertyUnitEnabled"
        )

        applyRepairPersonToPreview()
        applyRepairProjectToPreview()
        applyPropertyUnitToPreview()
        updatePreviewVisibility()
    }

    /**
     * 应用维修人到预览布局
     */
    private fun applyRepairPersonToPreview() {
        if (dynamicRepairPersonView == null) {
            return
        }
        val value = previewRepairPersonText
        if (value.isNotBlank()) {
            dynamicRepairPersonView?.text = "维修人： $value"
        }
    }

    /**
     * 应用维修项目到预览布局
     */
    private fun applyRepairProjectToPreview() {
        if (dynamicRepairProjectView == null) {
            return
        }
        val value = previewRepairProjectText
        if (value.isNotBlank()) {
            dynamicRepairProjectView?.text = "维修项目： $value"
        }
    }

    /**
     * 应用物业单位到预览布局
     */
    private fun applyPropertyUnitToPreview() {
        if (dynamicPropertyUnitView == null) {
            return
        }
        val value = previewPropertyUnitText
        if (value.isNotBlank()) {
            dynamicPropertyUnitView?.text = "物业单位： $value"
        }
    }
}
