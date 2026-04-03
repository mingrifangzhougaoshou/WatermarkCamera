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
import com.dream.senalib.advanced_popup.tools.quickShow
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityWatermark42Binding
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
import com.hzyyg.syxjzddk.pop.WatermarkTimePickerPopup
import com.hzyyg.syxjzddk.splash.setting.ElevationActivity
import com.hzyyg.syxjzddk.splash.setting.LatActivity
import com.hzyyg.syxjzddk.splash.setting.RemarkActivity
import com.hzyyg.syxjzddk.splash.setting.UpdateWeatherActivity
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.splash.location.ChooseLocationActivity
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.VipHelper
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.lxj.xpopup.XPopup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

class UpdateWatermark42Activity : BaseActivity<ActivityWatermark42Binding>() {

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
    private var dynamicTitleView: TextView? = null
    private var dynamicOtherContainer: View? = null
    private var dynamicLatLngContainer: View? = null
    private var dynamicAltitudeContainer: View? = null
    private var dynamicRemarkContainer: View? = null
    private var dynamicHeaderView: View? = null

    // 当前示例时间和检查字段文案
    private var previewTimeText: String = ""
    private var previewDateText: String = ""
    private var previewProjectContentText: String = ""
    private var previewProjectAreaText: String = ""
    private var previewLeaderText: String = ""
    private var previewTitleText: String = "消防检查"

    // 检查字段是否在预览中展示
    private var isProjectContentEnabled: Boolean = false
    private var isProjectAreaEnabled: Boolean = false
    private var isLeaderEnabled: Boolean = false
    private var isTitleEnabled: Boolean = true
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

    // 样式编辑相关状态
    private var currentScaleProgress: Int = 50
    private var currentTextColor: Int = 0
    private var isStyleTab: Boolean = false

