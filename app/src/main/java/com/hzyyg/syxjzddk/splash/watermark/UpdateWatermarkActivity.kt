package com.hzyyg.syxjzddk.splash.watermark

import android.app.Activity
import android.content.Intent
import android.icu.util.Calendar
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.SeekBar
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.gone
import com.dream.baselib.ext.toast
import com.dream.baselib.ext.visible
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityWatermarkBinding
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
import com.hzyyg.syxjzddk.pop.WarmTipPopup
import com.hzyyg.syxjzddk.pop.WatermarkTimePickerPopup
import com.hzyyg.syxjzddk.splash.location.ChooseLocationActivity
import com.hzyyg.syxjzddk.splash.setting.ElevationActivity
import com.hzyyg.syxjzddk.splash.setting.LatActivity
import com.hzyyg.syxjzddk.splash.setting.RemarkActivity
import com.hzyyg.syxjzddk.splash.setting.UpdateWeatherActivity
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.VipHelper
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.lxj.xpopup.XPopup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

class UpdateWatermarkActivity : BaseActivity<ActivityWatermarkBinding>() {

    companion object {
        private const val TAG = "WatermarkActivity"
        const val EXTRA_WATERMARK_MODE = "extra_watermark_mode"
        const val ACTION_WATERMARK_CONFIG_CHANGED =
            "com.hfgqzl.jrmfsyxjdk.ACTION_WATERMARK_CONFIG_CHANGED"
        const val EXTRA_CHANGED_WATERMARK_MODE = "extra_changed_watermark_mode"

        @Volatile
        private var cachedElevationItems: List<CityElevationItem>? = null
    }

    private data class CityElevationItem(
        val city: String?,
        val longitude: Double,
        val latitude: Double,
        val elevation: Double,
    )

    // 当前编辑的水印样式模式 id
    private var currentWatermarkMode: Int = 1

    // 动态水印预览视图
    private var dynamicWatermarkView: View? = null
    private var dynamicTimeView: TextView? = null
    private var dynamicDateView: TextView? = null
    private var dynamicWeekView: TextView? = null
    private var dynamicLocationView: TextView? = null
    private var dynamicLocationIconView: View? = null
    private var dynamicLatLngView: TextView? = null
    private var dynamicAltitudeView: TextView? = null
    private var dynamicRemarkView: TextView? = null
    private var dynamicWeatherView: TextView? = null
    private var dynamicExtraView: TextView? = null

    // 动态水印布局中“其他信息”容器
    private var dynamicOtherContainer: View? = null
    private var dynamicLatLngContainer: View? = null
    private var dynamicAltitudeContainer: View? = null
    private var dynamicRemarkContainer: View? = null

    // 当前示例时间和日期文案
    private var previewTimeText: String = ""
    private var previewDateText: String = ""
    private var previewWeekText: String = ""
    private var previewWeekPrefix: String = ""

    private fun buildDateDisplayText(): String {
        val date = previewDateText.trim()
        val week = previewWeekText.trim()
        return listOf(date, week).filter { it.isNotBlank() }.joinToString(" ")
    }

    private fun applyPreviewDateTimeToViews() {
        dynamicTimeView?.text = previewTimeText
        if (dynamicWeekView != null) {
            val week = previewWeekText.trim()
            dynamicDateView?.text = previewDateText
            dynamicWeekView?.text = if (week.isBlank()) "" else "${previewWeekPrefix}${week}"
        } else {
            dynamicDateView?.text = buildDateDisplayText()
        }
    }

    // 样式编辑相关状态
    private var currentScaleProgress: Int = 50
    private var currentTextColor: Int = 0
    private var isStyleTab: Boolean = false

    // 三个 ImageView 开关（拍摄时间/天气/地点）的状态
    private var isShootTimeEnabled: Boolean = true
    private var isWeatherEnabled: Boolean = true
    private var isLocationEnabled: Boolean = true
    private var lastAppliedLocationSignature: String? = null
    private var hasUnsavedChanges: Boolean = false
    private var altitudeManuallyEdited: Boolean = false
    private var latLngManuallyEdited: Boolean = false
    private var useCustomTime: Boolean = false

    private fun defaultWeatherEnabledForMode(mode: Int): Boolean {
        // 考勤打卡 1_4（id=12）、1_5（id=13）模板中“额外信息/天气”默认隐藏（XML 为 gone），
        // 初始进入编辑页时不应强制展示天气。
        return mode != 12 && mode != 13
    }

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

    private fun markDirty(reason: String) {
        hasUnsavedChanges = true
        LogUtil.d(TAG, "markDirty reason=$reason mode=$currentWatermarkMode")
        updateSaveButtonState()
    }

