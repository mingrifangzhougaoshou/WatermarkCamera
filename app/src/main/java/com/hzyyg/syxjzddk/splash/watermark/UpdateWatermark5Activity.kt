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
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
import com.dream.senalib.advanced_popup.time_select.BottomDateAndTimeSelectPopup
import com.dream.senalib.advanced_popup.time_select.VisibilityConfig
import com.dream.senalib.advanced_popup.tools.quickShow
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityWatermark5Binding
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
import com.hzyyg.syxjzddk.splash.setting.ElevationActivity
import com.hzyyg.syxjzddk.splash.setting.LatActivity
import com.hzyyg.syxjzddk.splash.setting.RemarkActivity
import com.hzyyg.syxjzddk.splash.setting.UpdateWeatherActivity
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.hzyyg.syxjzddk.utils.VipHelper
import com.lxj.xpopup.XPopup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class UpdateWatermark5Activity : BaseActivity<ActivityWatermark5Binding>() {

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
    private var dynamicWeekView: TextView? = null
    private var dynamicLocationView: TextView? = null
    private var dynamicWeatherView: TextView? = null
    private var dynamicLatLngView: TextView? = null
    private var dynamicAltitudeView: TextView? = null
    private var dynamicRemarkView: TextView? = null
    private var dynamicProjectContentView: TextView? = null
    private var dynamicProjectAreaView: TextView? = null
    private var dynamicLeaderView: TextView? = null
    private var dynamicOtherContainer: View? = null
    private var dynamicLatLngContainer: View? = null
    private var dynamicAltitudeContainer: View? = null
    private var dynamicRemarkContainer: View? = null

    // 当前示例时间和养护字段文案
    private var previewTimeText: String = ""
    private var previewDateText: String = ""
    private var previewProjectContentText: String = ""
    private var previewProjectAreaText: String = ""
    private var previewLeaderText: String = ""

    // 养护字段是否在预览中展示
    private var isProjectContentEnabled: Boolean = false
    private var isProjectAreaEnabled: Boolean = false
    private var isLeaderEnabled: Boolean = false
    private var isShootTimeEnabled: Boolean = true
    private var isLocationEnabled: Boolean = true
    private var latLngManuallyEdited: Boolean = false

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

    // 样式编辑相关状态（水印缩放、颜色及当前是否为样式Tab）
    private var currentScaleProgress: Int = 50
    private var currentTextColor: Int = 0
    private var isStyleTab: Boolean = false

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
                binding.ivWeatherIcon.isChecked = true

                val cachedWeather = getCachedWeatherText()
                val prefix = "watermark_${currentWatermarkMode}_"
                val trimmedValue = value.trim()
                val isCustom = trimmedValue.isNotBlank() && trimmedValue != cachedWeather
                MMKVUtils.put("${prefix}weather_custom", isCustom)
                updatePreviewVisibility()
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
                "0m"
            } else {
                value
            }
            binding.tvAltitudeValue.text = displayText
            binding.ivAltitudeIcon.isChecked = true
            updatePreviewVisibility()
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
                    val curLocation =
                        SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
                    if (curLocation != null) {
                        val intent = Intent(this, LatActivity::class.java)
                        latEditLauncher.launch(intent)
                    } else {
                        "请先开启定位".toast()
                    }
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

    override fun initView() {
        AdManager.showHalfScreenAd("ad_watermark_edit_half",this)

        LogUtil.d(TAG, "initView start")
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        LogUtil.d(TAG, "initView currentWatermarkMode=$currentWatermarkMode")
        initPreviewSample()
        inflatePreviewWatermark()
        initOptionSample()
        restoreSimpleMarkStyle()
        initStylePanel()
    }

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

    private fun inflatePreviewWatermark() {
        val layoutResId = getLayoutResIdForWatermarkMode(currentWatermarkMode)
        LogUtil.d(
            TAG,
            "inflatePreviewWatermark mode=$currentWatermarkMode layoutResId=$layoutResId"
        )
        val container = binding.flDynamicWatermark
        container.removeAllViews()
        val view = layoutInflater.inflate(layoutResId, container, false)
        // 修复：id=26 预览区域存在 HorizontalScrollView，使用 WRAP_CONTENT 会被长文本撑宽导致宽度变化。
        // 对 id=26 优先复用 XML 里定义的固定宽度，确保预览宽度稳定。
        if (currentWatermarkMode == 26) {
            val xmlLp = view.layoutParams as? android.widget.FrameLayout.LayoutParams
            val lp = xmlLp ?: android.widget.FrameLayout.LayoutParams(
                view.layoutParams?.width ?: ViewGroup.LayoutParams.WRAP_CONTENT,
                view.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.gravity = Gravity.CENTER
            container.addView(view, lp)
            LogUtil.d(
                TAG,
                "inflatePreviewWatermark(fixedWidth) mode=$currentWatermarkMode lpWidth=${lp.width} lpHeight=${lp.height} layoutResId=$layoutResId"
            )
        } else {
            val layoutParams = android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER
            }
            container.addView(view, layoutParams)
        }

        dynamicWatermarkView = view
        dynamicTimeView = view.findViewById(R.id.tvPreviewTime)
        dynamicDateView = view.findViewById(R.id.tvPreviewDate)
        dynamicWeekView = view.findViewById(R.id.tvPreviewWeek)
        dynamicLocationView = view.findViewById(R.id.tvPreviewLocation)
        dynamicWeatherView = view.findViewById(R.id.tvPreviewWeather)
        dynamicLatLngView = view.findViewById(R.id.tv_jw)
        dynamicAltitudeView = view.findViewById(R.id.tv_hb)
        dynamicRemarkView = view.findViewById(R.id.tv_bz)
        dynamicProjectContentView = view.findViewById(R.id.tvHeaderTitle) ?: view.findViewById(R.id.tv_name)
        dynamicProjectAreaView = view.findViewById(R.id.tvPreviewArea) ?: view.findViewById(R.id.tvPreviewExtra)
        dynamicLeaderView = view.findViewById(R.id.tvPreviewContent) ?: view.findViewById(R.id.tvPreviewLeader)
        dynamicOtherContainer = view.findViewById(R.id.ll_other)
        dynamicLatLngContainer = view.findViewById(R.id.ll_jwd)
        dynamicAltitudeContainer = view.findViewById(R.id.ll_hb)
        dynamicRemarkContainer = view.findViewById(R.id.ll_bz)

        applyPreviewDateTimeToViews()

        LogUtil.d(
            TAG,
            "inflatePreviewWatermark bindViews hasOther=${dynamicOtherContainer != null} " +
                    "latLngView=${dynamicLatLngView != null} altitudeView=${dynamicAltitudeView != null} " +
                    "remarkView=${dynamicRemarkView != null} projectContentView=${dynamicProjectContentView != null} " +
                    "projectAreaView=${dynamicProjectAreaView != null} leaderView=${dynamicLeaderView != null}"
        )

        updatePreviewVisibility()
    }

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
        previewProjectContentText = ""
        previewProjectAreaText = ""
        previewLeaderText = ""
        LogUtil.d(TAG, "initPreviewSample time=$time date=$date")
    }

    private fun applyPreviewDateTimeToViews() {
        dynamicTimeView?.text = previewTimeText

        val weekView =
            dynamicWeekView ?: dynamicWatermarkView?.findViewById<TextView?>(R.id.tvPreviewWeek)
        if (weekView != null) {
            val normalized = WatermarkDateTimeUtils.normalizeDateAndWeek(
                dateText = previewDateText,
                weekText = "",
                locale = java.util.Locale.getDefault()
            )
            dynamicDateView?.text = normalized.date
            weekView.text = normalized.week
        } else {
            dynamicDateView?.text = previewDateText
        }
    }

    private fun initOptionSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(
            currentWatermarkMode,
            java.util.Date(currentTimeMillis)
        )

        // 经纬度、海拔、备注默认关闭；天气默认开启（mode=26 默认关闭，满足“检查项目/日期/检查人/地点”初始展示）
        binding.ivWeatherIcon.isChecked = currentWatermarkMode != 26
        binding.ivLatLngIcon.isChecked = false
        binding.ivAltitudeIcon.isChecked = false
        binding.ivRemarkIcon.isChecked = false

        isProjectContentEnabled = false
        isProjectAreaEnabled = false
        isLeaderEnabled = false
        binding.ivProjectContentIcon.isChecked = false
        binding.ivProjectAreaIcon.isChecked = false
        binding.ivLeaderIcon.isChecked = false

        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime
        LogUtil.d(TAG, "initOptionSample dateTime=$dateTime")

        if (currentWatermarkMode == 26) {
            isProjectContentEnabled = true
            binding.ivProjectContentIcon.isChecked = true
            binding.ivProjectContentIcon.isEnabled = true

            isLeaderEnabled = true
            binding.ivLeaderIcon.isChecked = true
            binding.ivLeaderIcon.isEnabled = true

            LogUtil.d(TAG, "initOptionSample default for mode=26 maintain core enabled but closable")
        }

        restoreWatermarkConfig()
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

        lifecycleScope.launch {
            val elevation = withContext(Dispatchers.IO) {
                LocationHelper.lookupElevationFromLocalJson(this@UpdateWatermark5Activity, locationInfo)
            }
            if (elevation == null) {
                LogUtil.d(
                    TAG,
                    "refreshLatLngAndAltitudeOnEnter elevation not found, keep=${binding.tvAltitudeValue.text}"
                )
                return@launch
            }

            val elevationText = "${elevation.roundToInt()}"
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

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")
        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack finish Watermark5Activity")
            finish()
        }

        binding.tvsave.setOnClickListener {
            LogUtil.d(TAG, "click tvsave ignored, auto save is enabled")
        }

        binding.tvTabContent.setOnClickListener {
            LogUtil.d(TAG, "click tvTabContent")
            switchToContentTab()
        }

        binding.ivShootTimeIcon.setOnClickListener {
            if (currentWatermarkMode != 26) {
                LogUtil.d(TAG, "click ivShootTimeIcon ignored mode=$currentWatermarkMode")
                return@setOnClickListener
            }
            isShootTimeEnabled = !isShootTimeEnabled
            applyShootTimeAndLocationToggleUi(from = "toggleShootTime")
            updatePreviewVisibility()
            LogUtil.d(TAG, "click ivShootTimeIcon toggle isShootTimeEnabled=$isShootTimeEnabled")
        }

        binding.ivWeatherIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivWeatherIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }

        binding.ivLocationIcon.setOnClickListener {
            if (currentWatermarkMode != 26) {
                LogUtil.d(TAG, "click ivLocationIcon ignored mode=$currentWatermarkMode")
                return@setOnClickListener
            }
            isLocationEnabled = !isLocationEnabled
            applyShootTimeAndLocationToggleUi(from = "toggleLocation")
            updatePreviewVisibility()
            LogUtil.d(TAG, "click ivLocationIcon toggle isLocationEnabled=$isLocationEnabled")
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

        binding.tvTabStyle.setOnClickListener {
            LogUtil.d(TAG, "click tvTabStyle")
            switchToStyleTab()
        }

        binding.tvModifyRefresh.setOnClickListener {
            val currentTimeMillis = System.currentTimeMillis()
            val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(
                currentWatermarkMode,
                java.util.Date(currentTimeMillis)
            )
            binding.tvModifyTimeValue.text = dateTime
            LogUtil.d(TAG, "click tvModifyRefresh newTime=$dateTime")
        }

        binding.itemWeather.setOnClickListener {
            LogUtil.d(TAG, "click itemWeather ignore, fixed enabled")
            val intent = Intent(this, UpdateWeatherActivity::class.java)
            intent.putExtra(
                UpdateWeatherActivity.EXTRA_INITIAL_VALUE,
                binding.tvWeatherValue.text?.toString().orEmpty()
            )
            weatherEditLauncher.launch(intent)
        }

        binding.itemLocation.setOnClickListener {
            LogUtil.d(TAG, "click itemLocation ignore, fixed enabled")
            if (AdManager.isReviewMode()) {
                val curLocation =
                    SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
                if (curLocation != null) {
                    val intent = Intent(this, LatActivity::class.java)
                    latEditLauncher.launch(intent)
                } else {
                    "请先开启定位".toast()
                }
            } else {
                val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                LogUtil.d(TAG, "click itemLocation reviewMode=false isVip=$isVip")
                if (isVip) {
                    val curLocation =
                        SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
                    if (curLocation != null) {
                        val intent = Intent(this, LatActivity::class.java)
                        latEditLauncher.launch(intent)
                    } else {
                        "请先开启定位".toast()
                    }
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


        binding.ivProjectContentIcon.setOnCheckedChangeListener { _, isChecked ->
            isProjectContentEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectContentIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemProjectContent.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectContent")
            val title = if (currentWatermarkMode == 26) "检查项目" else "养护项目"
            showMaintainFieldInputDialog(title) { value ->
                previewProjectContentText = value
                binding.tvProjectContentValue.text = if (value.isBlank()) "点击添加" else value
                applyProjectContentToPreview()
                // 添加内容时自动打开开关
                binding.ivProjectContentIcon.isChecked = true
            }
        }

        binding.ivProjectAreaIcon.setOnCheckedChangeListener { _, isChecked ->
            isProjectAreaEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectAreaIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemProjectArea.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectArea")
            showMaintainFieldInputDialog("养护区域") { value ->
                previewProjectAreaText = value
                binding.tvProjectAreaValue.text = if (value.isBlank()) "点击添加" else value
                applyProjectAreaToPreview()
                // 添加内容时自动打开开关
                binding.ivProjectAreaIcon.isChecked = true
            }
        }

        binding.ivLeaderIcon.setOnCheckedChangeListener { _, isChecked ->
            isLeaderEnabled = isChecked
            LogUtil.d(TAG, "check ivLeaderIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemLeader.setOnClickListener {
            LogUtil.d(TAG, "click itemLeader")
            val title = if (currentWatermarkMode == 26) "检查人" else "养护人"
            showMaintainFieldInputDialog(title) { value ->
                previewLeaderText = value
                binding.tvLeaderValue.text = if (value.isBlank()) "点击添加" else value
                applyLeaderToPreview()
                // 添加内容时自动打开开关
                binding.ivLeaderIcon.isChecked = true
            }
        }

        // 水印缩放进度监听
        binding.seekWatermarkScale.setOnSeekBarChangeListener(object :
            SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                currentScaleProgress = progress
                applyScaleToPreview(progress)
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {
            }

            override fun onStopTrackingTouch(seekBar: SeekBar?) {
                LogUtil.d(
                    TAG,
                    "seekWatermarkScale stop progress=$currentScaleProgress 仅更新预览不保存"
                )
            }
        })

        // 颜色选择点击事件
        binding.viewColorWhite.setOnClickListener {
            val color = ContextCompat.getColor(this, android.R.color.white)
            LogUtil.d(TAG, "click viewColorWhite 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
        }

        binding.viewColorBlack.setOnClickListener {
            val color = ContextCompat.getColor(this, android.R.color.black)
            LogUtil.d(TAG, "click viewColorBlack 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
        }

        binding.viewColorBlue.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_288DFF)
            LogUtil.d(TAG, "click viewColorBlue 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
        }

        binding.viewColorYellow.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_FF8C2A)
            LogUtil.d(TAG, "click viewColorYellow 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
        }

        binding.viewColorGreen.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_1CCC54)
            LogUtil.d(TAG, "click viewColorGreen 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
        }

        binding.viewColorRed.setOnClickListener {
            val color = ContextCompat.getColor(this, R.color.color_EA2D2D)
            LogUtil.d(TAG, "click viewColorRed 仅更新预览颜色不保存")
            applyTextColorToPreview(color)
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    private fun updatePreviewVisibility() {
        val showShootTime = if (currentWatermarkMode == 26) isShootTimeEnabled else true
        val showWeather = binding.ivWeatherIcon.isChecked
        val showLocation = if (currentWatermarkMode == 26) isLocationEnabled else true
        val showLatLng = binding.ivLatLngIcon.isChecked
        val showAltitude = binding.ivAltitudeIcon.isChecked
        val showRemark = binding.ivRemarkIcon.isChecked
        val showProjectContent = isProjectContentEnabled
        val showProjectArea = isProjectAreaEnabled
        val showLeader = isLeaderEnabled

        val locationText = binding.tvLocationValue.text?.toString().orEmpty()
        val weatherText = binding.tvWeatherValue.text?.toString().orEmpty()
        val latLngText = binding.tvLatLngValue.text?.toString().orEmpty()
        val altitudeText = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remarkText = binding.tvRemarkValue.text?.toString().orEmpty()
        val placeholder = "请输入内容"

        applyPreviewDateTimeToViews()

        val latPrefixCn = "经纬度："
        val latPrefixEn = "经纬度:"
        val altitudePrefixCn = "海拔："
        val altitudePrefixEn = "海拔:"
        val remarkPrefixCn = "备注："
        val remarkPrefixEn = "备注:"

        fun stripDualPrefix(raw: String, cn: String, en: String): String {
            val t = raw.trim()
            if (t.isBlank()) return t
            return t.removePrefix(cn).removePrefix(en).trimStart()
        }

        val hasLatLngLabel = dynamicLatLngView?.id == R.id.tv_jw
        val hasAltitudeLabel = dynamicAltitudeView?.id == R.id.tv_hb
        val hasRemarkLabel = dynamicRemarkView?.id == R.id.tv_bz

        // 统一为预览文案添加前缀（若预览模板为「标签+值」两列，则 value 不再重复写前缀）
        dynamicLocationView?.text = "地点： $locationText"
        val finalWeatherText = weatherText.ifBlank { placeholder }
        dynamicWeatherView?.text =
            if (finalWeatherText.startsWith("天气：")) finalWeatherText else "天气： $finalWeatherText"
        val finalLatLngText = latLngText.ifBlank { placeholder }.trim()
        dynamicLatLngView?.text = if (hasLatLngLabel) {
            stripDualPrefix(finalLatLngText, latPrefixCn, latPrefixEn).ifBlank { placeholder }
        } else {
            when {
                finalLatLngText.startsWith(latPrefixCn) || finalLatLngText.startsWith(latPrefixEn) -> finalLatLngText
                else -> "$latPrefixCn $finalLatLngText"
            }
        }

        val finalAltitudeText = altitudeText.ifBlank { placeholder }.trim()
        dynamicAltitudeView?.text = if (hasAltitudeLabel) {
            stripDualPrefix(finalAltitudeText, altitudePrefixCn, altitudePrefixEn).ifBlank { placeholder }
        } else {
            when {
                finalAltitudeText.startsWith(altitudePrefixCn) || finalAltitudeText.startsWith(altitudePrefixEn) -> finalAltitudeText
                else -> "$altitudePrefixCn $finalAltitudeText"
            }
        }

        val normalizedRemarkText = remarkText
            .trim()
            .takeIf { it.isNotBlank() && it != "点击添加" && it != "请输入备注" }
            .orEmpty()
        val finalRemarkText = normalizedRemarkText.ifBlank { placeholder }.trim()
        dynamicRemarkView?.text = if (hasRemarkLabel) {
            stripDualPrefix(finalRemarkText, remarkPrefixCn, remarkPrefixEn).ifBlank { placeholder }
        } else {
            when {
                finalRemarkText.startsWith(remarkPrefixCn) || finalRemarkText.startsWith(remarkPrefixEn) -> finalRemarkText
                else -> "$remarkPrefixCn $finalRemarkText"
            }
        }

        val weekView =
            dynamicWeekView ?: dynamicWatermarkView?.findViewById<TextView?>(R.id.tvPreviewWeek)
        val timeRow = dynamicTimeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        }
        dynamicTimeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        dynamicDateView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        weekView?.visibility = if (showShootTime) View.VISIBLE else View.GONE

        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()

        dynamicLocationView?.visibility = if (showLocation) View.VISIBLE else View.GONE
        dynamicWeatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE
        dynamicLatLngView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        dynamicLatLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        dynamicProjectContentView?.visibility =
            if (showProjectContent && dynamicProjectContentView != null) View.VISIBLE else View.GONE
        dynamicProjectAreaView?.visibility =
            if (showProjectArea && dynamicProjectAreaView != null) View.VISIBLE else View.GONE
        dynamicLeaderView?.visibility =
            if (showLeader && dynamicLeaderView != null) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        dynamicOtherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "updatePreviewVisibility time=$showShootTime location=$showLocation weather=$showWeather latlng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "content=$showProjectContent area=$showProjectArea leader=$showLeader anyExtraVisible=$anyExtraVisible " +
                    "labels lat=$hasLatLngLabel altitude=$hasAltitudeLabel remark=$hasRemarkLabel week=${weekView != null} mode=$currentWatermarkMode"
        )
    }

    private fun applyShootTimeAndLocationToggleUi(from: String) {
        if (currentWatermarkMode != 26) {
            binding.ivShootTimeIcon.setImageResource(R.drawable.icon_xx_none)
            binding.ivLocationIcon.setImageResource(R.drawable.icon_xx_none)
            binding.ivShootTimeIcon.isEnabled = false
            binding.ivLocationIcon.isEnabled = false
            isShootTimeEnabled = true
            isLocationEnabled = true
            LogUtil.d(TAG, "applyShootTimeAndLocationToggleUi skip mode=$currentWatermarkMode from=$from")
            return
        }

        binding.ivShootTimeIcon.setImageResource(if (isShootTimeEnabled) R.drawable.icon_xx_select else R.drawable.icon_xx_unselect)
        binding.ivLocationIcon.setImageResource(if (isLocationEnabled) R.drawable.icon_xx_select else R.drawable.icon_xx_unselect)
        binding.ivShootTimeIcon.isEnabled = true
        binding.ivLocationIcon.isEnabled = true
        LogUtil.d(TAG, "applyShootTimeAndLocationToggleUi from=$from shootTime=$isShootTimeEnabled location=$isLocationEnabled")
    }

    private fun saveWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"
        MMKVUtils.put("${prefix}show_shoot_time", isShootTimeEnabled)
        MMKVUtils.put("${prefix}show_weather", binding.ivWeatherIcon.isChecked)
        MMKVUtils.put("${prefix}show_location", isLocationEnabled)
        MMKVUtils.put("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        MMKVUtils.put("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        MMKVUtils.put("${prefix}show_remark", binding.ivRemarkIcon.isChecked)
        MMKVUtils.put("${prefix}enable_project_content", isProjectContentEnabled)
        MMKVUtils.put("${prefix}enable_project_area", isProjectAreaEnabled)
        MMKVUtils.put("${prefix}enable_leader", isLeaderEnabled)
        MMKVUtils.put("${prefix}project_content", previewProjectContentText)
        MMKVUtils.put("${prefix}project_area", previewProjectAreaText)
        MMKVUtils.put("${prefix}leader", previewLeaderText)
        val weatherCustom = MMKVUtils.getBoolean("${prefix}weather_custom", false)
        val weatherValue = binding.tvWeatherValue.text?.toString().orEmpty().trim()
        MMKVUtils.put("${prefix}weather_value", if (weatherCustom) weatherValue else "")
        MMKVUtils.put("${prefix}location_value", binding.tvLocationValue.text?.toString().orEmpty())
        MMKVUtils.put("${prefix}latlng_value", binding.tvLatLngValue.text?.toString().orEmpty())
        MMKVUtils.put("${prefix}altitude_value", binding.tvAltitudeValue.text?.toString().orEmpty())
        MMKVUtils.put("${prefix}remark_value", binding.tvRemarkValue.text?.toString().orEmpty())
        LogUtil.d(TAG, "saveWatermarkConfig mode=$currentWatermarkMode shootTime=$isShootTimeEnabled location=$isLocationEnabled")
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
                if (info.weather.isNotBlank()) {
                    builder.append(info.weather)
                }
                if (info.temperature.isNotBlank()) {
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

    private fun restoreWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"

        val savedShowShootTime =
            MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val savedShowWeather =
            MMKVUtils.getBoolean("${prefix}show_weather", binding.ivWeatherIcon.isChecked)
        val savedShowLocation =
            MMKVUtils.getBoolean("${prefix}show_location", true)
        val savedShowLatLng =
            MMKVUtils.getBoolean("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        val savedShowAltitude =
            MMKVUtils.getBoolean("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        val savedShowRemark =
            MMKVUtils.getBoolean("${prefix}show_remark", binding.ivRemarkIcon.isChecked)

        isShootTimeEnabled = savedShowShootTime
        binding.ivWeatherIcon.isChecked = savedShowWeather
        isLocationEnabled = savedShowLocation
        binding.ivLatLngIcon.isChecked = savedShowLatLng
        binding.ivAltitudeIcon.isChecked = savedShowAltitude
        binding.ivRemarkIcon.isChecked = savedShowRemark

        val savedProjectContentEnabled =
            MMKVUtils.getBoolean("${prefix}enable_project_content", isProjectContentEnabled)
        val savedProjectAreaEnabled =
            MMKVUtils.getBoolean("${prefix}enable_project_area", isProjectAreaEnabled)
        val savedLeaderEnabled =
            MMKVUtils.getBoolean("${prefix}enable_leader", isLeaderEnabled)

        isProjectContentEnabled = savedProjectContentEnabled
        isProjectAreaEnabled = savedProjectAreaEnabled
        isLeaderEnabled = savedLeaderEnabled
        binding.ivProjectContentIcon.isChecked = savedProjectContentEnabled
        binding.ivProjectAreaIcon.isChecked = savedProjectAreaEnabled
        binding.ivLeaderIcon.isChecked = savedLeaderEnabled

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

        val savedWeatherValue = MMKVUtils.getString("${prefix}weather_value").orEmpty().trim()
        if (MMKVUtils.getBoolean("${prefix}weather_custom", false) && savedWeatherValue.isNotBlank()) {
            binding.tvWeatherValue.text = savedWeatherValue
        } else {
            val cachedWeather = getCachedWeatherText()
            val displayWeather = if (cachedWeather.isNotBlank()) cachedWeather else "暂无"
            binding.tvWeatherValue.text = displayWeather
        }
        MMKVUtils.getString("${prefix}location_value")?.let { if (it.isNotBlank()) binding.tvLocationValue.text = it }
        MMKVUtils.getString("${prefix}latlng_value")?.let { if (it.isNotBlank()) binding.tvLatLngValue.text = it }
        latLngManuallyEdited =
            isLatLngManuallyEditedValue(binding.tvLatLngValue.text?.toString().orEmpty())
        MMKVUtils.getString("${prefix}altitude_value")?.let { if (it.isNotBlank()) binding.tvAltitudeValue.text = it }
        MMKVUtils.getString("${prefix}remark_value")?.let { if (it.isNotBlank()) binding.tvRemarkValue.text = it }

        if (currentWatermarkMode == 26) {
            // mode=26：允许所有开关关闭
            binding.ivProjectContentIcon.isEnabled = true
            binding.ivLeaderIcon.isEnabled = true
        }

        applyShootTimeAndLocationToggleUi(from = "restoreWatermarkConfig")

        LogUtil.d(
            TAG,
            "restoreWatermarkConfig mode=$currentWatermarkMode showShootTime=$savedShowShootTime showLocation=$savedShowLocation " +
                    "showWeather=$savedShowWeather showLatLng=$savedShowLatLng " +
                    "showAltitude=$savedShowAltitude showRemark=$savedShowRemark " +
                    "contentEnabled=$savedProjectContentEnabled areaEnabled=$savedProjectAreaEnabled leaderEnabled=$savedLeaderEnabled"
        )

        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()
        updatePreviewVisibility()
    }

    private fun showMaintainFieldInputDialog(
        title: String,
        onConfirm: (String) -> Unit,
    ) {
        XPopup.Builder(this)
            .autoOpenSoftInput(true)
            .dismissOnBackPressed(true)
            .dismissOnTouchOutside(true)
            .asInputConfirm(title, "") { text ->
                val value = text.trim()
                LogUtil.d(TAG, "showMaintainFieldInputDialog title=$title value=$value")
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
        val placeholder = "请输入内容"
        if (currentWatermarkMode == 26 && previewProjectContentText.isBlank()) {
            // 主水印 3-6：未编辑前保持模板默认文案（如“检查项目”），避免首屏变成“请输入内容”
            return
        }
        val value = previewProjectContentText.ifBlank { placeholder }
        // mode=26 模板标题栏控件承载“检查项目/养护项目”类内容，直接展示内容，避免重复前缀
        dynamicProjectContentView?.text = if (currentWatermarkMode == 26) value else "养护项目： $value"
    }

    private fun applyProjectAreaToPreview() {
        if (dynamicProjectAreaView == null) {
            return
        }
        val value = previewProjectAreaText.trim()
        if (value.isBlank()) {
            // 未编辑时保持模板默认文案
            return
        }
        dynamicProjectAreaView?.text = "养护区域： $value"
    }

    private fun applyLeaderToPreview() {
        if (dynamicLeaderView == null) {
            return
        }
        val placeholder = "请输入内容"
        if (currentWatermarkMode == 26 && previewLeaderText.isBlank()) {
            // 主水印 3-6：未编辑前保持模板默认文案（如“检查人：请输入检查人”），避免首屏变成“检查人： 请输入内容”
            return
        }
        val value = previewLeaderText.ifBlank { placeholder }
        val prefix = if (currentWatermarkMode == 26) "检查人：" else "养护人："
        dynamicLeaderView?.text = "$prefix $value"
    }

    // 初始化样式面板默认值
    private fun initStylePanel() {
        if (currentScaleProgress <= 0) {
            currentScaleProgress = 50
        }
        binding.seekWatermarkScale.progress = currentScaleProgress
        applyCurrentStyleToPreview()
        LogUtil.d(
            TAG,
            "initStylePanel mode=$currentWatermarkMode progress=$currentScaleProgress color=$currentTextColor"
        )
    }

    // 将当前样式状态应用到预览
    private fun applyCurrentStyleToPreview() {
        applyScaleToPreview(currentScaleProgress)
        applyTextColorToPreview(currentTextColor)
    }

    // 根据进度条缩放水印整体
    private fun applyScaleToPreview(progress: Int) {
        ToolUtils.applyWatermarkScale(dynamicWatermarkView, progress, logTag = TAG)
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
        dynamicLatLngView?.setTextColor(color)
        dynamicAltitudeView?.setTextColor(color)
        dynamicRemarkView?.setTextColor(color)
        dynamicProjectContentView?.setTextColor(color)
        dynamicProjectAreaView?.setTextColor(color)
        dynamicLeaderView?.setTextColor(color)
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
        val selectedColor = ContextCompat.getColor(this, R.color.color_FFC13B)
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
        val selectedColor = ContextCompat.getColor(this, R.color.color_FFC13B)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabContent.setTextColor(normalColor)
        binding.tvTabStyle.setTextColor(selectedColor)
        binding.optionsContainer.visibility = View.GONE
        binding.styleOptionsContainer.visibility = View.VISIBLE
        LogUtil.d(TAG, "switchToStyleTab")
    }

    // 生成当前模式对应的简单水印样式存储Key
    private fun getSimpleMarkKey(): String {
        return "simple_mark_style_mode_$currentWatermarkMode"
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
     * 弹出时间选择弹窗
     */
    private fun showTimeSelectPopup(isShootTime: Boolean = false) {
        val config = VisibilityConfig().apply {
            isShowSecond = false
        }
        val pop = BottomDateAndTimeSelectPopup(this, config)
        pop.setBaseColor("#0C73E0")
        pop.setTaniVisibility(true)
        pop.setOnConfirmClickListener { year, month, day, hour, min, second ->
            val calendar = Calendar.getInstance()
            calendar.set(Calendar.YEAR, year)
            calendar.set(Calendar.MONTH, month - 1)
            calendar.set(Calendar.DAY_OF_MONTH, day)
            calendar.set(Calendar.HOUR_OF_DAY, hour)
            calendar.set(Calendar.MINUTE, min)
            calendar.set(Calendar.SECOND, 0)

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

            if (isShootTime) {
                binding.tvShootTimeValue.text = selectedDateTime
                // 拍摄时间通常不直接同步到预览中的动态时间，动态时间通常显示的是当前时间或“修改时间”
            } else {
                previewTimeText = selectedTime
                previewDateText = selectedDate
                binding.tvModifyTimeValue.text = selectedDateTime
                applyPreviewDateTimeToViews()
            }

            LogUtil.d(
                TAG,
                "showTimeSelectPopup confirm isShootTime=$isShootTime time=$selectedTime date=$selectedDate dateTime=$selectedDateTime"
            )
            updatePreviewVisibility()
        }
        pop.quickShow(this)
    }

    override fun onPause() {
        try {
            saveSimpleMarkStyle()
            saveWatermarkConfig()
            LogUtil.d(TAG, "onPause auto save success mode=$currentWatermarkMode")
        } catch (e: Exception) {
            LogUtil.e(TAG, "onPause auto save exception=${e.message}")
        }
        super.onPause()
    }
}