    private val locationEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            LogUtil.d(TAG, "locationEditLauncher resultCode=${result.resultCode}")
            refreshLocationFromCache(shouldAutoEnable = true, from = "locationEditLauncher")
        }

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
                // 仅更新天气文案，不自动开启展示；是否显示由“天气开关”决定
                val isWeatherEnabled = binding.ivWeatherIcon.isChecked
                LogUtil.d(TAG, "weatherEditLauncher apply text only, isWeatherEnabled=$isWeatherEnabled")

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
            val normalized = value
                .trim()
                .removePrefix("经纬度：")
                .removePrefix("经纬度:")
                .trimStart()
            if (normalized.isNotBlank()) {
                binding.tvLatLngValue.text = normalized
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
            val normalized = value
                .trim()
                .removePrefix("海拔：")
                .removePrefix("海拔:")
                .trimStart()
            val displayText = if (normalized.isBlank()) {
                "0米"
            } else {
                normalized
            }
            binding.tvAltitudeValue.text = AltitudeDisplayUtils.formatDisplay(displayText)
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
            val normalized = value
                .trim()
                .removePrefix("备注：")
                .removePrefix("备注:")
                .trimStart()
            val displayText = if (normalized.isBlank()) {
                "点击添加"
            } else {
                normalized
            }
            binding.tvRemarkValue.text = displayText
            binding.ivRemarkIcon.isChecked = normalized.isNotBlank()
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

    override fun initView() {
        AdManager.showHalfScreenAd("ad_watermark_edit_half",this)

        LogUtil.d(TAG, "initView start")
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        LogUtil.d(TAG, "initView currentWatermarkMode=$currentWatermarkMode")
        initPreviewSample()
        inflatePreviewWatermark()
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

    override fun onResume() {
        super.onResume()
        refreshLocationFromCache(shouldAutoEnable = false, from = "onResume")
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
        LogUtil.d(TAG, "inflatePreviewWatermark mode=$currentWatermarkMode layoutResId=$layoutResId")
        val container = binding.flDynamicWatermark
        container.removeAllViews()
        val view = layoutInflater.inflate(layoutResId, container, false)
        // 修复：id=23/24/25 在预览区域存在 HorizontalScrollView，使用 WRAP_CONTENT 会被长文本撑宽。
        // 对 id=23/24/25 优先复用 XML 里定义的固定宽度，避免开关切换时宽度抖动。
        if (currentWatermarkMode == 23 || currentWatermarkMode == 24 || currentWatermarkMode == 25) {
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
        dynamicWeatherView = view.findViewById(R.id.tvPreviewWeather) ?: view.findViewById(R.id.tvPreviewExtra)
        dynamicLatLngView = view.findViewById(R.id.tv_jw)
        dynamicAltitudeView = view.findViewById(R.id.tv_hb)
        dynamicRemarkView = view.findViewById(R.id.tv_bz)
        dynamicProjectContentView = view.findViewById(R.id.tvPreviewNo)
        dynamicProjectAreaView = view.findViewById(R.id.tvPreviewArea)
        dynamicLeaderView = view.findViewById(R.id.tvPreviewContent)
        dynamicTitleView = view.findViewById(R.id.tvHeaderTitle)
        if (dynamicTitleView == null) {
            // 兼容 layout_watermark_3_4 的标题结构
            dynamicTitleView = view.findViewById(R.id.tv_name)
        }
        dynamicHeaderView = dynamicTitleView?.parent as? View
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
                "remarkView=${dynamicRemarkView != null} projectContentView=${dynamicProjectContentView != null} " +
                "projectAreaView=${dynamicProjectAreaView != null} leaderView=${dynamicLeaderView != null}"
        )

        updatePreviewVisibility()
    }

    private fun initPreviewSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val now = java.util.Date(currentTimeMillis)
        val time =
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(now)
        val date = WatermarkDateTimeUtils.formatDateWithWeekForMode(currentWatermarkMode, now)
        previewTimeText = time
        previewDateText = date
        previewProjectContentText = ""
        previewProjectAreaText = ""
        previewLeaderText = ""
        LogUtil.d(TAG, "initPreviewSample time=$time date=$date")
    }

    // 初始化选项预览状态
    private fun initOptionSample() {
        // 获取当前时间用于默认展示
        val currentTimeMillis = System.currentTimeMillis()
        val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(
            currentWatermarkMode,
            java.util.Date(currentTimeMillis)
        )

        binding.ivShootTimeIcon.isChecked = true
        binding.ivWeatherIcon.isChecked = true
        binding.ivLocationIcon.isChecked = true
        binding.ivLatLngIcon.isChecked = false
        binding.ivAltitudeIcon.isChecked = false
        binding.ivRemarkIcon.isChecked = false

        // 默认关闭检查项目/检查区域/检查人
        isProjectContentEnabled = false
        isProjectAreaEnabled = false
        isLeaderEnabled = false
        binding.ivProjectContentIcon.isChecked = false
        binding.ivProjectAreaIcon.isChecked = false
        binding.ivLeaderIcon.isChecked = false
        
        // 标题默认开启
        isTitleEnabled = true
        binding.ivTitleIcon.isChecked = true

        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime

        binding.tvRemarkValue.text = "点击添加"
        binding.tvAltitudeValue.text = "0米"
        binding.tvLatLngValue.text = "暂无经纬度"
        binding.tvLocationValue.text = "未开启定位"

        val cachedWeather = getCachedWeatherText()
        binding.tvWeatherValue.text = if (cachedWeather.isNotBlank()) cachedWeather else "暂无"

        val locationInfo = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (locationInfo != null) {
            val addressText = LocationHelper.formatLocationAddress(locationInfo).trim()
            if (addressText.isNotBlank()) {
                binding.tvLocationValue.text = addressText
            }
            if (!latLngManuallyEdited) {
                binding.tvLatLngValue.text =
                    LocationHelper.formatLatLngText(locationInfo.latitude, locationInfo.longitude)
            }
            if (locationInfo.altitude > 0) {
                binding.tvAltitudeValue.text =
                    AltitudeDisplayUtils.formatDisplay(locationInfo.altitude.roundToInt().toString())
            }
        }

        LogUtil.d(
            TAG,
            "initOptionSample default dateTime=$dateTime location=${binding.tvLocationValue.text} latlng=${binding.tvLatLngValue.text} remark=${binding.tvRemarkValue.text}"
        )

        // 根据不同的水印模式应用默认显示逻辑
        if (currentWatermarkMode == 24) {
            isTitleEnabled = true
            binding.ivTitleIcon.isChecked = true
            binding.itemTitle.visibility = View.GONE
            isProjectContentEnabled = true
            binding.ivProjectContentIcon.isChecked = true
            binding.ivProjectContentIcon.isEnabled = true
            isLeaderEnabled = true
            binding.ivLeaderIcon.isChecked = true
            binding.ivLeaderIcon.isEnabled = true
            isProjectAreaEnabled = false
            binding.ivProjectAreaIcon.isChecked = false
            binding.ivProjectAreaIcon.isEnabled = true

            binding.ivLocationIcon.isChecked = true
            binding.ivLocationIcon.isEnabled = true
            binding.ivWeatherIcon.isChecked = false
            binding.ivWeatherIcon.isEnabled = true
            binding.ivShootTimeIcon.isChecked = true
            binding.ivShootTimeIcon.isEnabled = true

            LogUtil.d(TAG, "initOptionSample default for mode=24 title(projectContent) leader location")
        } else if (currentWatermarkMode == 25) {
            isTitleEnabled = true
            binding.ivTitleIcon.isChecked = true
            binding.ivTitleIcon.isEnabled = true
            previewTitleText = "消防检查"
            binding.tvTitleValue.text = "消防检查"
            binding.itemTitle.visibility = View.VISIBLE

            isProjectAreaEnabled = true
            binding.ivProjectAreaIcon.isChecked = true
            binding.ivProjectAreaIcon.isEnabled = true

            isLeaderEnabled = true
            binding.ivLeaderIcon.isChecked = true
            binding.ivLeaderIcon.isEnabled = true

            isProjectContentEnabled = false
            binding.ivProjectContentIcon.isChecked = false
            binding.ivProjectContentIcon.isEnabled = true

            binding.ivShootTimeIcon.isChecked = true
            binding.ivShootTimeIcon.isEnabled = true
            binding.ivLocationIcon.isChecked = false
            binding.ivLocationIcon.isEnabled = true
            binding.ivWeatherIcon.isChecked = false
            binding.ivWeatherIcon.isEnabled = true

            LogUtil.d(TAG, "initOptionSample default for mode=25 title time area leader")
        } else {
            // 其他模式默认隐藏标题编辑项
            binding.itemTitle.visibility = View.GONE
        }

        // 恢复之前保存的配置 (如果有的话)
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
                LocationHelper.lookupElevationFromLocalJson(this@UpdateWatermark42Activity, locationInfo)
            }
            if (elevation == null) {
                LogUtil.d(
                    TAG,
                    "refreshLatLngAndAltitudeOnEnter elevation not found, keep=${binding.tvAltitudeValue.text}"
                )
                return@launch
            }

            val elevationText = AltitudeDisplayUtils.formatDisplay(elevation.roundToInt().toString())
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
            LogUtil.d(TAG, "click ivBack finish Watermark4Activity")
            finish()
        }

        binding.tvsave.setOnClickListener {
            LogUtil.d(TAG, "click tvsave ignored, auto save is enabled")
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
            val now = java.util.Date(currentTimeMillis)
            val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(currentWatermarkMode, now)
            binding.tvModifyTimeValue.text = dateTime
            val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                .format(now)
            val date = WatermarkDateTimeUtils.formatDateWithWeekForMode(currentWatermarkMode, now)
            previewTimeText = time
            previewDateText = date
            MMKVUtils.put("watermark_${currentWatermarkMode}_use_custom_time", true)
            updatePreviewVisibility()
            LogUtil.d(TAG, "click tvModifyRefresh newTime=$dateTime")
        }

        binding.ivTitleIcon.setOnCheckedChangeListener { _, isChecked ->
            isTitleEnabled = isChecked
            LogUtil.d(TAG, "check ivTitleIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemTitle.setOnClickListener {
            LogUtil.d(TAG, "click itemTitle")
            showCheckFieldInputDialog("标题") { value ->
                previewTitleText = value
                binding.tvTitleValue.text = if (value.isBlank()) "消防检查" else value
                applyTitleToPreview()
                binding.ivTitleIcon.isChecked = true
                isTitleEnabled = true
            }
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

        binding.ivShootTimeIcon.setOnCheckedChangeListener { _, isChecked ->
            if (!isChecked) binding.ivShootTimeIcon.isChecked = true
            LogUtil.d(TAG, "check ivShootTimeIcon ignored, shoot time is locked")
            updatePreviewVisibility()
        }

        binding.ivWeatherIcon.setOnCheckedChangeListener { _, isChecked ->
            if (!isChecked) binding.ivWeatherIcon.isChecked = true
            LogUtil.d(TAG, "check ivWeatherIcon ignored, weather is locked")
            updatePreviewVisibility()
        }

        binding.ivLocationIcon.setOnCheckedChangeListener { _, isChecked ->
            if (!isChecked) binding.ivLocationIcon.isChecked = true
            LogUtil.d(TAG, "check ivLocationIcon ignored, location is locked")
            updatePreviewVisibility()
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

        binding.itemWeather.setOnClickListener {
            LogUtil.d(TAG, "click itemWeather")
            val intent = Intent(this, UpdateWeatherActivity::class.java)
            intent.putExtra(
                UpdateWeatherActivity.EXTRA_INITIAL_VALUE,
                binding.tvWeatherValue.text?.toString().orEmpty()
            )
            weatherEditLauncher.launch(intent)
        }

        binding.itemLocation.setOnClickListener {
            LogUtil.d(TAG, "click itemLocation")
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
            showCheckFieldInputDialog("检查项目") { value ->
                previewProjectContentText = value
                binding.tvProjectContentValue.text = if (value.isBlank()) "点击添加" else value
                applyProjectContentToPreview()
                binding.ivTitleIcon.isChecked = true
                isTitleEnabled = true
                binding.ivProjectContentIcon.isChecked = true
                isProjectContentEnabled = true
            }
        }

        binding.ivProjectAreaIcon.setOnCheckedChangeListener { _, isChecked ->
            isProjectAreaEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectAreaIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemProjectArea.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectArea")
            showCheckFieldInputDialog("检查区域") { value ->
                previewProjectAreaText = value
                binding.tvProjectAreaValue.text = if (value.isBlank()) "点击添加" else value
                applyProjectAreaToPreview()
                binding.ivProjectAreaIcon.isChecked = true
                isProjectAreaEnabled = true
            }
        }

        binding.ivLeaderIcon.setOnCheckedChangeListener { _, isChecked ->
            isLeaderEnabled = isChecked
            LogUtil.d(TAG, "check ivLeaderIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemLeader.setOnClickListener {
            LogUtil.d(TAG, "click itemLeader")
            showCheckFieldInputDialog("检查人") { value ->
                previewLeaderText = value
                binding.tvLeaderValue.text = if (value.isBlank()) "点击添加" else value
                applyLeaderToPreview()
                binding.ivLeaderIcon.isChecked = true
                isLeaderEnabled = true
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
            }
        })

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
            val color = ContextCompat.getColor(this, R.color.color_FFC13B)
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

    // 更新预览水印的可见性及文本内容
    private fun updatePreviewVisibility() {
        val showShootTime = true
        val showWeather = true
        val showLocation = true
        val showLatLng = binding.ivLatLngIcon.isChecked
        val showAltitude = binding.ivAltitudeIcon.isChecked
        val showRemark = binding.ivRemarkIcon.isChecked
        val showProjectContent = isProjectContentEnabled
        val showProjectArea = isProjectAreaEnabled
        val showLeader = isLeaderEnabled
        val showTitle = isTitleEnabled

        val locationText = binding.tvLocationValue.text?.toString().orEmpty()
        val latLngText = binding.tvLatLngValue.text?.toString().orEmpty()
        val altitudeText = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remarkText = binding.tvRemarkValue.text?.toString().orEmpty()
        val weatherText = binding.tvWeatherValue.text?.toString().orEmpty()

        dynamicTimeView?.text = previewTimeText
        val weekView = dynamicWeekView
        if (weekView != null) {
            val normalized = WatermarkDateTimeUtils.normalizeDateAndWeek(
                dateText = previewDateText,
                weekText = "",
                locale = java.util.Locale.getDefault()
            )
            dynamicDateView?.text = normalized.date
            weekView.text = normalized.week
            LogUtil.d(TAG, "updatePreviewVisibility apply date=${normalized.date} week=${normalized.week}")
        } else {
            dynamicDateView?.text = previewDateText
        }

        val hasLocationLabel =
            (dynamicLocationView?.parent as? ViewGroup)?.childCount?.let { it > 1 } == true
        val normalizedLocation = locationText
            .trimStart()
            .removePrefix("地点：")
            .removePrefix("地点:")
            .trimStart()
        dynamicLocationView?.text = if (hasLocationLabel) {
            "地点："+normalizedLocation
        } else {
            if (normalizedLocation.startsWith("地点：") || normalizedLocation.startsWith("地点:")) {
                normalizedLocation
            } else {
                "地点： $normalizedLocation"
            }
        }

        // 修复：部分模板（如 24/25）天气是单独一行 TextView，没有单独“天气：”标签兄弟节点，
        // 但 parent(childCount>1) 会误判为“有标签”，导致把前缀去掉。
        val hasWeatherLabel = hasSeparateWeatherLabel(dynamicWeatherView)
        val normalizedWeather = weatherText
            .trimStart()
            .removePrefix("天气：")
            .removePrefix("天气:")
            .trimStart()
        dynamicWeatherView?.text = if (hasWeatherLabel) {
            normalizedWeather
        } else {
            if (normalizedWeather.startsWith("天气：") || normalizedWeather.startsWith("天气:")) {
                normalizedWeather
            } else {
                "天气： $normalizedWeather"
            }
        }
        if (currentWatermarkMode == 24 || currentWatermarkMode == 25) {
            LogUtil.d(
                TAG,
                "updatePreviewVisibility(weatherPrefix) mode=$currentWatermarkMode hasLabel=$hasWeatherLabel raw=$weatherText normalized=$normalizedWeather"
            )
        }

        val latPrefixCn = "经纬度："
        val latPrefixEn = "经纬度:"
        val altitudePrefixCn = "海拔："
        val altitudePrefixEn = "海拔:"
        val remarkPrefixCn = "备注："
        val remarkPrefixEn = "备注:"

        val hasLatLngLabel = (dynamicLatLngContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val normalizedLat = latLngText
            .trimStart()
            .removePrefix(latPrefixCn)
            .removePrefix(latPrefixEn)
            .trimStart()
        dynamicLatLngView?.text = if (hasLatLngLabel) normalizedLat else {
            if (latLngText.startsWith(latPrefixCn) || latLngText.startsWith(latPrefixEn)) latLngText else "$latPrefixCn $normalizedLat"
        }

        val hasAltitudeLabel =
            (dynamicAltitudeContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val normalizedAltitude = altitudeText
            .trimStart()
            .removePrefix(altitudePrefixCn)
            .removePrefix(altitudePrefixEn)
            .trimStart()
        dynamicAltitudeView?.text = if (hasAltitudeLabel) normalizedAltitude else {
            if (altitudeText.startsWith(altitudePrefixCn) || altitudeText.startsWith(altitudePrefixEn)) altitudeText else "$altitudePrefixCn $normalizedAltitude"
        }

        val hasRemarkLabel = (dynamicRemarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val normalizedRemark = remarkText
            .trimStart()
            .removePrefix(remarkPrefixCn)
            .removePrefix(remarkPrefixEn)
            .trimStart()
        dynamicRemarkView?.text = if (hasRemarkLabel) normalizedRemark else {
            if (remarkText.startsWith(remarkPrefixCn) || remarkText.startsWith(remarkPrefixEn)) remarkText else "$remarkPrefixCn $normalizedRemark"
        }

        LogUtil.d(
            TAG,
            "updatePreviewVisibility normalize labels locationLabel=$hasLocationLabel weatherLabel=$hasWeatherLabel latLabel=$hasLatLngLabel altitudeLabel=$hasAltitudeLabel remarkLabel=$hasRemarkLabel"
        )

        // 修复：部分模板(例如 layout_watermark_3_2) 将「时间/星期/日期」放在同一行，
        // 仅隐藏 tvPreviewDate 会导致 tvPreviewWeek 仍然显示出默认文案（如“星期五”）。
        // 优先隐藏整行，避免残留；若找不到整行容器，再逐个控件兜底控制。
        val timeRow = dynamicTimeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
            LogUtil.d(TAG, "updatePreviewVisibility timeRowVisibility=${timeRow.visibility} showShootTime=$showShootTime")
        } else {
            // ID 24/25 要求时间常显，所以我们可以根据 showShootTime 控制，而在 initOptionSample 中强制 showShootTime = true
            dynamicTimeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            dynamicDateView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            dynamicWatermarkView?.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
        }

        // 应用各字段到预览
        applyTitleToPreview()
        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()

        // 控制标题容器显隐
        dynamicHeaderView?.visibility = if (showTitle) View.VISIBLE else View.GONE

        // 控制地点、经纬度、海拔、备注显隐
        dynamicLocationView?.visibility = if (showLocation) View.VISIBLE else View.GONE
        dynamicWeatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE
        dynamicLatLngView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 控制对应的容器显隐（如果布局中有容器的话）
        dynamicLatLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 控制检查项目、区域、人显隐
        dynamicProjectContentView?.visibility =
            if (showProjectContent && dynamicProjectContentView != null) View.VISIBLE else View.GONE
        dynamicProjectAreaView?.visibility =
            if (showProjectArea && dynamicProjectAreaView != null) View.VISIBLE else View.GONE
        dynamicLeaderView?.visibility =
            if (showLeader && dynamicLeaderView != null) View.VISIBLE else View.GONE
        if (currentWatermarkMode == 24 || currentWatermarkMode == 25) {
            LogUtil.d(
                TAG,
                "updatePreviewVisibility(checkFields) mode=$currentWatermarkMode contentEnabled=$showProjectContent hasContentView=${dynamicProjectContentView != null} " +
                    "areaEnabled=$showProjectArea hasAreaView=${dynamicProjectAreaView != null} leaderEnabled=$showLeader hasLeaderView=${dynamicLeaderView != null}"
            )
        }

        // 如果经纬度、海拔、备注任一显示，则显示“其他信息”容器
        val anyExtraVisible = showLatLng || showAltitude || showRemark
        dynamicOtherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "updatePreviewVisibility mode=$currentWatermarkMode title=$showTitle location=$showLocation latlng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                "content=$showProjectContent area=$showProjectArea leader=$showLeader anyExtraVisible=$anyExtraVisible"
        )
    }

    private fun hasSeparateWeatherLabel(valueView: TextView?): Boolean {
        val parent = valueView?.parent as? ViewGroup ?: return false
        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)
            if (child === valueView) continue
            val tv = child as? TextView ?: continue
            val label = tv.text?.toString()?.trim().orEmpty()
            if (label == "天气：" || label == "天气:" || label == "天气") {
                return true
            }
        }
        return false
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
        val useCustomTime = MMKVUtils.getBoolean("watermark_${currentWatermarkMode}_use_custom_time", false)
        if (existingJson.isNullOrBlank()) {
            val entry = SimpleMarkRntry(
                id = currentWatermarkMode,
                data = if (useCustomTime) previewDateText else "",
                time = if (useCustomTime) previewTimeText else "",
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
                    data = if (useCustomTime) previewDateText else "",
                    time = if (useCustomTime) previewTimeText else "",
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
            if (useCustomTime) {
                entry.time = previewTimeText
                entry.data = previewDateText
            }
            val json = GsonTools.toJson(entry)
            MMKVUtils.put(key, json)
            LogUtil.d(TAG, "saveSimpleMarkStyle update mode=$currentWatermarkMode json=$json")
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveSimpleMarkStyle exception=${e.message}")
            e.printStackTrace()
        }
    }

    private fun saveWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"
        MMKVUtils.put("${prefix}show_title", isTitleEnabled)
        MMKVUtils.put("${prefix}show_shoot_time", true)
        MMKVUtils.put("${prefix}show_weather", true)
        MMKVUtils.put("${prefix}show_location", true)
        MMKVUtils.put("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        MMKVUtils.put("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        MMKVUtils.put("${prefix}show_remark", binding.ivRemarkIcon.isChecked)
        MMKVUtils.put("${prefix}enable_project_content", isProjectContentEnabled)
        MMKVUtils.put("${prefix}enable_project_area", isProjectAreaEnabled)
        MMKVUtils.put("${prefix}enable_leader", isLeaderEnabled)
        MMKVUtils.put("${prefix}project_title", previewTitleText)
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
        MMKVUtils.put("${prefix}title_value", binding.tvTitleValue.text?.toString().orEmpty())
        MMKVUtils.put("${prefix}shoot_time_value", binding.tvShootTimeValue.text?.toString().orEmpty())
        MMKVUtils.put("${prefix}modify_time_value", binding.tvModifyTimeValue.text?.toString().orEmpty())
        LogUtil.d(
            TAG,
            "saveWatermarkConfig mode=$currentWatermarkMode title=$isTitleEnabled time=${binding.ivShootTimeIcon.isChecked} weather=${binding.ivWeatherIcon.isChecked} location=${binding.ivLocationIcon.isChecked}"
        )
    }

    // 恢复简单水印配置 (显隐状态和文案)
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

        // 从 MMKV 恢复显隐状态
        val defaultShowTitle = when (currentWatermarkMode) {
            24 -> true
            25 -> true
            else -> isTitleEnabled
        }
        val defaultShowShootTime = when (currentWatermarkMode) {
            24 -> true
            25 -> true
            else -> true
        }
        val defaultShowWeather = binding.ivWeatherIcon.isChecked
        val defaultShowLocation = when (currentWatermarkMode) {
            24 -> true
            25 -> false
            else -> true
        }

        val savedShowTitle =
            MMKVUtils.getBoolean("${prefix}show_title", defaultShowTitle)
        val savedShowShootTime = true
        val savedShowWeather = true
        val savedShowLocation = true
        val savedShowLatLng =
            MMKVUtils.getBoolean("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        val savedShowAltitude =
            MMKVUtils.getBoolean("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        val savedShowRemark =
            MMKVUtils.getBoolean("${prefix}show_remark", binding.ivRemarkIcon.isChecked)

        isTitleEnabled = savedShowTitle
        binding.ivTitleIcon.isChecked = savedShowTitle
        binding.ivShootTimeIcon.isChecked = savedShowShootTime
        binding.ivWeatherIcon.isChecked = savedShowWeather
        binding.ivLocationIcon.isChecked = savedShowLocation
        binding.ivShootTimeIcon.isEnabled = false
        binding.ivWeatherIcon.isEnabled = false
        binding.ivLocationIcon.isEnabled = false
        binding.ivLatLngIcon.isChecked = savedShowLatLng
        binding.ivAltitudeIcon.isChecked = savedShowAltitude
        binding.ivRemarkIcon.isChecked = savedShowRemark

        // 恢复内容字段使能状态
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

        val savedWeatherValue = MMKVUtils.getString("${prefix}weather_value").orEmpty().trim()
        if (MMKVUtils.getBoolean("${prefix}weather_custom", false) && savedWeatherValue.isNotBlank()) {
            binding.tvWeatherValue.text = savedWeatherValue
        } else {
            val cachedWeather = getCachedWeatherText()
            val displayWeather = if (cachedWeather.isNotBlank()) cachedWeather else "暂无"
            binding.tvWeatherValue.text = displayWeather
        }
        MMKVUtils.getString("${prefix}location_value")?.let { if (it.isNotBlank()) binding.tvLocationValue.text = it }
        MMKVUtils.getString("${prefix}latlng_value")?.let { value ->
            val normalized = value
                .trim()
                .removePrefix("经纬度：")
                .removePrefix("经纬度:")
                .trimStart()
            if (normalized.isNotBlank()) {
                binding.tvLatLngValue.text = normalized
            }
        }
        latLngManuallyEdited =
            isLatLngManuallyEditedValue(binding.tvLatLngValue.text?.toString().orEmpty())
        MMKVUtils.getString("${prefix}altitude_value")?.let { value ->
            val normalized = value
                .trim()
                .removePrefix("海拔：")
                .removePrefix("海拔:")
                .trimStart()
            if (normalized.isNotBlank()) {
                binding.tvAltitudeValue.text = AltitudeDisplayUtils.formatDisplay(normalized)
            }
        }
        MMKVUtils.getString("${prefix}remark_value")?.let { value ->
            val normalized = value
                .trim()
                .removePrefix("备注：")
                .removePrefix("备注:")
                .trimStart()
            if (normalized.isNotBlank()) {
                binding.tvRemarkValue.text = normalized
            }
        }
        // 拍摄时间固定使用真实当前时间，不从缓存恢复，避免被“修改时间”等操作污染
        binding.tvShootTimeValue.text = WatermarkDateTimeUtils.formatDateTimeForMode(
            currentWatermarkMode,
            java.util.Date()
        )
        MMKVUtils.getString("${prefix}modify_time_value")?.let {
            if (it.isNotBlank()) {
                binding.tvModifyTimeValue.text = it
                try {
                    val date =
                        WatermarkDateTimeUtils.parseDateTimeText(it, java.util.Locale.getDefault())
                    if (date != null) {
                        previewTimeText =
                            java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                                .format(date)
                        previewDateText =
                            WatermarkDateTimeUtils.formatDateWithWeekForMode(currentWatermarkMode, date)
                        dynamicTimeView?.text = previewTimeText
                        dynamicDateView?.text = previewDateText
                        MMKVUtils.put("watermark_${currentWatermarkMode}_use_custom_time", true)
                    }
                } catch (e: Exception) {
                    LogUtil.e(TAG, "restoreWatermarkConfig parse modify_time_value exception=${e.message}")
                }
            }
        }

        // 恢复保存的文本内容
        MMKVUtils.getString("${prefix}project_title")?.let { value ->
            if (value.isNotBlank()) {
                previewTitleText = value
                binding.tvTitleValue.text = value
            }
        }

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

        LogUtil.d(
            TAG,
            "restoreWatermarkConfig success mode=$currentWatermarkMode title=$savedShowTitle " +
                "time=$savedShowShootTime weather=$savedShowWeather location=$savedShowLocation " +
                "latlng=$savedShowLatLng altitude=$savedShowAltitude remark=$savedShowRemark " +
                "contentEnabled=$savedProjectContentEnabled areaEnabled=$savedProjectAreaEnabled leaderEnabled=$savedLeaderEnabled"
        )

        if (currentWatermarkMode == 24) {
            binding.itemTitle.visibility = View.GONE
        } else if (currentWatermarkMode == 25) {
            binding.itemTitle.visibility = View.VISIBLE
        }

        // 应用恢复的内容到预览
        applyTitleToPreview()
        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()
        // 更新整体预览可见性
        updatePreviewVisibility()
    }

    private fun showCheckFieldInputDialog(
        title: String,
        onConfirm: (String) -> Unit
    ) {
        XPopup.Builder(this)
            .autoOpenSoftInput(true)
            .dismissOnBackPressed(true)
            .dismissOnTouchOutside(true)
            .asInputConfirm(title, "") { text ->
                val value = text.trim()
                LogUtil.d(TAG, "showCheckFieldInputDialog title=$title value=$value")
                if (value.isEmpty()) {
                    return@asInputConfirm
                }
                onConfirm(value)
                updatePreviewVisibility()
            }
            .show()
    }

    private fun applyTitleToPreview() {
        if (dynamicTitleView == null) {
            return
        }
        if (currentWatermarkMode == 24) {
            val value = previewProjectContentText
            if (value.isNotBlank()) {
                dynamicTitleView?.text = value
            }
        } else {
            val value = previewTitleText
            if (value.isNotBlank()) {
                dynamicTitleView?.text = value
            }
        }
    }

    private fun applyProjectContentToPreview() {
        if (dynamicProjectContentView == null) {
            return
        }
        val value = previewProjectContentText
        if (value.isNotBlank()) {
            dynamicProjectContentView?.text = "检查项目： $value"
            if (currentWatermarkMode == 24) {
                applyTitleToPreview()
            }
        }
    }

    private fun applyProjectAreaToPreview() {
        if (dynamicProjectAreaView == null) {
            return
        }
        val value = previewProjectAreaText
        if (value.isNotBlank()) {
            dynamicProjectAreaView?.text = "检查区域： $value"
        }
    }

    private fun applyLeaderToPreview() {
        if (dynamicLeaderView == null) {
            return
        }
        val value = previewLeaderText
        if (value.isNotBlank()) {
            dynamicLeaderView?.text = "检查人： $value"
        }
    }

    /**
     * 弹出时间选择弹窗
     */
    private fun showTimeSelectPopup(isShootTime: Boolean = false) {
        val now = java.util.Calendar.getInstance()
        val pop = WatermarkTimePickerPopup(this, now) { year, month, day, hour, min, second ->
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
                // 拍摄时间固定为真实当前时间，不允许被选择器修改
                "拍摄时间固定为当前真实时间".toast()
            } else {
                previewTimeText = selectedTime
                previewDateText = selectedDate
                binding.tvModifyTimeValue.text = selectedDateTime
                MMKVUtils.put("watermark_${currentWatermarkMode}_use_custom_time", true)
                updatePreviewVisibility()
            }

            LogUtil.d(
                TAG,
                "showTimeSelectPopup confirm isShootTime=$isShootTime time=$selectedTime date=$selectedDate dateTime=$selectedDateTime"
            )
        }
        XPopup.Builder(this)
            .dismissOnTouchOutside(true)
            .isDestroyOnDismiss(true)
            .asCustom(pop)
            .show()
    }

    private fun launchChooseLocation() {
        val intent = Intent(this, ChooseLocationActivity::class.java)
        locationEditLauncher.launch(intent)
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

    private fun refreshLocationFromCache(shouldAutoEnable: Boolean, from: String) {
        val locationInfo = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (locationInfo == null) {
            LogUtil.d(TAG, "refreshLocationFromCache skip, no LOCATION_ADDRESS from=$from")
            return
        }
        val addressText = LocationHelper.formatLocationAddress(locationInfo).trim()
        if (addressText.isBlank()) {
            LogUtil.d(TAG, "refreshLocationFromCache skip, blank address from=$from locationInfo=$locationInfo")
            return
        }
        binding.tvLocationValue.text = addressText
        if (shouldAutoEnable) {
            binding.ivLocationIcon.isChecked = true
        }
        updatePreviewVisibility()
        LogUtil.d(TAG, "refreshLocationFromCache success from=$from autoEnable=$shouldAutoEnable address=$addressText")
    }
}