    private fun commitChanges(trigger: String) {
        LogUtil.d(
            TAG,
            "commitChanges trigger=$trigger mode=$currentWatermarkMode dirty=$hasUnsavedChanges"
        )
        try {
            MMKVUtils.put("watermark_${currentWatermarkMode}_use_custom_time", useCustomTime)
        } catch (e: Exception) {
            LogUtil.e(TAG, "commitChanges save use_custom_time exception=${e.message}")
        }
        try {
            saveSimpleMarkEntry()
        } catch (e: Exception) {
            LogUtil.e(TAG, "commitChanges saveSimpleMarkEntry exception=${e.message}")
        }
        try {
            saveVisibilityConfig()
        } catch (e: Exception) {
            LogUtil.e(TAG, "commitChanges saveVisibilityConfig exception=${e.message}")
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

    private fun shouldStripLocationPrefixForMode(mode: Int): Boolean {
        // 通用(1..8) & 考勤(9..14) 都走 UpdateWatermarkActivity；
        // 主水印地点不展示“地点：/地点:”前缀，避免与模板内标签重复。
        return mode in 1..14
    }

    private fun stripLocationPrefix(text: String): String {
        val t = text.trim()
        if (t.isBlank()) return t
        val prefixCn = "\u5730\u70b9\uff1a" // 地点：
        val prefixEn = "\u5730\u70b9:" // 地点:
        return when {
            t.startsWith(prefixCn) -> t.removePrefix(prefixCn).trimStart()
            t.startsWith(prefixEn) -> t.removePrefix(prefixEn).trimStart()
            else -> t
        }
    }

    private fun refreshLocationFromCache(trigger: String, shouldAutoEnable: Boolean) {
        val savedAddress = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (savedAddress == null) {
            LogUtil.d(TAG, "refreshLocationFromCache no LOCATION_ADDRESS trigger=$trigger")
            binding.tvLocationValue.text = "请开启定位"
            binding.tvLatLngValue.text = "暂无"
            binding.tvAltitudeValue.text = "0米"
            latLngManuallyEdited = false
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
        val changed = signature != lastAppliedLocationSignature

        val displayLocationText =
            if (shouldStripLocationPrefixForMode(currentWatermarkMode)) stripLocationPrefix(
                finalLocationText
            ) else finalLocationText
        binding.tvLocationValue.text = displayLocationText
        isLocationEnabled = true
        binding.ivLocationIcon.setImageResource(R.drawable.tab2_icon_cantselect)

        if (!changed) {
            LogUtil.d(
                TAG,
                "refreshLocationFromCache no change trigger=$trigger signature=$signature locationText=$locationText"
            )
            updatePreviewVisibility()
            return
        }

        val latLngText =
            LocationHelper.formatLatLngText(savedAddress.latitude, savedAddress.longitude)
        val altitudeText = AltitudeDisplayUtils.formatDisplay(savedAddress.altitude.toString())
        if (!latLngManuallyEdited) {
            binding.tvLatLngValue.text = latLngText
        } else {
            LogUtil.d(
                TAG,
                "refreshLocationFromCache skip latlng due to manual edit keep=${binding.tvLatLngValue.text}"
            )
        }
        binding.tvAltitudeValue.text = altitudeText

        lastAppliedLocationSignature = signature
        altitudeManuallyEdited = false
        LogUtil.d(
            TAG,
            "refreshLocationFromCache trigger=$trigger changed=$changed signature=$signature locationText=$locationText latlng=$latLngText altitude=$altitudeText"
        )

        refreshLatLngAndAltitudeOnEnter()
        updatePreviewVisibility()

        if (shouldAutoEnable) {
            markDirty("location_changed")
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

    // 海拔编辑结果回调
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
                "0米"
            } else {
                value
            }
            binding.tvAltitudeValue.text = AltitudeDisplayUtils.formatDisplay(displayText)
            // 勾选海拔显示开关并刷新预览
            binding.ivAltitudeIcon.isChecked = true
            updatePreviewVisibility()
            altitudeManuallyEdited = true
            markDirty("altitude_edit")
        }

    // 备注编辑结果回调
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
            // 有备注内容时默认勾选展示
            binding.ivRemarkIcon.isChecked = value.isNotBlank()
            updatePreviewVisibility()
            markDirty("remark_edit")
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

    // 会员充值结果回调，用于充值成功后继续执行当前操作（修改时间 / 编辑地点）
    private val vipPayLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            LogUtil.d(
                TAG,
                "vipPayLauncher resultCode=${result.resultCode} pendingAction=$pendingVipAction"
            )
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
        AdManager.showHalfScreenAd("ad_watermark_edit_half", this)

        LogUtil.d(TAG, "initView")
        setupSaveButton()
        // 读取从水印列表弹窗传递过来的当前水印样式
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        useCustomTime =
            MMKVUtils.getBoolean("watermark_${currentWatermarkMode}_use_custom_time", false)
        LogUtil.d(TAG, "initView currentWatermarkMode=$currentWatermarkMode")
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
        restoreSimpleMarkEntry()
        initStylePanel()
        if (currentWatermarkMode == 2 || currentWatermarkMode == 9) {
            binding.itemWeather.gone()
        } else {
            binding.itemWeather.visible()
        }
    }

    // 初始化示例时间和日期文案
    private fun initPreviewSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val now = java.util.Date(currentTimeMillis)
        val time =
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(now)
        val date = WatermarkDateTimeUtils.formatDateForMode(currentWatermarkMode, now)
        val week =
            java.text.SimpleDateFormat("E", java.util.Locale.getDefault()).format(now)
        previewTimeText = time
        previewDateText = date
        previewWeekText = week
        LogUtil.d(TAG, "initPreviewSample time=$time date=$date week=$week")
    }

    // 根据水印模式计算对应布局
    private fun getLayoutResIdForWatermarkMode(mode: Int): Int {
        val templateIndex = when {
            mode in 1..8 -> mode
            mode in 9..14 -> mode - 8
            mode in 15..20 -> mode - 14
            mode in 21..26 -> mode - 20
            else -> 1
        }
        return when {
            mode in 1..8 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_1
                    2 -> R.layout.layout_watermark_2
                    3 -> R.layout.layout_watermark_3
                    4 -> R.layout.layout_watermark_4
                    5 -> R.layout.layout_watermark_5
                    6 -> R.layout.layout_watermark_6
                    7 -> R.layout.layout_watermark_7
                    8 -> R.layout.layout_watermark_8
                    else -> R.layout.layout_watermark_1
                }
            }

            mode in 9..14 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_1_1
                    2 -> R.layout.layout_watermark_1_2
                    3 -> R.layout.layout_watermark_1_3
                    4 -> R.layout.layout_watermark_1_4
                    5 -> R.layout.layout_watermark_1_5
                    6 -> R.layout.layout_watermark_1_6
                    else -> R.layout.layout_watermark_1_1
                }
            }

            else -> R.layout.layout_watermark_1
        }
    }

    // 加载当前样式对应的水印布局，并与示例数据联动
    private fun inflateDynamicWatermark() {
        val layoutResId = getLayoutResIdForWatermarkMode(currentWatermarkMode)
        LogUtil.d(
            TAG,
            "inflateDynamicWatermark mode=$currentWatermarkMode layoutResId=$layoutResId"
        )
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
        dynamicWeekView = view.findViewById(R.id.tvPreviewWeek)
        dynamicLocationView = view.findViewById(R.id.tvPreviewLocation)
        dynamicLocationIconView = view.findViewById(R.id.ivPreviewLocationIcon)
        dynamicWeatherView = view.findViewById(R.id.tvPreviewWeather)
        dynamicExtraView = view.findViewById(R.id.tvPreviewExtra)
        dynamicLatLngView = view.findViewById(R.id.tv_jw)
        dynamicAltitudeView = view.findViewById(R.id.tv_hb)
        dynamicRemarkView = view.findViewById(R.id.tvPreviewRemark) ?: view.findViewById(R.id.tv_bz)
        dynamicOtherContainer = view.findViewById(R.id.ll_other)
        dynamicLatLngContainer = view.findViewById(R.id.ll_jwd)
        dynamicAltitudeContainer = view.findViewById(R.id.ll_hb)
        dynamicRemarkContainer = view.findViewById(R.id.ll_bz)

        // 将时间和日期文案写入当前水印布局
        previewWeekPrefix = dynamicWeekView?.text?.toString()?.let { text ->
            if (text.trimStart().startsWith("/")) "/" else ""
        }.orEmpty()

        applyPreviewDateTimeToViews()
        ToolUtils.applyMainWatermarkOtherInfoAlignment(view, currentWatermarkMode)
        applyOtherInfoLeftAlignForMode(currentWatermarkMode)

        LogUtil.d(
            TAG,
            "inflateDynamicWatermark bindViews hasOther=${dynamicOtherContainer != null} " +
                    "latLngView=${dynamicLatLngView != null} altitudeView=${dynamicAltitudeView != null} " +
                    "remarkView=${dynamicRemarkView != null} weatherView=${dynamicWeatherView != null} extraView=${dynamicExtraView != null}"
        )

        applyCurrentStyleToPreview()
        updatePreviewVisibility()
    }

    private fun applyOtherInfoLeftAlignForMode(mode: Int) {
        if (mode != 2 && mode != 9) {
            return
        }

        val other = dynamicOtherContainer
        if (other == null) {
            LogUtil.d(TAG, "applyOtherInfoLeftAlignForMode skip ll_other missing mode=$mode")
            return
        }

        val paddingStartPx = (10f * resources.displayMetrics.density).roundToInt()
        other.setPaddingRelative(
            paddingStartPx,
            other.paddingTop,
            other.paddingEnd,
            other.paddingBottom
        )

        dynamicLatLngView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        dynamicAltitudeView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        dynamicRemarkView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }

        LogUtil.d(
            TAG,
            "applyOtherInfoLeftAlignForMode done mode=$mode paddingStart=$paddingStartPx " +
                    "latLngView=${dynamicLatLngView?.id} altitudeView=${dynamicAltitudeView?.id} remarkView=${dynamicRemarkView?.id}"
        )
    }

    /**
     * 初始化选项区域示例数据
     */
    private fun initOptionSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(
            currentWatermarkMode,
            java.util.Date(currentTimeMillis)
        )

        // 拍摄时间/天气/地点默认开启（满足现有默认展示逻辑）
        isShootTimeEnabled = true
        isWeatherEnabled = true
        isLocationEnabled = true
        binding.ivShootTimeIcon.setImageResource(R.drawable.tab2_icon_cantselect)
        binding.ivWeatherIcon.setImageResource(R.drawable.tab2_icon_cantselect)
        binding.ivLocationIcon.setImageResource(R.drawable.tab2_icon_cantselect)

        // 经纬度、海拔、备注默认关闭
        binding.ivLatLngIcon.isChecked = false
        binding.ivAltitudeIcon.isChecked = false
        binding.ivRemarkIcon.isChecked = false

        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime
        LogUtil.d(TAG, "initOptionSample dateTime=$dateTime")

        updatePreviewVisibility()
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
            logTag = TAG
        )
    }

    private fun applyTextColorToPreview(color: Int) {
        if (color == 0) {
            return
        }
        currentTextColor = color
        dynamicTimeView?.setTextColor(color)
        dynamicDateView?.setTextColor(color)
        dynamicWeekView?.setTextColor(color)
        dynamicLocationView?.setTextColor(color)
        dynamicLatLngView?.setTextColor(color)
        dynamicAltitudeView?.setTextColor(color)
        dynamicRemarkView?.setTextColor(color)
        setTextColorForAllTextViews(dynamicWatermarkView, color)
        LogUtil.d(TAG, "applyTextColorToPreview color=$color")
    }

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

    override fun initData() {
        LogUtil.d(TAG, "initData")
        val templateIndex = getTemplateIndex(currentWatermarkMode)
        if (templateIndex in 1..5) {
            val savedAddress =
                SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
            if (savedAddress != null) {
                lastAppliedLocationSignature =
                    buildLocationSignature(savedAddress)
                LogUtil.d(
                    TAG,
                    "initData set lastAppliedLocationSignature=$lastAppliedLocationSignature"
                )
            }
            refreshLatLngAndAltitudeOnEnter()
        } else {
            LogUtil.d(
                TAG,
                "initData skip auto refresh templateIndex=$templateIndex mode=$currentWatermarkMode"
            )
        }
    }

    override fun onResume() {
        super.onResume()
        refreshLocationFromCache("onResume", shouldAutoEnable = false)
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

        binding.tvTabContent.setOnClickListener {
            LogUtil.d(TAG, "click tvTabContent")
            switchToContentTab()
        }

        binding.tvTabStyle.setOnClickListener {
            LogUtil.d(TAG, "click tvTabStyle")
            switchToStyleTab()
        }

        binding.ivShootTimeIcon.setOnClickListener {
            // UI 要求：拍摄时间不可修改，开关固定为不可点状态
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

        // 点击“刷新”按钮，更新拍摄时间/修改时间和预览时间
        binding.tvModifyRefresh.setOnClickListener {
            val currentTimeMillis = System.currentTimeMillis()
            val now = java.util.Date(currentTimeMillis)
            val time =
                java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(now)
            val date = WatermarkDateTimeUtils.formatDateForMode(currentWatermarkMode, now)
            val week =
                java.text.SimpleDateFormat("E", java.util.Locale.getDefault()).format(now)
            val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(currentWatermarkMode, now)

            previewTimeText = time
            previewDateText = date
            previewWeekText = week
            binding.tvShootTimeValue.text = dateTime
            binding.tvModifyTimeValue.text = dateTime
            applyPreviewDateTimeToViews()

            LogUtil.d(
                TAG,
                "click tvModifyRefresh time=$time date=$date week=$week dateTime=$dateTime"
            )
            updatePreviewVisibility()
            useCustomTime = false
            markDirty("time_refresh_now")
        }

        // 点击“天气”行，跳转到天气编辑页
        binding.itemWeather.setOnClickListener {
            LogUtil.d(TAG, "click itemWeather to UpdateWeatherActivity")
            val intent = Intent(this, UpdateWeatherActivity::class.java)
            intent.putExtra(
                UpdateWeatherActivity.EXTRA_INITIAL_VALUE,
                binding.tvWeatherValue.text?.toString().orEmpty()
            )
            weatherEditLauncher.launch(intent)
        }

        // 点击“修改时间”条目弹出时间选择弹窗，仅修改“修改时间”
        binding.itemModifyTime.setOnClickListener {
            LogUtil.d(TAG, "click itemModifyTime showTimeSelectPopup")
            if (AdManager.isReviewMode()) {
                // 审核模式下直接弹出时间选择
                showTimeSelectPopup()
            } else {
                // 非审核模式下需先检查会员资格，未开通会员则跳转到会员中心，支付成功后继续弹出时间选择
                val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                LogUtil.d(TAG, "click itemModifyTime reviewMode=false isVip=$isVip")
                if (isVip) {
                    showTimeSelectPopup()
                } else {
                    pendingVipAction = VipAction.MODIFY_TIME
                    LogUtil.d(
                        TAG,
                        "click itemModifyTime not vip, launch VipShowActivity for result"
                    )
                    val intent = Intent(this, VipShowActivity::class.java).apply {
                        putExtra("vip_from", 0)
                    }
                    vipPayLauncher.launch(intent)
                }
            }
        }

        binding.itemLocation.setOnClickListener {
            LogUtil.d(TAG, "click itemLocation to ChooseLocationActivity")
            if (AdManager.isReviewMode()) {
                // 审核模式下直接跳转地点选择页
                launchChooseLocation()
            } else {
                // 非审核模式下先检查会员资格，未开通会员则跳转会员中心，支付成功后继续跳转地点选择页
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

        // 点击“经纬度”行，跳转到经纬度设置页
        binding.itemLatLng.setOnClickListener {
            LogUtil.d(TAG, "click itemLatLng to LatActivity")
            val curLocation =
                SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
            if (curLocation != null) {
                val intent = Intent(this, LatActivity::class.java).apply {
                    putExtra(
                        LatActivity.EXTRA_INITIAL_VALUE,
                        binding.tvLatLngValue.text?.toString().orEmpty()
                    )
                }
                latEditLauncher.launch(intent)
            } else {
                "请先开启定位".toast()
            }
        }


        // 点击“海拔”行，跳转到海拔设置页
        binding.itemAltitude.setOnClickListener {
            LogUtil.d(TAG, "click itemAltitude to ElevationActivity")
            val intent = Intent(this, ElevationActivity::class.java)
            // 传入当前海拔文案，便于编辑
            intent.putExtra(
                ElevationActivity.EXTRA_INITIAL_VALUE,
                binding.tvAltitudeValue.text?.toString().orEmpty()
            )
            elevationEditLauncher.launch(intent)
        }

        // 点击“备注”行，跳转到备注编辑页
        binding.itemRemark.setOnClickListener {
            LogUtil.d(TAG, "click itemRemark to RemarkActivity")
            val intent = Intent(this, RemarkActivity::class.java)
            // 传入当前备注文案，便于编辑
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
                markDirty("scale_change")
            }
        })

        binding.viewColorWhite.setOnClickListener {
            val color = ContextCompat.getColor(this, android.R.color.white)
            LogUtil.d(TAG, "click viewColorWhite")
            applyTextColorToPreview(color)
            markDirty("color_change")
        }

        binding.viewColorBlack.setOnClickListener {
            val color = ContextCompat.getColor(this, android.R.color.black)
            LogUtil.d(TAG, "click viewColorBlack")
            applyTextColorToPreview(color)
            markDirty("color_change")
        }

        binding.viewColorBlue.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_FFC13B)
            LogUtil.d(TAG, "click viewColorBlue")
            applyTextColorToPreview(color)
            markDirty("color_change")
        }

        binding.viewColorYellow.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_FF8C2A)
            LogUtil.d(TAG, "click viewColorYellow")
            applyTextColorToPreview(color)
            markDirty("color_change")
        }

        binding.viewColorGreen.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_1CCC54)
            LogUtil.d(TAG, "click viewColorGreen")
            applyTextColorToPreview(color)
            markDirty("color_change")
        }

        binding.viewColorRed.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_EA2D2D)
            LogUtil.d(TAG, "click viewColorRed")
            applyTextColorToPreview(color)
            markDirty("color_change")
        }
    }

    private fun getSimpleMarkKey(): String {
        // 不同水印id单独保存配置，避免互相覆盖
        return "simple_mark_entry_$currentWatermarkMode"
    }

    private fun saveSimpleMarkEntry() {
        val (date, time, week) = parseSaveDateTimeParts()

        val weather = binding.tvWeatherValue.text?.toString().orEmpty()
        val address = binding.tvLocationValue.text?.toString().orEmpty()
        val lat = binding.tvLatLngValue.text?.toString().orEmpty()
        val elevation = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remark = binding.tvRemarkValue.text?.toString().orEmpty()

        val weight = currentScaleProgress.toString()
        val colorS = currentTextColor.toString()

        val entry = SimpleMarkRntry(
            id = currentWatermarkMode,
            data = date,
            time = time,
            week = week,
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
        MMKVUtils.put(getSimpleMarkKey(), json)
        LogUtil.d(TAG, "saveSimpleMarkEntry mode=$currentWatermarkMode json=$json")
    }

    private fun getWatermarkConfigPrefix(): String {
        return "watermark_${currentWatermarkMode}_"
    }

    private fun saveVisibilityConfig() {
        val prefix = getWatermarkConfigPrefix()
        MMKVUtils.put("${prefix}show_shoot_time", true)
        MMKVUtils.put("${prefix}show_weather", true)
        MMKVUtils.put("${prefix}show_location", true)
        LogUtil.d(
            TAG,
            "saveVisibilityConfig mode=$currentWatermarkMode shootTime=$isShootTimeEnabled weather=$isWeatherEnabled location=$isLocationEnabled"
        )
    }

    private fun restoreVisibilityConfig() {
        val prefix = getWatermarkConfigPrefix()
        // UI 要求：拍摄时间固定显示，不允许关闭
        isShootTimeEnabled = true
        isWeatherEnabled = true
        isLocationEnabled = true

        binding.ivShootTimeIcon.setImageResource(R.drawable.tab2_icon_cantselect)
        binding.ivWeatherIcon.setImageResource(R.drawable.tab2_icon_cantselect)
        binding.ivLocationIcon.setImageResource(R.drawable.tab2_icon_cantselect)

        LogUtil.d(
            TAG,
            "restoreVisibilityConfig mode=$currentWatermarkMode shootTime=$isShootTimeEnabled weather=$isWeatherEnabled location=$isLocationEnabled"
        )
    }

    private fun parseSaveDateTimeParts(): Triple<String, String, String> {
        val dateTimeText = binding.tvModifyTimeValue.text?.toString().orEmpty()
        if (dateTimeText.isNotBlank()) {
            try {
                val parsed = WatermarkDateTimeUtils.parseDateTimeText(dateTimeText, Locale.getDefault())
                if (parsed != null) {
                    val date = WatermarkDateTimeUtils.formatDateForMode(currentWatermarkMode, parsed)
                    val time = java.text.SimpleDateFormat("HH:mm", Locale.getDefault()).format(parsed)
                    val week = java.text.SimpleDateFormat("E", Locale.getDefault()).format(parsed)
                    return Triple(date, time, week)
                }
            } catch (e: Exception) {
                LogUtil.e(
                    TAG,
                    "parseSaveDateTimeParts parse exception=${e.message} text=$dateTimeText"
                )
            }
        }

        val currentTimeMillis = System.currentTimeMillis()
        val date = WatermarkDateTimeUtils.formatDateForMode(
            currentWatermarkMode,
            java.util.Date(currentTimeMillis),
            Locale.getDefault()
        )
        val time = java.text.SimpleDateFormat("HH:mm", Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        val week = java.text.SimpleDateFormat("E", Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        return Triple(date, time, week)
    }

    private fun restoreSimpleMarkEntry() {
        val json = MMKVUtils.getString(getSimpleMarkKey())
        if (json.isNullOrBlank()) {
            LogUtil.d(
                TAG,
                "restoreSimpleMarkEntry no data for mode=$currentWatermarkMode, use defaults"
            )
            // 无单独保存的水印配置时，优先使用定位天气信息，其次使用默认占位文案
            applyWeatherAndLocationDefaultsWhenNoEntry()
            restoreVisibilityConfig()
            updatePreviewVisibility()
            return
        }
        try {
            val entry = GsonTools.fromJson(json, SimpleMarkRntry::class.java)
            if (entry == null) {
                LogUtil.d(TAG, "restoreSimpleMarkEntry parse null mode=$currentWatermarkMode")
                return
            }

            previewTimeText = entry.time
            previewDateText = WatermarkDateTimeUtils.normalizeDateTextForMode(
                currentWatermarkMode,
                entry.data
            )
            previewWeekText = entry.week

            val dateTime = "${previewDateText} ${entry.time}"
            binding.tvShootTimeValue.text = dateTime
            binding.tvModifyTimeValue.text = dateTime
            val restoredWeather = if (entry.weather.isBlank()) {
                val cachedWeather = getCachedWeatherText()
                LogUtil.d(
                    TAG,
                    "restoreSimpleMarkEntry empty weather, fallback cachedWeather=$cachedWeather"
                )
                cachedWeather
            } else {
                entry.weather
            }
            binding.tvWeatherValue.text = restoredWeather
            val rawAddress = entry.address.trim()
            val shouldFixLegacyCoordAddress =
                rawAddress.contains("纬度") && rawAddress.contains("经度") && entry.lat.isNotBlank()
            val restoredAddress = if (shouldFixLegacyCoordAddress) {
                val cachedInfo =
                    SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
                val cachedAddress = LocationHelper.formatLocationAddress(cachedInfo).trim()
                val finalAddress = if (cachedAddress.isBlank()) "请开启定位" else cachedAddress
                LogUtil.d(
                    TAG,
                    "restoreSimpleMarkEntry fix legacy coord address raw=$rawAddress lat=${entry.lat} cachedAddress=$cachedAddress final=$finalAddress"
                )
                finalAddress
            } else {
                entry.address
            }
            val displayAddress =
                if (shouldStripLocationPrefixForMode(currentWatermarkMode)) stripLocationPrefix(
                    restoredAddress
                ) else restoredAddress
            binding.tvLocationValue.text = displayAddress
            binding.tvLatLngValue.text = entry.lat
            binding.tvAltitudeValue.text = AltitudeDisplayUtils.formatDisplay(entry.elevation)
            binding.tvRemarkValue.text = if (entry.remark.isBlank()) "点击添加" else entry.remark
            latLngManuallyEdited = isLatLngManuallyEditedValue(entry.lat)

            binding.ivLatLngIcon.isChecked = entry.isLatShow
            binding.ivAltitudeIcon.isChecked = entry.isShowElevation
            binding.ivRemarkIcon.isChecked = entry.isShowRemark

            applyPreviewDateTimeToViews()

            restoreVisibilityConfig()
            val savedScale = entry.weight
            val savedColor = entry.colorS
            try {
                if (!savedScale.isNullOrBlank()) {
                    currentScaleProgress = savedScale.toInt()
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "restoreSimpleMarkEntry parse weight exception=${e.message}")
            }
            try {
                if (!savedColor.isNullOrBlank()) {
                    currentTextColor = savedColor.toInt()
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "restoreSimpleMarkEntry parse colorS exception=${e.message}")
            }

            LogUtil.d(
                TAG,
                "restoreSimpleMarkEntry success mode=$currentWatermarkMode entry=$entry scale=$currentScaleProgress color=$currentTextColor"
            )

            binding.seekWatermarkScale.progress = currentScaleProgress
            applyCurrentStyleToPreview()
            updatePreviewVisibility()
        } catch (e: Exception) {
            LogUtil.e(TAG, "restoreSimpleMarkEntry exception=${e.message}")
            e.printStackTrace()
        }
    }

    /**
     * 当当前水印样式尚未有保存记录时，使用定位天气信息或默认占位文案初始化内容
     */
    private fun applyWeatherAndLocationDefaultsWhenNoEntry() {
        // 天气优先使用 MainActivity 写入的 WEATHER_INFO
        val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
        if (!weatherJson.isNullOrBlank()) {
            try {
                val info = GsonTools.fromJson(weatherJson, WeatherInfo::class.java)
                if (info != null) {
                    val builder = StringBuilder()
                    if (!info.weather.isNullOrBlank()) {
                        builder.append(info.weather)
                    }
                    if (!info.temperature.isNullOrBlank()) {
                        if (builder.isNotEmpty()) builder.append(" ")
                        builder.append(info.temperature)
                    }
                    val weatherDisplay = builder.toString()
                    if (weatherDisplay.isNotBlank()) {
                        binding.tvWeatherValue.text = weatherDisplay
                    }
                    LogUtil.d(
                        TAG,
                        "applyWeatherAndLocationDefaultsWhenNoEntry use WEATHER_INFO weather=${info.weather} temp=${info.temperature}"
                    )
                }
            } catch (e: Exception) {
                LogUtil.e(
                    TAG,
                    "applyWeatherAndLocationDefaultsWhenNoEntry parse WEATHER_INFO exception=${e.message}"
                )
                e.printStackTrace()
            }
        } else {
            // 无天气缓存时展示“暂无”
            binding.tvWeatherValue.text = "暂无"
            LogUtil.d(
                TAG,
                "applyWeatherAndLocationDefaultsWhenNoEntry no WEATHER_INFO, use default weather=暂无"
            )
        }

        // 定位相关字段：优先使用首页缓存的定位地址、经纬度与海拔，没有则使用占位文案
        val savedAddress = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)

        if (savedAddress != null) {
            val locationText = LocationHelper.formatLocationAddress(savedAddress).trim()
            val finalLocationText = if (locationText.isBlank()) {
                LogUtil.d(
                    TAG,
                    "applyWeatherAndLocationDefaultsWhenNoEntry empty locationText, fallback placeholder provider=${savedAddress.provider} lat=${savedAddress.latitude} lng=${savedAddress.longitude}"
                )
                "请开启定位"
            } else {
                locationText
            }
            val displayLocationText =
                if (shouldStripLocationPrefixForMode(currentWatermarkMode)) stripLocationPrefix(
                    finalLocationText
                ) else finalLocationText
            binding.tvLocationValue.text = displayLocationText
            binding.tvAltitudeValue.text = AltitudeDisplayUtils.formatDisplay(savedAddress.altitude.toString())
            binding.tvLatLngValue.text = "${savedAddress.latitude}、${savedAddress.longitude}"
            latLngManuallyEdited = false
            LogUtil.d(
                TAG,
                "applyWeatherAndLocationDefaultsWhenNoEntry use LOCATION_ADDRESS=$savedAddress locationText=$finalLocationText"
            )
        } else {
            binding.tvLocationValue.text = "请开启定位"
            binding.tvAltitudeValue.text = "0米"
            binding.tvLatLngValue.text = "暂无"
            latLngManuallyEdited = false
            LogUtil.d(
                TAG,
                "applyWeatherAndLocationDefaultsWhenNoEntry no LOCATION_ADDRESS, use default location=请开启定位"
            )
        }

        // 备注默认“点击添加”
        binding.tvRemarkValue.text = "点击添加"

        updatePreviewVisibility()
    }

    private fun updatePreviewVisibility() {
        val showShootTime = true
        val showWeather = true
        val showLocation = true
        val showLatLng = binding.ivLatLngIcon.isChecked
        val showAltitude = binding.ivAltitudeIcon.isChecked
        val showRemark = binding.ivRemarkIcon.isChecked

        val weatherText = binding.tvWeatherValue.text?.toString().orEmpty()
        val locationText = binding.tvLocationValue.text?.toString().orEmpty()
        val latLngText = binding.tvLatLngValue.text?.toString().orEmpty()
        val altitudeText = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remarkText = binding.tvRemarkValue.text?.toString().orEmpty()

        // 同步天气到当前水印布局（不同模板可能使用 tvPreviewWeather 或 tvPreviewExtra 承载）
        if (showWeather) {
            applyWeatherToPreview(weatherText)
        } else {
            dynamicWeatherView?.visibility = View.GONE
            dynamicExtraView?.visibility = View.GONE
        }

        // 同步选项文案到当前水印布局
        val displayLocationText =
            if (shouldStripLocationPrefixForMode(currentWatermarkMode)) stripLocationPrefix(
                locationText
            ) else locationText
        dynamicLocationView?.text = displayLocationText
        dynamicLatLngView?.text = latLngText
        dynamicAltitudeView?.text = altitudeText
        dynamicRemarkView?.text = remarkText

        dynamicTimeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        dynamicDateView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        dynamicWeekView?.visibility = if (showShootTime) View.VISIBLE else View.GONE

        // 控制基础字段可见性：地点可关闭，经纬度/海拔/备注跟随选项
        dynamicLocationView?.visibility = if (showLocation) View.VISIBLE else View.GONE
        dynamicLocationIconView?.visibility = if (showLocation) View.VISIBLE else View.GONE
        dynamicLatLngView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 复杂布局中 ll_other/ll_jwd/ll_hb/ll_bz 的显隐控制
        dynamicLatLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        dynamicOtherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "updatePreviewVisibility shootTime=$showShootTime weather=$showWeather location=$showLocation latlng=$showLatLng altitude=$showAltitude remark=$showRemark anyExtraVisible=$anyExtraVisible"
        )
    }

    private fun applyWeatherToPreview(weatherText: String) {
        val finalWeather = if (weatherText.isBlank()) getCachedWeatherText() else weatherText

        if (dynamicWeatherView != null) {
            dynamicWeatherView?.text = "天气： $finalWeather"
            dynamicWeatherView?.visibility = View.VISIBLE
            LogUtil.d(TAG, "applyWeatherToPreview use tvPreviewWeather weather=$finalWeather")
            return
        }

        if (dynamicExtraView != null) {
            dynamicExtraView?.text = finalWeather
            dynamicExtraView?.visibility = View.VISIBLE
            LogUtil.d(TAG, "applyWeatherToPreview use tvPreviewExtra weather=$finalWeather")
            return
        }

        LogUtil.d(TAG, "applyWeatherToPreview no weather view for mode=$currentWatermarkMode")
    }

    private fun getCachedWeatherText(): String {
        val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
        if (!weatherJson.isNullOrBlank()) {
            try {
                val info = GsonTools.fromJson(weatherJson, WeatherInfo::class.java)
                if (info != null) {
                    val builder = StringBuilder()
                    if (!info.weather.isNullOrBlank()) {
                        builder.append(info.weather)
                    }
                    if (!info.temperature.isNullOrBlank()) {
                        if (builder.isNotEmpty()) builder.append(" ")
                        builder.append(info.temperature)
                    }
                    val weatherDisplay = builder.toString()
                    if (weatherDisplay.isNotBlank()) {
                        return weatherDisplay
                    }
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "getCachedWeatherText parse WEATHER_INFO exception=${e.message}")
                e.printStackTrace()
            }
        }
        return "暂无"
    }

    private fun getTemplateIndex(mode: Int): Int {
        return when {
            mode in 1..8 -> mode
            mode in 9..14 -> mode - 8
            mode in 15..20 -> mode - 14
            mode in 21..26 -> mode - 20
            else -> 1
        }
    }

    private fun refreshLatLngAndAltitudeOnEnter() {
        val locationInfo = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (locationInfo == null) {
            LogUtil.d(TAG, "refreshLatLngAndAltitudeOnEnter no LOCATION_ADDRESS")
            return
        }

        val latText = String.format(Locale.getDefault(), "%.6f", locationInfo.latitude)
        val lngText = String.format(Locale.getDefault(), "%.6f", locationInfo.longitude)
        val latLngText = "$latText、$lngText"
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

        lifecycleScope.launch {
            val elevation = withContext(Dispatchers.IO) {
                lookupElevationFromLocalJson(locationInfo)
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
                    "refreshLatLngAndAltitudeOnEnter skip auto altitude due to manual edit keep=${binding.tvAltitudeValue.text}"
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

    private fun lookupElevationFromLocalJson(info: LocationHelper.LocationInfo): Double? {
        val items = loadElevationItems()
        if (items.isEmpty()) {
            LogUtil.e(TAG, "lookupElevationFromLocalJson empty items")
            return null
        }

        val candidates = listOfNotNull(info.city, info.district, info.province)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        for (raw in candidates) {
            val key = normalizeCityName(raw)
            val match = items.firstOrNull { normalizeCityName(it.city) == key }
            if (match != null) {
                LogUtil.d(
                    TAG,
                    "lookupElevationFromLocalJson match by name raw=$raw key=$key elevation=${match.elevation}"
                )
                return match.elevation
            }
        }

        val lat = info.latitude
        val lng = info.longitude
        if (lat == 0.0 && lng == 0.0) {
            LogUtil.d(TAG, "lookupElevationFromLocalJson skip nearest due to 0,0 coords")
            return null
        }

        var best: CityElevationItem? = null
        var bestScore = Double.MAX_VALUE
        for (item in items) {
            val dLat = lat - item.latitude
            val dLng = lng - item.longitude
            val score = dLat * dLat + dLng * dLng
            if (score < bestScore) {
                bestScore = score
                best = item
            }
        }

        val nearest = best ?: return null
        val maxDelta = 1.5
        val accept =
            abs(lat - nearest.latitude) <= maxDelta && abs(lng - nearest.longitude) <= maxDelta
        if (!accept) {
            LogUtil.d(
                TAG,
                "lookupElevationFromLocalJson nearest too far city=${nearest.city} " +
                        "loc=($lat,$lng) nearest=(${nearest.latitude},${nearest.longitude}) score=$bestScore"
            )
            return null
        }

        LogUtil.d(
            TAG,
            "lookupElevationFromLocalJson match by nearest city=${nearest.city} elevation=${nearest.elevation} " +
                    "loc=($lat,$lng) nearest=(${nearest.latitude},${nearest.longitude}) score=$bestScore"
        )
        return nearest.elevation
    }

    private fun loadElevationItems(): List<CityElevationItem> {
        val cached = cachedElevationItems
        if (cached != null) return cached

        return try {
            val json = assets.open("city_elevation.json").use { input ->
                BufferedReader(InputStreamReader(input)).use { it.readText() }
            }
            val array = GsonTools.fromJson(json, Array<CityElevationItem>::class.java)
            val list = array?.toList().orEmpty()
            cachedElevationItems = list
            LogUtil.d(TAG, "loadElevationItems success size=${list.size}")
            list
        } catch (e: Exception) {
            LogUtil.e(TAG, "loadElevationItems exception=${e.message}")
            e.printStackTrace()
            emptyList()
        }
    }

    private fun normalizeCityName(name: String?): String {
        val raw = name?.trim().orEmpty()
        if (raw.isEmpty()) return ""

        var s = raw
        val suffixes = arrayOf(
            "市",
            "地区",
            "盟",
            "自治州",
            "自治县",
            "自治旗",
            "旗",
            "县",
            "区"
        )
        var changed = true
        while (changed) {
            changed = false
            for (suffix in suffixes) {
                if (s.endsWith(suffix) && s.length > suffix.length) {
                    s = s.removeSuffix(suffix).trim()
                    changed = true
                }
            }
        }
        return s
    }

    private fun notifyWatermarkConfigChanged() {
        try {
            val intent = Intent(ACTION_WATERMARK_CONFIG_CHANGED).apply {
                putExtra(EXTRA_CHANGED_WATERMARK_MODE, currentWatermarkMode)
            }
            sendBroadcast(intent)
            LogUtil.d(TAG, "notifyWatermarkConfigChanged mode=$currentWatermarkMode")
        } catch (e: Exception) {
            LogUtil.e(TAG, "notifyWatermarkConfigChanged exception=${e.message}")
        }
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
                WatermarkDateTimeUtils.datePatternForMode(currentWatermarkMode),
                java.util.Locale.getDefault()
            ).format(calendar.time)
            val selectedWeek = java.text.SimpleDateFormat(
                "E",
                java.util.Locale.getDefault()
            ).format(calendar.time)
            val selectedDateTime = java.text.SimpleDateFormat(
                WatermarkDateTimeUtils.dateTimePatternForMode(currentWatermarkMode),
                java.util.Locale.getDefault()
            ).format(calendar.time)

            previewTimeText = selectedTime
            previewDateText = selectedDate
            previewWeekText = selectedWeek
            binding.tvModifyTimeValue.text = selectedDateTime
            applyPreviewDateTimeToViews()

            LogUtil.d(
                TAG,
                "showTimeSelectPopup confirm time=$selectedTime date=$selectedDate week=$selectedWeek dateTime=$selectedDateTime"
            )
            updatePreviewVisibility()
            useCustomTime = true
            markDirty("modify_time_select")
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

}



