package com.hzyyg.syxjzddk.splash.watermark

import android.app.Activity
import android.content.Intent
import android.icu.util.Calendar
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.toast
import com.dream.baselib.ext.visible
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
import com.dream.senalib.advanced_popup.tools.quickShow
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityWatermark1Binding
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.entry.waterEntry.GCMarkEntry
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
import com.hzyyg.syxjzddk.pop.WarmTipPopup
import com.hzyyg.syxjzddk.pop.WatermarkTimePickerPopup
import com.hzyyg.syxjzddk.splash.setting.ElevationActivity
import com.hzyyg.syxjzddk.splash.setting.LatActivity
import com.hzyyg.syxjzddk.splash.setting.RemarkActivity
import com.hzyyg.syxjzddk.splash.setting.UpdateWeatherActivity
import com.hzyyg.syxjzddk.splash.location.ChooseLocationActivity
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.VipHelper
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.lxj.xpopup.XPopup
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class UpdateWatermark1Activity : BaseActivity<ActivityWatermark1Binding>() {

    companion object {
        private const val TAG = "WatermarkActivity"
        const val EXTRA_WATERMARK_MODE = "extra_watermark_mode"
    }

    // 当前编辑的水印样式模式 id
    private var currentWatermarkMode: Int = 1

    // 动态水印预览视图
    private var dynamicWatermarkView: View? = null
    private var dynamicTitleView: TextView? = null
    private var dynamicTimeView: TextView? = null
    private var dynamicDateView: TextView? = null
    private var dynamicLocationView: TextView? = null
    private var dynamicLocationRow: View? = null
    private var dynamicWeatherView: TextView? = null
    private var dynamicExtraView: TextView? = null
    private var dynamicWeatherRow: View? = null
    private var dynamicLatLngView: TextView? = null
    private var dynamicAltitudeView: TextView? = null
    private var dynamicRemarkView: TextView? = null
    private var dynamicProjectContentView: TextView? = null
    private var dynamicProjectAreaView: TextView? = null
    private var dynamicLeaderView: TextView? = null
    private var dynamicSupervisorView: TextView? = null
    private var dynamicBuildUnitView: TextView? = null
    private var dynamicMonitorUnitView: TextView? = null
    private var dynamicDesignUnitView: TextView? = null
    // 动态水印布局中“其他信息”容器
    private var dynamicOtherContainer: View? = null
    private var dynamicLatLngContainer: View? = null
    private var dynamicAltitudeContainer: View? = null
    private var dynamicRemarkContainer: View? = null

    // 当前示例时间和日期文案
    private var previewTimeText: String = ""
    private var previewDateText: String = ""
    private var previewTitleText: String = ""
    private var previewProjectContentText: String = ""
    private var previewProjectAreaText: String = ""
    private var previewLeaderText: String = ""
    private var previewSupervisorText: String = ""
    private var previewBuildUnitText: String = ""
    private var previewMonitorUnitText: String = ""
    private var previewDesignUnitText: String = ""
    // 标题/拍摄时间/天气/地点 的开关状态（需要支持关闭显示）
    private var isTitleEnabled: Boolean = true
    private var isShootTimeEnabled: Boolean = true
    private var isWeatherEnabled: Boolean = true
    private var isLocationEnabled: Boolean = true
    // 工程字段是否在预览中展示
    private var isProjectContentEnabled: Boolean = true
    private var isProjectAreaEnabled: Boolean = false
    private var isLeaderEnabled: Boolean = false
    private var isSupervisorEnabled: Boolean = false
    private var isBuildUnitEnabled: Boolean = false
    private var isMonitorUnitEnabled: Boolean = false
    private var isDesignUnitEnabled: Boolean = false
    
    private var lastAppliedLocationSignature: String? = null
    private var hasUnsavedChanges: Boolean = false
    private var latLngManuallyEdited: Boolean = false
    private var useCustomTime: Boolean = false

    private fun isLatLngManuallyEditedValue(value: String): Boolean {
        val raw = value.trim()
        if (raw.isBlank() || raw == "暂无" || raw == "暂无经纬度") {
            return false
        }
        // 用户在经纬度编辑页选择格式后，文本一般带有：中文前缀/英文方向/度数符号/逗号 等特征。
        // 默认自动填充为“纬度、经度”(中文顿号)，不会命中这些特征。
        val normalized = raw.replace(" ", "")
        return normalized.contains("北纬") ||
                normalized.contains("南纬") ||
                normalized.contains("东经") ||
                normalized.contains("西经") ||
                normalized.contains('\u00B0') ||
                normalized.contains('°') ||
                normalized.contains(',') ||
                normalized.contains('，') ||
                normalized.endsWith("N", ignoreCase = true) ||
                normalized.endsWith("S", ignoreCase = true) ||
                normalized.endsWith("E", ignoreCase = true) ||
                normalized.endsWith("W", ignoreCase = true)
    }

    // 样式编辑相关状态
    private var currentScaleProgress: Int = 50
    private var currentTextColor: Int = 0
    private var isStyleTab: Boolean = false

    private var altitudeManuallyEdited: Boolean = false
    private var elevationLookupJob: Job? = null
    
    private fun markDirty(reason: String) {
        hasUnsavedChanges = true
        LogUtil.d(TAG, "markDirty reason=$reason mode=$currentWatermarkMode")
        updateSaveButtonState()
    }
    
    private fun commitChanges(trigger: String) {
        LogUtil.d(TAG, "commitChanges trigger=$trigger mode=$currentWatermarkMode dirty=$hasUnsavedChanges")
        try {
            MMKVUtils.put("watermark_${currentWatermarkMode}_use_custom_time", useCustomTime)
        } catch (e: Exception) {
            LogUtil.e(TAG, "commitChanges save use_custom_time exception=${e.message}")
        }
        try {
            saveGCMarkEntry()
        } catch (e: Exception) {
            LogUtil.e(TAG, "commitChanges saveGCMarkEntry exception=${e.message}")
        }
        try {
            saveWatermarkConfig()
        } catch (e: Exception) {
            LogUtil.e(TAG, "commitChanges saveWatermarkConfig exception=${e.message}")
        }
        try {
            saveSimpleMarkStyle()
        } catch (e: Exception) {
            LogUtil.e(TAG, "commitChanges saveSimpleMarkStyle exception=${e.message}")
        }
        try {
            notifyWatermarkConfigChanged()
        } catch (e: Exception) {
            LogUtil.e(TAG, "commitChanges notifyWatermarkConfigChanged exception=${e.message}")
        }
        hasUnsavedChanges = false
        updateSaveButtonState()
    }

    private fun buildLocationSignature(info: LocationHelper.LocationInfo): String {
        val address = info.address?.trim().orEmpty()
        val city = info.city?.trim().orEmpty()
        val district = info.district?.trim().orEmpty()
        val provider = info.provider?.trim().orEmpty()
        return "${info.latitude}_${info.longitude}_${info.altitude}_${city}_${district}_${provider}_${address}"
    }

    private fun refreshLocationFromCache(trigger: String, shouldAutoEnable: Boolean = false) {
        val savedAddress = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (savedAddress == null) {
            LogUtil.d(TAG, "refreshLocationFromCache no LOCATION_ADDRESS trigger=$trigger")
            binding.tvLocationValue.text = "请开启定位"
            binding.tvLatLngValue.text = "暂无"
            binding.tvAltitudeValue.text = "0米"
            latLngManuallyEdited = false
            altitudeManuallyEdited = false
            if (shouldAutoEnable) {
                isLocationEnabled = true
            }
            binding.ivLocationIcon.setImageResource(R.drawable.tab2_icon_cantselect)
            updatePreviewVisibility()
            return
        }

        val signature = buildLocationSignature(savedAddress)
        val locationText = LocationHelper.formatLocationAddress(savedAddress).trim()
        val finalLocationText = if (locationText.isBlank()) {
            LogUtil.d(
                TAG,
                "refreshLocationFromCache empty locationText, fallback placeholder provider=${savedAddress.provider} lat=${savedAddress.latitude} lng=${savedAddress.longitude}"
            )
            "请开启定位"
        } else {
            locationText
        }
        val latLngText = LocationHelper.formatLatLngText(savedAddress.latitude, savedAddress.longitude)
        val altitudeText = AltitudeDisplayUtils.formatDisplay(savedAddress.altitude.toString())

        binding.tvLocationValue.text = finalLocationText
        if (!latLngManuallyEdited) {
            binding.tvLatLngValue.text = latLngText
        } else {
            LogUtil.d(
                TAG,
                "refreshLocationFromCache skip latlng due to manual edit keep=${binding.tvLatLngValue.text}"
            )
        }
        if (!altitudeManuallyEdited) {
            binding.tvAltitudeValue.text = altitudeText
        } else {
            LogUtil.d(
                TAG,
                "refreshLocationFromCache skip altitude due to manual edit keep=${binding.tvAltitudeValue.text}"
            )
        }

        if (shouldAutoEnable) {
            isLocationEnabled = true
        }
        binding.ivLocationIcon.setImageResource(R.drawable.tab2_icon_cantselect)

        val changed = signature != lastAppliedLocationSignature
        lastAppliedLocationSignature = signature

        LogUtil.d(
            TAG,
            "refreshLocationFromCache trigger=$trigger changed=$changed signature=$signature locationText=$finalLocationText latlng=$latLngText altitude=$altitudeText"
        )

        refreshLatLngAndAltitudeOnEnter()
        updatePreviewVisibility()

        if (changed) {
            if (shouldAutoEnable) {
                markDirty("location_changed")
            }
        }
    }

    private val locationEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            LogUtil.d(TAG, "locationEditLauncher resultCode=${result.resultCode}")
            refreshLocationFromCache("locationEditLauncher", shouldAutoEnable = true)
        }

    private fun launchChooseLocation() {
        val intent = Intent(this, ChooseLocationActivity::class.java)
        locationEditLauncher.launch(intent)
    }

    // 天气编辑结果回调
    private val weatherEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                LogUtil.d(TAG, "weatherEditLauncher canceled or resultCode=${result.resultCode}")
                return@registerForActivityResult
            }
            val data = result.data
            val value = data?.getStringExtra(UpdateWeatherActivity.EXTRA_RESULT_VALUE).orEmpty()
            LogUtil.d(TAG, "weatherEditLauncher value=$value")
            if (value.isNotBlank()) {
                binding.tvWeatherValue.text = value
                isWeatherEnabled = true
                binding.ivWeatherIcon.setImageResource(R.drawable.tab2_icon_cantselect)
                applyWeatherToPreview(value)
                updatePreviewVisibility()
                markDirty("weather_edit")
            }
        }

    // 经纬度编辑结果回调
    private val latEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                LogUtil.d(TAG, "latEditLauncher canceled or resultCode=${result.resultCode}")
                return@registerForActivityResult
            }
            val data = result.data
            val value = data?.getStringExtra(LatActivity.EXTRA_RESULT_VALUE).orEmpty()
            LogUtil.d(TAG, "latEditLauncher value=$value")
            if (value.isNotBlank()) {
                binding.tvLatLngValue.text = value
                binding.ivLatLngIcon.isChecked = true
                latLngManuallyEdited = true
                updatePreviewVisibility()
                markDirty("latlng_edit")
            }
        }

    private val elevationEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                LogUtil.d(TAG, "elevationEditLauncher canceled or resultCode=${result.resultCode}")
                return@registerForActivityResult
            }
            val data = result.data
            val value = data?.getStringExtra(ElevationActivity.EXTRA_RESULT_VALUE).orEmpty()
            LogUtil.d(TAG, "elevationEditLauncher value=$value")
            val displayText = if (value.isBlank()) {
                "0"
            } else {
                value
            }
            altitudeManuallyEdited = true
            elevationLookupJob?.cancel()
            elevationLookupJob = null
            binding.tvAltitudeValue.text = AltitudeDisplayUtils.formatDisplay(displayText)
            binding.ivAltitudeIcon.isChecked = true
            updatePreviewVisibility()
            markDirty("altitude_edit")
        }

    private val remarkEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                LogUtil.d(TAG, "remarkEditLauncher canceled or resultCode=${result.resultCode}")
                return@registerForActivityResult
            }
            val data = result.data
            val value = data?.getStringExtra(RemarkActivity.EXTRA_RESULT_VALUE).orEmpty()
            LogUtil.d(TAG, "remarkEditLauncher value=$value")
            val displayText = if (value.isBlank()) {
                "点击添加"
            } else {
                value
            }
            binding.tvRemarkValue.text = displayText
            binding.ivRemarkIcon.isChecked = value.isNotBlank()
            updatePreviewVisibility()
            markDirty("remark_edit")
        }


    // 会员充值结果回调，用于充值成功后继续执行当前操作（修改时间 / 编辑地点）
    private val vipPayLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            LogUtil.d(TAG, "vipPayLauncher resultCode=${result.resultCode} pendingAction=$pendingVipAction")
            if (result.resultCode != Activity.RESULT_OK) {
                pendingVipAction = VipAction.NONE
                return@registerForActivityResult
            }
            val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
            LogUtil.d(TAG, "vipPayLauncher isVip=$isVip pendingAction=$pendingVipAction")
            if (!isVip) {
                "未开通会员，无法使用高级编辑功能".toast()
                pendingVipAction = VipAction.NONE
                return@registerForActivityResult
            }
            when (pendingVipAction) {
                VipAction.MODIFY_TIME -> {
                    LogUtil.d(TAG, "vipPayLauncher resume MODIFY_TIME")
                    showTimeSelectPopup()
                }
                VipAction.EDIT_LOCATION -> {
                    LogUtil.d(TAG, "vipPayLauncher resume EDIT_LOCATION")
                    launchChooseLocation()
                }
                else -> {
                    LogUtil.d(TAG, "vipPayLauncher no pending action")
                }
            }
            pendingVipAction = VipAction.NONE
        }

    // 当前等待在会员支付完成后要继续执行的操作类型
    private var pendingVipAction: VipAction = VipAction.NONE

    // 针对需要会员权限的操作定义枚举，便于在支付成功后恢复
    private enum class VipAction {
        NONE,
        MODIFY_TIME,
        EDIT_LOCATION
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    /**
     * 初始化水印编辑页面视图
     */
    override fun initView() {
        AdManager.showHalfScreenAd("ad_watermark_edit_half",this)

        LogUtil.d(TAG, "initView")
        setupSaveButton()
        // 读取从水印列表弹窗传递过来的当前水印样式
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        useCustomTime = MMKVUtils.getBoolean("watermark_${currentWatermarkMode}_use_custom_time", false)
        LogUtil.d(TAG, "initView: currentWatermarkMode=$currentWatermarkMode") // 添加关键 Log
        initPreviewSample()
        inflateDynamicWatermark()
        initOptionSample()
        WatermarkEditorUiHelper.decorateCoreRows(
            this,
            binding.itemShootTime,
            binding.tvModifyTimeValue,
            binding.tvWeatherValue,
            binding.tvLocationValue,
            binding.ivShootTimeIcon,
            binding.ivWeatherIcon,
            binding.ivLocationIcon
        )
        restoreSimpleMarkStyle()
        initStylePanel()
    }

    // 初始化示例时间和日期文案
    private fun initPreviewSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        val date = WatermarkDateTimeUtils.formatDateWithWeekForMode(
            currentWatermarkMode,
            java.util.Date(currentTimeMillis)
        )
        previewTimeText = time
        previewDateText = date
        
        // 根据水印模式初始化默认标题
        previewTitleText = when (currentWatermarkMode) {
            17->"班组电工统计"
            18 -> "施工前"
            19 -> "施工中"
            20 -> "施工后"
            else -> "工程记录"
        }
        
        previewProjectContentText = "请输入内容"
        previewProjectAreaText = ""
        previewLeaderText = ""
        previewSupervisorText = ""
        previewBuildUnitText = ""
        previewMonitorUnitText = ""
        previewDesignUnitText = ""
        LogUtil.d(TAG, "initPreviewSample: mode=$currentWatermarkMode time=$time date=$date title=$previewTitleText") // 添加 Log
    }

    // 根据水印模式计算对应布局
    private fun getLayoutResIdForWatermarkMode(mode: Int): Int {
        // 计算模板索引，工程模式 ID 15-20 映射到 1-6
        val templateIndex = when {
            mode in 15..20 -> mode - 14
            else -> 1
        }
        LogUtil.d(TAG, "getLayoutResIdForWatermarkMode: mode=$mode templateIndex=$templateIndex")
        
        // 工程记录编辑页专用，仅处理模式 15-20
        return when (templateIndex) {
            1 -> R.layout.layout_watermark_2_1
            2 -> R.layout.layout_watermark_2_2
            3 -> R.layout.layout_watermark_2_3
            4 -> R.layout.layout_watermark_2_4
            5 -> R.layout.layout_watermark_2_5
            6 -> R.layout.layout_watermark_2_6
            else -> R.layout.layout_watermark_2_1
        }
    }

    // 加载当前样式对应的水印布局，并与示例数据联动
    private fun inflateDynamicWatermark() {
        val layoutResId = getLayoutResIdForWatermarkMode(currentWatermarkMode)
        LogUtil.d(TAG, "inflateDynamicWatermark: mode=$currentWatermarkMode layoutResId=$layoutResId") // 添加 Log
        val container = binding.flDynamicWatermark
        container.removeAllViews()
        val view = layoutInflater.inflate(layoutResId, container, false)
        // 修复：工程水印（id=15..20）编辑页预览宽度抖动
        // 这里不能强行用 WRAP_CONTENT 覆盖 XML 的固定宽度，否则在 HorizontalScrollView 中会被长内容撑宽。
        val layoutParams =
            (view.layoutParams as? android.widget.FrameLayout.LayoutParams)
                ?: android.widget.FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
        if (currentWatermarkMode in 15..20 &&
            (layoutParams.width <= 0 || layoutParams.width == ViewGroup.LayoutParams.WRAP_CONTENT)
        ) {
            layoutParams.width = resources.getDimensionPixelSize(R.dimen.dp_200)
        }
        layoutParams.gravity = Gravity.CENTER
        container.addView(view, layoutParams)

        dynamicWatermarkView = view
        dynamicTitleView = view.findViewById(R.id.tvHeaderTitle)
        dynamicTimeView = view.findViewById(R.id.tvPreviewTime)
        dynamicDateView = view.findViewById(R.id.tvPreviewDate)
        dynamicLocationView = view.findViewById(R.id.tvPreviewLocation)
        dynamicLocationRow = (dynamicLocationView?.parent as? ViewGroup)?.takeIf { parent ->
            parent.childCount in 2..4 &&
                    (0 until parent.childCount).any { index ->
                        parent.getChildAt(index) === dynamicLocationView
                    } &&
                    (0 until parent.childCount).any { index ->
                        val child = parent.getChildAt(index)
                        child is TextView &&
                                child !== dynamicLocationView &&
                                child.text?.toString()?.contains("地点") == true
                    }
        }
        dynamicWeatherView = view.findViewById(R.id.tvPreviewWeather)
        // 预览布局中的经纬度与海拔文本
        dynamicLatLngView = view.findViewById(R.id.tv_jw)
        dynamicAltitudeView = view.findViewById(R.id.tv_hb)
        dynamicRemarkView = view.findViewById(R.id.tvPreviewRemark) ?: view.findViewById(R.id.tv_bz)
        dynamicOtherContainer = view.findViewById(R.id.ll_other)
        dynamicLatLngContainer = view.findViewById(R.id.ll_jwd)
        dynamicAltitudeContainer = view.findViewById(R.id.ll_hb)
        dynamicRemarkContainer = view.findViewById(R.id.ll_bz)
        dynamicProjectContentView = view.findViewById(R.id.tvPreviewContent)

        // 预览布局中的“额外信息”文本，一部分模板用作天气，一部分模板用作施工区域
        val previewExtraView = view.findViewById<TextView?>(R.id.tvPreviewExtra)
        dynamicExtraView = previewExtraView
        val previewAreaWqView = view.findViewById<TextView?>(R.id.tvPreviewWq)
        // 施工区域优先使用专门的 tvPreviewWq，其次复用默认文案以“施工区域”开头的 tvPreviewExtra
        dynamicProjectAreaView = when {
            previewAreaWqView != null -> {
                LogUtil.d(TAG, "inflateDynamicWatermark use tvPreviewWq as projectAreaView")
                previewAreaWqView
            }
            previewExtraView != null && previewExtraView.text?.startsWith("施工区域") == true -> {
                LogUtil.d(TAG, "inflateDynamicWatermark reuse tvPreviewExtra as projectAreaView")
                previewExtraView
            }
            else -> {
                LogUtil.d(TAG, "inflateDynamicWatermark no projectAreaView in current template")
                null
            }
        }

        val weatherCarrier = when {
            dynamicWeatherView != null -> dynamicWeatherView
            previewExtraView != null && previewExtraView != dynamicProjectAreaView -> previewExtraView
            else -> null
        }
        dynamicWeatherRow = weatherCarrier?.parent as? View
        dynamicLeaderView = view.findViewById(R.id.tvPreviewLeader)
        dynamicSupervisorView = view.findViewById(R.id.tvPreviewSupervisor)
        dynamicBuildUnitView = view.findViewById(R.id.tvPreviewBuildUnit)
        dynamicMonitorUnitView = view.findViewById(R.id.tvPreviewMonitorUnit)
        dynamicDesignUnitView = view.findViewById(R.id.tvPreviewDesignUnit)
        configurePreviewTextViews()

        val weatherValue = binding.tvWeatherValue.text?.toString().orEmpty()
        applyWeatherToPreview(weatherValue)

        // 将时间和日期文案写入当前水印布局
        dynamicTitleView?.text = previewTitleText
        dynamicTimeView?.text = previewTimeText
        dynamicDateView?.text = previewDateText

        LogUtil.d(
            TAG,
            "inflateDynamicWatermark bindViews hasOther=${dynamicOtherContainer != null} " +
                    "latLngView=${dynamicLatLngView != null} altitudeView=${dynamicAltitudeView != null} " +
                    "remarkView=${dynamicRemarkView != null} weatherView=${dynamicWeatherView != null} extraView=${dynamicExtraView != null} weatherRow=${dynamicWeatherRow != null}"
        )

        updatePreviewVisibility()
    }

    /**
     * 初始化选项区域示例数据
     */
    private fun configurePreviewTextViews() {
        // 预览文本交给 TextView 根据真实像素宽度自动换行 + 省略，
        // 避免“按字符数插入换行”与 TextView 自动换行叠加，导致第二行只剩 1~2 个字就被 …。
        configurePreviewTextView(dynamicTitleView, maxLines = 1)
        configurePreviewTextView(dynamicTimeView, maxLines = 1)
        configurePreviewTextView(dynamicDateView, maxLines = 1)
        configurePreviewTextView(dynamicWeatherView, maxLines = 2)
        configurePreviewTextView(dynamicExtraView, maxLines = 2)
        configurePreviewTextView(dynamicLocationView, maxLines = 2)
        configurePreviewTextView(dynamicLatLngView, maxLines = 2)
        configurePreviewTextView(dynamicAltitudeView, maxLines = 2)
        configurePreviewTextView(dynamicRemarkView, maxLines = 2)
        configurePreviewTextView(dynamicProjectContentView, maxLines = 2)
        configurePreviewTextView(dynamicProjectAreaView, maxLines = 2)
        configurePreviewTextView(dynamicLeaderView, maxLines = 2)
        configurePreviewTextView(dynamicSupervisorView, maxLines = 2)
        configurePreviewTextView(dynamicBuildUnitView, maxLines = 2)
        configurePreviewTextView(dynamicMonitorUnitView, maxLines = 2)
        configurePreviewTextView(dynamicDesignUnitView, maxLines = 2)
    }

    private fun configurePreviewTextView(view: TextView?, maxLines: Int) {
        if (view == null) return
        view.setHorizontallyScrolling(false)
        view.maxLines = maxLines.coerceAtLeast(1)
        view.ellipsize = TextUtils.TruncateAt.END
    }

    private fun initOptionSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(
            currentWatermarkMode,
            java.util.Date(currentTimeMillis)
        )

        // 天气、地点允许点击进入编辑
        binding.itemWeather.isEnabled = true
        binding.itemLocation.isEnabled = true

        // 默认显示字段根据水印 id 设定
        when (currentWatermarkMode) {
            15, 16 -> {
                isTitleEnabled = true
                isShootTimeEnabled = true
                isWeatherEnabled = true
                isLocationEnabled = true

                isProjectContentEnabled = true
                isProjectAreaEnabled = false
                isLeaderEnabled = false
            }

            17, 18, 19 -> {
                isTitleEnabled = true
                isShootTimeEnabled = true
                isWeatherEnabled = true
                isLocationEnabled = false

                isProjectContentEnabled = true
                isProjectAreaEnabled = true
                isLeaderEnabled = false
            }

            20 -> {
                isTitleEnabled = true
                isShootTimeEnabled = false
                isWeatherEnabled = false
                isLocationEnabled = false

                isProjectContentEnabled = true
                isProjectAreaEnabled = true
                isLeaderEnabled = true
            }

            else -> {
                isTitleEnabled = true
                isShootTimeEnabled = true
                isWeatherEnabled = true
                isLocationEnabled = true

                isProjectContentEnabled = true
                isProjectAreaEnabled = false
                isLeaderEnabled = false
            }
        }

        isSupervisorEnabled = false
        isBuildUnitEnabled = false
        isMonitorUnitEnabled = false
        isDesignUnitEnabled = false

        // 标题/拍摄时间/天气/地点 的开关
        binding.ivTitleIcon.isEnabled = true
        binding.ivTitleIcon.isChecked = isTitleEnabled
        binding.ivShootTimeIcon.setImageResource(R.drawable.tab2_icon_cantselect)
        binding.ivWeatherIcon.setImageResource(R.drawable.tab2_icon_cantselect)
        binding.ivLocationIcon.setImageResource(R.drawable.tab2_icon_cantselect)

        // 经纬度、海拔、备注默认关闭
        binding.ivLatLngIcon.isChecked = false
        binding.ivAltitudeIcon.isChecked = false
        binding.ivRemarkIcon.isChecked = false

        // 工程字段默认显示/隐藏
        binding.ivProjectContentIcon.isChecked = isProjectContentEnabled
        binding.ivProjectAreaIcon.isChecked = isProjectAreaEnabled
        binding.ivLeaderIcon.isChecked = isLeaderEnabled
        binding.ivSupervisorIcon.isChecked = isSupervisorEnabled
        binding.ivBuildUnitIcon.isChecked = isBuildUnitEnabled
        binding.ivMonitorUnitIcon.isChecked = isMonitorUnitEnabled
        binding.ivDesignUnitIcon.isChecked = isDesignUnitEnabled

        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime
        binding.tvTitleValue.text = previewTitleText
        
        val savedAddress = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (savedAddress != null) {
            lastAppliedLocationSignature =
                buildLocationSignature(savedAddress)
            LogUtil.d(TAG, "initOptionSample set lastAppliedLocationSignature=$lastAppliedLocationSignature")
        }
        LogUtil.d(
            TAG,
            "initOptionSample mode=$currentWatermarkMode dateTime=$dateTime " +
                    "title=$isTitleEnabled shootTime=$isShootTimeEnabled weather=$isWeatherEnabled location=$isLocationEnabled " +
                    "projectContent=$isProjectContentEnabled projectArea=$isProjectAreaEnabled leader=$isLeaderEnabled"
        )

        restoreWatermarkConfig()
    }

    override fun onResume() {
        super.onResume()
        refreshLocationFromCache("onResume", shouldAutoEnable = false)
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
        refreshLatLngAndAltitudeOnEnter()
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    private fun refreshLatLngAndAltitudeOnEnter() {
        val locationInfo = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (locationInfo == null) {
            LogUtil.d(TAG, "refreshLatLngAndAltitudeOnEnter no LOCATION_ADDRESS")
            return
        }

        val latLngText = LocationHelper.formatLatLngText(locationInfo.latitude, locationInfo.longitude)
        if (!latLngManuallyEdited) {
            binding.tvLatLngValue.text = latLngText
        } else {
            LogUtil.d(
                TAG,
                "refreshLatLngAndAltitudeOnEnter skip latlng due to manual edit keep=${binding.tvLatLngValue.text}"
            )
        }
        LogUtil.d(
            TAG,
            "refreshLatLngAndAltitudeOnEnter set latlng=$latLngText city=${locationInfo.city} district=${locationInfo.district} provider=${locationInfo.provider}"
        )
        updatePreviewVisibility()

        if (altitudeManuallyEdited) {
            LogUtil.d(
                TAG,
                "refreshLatLngAndAltitudeOnEnter skip elevation lookup due to manual edit keep=${binding.tvAltitudeValue.text}"
            )
            return
        }

        elevationLookupJob?.cancel()
        elevationLookupJob = lifecycleScope.launch {
            val elevation = withContext(Dispatchers.IO) {
                LocationHelper.lookupElevationFromLocalJson(this@UpdateWatermark1Activity, locationInfo)
            }
            if (elevation == null) {
                LogUtil.d(
                    TAG,
                    "refreshLatLngAndAltitudeOnEnter elevation not found, keep=${binding.tvAltitudeValue.text}"
                )
                return@launch
            }

            if (altitudeManuallyEdited) {
                LogUtil.d(
                    TAG,
                    "refreshLatLngAndAltitudeOnEnter skip apply elevation due to manual edit keep=${binding.tvAltitudeValue.text}"
                )
                return@launch
            }

            val elevationText = AltitudeDisplayUtils.formatDisplay(elevation.toString())
            binding.tvAltitudeValue.text = elevationText

            val newInfo = locationInfo.copy(altitude = elevation)
            SpUtil.putObject(SpContent.LOCATION_ADDRESS, newInfo)

            LogUtil.d(
                TAG,
                "refreshLatLngAndAltitudeOnEnter set altitude=$elevationText (cache updated) mode=$currentWatermarkMode"
            )
            updatePreviewVisibility()
        }
    }

    /**
     * 设置界面点击事件
     */
    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack dirty=$hasUnsavedChanges")
            attemptExit()
        }

        binding.tvsave.setOnClickListener {
            if (!hasUnsavedChanges) {
                LogUtil.d(TAG, "click tvsave ignored dirty=false")
                return@setOnClickListener
            }
            commitChanges("manual_save")
            "已保存".toast()
        }

        // 点击“修改时间”条目弹出时间选择弹窗，仅修改“修改时间”
        binding.itemModifyTime.setOnClickListener {
            LogUtil.d(TAG, "click itemModifyTime showTimeSelectPopup")
            if (AdManager.isReviewMode()) {
                showTimeSelectPopup()
            } else {
                val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                LogUtil.d(TAG, "click itemModifyTime reviewMode=false isVip=$isVip")
                if (isVip) {
                    showTimeSelectPopup()
                } else {
                    pendingVipAction = VipAction.MODIFY_TIME
                    LogUtil.d(TAG, "click itemModifyTime not vip, launch VipShowActivity for result")
                    val intent = Intent(this, VipShowActivity::class.java).apply {
                        putExtra("vip_from", 0)
                    }
                    vipPayLauncher.launch(intent)
                }
            }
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
            val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                .format(java.util.Date(currentTimeMillis))
            val now = java.util.Date(currentTimeMillis)
            val date = WatermarkDateTimeUtils.formatDateWithWeekForMode(currentWatermarkMode, now)
            val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(currentWatermarkMode, now)

            previewTimeText = time
            previewDateText = date
            binding.tvShootTimeValue.text = dateTime
            binding.tvModifyTimeValue.text = dateTime

            isShootTimeEnabled = true
            binding.ivShootTimeIcon.setImageResource(R.drawable.tab2_icon_select)
            dynamicTimeView?.text = previewTimeText
            dynamicDateView?.text = previewDateText

            LogUtil.d(TAG, "click tvModifyRefresh time=$time date=$date dateTime=$dateTime")
            updatePreviewVisibility()
            useCustomTime = false
            markDirty("time_refresh_now")
        }

        binding.itemWeather.setOnClickListener {
            LogUtil.d(TAG, "click itemWeather to UpdateWeatherActivity")
            val intent = Intent(this, UpdateWeatherActivity::class.java)
            intent.putExtra(
                UpdateWeatherActivity.EXTRA_INITIAL_VALUE,
                binding.tvWeatherValue.text?.toString().orEmpty()
            )
            weatherEditLauncher.launch(intent)
        }

        binding.itemLocation.setOnClickListener {
            LogUtil.d(TAG, "click itemLocation to ChooseLocationActivity")
            if (AdManager.isReviewMode()) {
                launchChooseLocation()
            } else {
                val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                LogUtil.d(TAG, "click itemLocation reviewMode=false isVip=$isVip")
                if (isVip) {
                    launchChooseLocation()
                } else {
                    pendingVipAction = VipAction.EDIT_LOCATION
                    LogUtil.d(TAG, "click itemLocation not vip, launch VipShowActivity for result")
                    val intent = Intent(this, VipShowActivity::class.java).apply {
                        putExtra("vip_from", 0)
                    }
                    vipPayLauncher.launch(intent)
                }
            }
        }

        binding.itemTitle.setOnClickListener {
            LogUtil.d(TAG, "click itemTitle")
            val current = binding.tvTitleValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("标题", current) { value ->
                previewTitleText = value
                binding.tvTitleValue.text = value
                isTitleEnabled = true
                binding.ivTitleIcon.isChecked = true
                LogUtil.d(TAG, "update title value=$value enableTitle=$isTitleEnabled")
                updatePreviewVisibility()
                markDirty("title_edit")
            }
        }

        binding.ivTitleIcon.setOnCheckedChangeListener { _, isChecked ->
            isTitleEnabled = isChecked
            LogUtil.d(TAG, "check ivTitleIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_title")
        }

        binding.ivShootTimeIcon.setOnClickListener {
            isShootTimeEnabled = true
            binding.ivShootTimeIcon.setImageResource(R.drawable.tab2_icon_cantselect)
            LogUtil.d(TAG, "click ivShootTimeIcon ignored because shoot time is locked")
        }

        binding.ivWeatherIcon.setOnClickListener {
            isWeatherEnabled = true
            binding.ivWeatherIcon.setImageResource(R.drawable.tab2_icon_cantselect)
            LogUtil.d(TAG, "click ivWeatherIcon ignored because weather is locked")
        }

        binding.ivLocationIcon.setOnClickListener {
            isLocationEnabled = true
            binding.ivLocationIcon.setImageResource(R.drawable.tab2_icon_cantselect)
            LogUtil.d(TAG, "click ivLocationIcon ignored because location is locked")
        }

        // 经纬度、海拔、备注行点击跳转编辑页
        binding.itemLatLng.setOnClickListener {
            LogUtil.d(TAG, "click itemLatLng to LatActivity")
            val intent = Intent(this, LatActivity::class.java)
            intent.putExtra(
                LatActivity.EXTRA_INITIAL_VALUE,
                binding.tvLatLngValue.text?.toString().orEmpty()
            )
            latEditLauncher.launch(intent)
        }

        binding.itemAltitude.setOnClickListener {
            LogUtil.d(TAG, "click itemAltitude to ElevationActivity")
            val intent = Intent(this, ElevationActivity::class.java)
            intent.putExtra(
                ElevationActivity.EXTRA_INITIAL_VALUE,
                binding.tvAltitudeValue.text?.toString().orEmpty()
            )
            elevationEditLauncher.launch(intent)
        }

        binding.itemRemark.setOnClickListener {
            LogUtil.d(TAG, "click itemRemark to RemarkActivity")
            val intent = Intent(this, RemarkActivity::class.java)
            intent.putExtra(
                RemarkActivity.EXTRA_INITIAL_VALUE,
                binding.tvRemarkValue.text?.toString().orEmpty()
            )
            remarkEditLauncher.launch(intent)
        }


        // 仅点击 CheckBox 本身触发切换
        binding.ivLatLngIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivLatLngIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_latlng")
        }

        binding.ivAltitudeIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivAltitudeIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_altitude")
        }

        binding.ivRemarkIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivRemarkIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_remark")
        }

        // 工程字段仅点击文案区域弹出输入框，勾选框单独控制显隐
        binding.ivProjectContentIcon.setOnCheckedChangeListener { _, isChecked ->
            isProjectContentEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectContentIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_project_content")
        }
        binding.itemProjectContent.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectContent")
            val current = binding.tvProjectContentValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("施工内容", current) { value ->
                previewProjectContentText = value
                binding.tvProjectContentValue.text = if (value.isBlank()) "请输入内容" else value
                isProjectContentEnabled = true
                binding.ivProjectContentIcon.isChecked = true
                applyProjectContentToPreview()
                markDirty("project_content_edit")
            }
        }

        binding.ivProjectAreaIcon.setOnCheckedChangeListener { _, isChecked ->
            isProjectAreaEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectAreaIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_project_area")
        }
        binding.itemProjectArea.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectArea")
            val current = binding.tvProjectAreaValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("施工区域", current) { value ->
                previewProjectAreaText = value
                binding.tvProjectAreaValue.text = if (value.isBlank()) "点击添加" else value
                isProjectAreaEnabled = true
                binding.ivProjectAreaIcon.isChecked = true
                applyProjectAreaToPreview()
                markDirty("project_area_edit")
            }
        }

        binding.ivLeaderIcon.setOnCheckedChangeListener { _, isChecked ->
            isLeaderEnabled = isChecked
            LogUtil.d(TAG, "check ivLeaderIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_leader")
        }
        binding.itemLeader.setOnClickListener {
            LogUtil.d(TAG, "click itemLeader")
            val current = binding.tvLeaderValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("施工负责人", current) { value ->
                previewLeaderText = value
                binding.tvLeaderValue.text = if (value.isBlank()) "点击添加" else value
                isLeaderEnabled = true
                binding.ivLeaderIcon.isChecked = true
                applyLeaderToPreview()
                markDirty("leader_edit")
            }
        }

        binding.ivSupervisorIcon.setOnCheckedChangeListener { _, isChecked ->
            isSupervisorEnabled = isChecked
            LogUtil.d(TAG, "check ivSupervisorIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_supervisor")
        }
        binding.itemSupervisor.setOnClickListener {
            LogUtil.d(TAG, "click itemSupervisor")
            val current = binding.tvSupervisorValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("监理负责人", current) { value ->
                previewSupervisorText = value
                binding.tvSupervisorValue.text = if (value.isBlank()) "点击添加" else value
                isSupervisorEnabled = true
                binding.ivSupervisorIcon.isChecked = true
                applySupervisorToPreview()
                markDirty("supervisor_edit")
            }
        }

        binding.ivBuildUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isBuildUnitEnabled = isChecked
            LogUtil.d(TAG, "check ivBuildUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_build_unit")
        }
        binding.itemBuildUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemBuildUnit")
            val current = binding.tvBuildUnitValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("建设单位", current) { value ->
                previewBuildUnitText = value
                binding.tvBuildUnitValue.text = if (value.isBlank()) "点击添加" else value
                isBuildUnitEnabled = true
                binding.ivBuildUnitIcon.isChecked = true
                applyBuildUnitToPreview()
                markDirty("build_unit_edit")
            }
        }

        binding.ivMonitorUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isMonitorUnitEnabled = isChecked
            LogUtil.d(TAG, "check ivMonitorUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_monitor_unit")
        }
        binding.itemMonitorUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemMonitorUnit")
            val current = binding.tvMonitorUnitValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("监理单位", current) { value ->
                previewMonitorUnitText = value
                binding.tvMonitorUnitValue.text = if (value.isBlank()) "点击添加" else value
                isMonitorUnitEnabled = true
                binding.ivMonitorUnitIcon.isChecked = true
                applyMonitorUnitToPreview()
                markDirty("monitor_unit_edit")
            }
        }

        binding.ivDesignUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isDesignUnitEnabled = isChecked
            LogUtil.d(TAG, "check ivDesignUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
            markDirty("toggle_design_unit")
        }
        binding.itemDesignUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemDesignUnit")
            val current = binding.tvDesignUnitValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("设计单位", current) { value ->
                previewDesignUnitText = value
                binding.tvDesignUnitValue.text = if (value.isBlank()) "点击添加" else value
                isDesignUnitEnabled = true
                binding.ivDesignUnitIcon.isChecked = true
                applyDesignUnitToPreview()
                markDirty("design_unit_edit")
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
                LogUtil.d(TAG, "seekWatermarkScale stop progress=$currentScaleProgress 仅更新预览不保存")
                markDirty("style_scale")
            }
        })

        binding.viewColorWhite.setOnClickListener {
            val color = ContextCompat.getColor(this, android.R.color.white)
            LogUtil.d(TAG, "click viewColorWhite 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
            markDirty("style_color")
        }

        binding.viewColorBlack.setOnClickListener {
            val color = ContextCompat.getColor(this, android.R.color.black)
            LogUtil.d(TAG, "click viewColorBlack 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
            markDirty("style_color")
        }

        binding.viewColorBlue.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_FFC13B)
            LogUtil.d(TAG, "click viewColorBlue 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
            markDirty("style_color")
        }

        binding.viewColorYellow.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_FF8C2A)
            LogUtil.d(TAG, "click viewColorYellow 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
            markDirty("style_color")
        }

        binding.viewColorGreen.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_1CCC54)
            LogUtil.d(TAG, "click viewColorGreen 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
            markDirty("style_color")
        }

        binding.viewColorRed.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_EA2D2D)
            LogUtil.d(TAG, "click viewColorRed 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
            markDirty("style_color")
        }
    }

    private fun updatePreviewVisibility() {
        // 读取各个可配置项当前的选中状态
        val showShootTime = true
        val showTitle = isTitleEnabled
        val showWeather = true
        val showLocation = true
        val showLatLng = binding.ivLatLngIcon.isChecked
        val showAltitude = binding.ivAltitudeIcon.isChecked
        val showRemark = binding.ivRemarkIcon.isChecked
        val showProjectContent = isProjectContentEnabled
        val showProjectArea = isProjectAreaEnabled
        val showLeader = isLeaderEnabled
        val showSupervisor = isSupervisorEnabled
        val showBuildUnit = isBuildUnitEnabled
        val showMonitorUnit = isMonitorUnitEnabled
        val showDesignUnit = isDesignUnitEnabled

        val locationText = binding.tvLocationValue.text?.toString().orEmpty()
        val weatherText = binding.tvWeatherValue.text?.toString().orEmpty()
        val latLngText = binding.tvLatLngValue.text?.toString().orEmpty()
        val altitudeText = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remarkText = binding.tvRemarkValue.text?.toString().orEmpty()

        val extraAsWeather = dynamicExtraView != null && dynamicExtraView != dynamicProjectAreaView
        val weatherCarrier = dynamicWeatherView ?: (if (extraAsWeather) dynamicExtraView else null)
        val weatherRow = dynamicWeatherRow ?: (weatherCarrier?.parent as? View)

        if (showWeather) {
            applyWeatherToPreview(weatherText)
            if (weatherRow != null) {
                weatherRow.visibility = View.VISIBLE
            } else {
                weatherCarrier?.visibility = View.VISIBLE
            }
        } else {
            if (weatherRow != null) {
                weatherRow.visibility = View.GONE
            } else {
                dynamicWeatherView?.visibility = View.GONE
                if (extraAsWeather) {
                    dynamicExtraView?.visibility = View.GONE
                }
            }
        }

        // 同步标题与基础信息到预览布局（超长内容通过换行避免撑大水印）
        dynamicTitleView?.text =
            binding.tvTitleValue.text?.toString().orEmpty().trim()
        dynamicLocationView?.text = locationText.trim()
        dynamicLatLngView?.text = latLngText.trim()
        dynamicAltitudeView?.text = altitudeText
        dynamicRemarkView?.text = remarkText.trim()

        // 同步拍摄时间行的显隐（时间开关控制时间+日期）
        dynamicTimeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        dynamicDateView?.visibility = if (showShootTime) View.VISIBLE else View.GONE

        // 同步工程字段到预览布局
        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()
        applySupervisorToPreview()
        applyBuildUnitToPreview()
        applyMonitorUnitToPreview()
        applyDesignUnitToPreview()

        // 控制标题与其他基础字段显隐
        dynamicTitleView?.visibility =
            if (showTitle && dynamicTitleView != null) View.VISIBLE else View.GONE
        val locationVisibility =
            if (showLocation && dynamicLocationView != null) View.VISIBLE else View.GONE
        dynamicLocationRow?.visibility = locationVisibility
        dynamicLocationView?.visibility = locationVisibility
        dynamicLatLngView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        dynamicLatLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 控制工程字段行显隐
        dynamicProjectContentView?.visibility =
            if (showProjectContent && dynamicProjectContentView != null) View.VISIBLE else View.GONE
        dynamicProjectAreaView?.visibility =
            if (showProjectArea && dynamicProjectAreaView != null) View.VISIBLE else View.GONE
        dynamicLeaderView?.visibility =
            if (showLeader && dynamicLeaderView != null) View.VISIBLE else View.GONE
        dynamicSupervisorView?.visibility =
            if (showSupervisor && dynamicSupervisorView != null) View.VISIBLE else View.GONE
        dynamicBuildUnitView?.visibility =
            if (showBuildUnit && dynamicBuildUnitView != null) View.VISIBLE else View.GONE
        dynamicMonitorUnitView?.visibility =
            if (showMonitorUnit && dynamicMonitorUnitView != null) View.VISIBLE else View.GONE
        dynamicDesignUnitView?.visibility =
            if (showDesignUnit && dynamicDesignUnitView != null) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        dynamicOtherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "updatePreviewVisibility shootTime=$showShootTime title=$showTitle weather=$showWeather location=$showLocation " +
                    "latlng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "anyExtraVisible=$anyExtraVisible"
        )
    }

    // 初始化样式面板默认值
    private fun initStylePanel() {
        if (currentScaleProgress <= 0) {
            currentScaleProgress = 50
        }
        binding.seekWatermarkScale.progress = currentScaleProgress
        applyCurrentStyleToPreview()
    }

    private fun applyCurrentStyleToPreview() {
        applyScaleToPreview(currentScaleProgress)
        applyTextColorToPreview(currentTextColor)
    }

    private fun applyScaleToPreview(progress: Int) {
        // 统一使用公共缩放方法，保持居中缩放
        ToolUtils.applyWatermarkScale(
            view = dynamicWatermarkView,
            progress = progress,
            // 编辑页预览容器本身支持滚动，这里不做“按屏幕宽度限缩”，避免开关内容后缩放比例抖动
            limitToScreenWidth = false,
            logTag = TAG
        )
    }

    private fun applyTextColorToPreview(color: Int) {
        if (color == 0) {
            return
        }
        currentTextColor = color
        dynamicTitleView?.setTextColor(color)
        dynamicTimeView?.setTextColor(color)
        dynamicDateView?.setTextColor(color)
        dynamicLocationView?.setTextColor(color)
        dynamicLatLngView?.setTextColor(color)
        dynamicAltitudeView?.setTextColor(color)
        dynamicRemarkView?.setTextColor(color)
        dynamicProjectContentView?.setTextColor(color)
        dynamicProjectAreaView?.setTextColor(color)
        dynamicLeaderView?.setTextColor(color)
        dynamicSupervisorView?.setTextColor(color)
        dynamicBuildUnitView?.setTextColor(color)
        dynamicMonitorUnitView?.setTextColor(color)
        dynamicDesignUnitView?.setTextColor(color)
        setTextColorForAllTextViews(dynamicWatermarkView, color)
        LogUtil.d(TAG, "applyTextColorToPreview color=$color")
    }

    private fun setTextColorForAllTextViews(root: View?, color: Int) {
        if (root == null) {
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

    private fun switchToContentTab() {
        if (!isStyleTab) {
            return
        }
        isStyleTab = false
        val selectedColor = ContextCompat.getColor(this, R.color.color_FFC13B)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabContent.setTextColor(selectedColor)
        binding.tvTabStyle.setTextColor(normalColor)
        binding.optionsContainer.visibility = View.VISIBLE
        binding.styleOptionsContainer.visibility = View.GONE
        LogUtil.d(TAG, "switchToContentTab")
    }

    private fun switchToStyleTab() {
        if (isStyleTab) {
            return
        }
        isStyleTab = true
        val selectedColor = ContextCompat.getColor(this, R.color.color_FFC13B)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabContent.setTextColor(normalColor)
        binding.tvTabStyle.setTextColor(selectedColor)
        binding.optionsContainer.visibility = View.GONE
        binding.styleOptionsContainer.visibility = View.VISIBLE
        LogUtil.d(TAG, "switchToStyleTab")
    }

    private fun getSimpleMarkKey(): String {
        return "simple_mark_entry_$currentWatermarkMode"
    }

    private fun getGCMarkKey(): String {
        return "gc_mark_entry_$currentWatermarkMode"
    }

    /**
     * 保存工程水印数据体 GCMarkEntry 到 SP
     */
    private fun saveGCMarkEntry() {
        val entry = GCMarkEntry(
            title = previewTitleText,
            sgConten = previewProjectContentText,
            sgArea = previewProjectAreaText,
            leader = previewLeaderText,
            supervisor = previewSupervisorText,
            buildUnit = previewBuildUnitText,
            monitorUnit = previewMonitorUnitText,
            designUnit = previewDesignUnitText
        )
        val json = GsonTools.toJson(entry)
        MMKVUtils.put(getGCMarkKey(), json)
        LogUtil.d(TAG, "saveGCMarkEntry 模式=$currentWatermarkMode 数据=$json")
    }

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

    private fun restoreSimpleMarkEntry() {
        val primaryKey = getSimpleMarkKey()
        val candidates = mutableListOf(primaryKey, "simple_mark_style_mode_$currentWatermarkMode")
        val templateIndex = if (currentWatermarkMode in 15..20) currentWatermarkMode - 14 else null
        val gcExists = !MMKVUtils.getString(getGCMarkKey()).isNullOrBlank()
        if (gcExists && templateIndex != null && templateIndex in 1..6) {
            candidates.add("simple_mark_entry_$templateIndex")
        }

        var resolvedEntry: SimpleMarkRntry? = null
        var resolvedKey: String? = null
        var resolvedJson: String? = null
        var shouldPersistToPrimary = false

        for (key in candidates.distinct()) {
            val json = MMKVUtils.getString(key)
            if (json.isNullOrBlank()) {
                continue
            }
            try {
                val entry = GsonTools.fromJson(json, SimpleMarkRntry::class.java)
                if (entry == null) {
                    LogUtil.d(TAG, "restoreSimpleMarkEntry parse null mode=$currentWatermarkMode key=$key")
                    continue
                }

                val isLegacyProjectEntry = gcExists &&
                        templateIndex != null &&
                        entry.id == templateIndex &&
                        entry.week.isBlank()
                val originId = entry.id
                if (isLegacyProjectEntry && entry.id != currentWatermarkMode) {
                    // 旧版本工程水印可能以模板序号(1-6)作为 id 保存，这里统一归一为真实 mode(15-20)
                    entry.id = currentWatermarkMode
                }

                val accept = entry.id == currentWatermarkMode
                if (!accept) {
                    LogUtil.d(
                        TAG,
                        "restoreSimpleMarkEntry ignore mismatched entryId=${entry.id} originId=$originId mode=$currentWatermarkMode key=$key templateIndex=$templateIndex gcExists=$gcExists"
                    )
                    continue
                }

                val normalizedJson = if (originId != entry.id) {
                    GsonTools.toJson(entry)
                } else {
                    json
                }

                resolvedEntry = entry
                resolvedKey = key
                resolvedJson = normalizedJson
                shouldPersistToPrimary = key != primaryKey || originId != entry.id
                break
            } catch (e: Exception) {
                LogUtil.e(TAG, "restoreSimpleMarkEntry exception key=$key msg=${e.message}")
                e.printStackTrace()
            }
        }

        val entry = resolvedEntry
        val json = resolvedJson
        if (entry == null || json.isNullOrBlank()) {
            val cachedWeather = getCachedWeatherText()
            if (cachedWeather.isNotBlank()) {
                binding.tvWeatherValue.text = cachedWeather
                LogUtil.d(
                    TAG,
                    "restoreSimpleMarkEntry no valid entry, fallback cachedWeather=$cachedWeather candidates=$candidates"
                )
            } else {
                LogUtil.d(TAG, "restoreSimpleMarkEntry no valid entry and cachedWeather blank candidates=$candidates")
            }
            return
        }

        previewTimeText = entry.time
        val normalized = WatermarkDateTimeUtils.normalizeDateAndWeekForMode(
            mode = currentWatermarkMode,
            dateText = entry.data,
            weekText = entry.week
        )
        previewDateText = WatermarkDateTimeUtils.formatDateWithWeek(normalized.date, normalized.week)
        dynamicTimeView?.text = previewTimeText
        dynamicDateView?.text = previewDateText

        val restoredWeather = if (entry.weather.isBlank()) getCachedWeatherText() else entry.weather
        binding.tvWeatherValue.text = restoredWeather
        binding.tvLocationValue.text = entry.address
        binding.tvLatLngValue.text = entry.lat
        binding.tvAltitudeValue.text = AltitudeDisplayUtils.formatDisplay(entry.elevation)
        binding.tvRemarkValue.text = if (entry.remark.isBlank()) "点击添加" else entry.remark
        latLngManuallyEdited = isLatLngManuallyEditedValue(entry.lat)

        binding.ivLatLngIcon.isChecked = entry.isLatShow
        binding.ivAltitudeIcon.isChecked = entry.isShowElevation
        binding.ivRemarkIcon.isChecked = entry.isShowRemark

        if (shouldPersistToPrimary) {
            MMKVUtils.put(primaryKey, json)
            LogUtil.d(TAG, "restoreSimpleMarkEntry migrate key=$resolvedKey -> $primaryKey mode=$currentWatermarkMode")
        }

        LogUtil.d(TAG, "restoreSimpleMarkEntry success mode=$currentWatermarkMode key=$resolvedKey weather=$restoredWeather")
    }

    private fun applyWeatherToPreview(weatherText: String) {
        val finalWeather = if (weatherText.isBlank()) getCachedWeatherText() else weatherText

        if (dynamicWeatherView != null) {
            val display = if (finalWeather.startsWith("天气：")) finalWeather else "天气： $finalWeather"
            dynamicWeatherView?.text = display.trim()
            dynamicWeatherView?.visibility = View.VISIBLE
            LogUtil.d(TAG, "applyWeatherToPreview use tvPreviewWeather weather=$display")
            return
        }

        val shouldApplyToExtra = dynamicExtraView != null && dynamicExtraView != dynamicProjectAreaView
        if (shouldApplyToExtra) {
            dynamicExtraView?.text = finalWeather.trim()
            dynamicExtraView?.visibility = View.VISIBLE
            LogUtil.d(TAG, "applyWeatherToPreview use tvPreviewExtra weather=$finalWeather")
            return
        }

        LogUtil.d(TAG, "applyWeatherToPreview no weather view found for mode=$currentWatermarkMode")
    }

    private fun getCachedWeatherText(): String {
        val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
        if (weatherJson.isNullOrBlank()) {
            return ""
        }
        return try {
            val info = GsonTools.fromJson(weatherJson, WeatherInfo::class.java)
            val builder = StringBuilder()
            if (info != null) {
                if (!info.weather.isNullOrBlank()) {
                    builder.append(info.weather)
                }
                if (!info.temperature.isNullOrBlank()) {
                    if (builder.isNotEmpty()) builder.append(" ")
                    builder.append(info.temperature)
                }
            }
            builder.toString()
        } catch (e: Exception) {
            LogUtil.e(TAG, "getCachedWeatherText parse WEATHER_INFO exception=${e.message}")
            ""
        }
    }

    private fun saveSimpleMarkStyle() {
        val key = getSimpleMarkKey()
        val weight = currentScaleProgress.toString()
        val colorS = currentTextColor.toString()

        val weather = binding.tvWeatherValue.text?.toString().orEmpty()
        val address = binding.tvLocationValue.text?.toString().orEmpty()
        val lat = binding.tvLatLngValue.text?.toString().orEmpty()
        val elevation = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remark = binding.tvRemarkValue.text?.toString().orEmpty()

        val existingJson = MMKVUtils.getString(key)
        if (existingJson.isNullOrBlank()) {
            val entry = SimpleMarkRntry(
                id = currentWatermarkMode,
                data = previewDateText,
                time = previewTimeText,
                week = "",
                weather = weather,
                address = address,
                lat = lat,
                isLatShow = binding.ivLatLngIcon.isChecked,
                elevation = elevation,
                isShowElevation = binding.ivAltitudeIcon.isChecked,
                remark = remark,
                isShowRemark = binding.ivRemarkIcon.isChecked,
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
                    data = previewDateText,
                    time = previewTimeText,
                    week = "",
                    weather = weather,
                    address = address,
                    lat = lat,
                    isLatShow = binding.ivLatLngIcon.isChecked,
                    elevation = elevation,
                    isShowElevation = binding.ivAltitudeIcon.isChecked,
                    remark = remark,
                    isShowRemark = binding.ivRemarkIcon.isChecked,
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
            entry.data = previewDateText
            entry.time = previewTimeText
            entry.weather = weather
            entry.address = address
            entry.lat = lat
            entry.isLatShow = binding.ivLatLngIcon.isChecked
            entry.elevation = elevation
            entry.isShowElevation = binding.ivAltitudeIcon.isChecked
            entry.remark = remark
            entry.isShowRemark = binding.ivRemarkIcon.isChecked
            
            val json = GsonTools.toJson(entry)
            MMKVUtils.put(key, json)
            LogUtil.d(TAG, "saveSimpleMarkStyle update mode=$currentWatermarkMode json=$json")
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveSimpleMarkStyle exception=${e.message}")
            e.printStackTrace()
        }
    }

    private fun showProjectFieldInputDialog(
        title: String,
        current: String,
        onConfirm: (String) -> Unit
    ) {
        XPopup.Builder(this)
            .autoOpenSoftInput(true)
            .dismissOnBackPressed(true)
            .dismissOnTouchOutside(true)
            // 不预填上一次内容，避免每次编辑都需要手动删除
            .asInputConfirm(title, "") { text ->
                val value = text.trim()
                LogUtil.d(TAG, "showProjectFieldInputDialog title=$title value=$value")
                if (value.isEmpty()) {
                    return@asInputConfirm
                }
                onConfirm(value)
                updatePreviewVisibility()
            }
            .show()
    }

    private fun applyProjectContentToPreview() {
        if (dynamicProjectContentView == null) {
            return
        }
        val value = resolveProjectFieldValue(
            previewValue = previewProjectContentText,
            enabled = isProjectContentEnabled,
            valueText = binding.tvProjectContentValue.text?.toString().orEmpty()
        )
        val trimmed = value.trim()
        if (trimmed.isBlank() || trimmed == "点击添加" || trimmed == "请输入内容") {
            // 未填写时保持模板默认文案
            return
        }
        dynamicProjectContentView?.text =
            formatLabeledValueForPreview(label = "施工内容：", value = trimmed, maxCharsPerLine = 14, tag = "project_content")
    }

    private fun applyProjectAreaToPreview() {
        if (dynamicProjectAreaView == null) {
            return
        }
        val value = resolveProjectFieldValue(
            previewValue = previewProjectAreaText,
            enabled = isProjectAreaEnabled,
            valueText = binding.tvProjectAreaValue.text?.toString().orEmpty()
        )
        val trimmed = value.trim()
        if (trimmed.isBlank() || trimmed == "点击添加" || trimmed == "请输入内容") {
            // 未填写时保持模板默认文案
            return
        }
        dynamicProjectAreaView?.text =
            formatLabeledValueForPreview(label = "施工区域：", value = trimmed, maxCharsPerLine = 14, tag = "project_area")
    }

    private fun applyLeaderToPreview() {
        if (dynamicLeaderView == null) {
            return
        }
        val value = resolveProjectFieldValue(
            previewValue = previewLeaderText,
            enabled = isLeaderEnabled,
            valueText = binding.tvLeaderValue.text?.toString().orEmpty()
        )
        val trimmed = value.trim()
        if (trimmed.isBlank() || trimmed == "点击添加" || trimmed == "请输入内容") {
            // 未填写时保持模板默认文案
            return
        }
        dynamicLeaderView?.text =
            formatLabeledValueForPreview(label = "施工负责人：", value = trimmed, maxCharsPerLine = 14, tag = "leader")
    }

    private fun applySupervisorToPreview() {
        if (dynamicSupervisorView == null) {
            return
        }
        val value = resolveProjectFieldValue(
            previewValue = previewSupervisorText,
            enabled = isSupervisorEnabled,
            valueText = binding.tvSupervisorValue.text?.toString().orEmpty()
        )
        val trimmed = value.trim()
        if (trimmed.isBlank() || trimmed == "点击添加" || trimmed == "请输入内容") {
            // 未填写时保持模板默认文案
            return
        }
        dynamicSupervisorView?.text =
            formatLabeledValueForPreview(label = "监理负责人：", value = trimmed, maxCharsPerLine = 14, tag = "supervisor")
    }

    private fun applyBuildUnitToPreview() {
        if (dynamicBuildUnitView == null) {
            return
        }
        val value = resolveProjectFieldValue(
            previewValue = previewBuildUnitText,
            enabled = isBuildUnitEnabled,
            valueText = binding.tvBuildUnitValue.text?.toString().orEmpty()
        )
        val trimmed = value.trim()
        if (trimmed.isBlank() || trimmed == "点击添加" || trimmed == "请输入内容") {
            // 未填写时保持模板默认文案
            return
        }
        dynamicBuildUnitView?.text =
            formatLabeledValueForPreview(label = "建设单位：", value = trimmed, maxCharsPerLine = 14, tag = "build_unit")
    }

    private fun applyMonitorUnitToPreview() {
        if (dynamicMonitorUnitView == null) {
            return
        }
        val value = resolveProjectFieldValue(
            previewValue = previewMonitorUnitText,
            enabled = isMonitorUnitEnabled,
            valueText = binding.tvMonitorUnitValue.text?.toString().orEmpty()
        )
        val trimmed = value.trim()
        if (trimmed.isBlank() || trimmed == "点击添加" || trimmed == "请输入内容") {
            // 未填写时保持模板默认文案
            return
        }
        dynamicMonitorUnitView?.text =
            formatLabeledValueForPreview(label = "监理单位：", value = trimmed, maxCharsPerLine = 14, tag = "monitor_unit")
    }

    private fun applyDesignUnitToPreview() {
        if (dynamicDesignUnitView == null) {
            return
        }
        val value = resolveProjectFieldValue(
            previewValue = previewDesignUnitText,
            enabled = isDesignUnitEnabled,
            valueText = binding.tvDesignUnitValue.text?.toString().orEmpty()
        )
        val trimmed = value.trim()
        if (trimmed.isBlank() || trimmed == "点击添加" || trimmed == "请输入内容") {
            // 未填写时保持模板默认文案
            return
        }
        dynamicDesignUnitView?.text =
            formatLabeledValueForPreview(label = "设计单位：", value = trimmed, maxCharsPerLine = 14, tag = "design_unit")
    }

    private fun resolveProjectFieldValue(
        previewValue: String,
        enabled: Boolean,
        valueText: String
    ): String {
        if (previewValue.isNotBlank()) {
            return previewValue
        }
        // 条目开关打开但没数据时：兜底从右侧 value 文案读取，避免预览空白
        if (!enabled) {
            return ""
        }
        val candidate = valueText.trim()
        val shouldUsePlaceholder = (currentWatermarkMode == 15 || currentWatermarkMode == 20) &&
            (candidate.isBlank() || candidate == "点击添加")
        if (shouldUsePlaceholder) {
            LogUtil.d(TAG, "resolveProjectFieldValue placeholder mode=$currentWatermarkMode valueText=$valueText")
            return "请输入内容"
        }
        return candidate
    }

    private fun formatLabeledValueForPreview(
        label: String,
        value: String,
        maxCharsPerLine: Int,
        tag: String
    ): String {
        val trimmed = value.trim()
        if (trimmed.isBlank()) {
            return label
        }
        val full = "$label$trimmed"
        return full
    }

    private fun wrapTextByCharCount(
        text: String,
        maxCharsPerLine: Int,
        tag: String,
        maxLines: Int = 2
    ): String {
        if (text.isBlank()) return text
        if (maxCharsPerLine <= 0) return text.trim()
        if (maxLines <= 0) return ""

        val src = text.trim()
        val out = StringBuilder(src.length + 8)
        var currentLineCharCount = 0
        var currentLine = 1
        var insertedNewLineCount = 0

        var truncated = false

        var index = 0
        while (index < src.length) {
            val ch = src[index]
            if (ch == '\n') {
                if (currentLine >= maxLines) {
                    truncated = hasRemainingNonWhitespace(src, startIndex = index + 1)
                    break
                }
                out.append('\n')
                currentLine++
                currentLineCharCount = 0
                index++
                continue
            }

            if (currentLineCharCount == maxCharsPerLine) {
                if (currentLine >= maxLines) {
                    truncated = hasRemainingNonWhitespace(src, startIndex = index)
                    break
                }
                out.append('\n')
                insertedNewLineCount++
                currentLine++
                currentLineCharCount = 0
            }

            out.append(ch)
            currentLineCharCount++
            index++
        }

        var result = out.toString().trimEnd()
        if (truncated) {
            result = appendEllipsis(result, maxCharsPerLine)
        }

        if (insertedNewLineCount > 0 || truncated) {
            LogUtil.d(
                TAG,
                "wrapTextByCharCount tag=$tag inserted=$insertedNewLineCount truncated=$truncated max=$maxCharsPerLine maxLines=$maxLines srcLen=${src.length}"
            )
        }
        return result
    }

    private fun hasRemainingNonWhitespace(src: String, startIndex: Int): Boolean {
        if (startIndex >= src.length) {
            return false
        }
        for (i in startIndex until src.length) {
            if (!src[i].isWhitespace()) {
                return true
            }
        }
        return false
    }

    private fun appendEllipsis(text: String, maxCharsPerLine: Int): String {
        val trimmed = text.trimEnd()
        if (trimmed.isBlank()) return trimmed
        if (trimmed.endsWith('…')) return trimmed

        val lastNewlineIndex = trimmed.lastIndexOf('\n')
        val lastLineLength = if (lastNewlineIndex >= 0) trimmed.length - lastNewlineIndex - 1 else trimmed.length
        val normalizedMax = maxCharsPerLine.coerceAtLeast(1)

        return if (lastLineLength >= normalizedMax) {
            trimmed.dropLast(1) + '…'
        } else {
            trimmed + '…'
        }
    }

    private fun saveWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"
        MMKVUtils.put("${prefix}show_title", isTitleEnabled)
        MMKVUtils.put("${prefix}show_shoot_time", isShootTimeEnabled)
        MMKVUtils.put("${prefix}show_weather", isWeatherEnabled)
        MMKVUtils.put("${prefix}show_location", isLocationEnabled)
        MMKVUtils.put("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        MMKVUtils.put("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        MMKVUtils.put("${prefix}show_remark", binding.ivRemarkIcon.isChecked)
        MMKVUtils.put("${prefix}altitude_manual", altitudeManuallyEdited)
        MMKVUtils.put("${prefix}enable_project_content", isProjectContentEnabled)
        MMKVUtils.put("${prefix}enable_project_area", isProjectAreaEnabled)
        MMKVUtils.put("${prefix}enable_leader", isLeaderEnabled)
        MMKVUtils.put("${prefix}enable_supervisor", isSupervisorEnabled)
        MMKVUtils.put("${prefix}enable_build_unit", isBuildUnitEnabled)
        MMKVUtils.put("${prefix}enable_monitor_unit", isMonitorUnitEnabled)
        MMKVUtils.put("${prefix}enable_design_unit", isDesignUnitEnabled)
        MMKVUtils.put("${prefix}project_content", previewProjectContentText)
        MMKVUtils.put("${prefix}project_area", previewProjectAreaText)
        MMKVUtils.put("${prefix}leader", previewLeaderText)
        MMKVUtils.put("${prefix}supervisor", previewSupervisorText)
        MMKVUtils.put("${prefix}build_unit", previewBuildUnitText)
        MMKVUtils.put("${prefix}monitor_unit", previewMonitorUnitText)
        MMKVUtils.put("${prefix}design_unit", previewDesignUnitText)
        MMKVUtils.put("${prefix}title", previewTitleText)
        LogUtil.d(
            TAG,
            "saveWatermarkConfig mode=$currentWatermarkMode title=$isTitleEnabled shootTime=$isShootTimeEnabled " +
                    "weather=$isWeatherEnabled location=$isLocationEnabled"
        )
    }

    private fun restoreWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"

        // 优先从 SimpleMarkRntry 中恢复天气/地点/经纬度/海拔/备注等基础字段
        restoreSimpleMarkEntry()

        altitudeManuallyEdited = MMKVUtils.getBoolean("${prefix}altitude_manual", false)

        // 优先从 GCMarkEntry 数据体中恢复工程数据
        val gcJson = MMKVUtils.getString(getGCMarkKey())
        if (!gcJson.isNullOrBlank()) {
            try {
                val gcEntry = GsonTools.fromJson(gcJson, GCMarkEntry::class.java)
                if (gcEntry != null) {
                    previewTitleText = gcEntry.title
                    previewProjectContentText = gcEntry.sgConten
                    previewProjectAreaText = gcEntry.sgArea
                    previewLeaderText = gcEntry.leader
                    previewSupervisorText = gcEntry.supervisor
                    previewBuildUnitText = gcEntry.buildUnit
                    previewMonitorUnitText = gcEntry.monitorUnit
                    previewDesignUnitText = gcEntry.designUnit

                    binding.tvTitleValue.text = previewTitleText
                    binding.tvProjectContentValue.text = if (previewProjectContentText.isBlank()) "请输入内容" else previewProjectContentText
                    binding.tvProjectAreaValue.text = if (previewProjectAreaText.isBlank()) "点击添加" else previewProjectAreaText
                    binding.tvLeaderValue.text = if (previewLeaderText.isBlank()) "点击添加" else previewLeaderText
                    binding.tvSupervisorValue.text = if (previewSupervisorText.isBlank()) "点击添加" else previewSupervisorText
                    binding.tvBuildUnitValue.text = if (previewBuildUnitText.isBlank()) "点击添加" else previewBuildUnitText
                    binding.tvMonitorUnitValue.text = if (previewMonitorUnitText.isBlank()) "点击添加" else previewMonitorUnitText
                    binding.tvDesignUnitValue.text = if (previewDesignUnitText.isBlank()) "点击添加" else previewDesignUnitText
                    LogUtil.d(TAG, "restoreWatermarkConfig: 从 GCMarkEntry 恢复成功")
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "restoreWatermarkConfig: 解析 GCMarkEntry 失败=${e.message}")
            }
        }

        val savedShowTitle = MMKVUtils.getBoolean("${prefix}show_title", isTitleEnabled)
        val savedShowShootTime = true
        val savedShowWeather = true
        val savedShowLocation = true

        isTitleEnabled = savedShowTitle
        isShootTimeEnabled = savedShowShootTime
        isWeatherEnabled = savedShowWeather
        isLocationEnabled = savedShowLocation

        binding.ivTitleIcon.isChecked = savedShowTitle
        binding.ivShootTimeIcon.setImageResource(R.drawable.tab2_icon_cantselect)
        binding.ivWeatherIcon.setImageResource(R.drawable.tab2_icon_cantselect)
        binding.ivLocationIcon.setImageResource(R.drawable.tab2_icon_cantselect)

        val savedShowLatLng =
            MMKVUtils.getBoolean("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        val savedShowAltitude =
            MMKVUtils.getBoolean("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        val savedShowRemark =
            MMKVUtils.getBoolean("${prefix}show_remark", binding.ivRemarkIcon.isChecked)

        binding.ivLatLngIcon.isChecked = savedShowLatLng
        binding.ivAltitudeIcon.isChecked = savedShowAltitude
        binding.ivRemarkIcon.isChecked = savedShowRemark

        val savedProjectContentEnabled =
            MMKVUtils.getBoolean("${prefix}enable_project_content", isProjectContentEnabled)
        val savedProjectAreaEnabled =
            MMKVUtils.getBoolean("${prefix}enable_project_area", isProjectAreaEnabled)
        val savedLeaderEnabled =
            MMKVUtils.getBoolean("${prefix}enable_leader", isLeaderEnabled)
        val savedSupervisorEnabled =
            MMKVUtils.getBoolean("${prefix}enable_supervisor", isSupervisorEnabled)
        val savedBuildUnitEnabled =
            MMKVUtils.getBoolean("${prefix}enable_build_unit", isBuildUnitEnabled)
        val savedMonitorUnitEnabled =
            MMKVUtils.getBoolean("${prefix}enable_monitor_unit", isMonitorUnitEnabled)
        val savedDesignUnitEnabled =
            MMKVUtils.getBoolean("${prefix}enable_design_unit", isDesignUnitEnabled)

        isProjectContentEnabled = savedProjectContentEnabled
        isProjectAreaEnabled = savedProjectAreaEnabled
        isLeaderEnabled = savedLeaderEnabled
        isSupervisorEnabled = savedSupervisorEnabled
        isBuildUnitEnabled = savedBuildUnitEnabled
        isMonitorUnitEnabled = savedMonitorUnitEnabled
        isDesignUnitEnabled = savedDesignUnitEnabled

        binding.ivProjectContentIcon.isChecked = savedProjectContentEnabled
        binding.ivProjectAreaIcon.isChecked = savedProjectAreaEnabled
        binding.ivLeaderIcon.isChecked = savedLeaderEnabled
        binding.ivSupervisorIcon.isChecked = savedSupervisorEnabled
        binding.ivBuildUnitIcon.isChecked = savedBuildUnitEnabled
        binding.ivMonitorUnitIcon.isChecked = savedMonitorUnitEnabled
        binding.ivDesignUnitIcon.isChecked = savedDesignUnitEnabled

        MMKVUtils.getString("${prefix}project_content")?.let { value ->
            if (value.isNotBlank()) {
                previewProjectContentText = value
                binding.tvProjectContentValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}project_area")?.let { value ->
            if (value.isNotBlank()) {
                previewProjectAreaText = value
                binding.tvProjectAreaValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}leader")?.let { value ->
            if (value.isNotBlank()) {
                previewLeaderText = value
                binding.tvLeaderValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}supervisor")?.let { value ->
            if (value.isNotBlank()) {
                previewSupervisorText = value
                binding.tvSupervisorValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}build_unit")?.let { value ->
            if (value.isNotBlank()) {
                previewBuildUnitText = value
                binding.tvBuildUnitValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}monitor_unit")?.let { value ->
            if (value.isNotBlank()) {
                previewMonitorUnitText = value
                binding.tvMonitorUnitValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}design_unit")?.let { value ->
            if (value.isNotBlank()) {
                previewDesignUnitText = value
                binding.tvDesignUnitValue.text = value
            }
        }
        
        MMKVUtils.getString("${prefix}title")?.let { value ->
            if (value.isNotBlank()) {
                previewTitleText = value
                binding.tvTitleValue.text = value
            }
        }

        LogUtil.d(
            TAG,
            "restoreWatermarkConfig mode=$currentWatermarkMode showLatLng=$savedShowLatLng " +
                    "showAltitude=$savedShowAltitude showRemark=$savedShowRemark " +
                    "projectContentEnabled=$savedProjectContentEnabled projectAreaEnabled=$savedProjectAreaEnabled " +
                    "leaderEnabled=$savedLeaderEnabled supervisorEnabled=$savedSupervisorEnabled " +
                    "buildUnitEnabled=$savedBuildUnitEnabled monitorUnitEnabled=$savedMonitorUnitEnabled designUnitEnabled=$savedDesignUnitEnabled"
        )

        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()
        applySupervisorToPreview()
        applyBuildUnitToPreview()
        applyMonitorUnitToPreview()
        applyDesignUnitToPreview()
        applyWeatherToPreview(binding.tvWeatherValue.text?.toString().orEmpty())
        updatePreviewVisibility()
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    private fun showTimeSelectPopup() {
        val now = java.util.Calendar.getInstance()
        val pop = WatermarkTimePickerPopup(this, now) { year, month, day, hour, min, second ->
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.YEAR, year)
            calendar.set(Calendar.MONTH, month - 1)
            calendar.set(Calendar.DAY_OF_MONTH, day)
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, min)
            calendar.set(Calendar.SECOND, 0)
            // 选择时间后，仅更新“修改时间”和预览时间；拍摄时间保持真实当前时间，不允许被修改
            val selectedTime = java.text.SimpleDateFormat(
                "HH:mm",
                java.util.Locale.getDefault()
            ).format(calendar.time)
            val selectedDate = java.text.SimpleDateFormat(
                WatermarkDateTimeUtils.dateWithWeekPatternForMode(currentWatermarkMode),
                java.util.Locale.getDefault()
            ).format(calendar.time)
            val selectedDateTime = java.text.SimpleDateFormat(
                WatermarkDateTimeUtils.dateTimePatternForMode(currentWatermarkMode),
                java.util.Locale.getDefault()
            ).format(calendar.time)

            previewTimeText = selectedTime
            previewDateText = selectedDate
            binding.tvModifyTimeValue.text = selectedDateTime
            isShootTimeEnabled = true
            binding.ivShootTimeIcon.setImageResource(R.drawable.tab2_icon_cantselect)
            dynamicTimeView?.text = previewTimeText
            dynamicDateView?.text = previewDateText

            LogUtil.d(
                TAG,
                "showTimeSelectPopup confirm time=$selectedTime date=$selectedDate dateTime=$selectedDateTime"
            )
            updatePreviewVisibility()
            useCustomTime = true
            markDirty("time_select")
        }
        XPopup.Builder(this)
            .dismissOnTouchOutside(true)
            .isDestroyOnDismiss(true)
            .asCustom(pop)
            .show()
    }

    override fun onBackPressed() {
        LogUtil.d(TAG, "onBackPressed dirty=$hasUnsavedChanges")
        attemptExit()
    }

    override fun onPause() {
        super.onPause()
    }

    private fun setupSaveButton() {
        binding.tvsave.apply {
            visible()
            text = "保存"
            setTextColor(ContextCompat.getColor(context, android.R.color.white))
            background = ContextCompat.getDrawable(context, R.drawable.shape_blue_100)
            minWidth = 0
            minHeight = 0
            setPadding(
                ToolUtils.dpToPx(18),
                ToolUtils.dpToPx(4),
                ToolUtils.dpToPx(18),
                ToolUtils.dpToPx(4)
            )
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, 0, 0)
        }
        updateSaveButtonState()
    }

    private fun updateSaveButtonState() {
        binding.tvsave.alpha = if (hasUnsavedChanges) 1f else 0.45f
        binding.tvsave.isEnabled = hasUnsavedChanges
    }

    private fun attemptExit() {
        if (!hasUnsavedChanges) {
            finish()
            return
        }
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "当前修改尚未保存，返回后不会生效，确认返回？",
                    cancelText = "确认返回",
                    confirmText = "继续编辑",
                    cancelTextColor = ContextCompat.getColor(this, R.color.color_333333),
                    confirmTextColor = ContextCompat.getColor(this, R.color.color_FFC13B),
                    onCancel = { finish() },
                    onConfirm = {}
                )
            )
            .show()
    }

    private fun notifyWatermarkConfigChanged() {
        try {
            val intent = Intent(UpdateWatermarkActivity.ACTION_WATERMARK_CONFIG_CHANGED).apply {
                putExtra(UpdateWatermarkActivity.EXTRA_CHANGED_WATERMARK_MODE, currentWatermarkMode)
            }
            sendBroadcast(intent)
            LogUtil.d(TAG, "notifyWatermarkConfigChanged mode=$currentWatermarkMode")
        } catch (e: Exception) {
            LogUtil.e(TAG, "notifyWatermarkConfigChanged exception=${e.message}")
        }
    }
}



