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
import com.dream.common.adn.AdManager
import com.dream.senalib.advanced_popup.time_select.BottomDateAndTimeSelectPopup
import com.dream.senalib.advanced_popup.time_select.VisibilityConfig
import com.dream.senalib.advanced_popup.tools.quickShow
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityWatermark3Binding
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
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
import com.dream.baselib.utils.SpUtil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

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
    private var dynamicHeaderTitleView: TextView? = null
    private var dynamicRepairPersonView: TextView? = null
    private var dynamicRepairProjectView: TextView? = null
    private var dynamicPropertyUnitView: TextView? = null
    private var dynamicRepairContentView: TextView? = null
    private var dynamicRepairLocationView: TextView? = null
    private var dynamicCommunityNameView: TextView? = null
    private var dynamicBuildingInfoView: TextView? = null
    private var dynamicOtherContainer: View? = null
    private var dynamicLatLngContainer: View? = null
    private var dynamicAltitudeContainer: View? = null
    private var dynamicRemarkContainer: View? = null

    // 当前示例时间和物业字段文案
    private var previewTimeText: String = ""
    private var previewDateText: String = ""
    private var previewRepairPersonText: String = "" // 维修人预览文本
    private var previewRepairProjectText: String = "" // 维修内容预览文本
    private var previewPropertyUnitText: String = "" // 物业单位预览文本
    private var previewRepairContentText: String = "" // 报修人预览文本
    private var previewRepairLocationText: String = "" // 维修位置预览文本
    private var previewCommunityNameText: String = "" // 小区名称预览文本
    private var previewBuildingInfoText: String = "" // 楼宇门窗预览文本

    // 物业字段是否在预览中展示的开关状态
    // 标题/拍摄时间仅在 mode=23 允许关闭（其他模式保持原逻辑常显）
    private var isTitleEnabled: Boolean = true
    private var isShootTimeEnabled: Boolean = true
    private var isRepairPersonEnabled: Boolean = false
    private var isRepairProjectEnabled: Boolean = false
    private var isPropertyUnitEnabled: Boolean = false
    private var isRepairContentEnabled: Boolean = false
    private var isRepairLocationEnabled: Boolean = false
    private var isCommunityNameEnabled: Boolean = false
    private var isBuildingInfoEnabled: Boolean = false
    private var latLngManuallyEdited: Boolean = false
    private var isRestoringConfig: Boolean = false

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
                "0m"
            } else {
                value
            }
            binding.tvAltitudeValue.text = displayText
            // 勾选海拔显示开关并刷新预览
            binding.ivAltitudeIcon.isChecked = true
            updatePreviewVisibility()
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
                binding.ivWeatherIcon.isChecked = true
                updatePreviewVisibility()
            }
        }

    private val locationEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            LogUtil.d(TAG, "locationEditLauncher resultCode=${result.resultCode}")
            // ChooseLocationActivity 会在内部保存 LOCATION_ADDRESS，但不一定会 setResult(RESULT_OK)
            refreshLocationFromCache(shouldAutoEnable = true, from = "locationEditLauncher")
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

    // 样式编辑相关状态
    private var currentScaleProgress: Int = 50
    private var currentTextColor: Int = 0
    private var isStyleTab: Boolean = false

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

        LogUtil.d(TAG, "initView start: initializing watermark edit page")
        // 获取传递的水印模式，默认为 1
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        LogUtil.d(TAG, "initView: currentWatermarkMode=$currentWatermarkMode")
        
        // 初始化预览所需的示例数据
        initPreviewSample()
        // 加载并填充水印预览布局
        inflatePreviewWatermark()
        // 初始化底部选项列表的示例数据
        initOptionSample()
        // 从缓存恢复样式配置（缩放、颜色等）
        restoreSimpleMarkStyle()
        // 初始化样式编辑面板
        initStylePanel()
        
        LogUtil.d(TAG, "initView end: initialization complete")
    }

    /**
     * 根据水印模式计算对应布局资源 ID
     */
    private fun getLayoutResIdForWatermarkMode(mode: Int): Int {
        // 计算模板索引
        val templateIndex = when {
            mode in 1..8 -> mode
            mode in 9..14 -> mode - 8
            mode in 15..20 -> mode - 14
            mode in 21..26 -> mode - 20
            else -> 1
        }
        LogUtil.d(TAG, "getLayoutResIdForWatermarkMode: mode=$mode, templateIndex=$templateIndex")
        
        // 目前仅针对 21-26 范围的样式有特定的 3_x 系列布局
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
            else -> R.layout.layout_watermark_3_1 // 默认布局
        }
    }

    /**
     * 加载当前样式对应的水印布局到预览区域
     */
    private fun inflatePreviewWatermark() {
        val layoutResId = getLayoutResIdForWatermarkMode(currentWatermarkMode)
        LogUtil.d(TAG, "inflatePreviewWatermark: loading layoutResId=$layoutResId for mode=$currentWatermarkMode")
        
        val container = binding.flDynamicWatermark
        container.removeAllViews()
        
        // 动态加载预览布局
        val view = layoutInflater.inflate(layoutResId, container, false)
        // 修复：id=23 使用 WRAP_CONTENT 时，长内容会撑宽水印预览，导致开关切换宽度变化。
        // 对 id=23 优先复用 XML 里定义的固定宽度，保证预览宽度稳定。
        if (currentWatermarkMode == 23) {
            val xmlLp = view.layoutParams as? android.widget.FrameLayout.LayoutParams
            val lp = xmlLp ?: android.widget.FrameLayout.LayoutParams(
                view.layoutParams?.width ?: ViewGroup.LayoutParams.WRAP_CONTENT,
                view.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
            )
            lp.gravity = Gravity.CENTER
            container.addView(view, lp)
            LogUtil.d(TAG, "inflatePreviewWatermark(mode23) attach lpWidth=${lp.width} lpHeight=${lp.height} layoutResId=$layoutResId")
        } else {
            val layoutParams = android.widget.FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER
            }
            container.addView(view, layoutParams)
        }

        // 绑定预览布局中的各个 TextView
        dynamicWatermarkView = view
        dynamicTimeView = view.findViewById(R.id.tvPreviewTime)
        dynamicDateView = view.findViewById(R.id.tvPreviewDate)
        dynamicLocationView = view.findViewById(R.id.tvPreviewLocation)
        dynamicWeatherView = view.findViewById(R.id.tvPreviewWeather)
        dynamicLatLngView = view.findViewById(R.id.tvPreviewLatLng) ?: view.findViewById(R.id.tv_jw)
        dynamicAltitudeView = view.findViewById(R.id.tvPreviewAltitude) ?: view.findViewById(R.id.tv_hb)
        dynamicRemarkView = view.findViewById(R.id.tvPreviewRemark) ?: view.findViewById(R.id.tv_bz)
        dynamicHeaderTitleView = view.findViewById(R.id.tvHeaderTitle)
        
        // 绑定物业管理相关的特定视图，支持多种 ID 兼容
        dynamicRepairPersonView = view.findViewById(R.id.tvPreviewContent)
        dynamicRepairProjectView = view.findViewById(R.id.tvPreviewXm) ?: view.findViewById(R.id.tvPreviewExtra) ?: view.findViewById(R.id.tvPreviewProblem)
        dynamicPropertyUnitView = view.findViewById(R.id.tvFootTitle)
        
        dynamicRepairContentView = view.findViewById(R.id.tvPreviewRepairContent)
        dynamicRepairLocationView = view.findViewById(R.id.tvPreviewRepairLocation)
        dynamicCommunityNameView = view.findViewById(R.id.tvPreviewCommunityName)
        dynamicBuildingInfoView = view.findViewById(R.id.tvPreviewBuildingInfo)
        
        // 绑定容器视图，用于控制整组显隐
        dynamicOtherContainer = view.findViewById(R.id.ll_other)
        dynamicLatLngContainer = view.findViewById(R.id.ll_jwd)
        dynamicAltitudeContainer = view.findViewById(R.id.ll_hb)
        dynamicRemarkContainer = view.findViewById(R.id.ll_bz)

        // 初始化预览文本
        dynamicTimeView?.text = previewTimeText
        dynamicDateView?.text = previewDateText

        LogUtil.d(
            TAG,
            "inflatePreviewWatermark: bindViews complete. hasOtherContainer=${dynamicOtherContainer != null}, " +
                    "hasLatLng=${dynamicLatLngView != null}, hasAltitude=${dynamicAltitudeView != null}, " +
                    "hasRemark=${dynamicRemarkView != null}"
        )

        // 同步当前显隐状态
        updatePreviewVisibility()
    }

    /**
     * 初始化示例时间和物业字段默认值
     */
    private fun initPreviewSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val now = java.util.Date(currentTimeMillis)
        val time =
            java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(now)
        val date = WatermarkDateTimeUtils.formatDateWithWeekForMode(currentWatermarkMode, now)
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
        val dateTime = WatermarkDateTimeUtils.formatDateTimeForMode(
            currentWatermarkMode,
            java.util.Date(currentTimeMillis)
        )

//        binding.itemWeather.isEnabled = false
//        binding.itemLocation.isEnabled = false

        binding.ivLatLngIcon.isChecked = false
        binding.ivAltitudeIcon.isChecked = false
        binding.ivRemarkIcon.isChecked = false
        if (currentWatermarkMode == 23) {
            binding.ivWeatherIcon.isChecked = false
            binding.ivLocationIcon.isChecked = false
        }

        // mode=23 默认标题/拍摄时间开启（可在本页手动关闭）
        isTitleEnabled = true
        isShootTimeEnabled = true
        applyTitleAndShootTimeToggleUi(from = "initOptionSample")

        // 水印 id 为 23 时，标题 / 时间 / 维修人 / 维修内容 / 物业单位默认常显
        if (currentWatermarkMode == 23) {
            isRepairPersonEnabled = true
            isRepairProjectEnabled = true
            isPropertyUnitEnabled = true
            
            binding.ivProjectAreaIcon.isChecked = true
            binding.ivLeaderIcon.isChecked = true
            binding.ivBuildUnitIcon.isChecked = true
            
            binding.ivProjectAreaIcon.isEnabled = true
            binding.ivLeaderIcon.isEnabled = true
            binding.ivBuildUnitIcon.isEnabled = true
            
            LogUtil.d(
                TAG,
                "initOptionSample enable default core fields for mode=23 (toggleable)"
            )
        } else {
            isRepairPersonEnabled = false
            isRepairProjectEnabled = false
            isPropertyUnitEnabled = false
            binding.ivProjectAreaIcon.isChecked = false
            binding.ivLeaderIcon.isChecked = false
            binding.ivBuildUnitIcon.isChecked = false
            binding.ivProjectAreaIcon.isEnabled = true
            binding.ivLeaderIcon.isEnabled = true
            binding.ivBuildUnitIcon.isEnabled = true
        }
        binding.ivSupervisorIcon.isChecked = false
        binding.ivMonitorUnitIcon.isChecked = false
        binding.ivDesignUnitIcon.isChecked = false

        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime
        LogUtil.d(TAG, "initOptionSample dateTime=$dateTime")

        restoreWatermarkConfig()
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
        refreshLatLngAndAltitudeOnEnter()
    }

    override fun onResume() {
        super.onResume()
        refreshLocationFromCache(shouldAutoEnable = false, from = "onResume")
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    private fun launchChooseLocation() {
        val intent = Intent(this, ChooseLocationActivity::class.java)
        locationEditLauncher.launch(intent)
    }

    private fun refreshLocationFromCache(shouldAutoEnable: Boolean, from: String) {
        val locationInfo = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (locationInfo == null) {
            LogUtil.d(TAG, "refreshLocationFromCache skip, no LOCATION_ADDRESS from=$from")
            return
        }
        val addressText = LocationHelper.formatLocationAddress(locationInfo).trim()
        if (addressText.isBlank()) {
            val current = binding.tvLocationValue.text?.toString().orEmpty().trim()
            if (current.contains("纬度") && current.contains("经度")) {
                binding.tvLocationValue.text = "请开启定位"
                updatePreviewVisibility()
                LogUtil.d(
                    TAG,
                    "refreshLocationFromCache clear coord-like locationText from=$from current=$current provider=${locationInfo.provider}"
                )
            } else {
                LogUtil.d(TAG, "refreshLocationFromCache skip, blank address from=$from locationInfo=$locationInfo")
            }
            return
        }
        binding.tvLocationValue.text = addressText
        if (shouldAutoEnable) {
            binding.ivLocationIcon.isChecked = true
        }
        updatePreviewVisibility()
        LogUtil.d(TAG, "refreshLocationFromCache success from=$from autoEnable=$shouldAutoEnable address=$addressText")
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
                LocationHelper.lookupElevationFromLocalJson(this@UpdateWatermark3Activity, locationInfo)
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

    /**
     * 设置界面点击事件
     */
    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        // mode=23：标题/拍摄时间允许关闭（点击左侧开关图标）
        binding.ivTitleIcon.setOnClickListener {
            if (currentWatermarkMode != 23) {
                LogUtil.d(TAG, "click ivTitleIcon ignored, mode=$currentWatermarkMode")
                return@setOnClickListener
            }
            isTitleEnabled = !isTitleEnabled
            applyTitleAndShootTimeToggleUi(from = "clickTitleToggle")
            updatePreviewVisibility()
            persistMode23ConfigIfNeeded(from = "clickTitleToggle")
            LogUtil.d(TAG, "toggle title enabled=$isTitleEnabled mode=$currentWatermarkMode")
        }
        binding.ivShootTimeIcon.setOnClickListener {
            if (currentWatermarkMode != 23) {
                LogUtil.d(TAG, "click ivShootTimeIcon ignored, mode=$currentWatermarkMode")
                return@setOnClickListener
            }
            isShootTimeEnabled = !isShootTimeEnabled
            applyTitleAndShootTimeToggleUi(from = "clickShootTimeToggle")
            updatePreviewVisibility()
            persistMode23ConfigIfNeeded(from = "clickShootTimeToggle")
            LogUtil.d(TAG, "toggle shootTime enabled=$isShootTimeEnabled mode=$currentWatermarkMode")
        }

        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack finish Watermark3Activity")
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
            dynamicTimeView?.text = previewTimeText
            dynamicDateView?.text = previewDateText
            MMKVUtils.put("watermark_${currentWatermarkMode}_use_custom_time", true)
            LogUtil.d(TAG, "click tvModifyRefresh newTime=$dateTime")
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

        binding.itemTitle.setOnClickListener {
            LogUtil.d(TAG, "click itemTitle")
            showPropertyFieldInputDialog("标题") { value ->
                binding.tvTitleValue.text = if (value.isBlank()) "故障维修" else value
                applyTitleToPreview()
            }
        }

        binding.itemShootTime.setOnClickListener {
            LogUtil.d(TAG, "click itemShootTime showTimeSelectPopup")
            showTimeSelectPopup(isShootTime = true)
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

        binding.itemLatLng.setOnClickListener {
            LogUtil.d(TAG, "click itemLatLng to LatActivity")
            val intent = Intent(this, LatActivity::class.java)
            intent.putExtra(
                LatActivity.EXTRA_INITIAL_VALUE,
                binding.tvLatLngValue.text?.toString().orEmpty()
            )
            binding.ivLatLngIcon.isChecked = true
            latEditLauncher.launch(intent)
        }

        binding.itemAltitude.setOnClickListener {
            LogUtil.d(TAG, "click itemAltitude to ElevationActivity")
            val intent = Intent(this, ElevationActivity::class.java)
            intent.putExtra(
                ElevationActivity.EXTRA_INITIAL_VALUE,
                binding.tvAltitudeValue.text?.toString().orEmpty()
            )
            binding.ivAltitudeIcon.isChecked = true
            elevationEditLauncher.launch(intent)
        }

        binding.itemRemark.setOnClickListener {
            LogUtil.d(TAG, "click itemRemark to RemarkActivity")
            val intent = Intent(this, RemarkActivity::class.java)
            intent.putExtra(
                RemarkActivity.EXTRA_INITIAL_VALUE,
                binding.tvRemarkValue.text?.toString().orEmpty()
            )
            binding.ivRemarkIcon.isChecked = true
            remarkEditLauncher.launch(intent)
        }

        binding.ivWeatherIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivWeatherIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }

        binding.ivLocationIcon.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "check ivLocationIcon isChecked=$isChecked")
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

        binding.ivProjectAreaIcon.setOnCheckedChangeListener { _, isChecked ->
            isRepairPersonEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectAreaIcon isChecked=$isChecked")
            updatePreviewVisibility()
            persistMode23ConfigIfNeeded(from = "toggleRepairPerson")
        }
        binding.itemProjectArea.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectArea")
            showPropertyFieldInputDialog("维修人") { value ->
                previewRepairPersonText = value
                binding.tvProjectAreaValue.text = if (value.isBlank()) "点击添加" else value
                binding.ivProjectAreaIcon.isChecked = true
                applyRepairPersonToPreview()
            }
        }

        binding.ivProjectContentIcon.setOnCheckedChangeListener { _, isChecked ->
            isRepairContentEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectContentIcon isChecked=$isChecked")
            updatePreviewVisibility()
            persistMode23ConfigIfNeeded(from = "toggleRepairContent")
        }
        binding.itemProjectContent.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectContent")
            showPropertyFieldInputDialog("报修人") { value ->
                previewRepairContentText = value
                binding.tvProjectContentValue.text = if (value.isBlank()) "点击添加" else value
                binding.ivProjectContentIcon.isChecked = true
                applyRepairContentToPreview()
            }
        }

        binding.ivLeaderIcon.setOnCheckedChangeListener { _, isChecked ->
            isRepairProjectEnabled = isChecked
            LogUtil.d(TAG, "check ivLeaderIcon isChecked=$isChecked")
            updatePreviewVisibility()
            persistMode23ConfigIfNeeded(from = "toggleRepairProject")
        }
        binding.itemLeader.setOnClickListener {
            LogUtil.d(TAG, "click itemLeader")
            showPropertyFieldInputDialog("维修内容") { value ->
                previewRepairProjectText = value
                binding.tvLeaderValue.text = if (value.isBlank()) "点击添加" else value
                binding.ivLeaderIcon.isChecked = true
                applyRepairProjectToPreview()
            }
        }

        binding.ivSupervisorIcon.setOnCheckedChangeListener { _, isChecked ->
            isRepairLocationEnabled = isChecked
            LogUtil.d(TAG, "check ivSupervisorIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemSupervisor.setOnClickListener {
            LogUtil.d(TAG, "click itemSupervisor")
            showPropertyFieldInputDialog("维修位置") { value ->
                previewRepairLocationText = value
                binding.tvSupervisorValue.text = if (value.isBlank()) "点击添加" else value
                binding.ivSupervisorIcon.isChecked = true
                applyRepairLocationToPreview()
            }
        }

        binding.ivBuildUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isPropertyUnitEnabled = isChecked
            LogUtil.d(TAG, "check ivBuildUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
            persistMode23ConfigIfNeeded(from = "togglePropertyUnit")
        }
        binding.itemBuildUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemBuildUnit")
            showPropertyFieldInputDialog("物业单位") { value ->
                previewPropertyUnitText = value
                binding.tvBuildUnitValue.text = if (value.isBlank()) "点击添加" else value
                binding.ivBuildUnitIcon.isChecked = true
                applyPropertyUnitToPreview()
            }
        }

        binding.ivMonitorUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isCommunityNameEnabled = isChecked
            LogUtil.d(TAG, "check ivMonitorUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemMonitorUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemMonitorUnit")
            showPropertyFieldInputDialog("小区名称") { value ->
                previewCommunityNameText = value
                binding.tvMonitorUnitValue.text = if (value.isBlank()) "点击添加" else value
                binding.ivMonitorUnitIcon.isChecked = true
                applyCommunityNameToPreview()
            }
        }

        binding.ivDesignUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isBuildingInfoEnabled = isChecked
            LogUtil.d(TAG, "check ivDesignUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemDesignUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemDesignUnit")
            showPropertyFieldInputDialog("楼宇门窗") { value ->
                previewBuildingInfoText = value
                binding.tvDesignUnitValue.text = if (value.isBlank()) "点击添加" else value
                binding.ivDesignUnitIcon.isChecked = true
                applyBuildingInfoToPreview()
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

    /**
     * 同步预览布局显隐与文案内容
     */
    private fun updatePreviewVisibility() {
        LogUtil.d(TAG, "updatePreviewVisibility: syncing visibility and text")
        
        // 获取底部选项栏中所有开关的当前状态
        val showWeather = binding.ivWeatherIcon.isChecked
        val showAddress = binding.ivLocationIcon.isChecked
        val showLatLng = binding.ivLatLngIcon.isChecked
        val showAltitude = binding.ivAltitudeIcon.isChecked
        val showRemark = binding.ivRemarkIcon.isChecked
        val showTitle = if (currentWatermarkMode == 23) isTitleEnabled else true
        val showShootTime = if (currentWatermarkMode == 23) isShootTimeEnabled else true

        // 获取当前界面上的所有文案内容
        val weatherText = binding.tvWeatherValue.text?.toString().orEmpty()
        val locationText = binding.tvLocationValue.text?.toString().orEmpty()
        val latLngText = binding.tvLatLngValue.text?.toString().orEmpty()
        val altitudeText = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remarkText = binding.tvRemarkValue.text?.toString().orEmpty()

        // 将最新文案内容同步到水印预览布局中的 TextView
        dynamicWeatherView?.text = "天气：$weatherText"
        dynamicLocationView?.text = "地点：$locationText"
        dynamicLatLngView?.text =
            if (dynamicLatLngView?.id == R.id.tv_jw) latLngText else "经纬度：$latLngText"
        dynamicAltitudeView?.text =
            if (dynamicAltitudeView?.id == R.id.tv_hb) altitudeText else "海拔：$altitudeText"
        dynamicRemarkView?.text =
            if (dynamicRemarkView?.id == R.id.tv_bz) remarkText else "备注：$remarkText"

        // 基础时间日期字段：mode=23 允许关闭，其余模式保持常显
        dynamicTimeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        dynamicDateView?.visibility = if (showShootTime) View.VISIBLE else View.GONE

        // 调用各个独立方法同步物业管理相关的字段内容到预览布局
        applyTitleToPreview()
        applyRepairPersonToPreview()
        applyRepairProjectToPreview()
        applyPropertyUnitToPreview()
        applyRepairContentToPreview()
        applyRepairLocationToPreview()
        applyCommunityNameToPreview()
        applyBuildingInfoToPreview()

        // 根据开关状态控制预览布局中对应字段的可见性
        dynamicWeatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE
        dynamicLocationView?.visibility = if (showAddress) View.VISIBLE else View.GONE
        dynamicLatLngView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 控制预览布局中容器视图的显隐
        dynamicLatLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 标题显隐：mode=23 可关闭，其余模式常显
        dynamicHeaderTitleView?.visibility = if (showTitle) View.VISIBLE else View.GONE

        // 维修人/维修内容/物业单位：mode=23 也允许开关（不再强制常显）
        dynamicRepairPersonView?.visibility =
            if (isRepairPersonEnabled && dynamicRepairPersonView != null) View.VISIBLE else View.GONE
        dynamicRepairProjectView?.visibility =
            if (isRepairProjectEnabled && dynamicRepairProjectView != null) View.VISIBLE else View.GONE
        dynamicPropertyUnitView?.visibility =
            if (isPropertyUnitEnabled && dynamicPropertyUnitView != null) View.VISIBLE else View.GONE

        // 处理其他物业字段的显隐
        dynamicRepairContentView?.visibility =
            if (isRepairContentEnabled && dynamicRepairContentView != null) View.VISIBLE else View.GONE
        dynamicRepairLocationView?.visibility =
            if (isRepairLocationEnabled && dynamicRepairLocationView != null) View.VISIBLE else View.GONE
        dynamicCommunityNameView?.visibility =
            if (isCommunityNameEnabled && dynamicCommunityNameView != null) View.VISIBLE else View.GONE
        dynamicBuildingInfoView?.visibility =
            if (isBuildingInfoEnabled && dynamicBuildingInfoView != null) View.VISIBLE else View.GONE

        // 如果经纬度、海拔或备注中任意一个开启，则显示整体容器
        val anyExtraVisible = showLatLng || showAltitude || showRemark
        dynamicOtherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "updatePreviewVisibility: complete. mode=$currentWatermarkMode, weather=$showWeather, address=$showAddress, latlng=$showLatLng, " +
                    "altitude=$showAltitude, remark=$showRemark, repairPerson=$isRepairPersonEnabled, " +
                    "repairProject=$isRepairProjectEnabled, propertyUnit=$isPropertyUnitEnabled, title=$showTitle shootTime=$showShootTime, anyExtraVisible=$anyExtraVisible"
        )
    }

    /**
     * mode=23：标题/拍摄时间开关状态同步到 UI（图标+可点击状态）
     */
    private fun applyTitleAndShootTimeToggleUi(from: String) {
        if (currentWatermarkMode != 23) {
            binding.ivTitleIcon.setImageResource(R.drawable.icon_xx_none)
            binding.ivShootTimeIcon.setImageResource(R.drawable.icon_xx_none)
            binding.ivTitleIcon.isEnabled = false
            binding.ivShootTimeIcon.isEnabled = false
            LogUtil.d(TAG, "applyTitleAndShootTimeToggleUi skip (mode!=23) from=$from mode=$currentWatermarkMode")
            return
        }

        binding.ivTitleIcon.setImageResource(if (isTitleEnabled) R.drawable.icon_xx_select else R.drawable.icon_xx_unselect)
        binding.ivShootTimeIcon.setImageResource(if (isShootTimeEnabled) R.drawable.icon_xx_select else R.drawable.icon_xx_unselect)
        binding.ivTitleIcon.isEnabled = true
        binding.ivShootTimeIcon.isEnabled = true
        LogUtil.d(TAG, "applyTitleAndShootTimeToggleUi from=$from title=$isTitleEnabled shootTime=$isShootTimeEnabled")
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

    /**
     * 弹出输入框编辑物业字段
     */
    private fun showPropertyFieldInputDialog(
        title: String,
        onConfirm: (String) -> Unit
    ) {
        LogUtil.d(TAG, "showPropertyFieldInputDialog open title=$title")
        XPopup.Builder(this)
            .autoOpenSoftInput(true)
            .dismissOnBackPressed(true)
            .dismissOnTouchOutside(true)
            .asInputConfirm(title, "") { text ->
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
        MMKVUtils.put("${prefix}show_title", isTitleEnabled)
        MMKVUtils.put("${prefix}show_shoot_time", isShootTimeEnabled)
        MMKVUtils.put("${prefix}show_weather", binding.ivWeatherIcon.isChecked)
        MMKVUtils.put("${prefix}show_location", binding.ivLocationIcon.isChecked)
        MMKVUtils.put("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        MMKVUtils.put("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        MMKVUtils.put("${prefix}show_remark", binding.ivRemarkIcon.isChecked)
        MMKVUtils.put("${prefix}enable_repair_person", isRepairPersonEnabled)
        MMKVUtils.put("${prefix}enable_repair_project", isRepairProjectEnabled)
        MMKVUtils.put("${prefix}enable_property_unit", isPropertyUnitEnabled)
        MMKVUtils.put("${prefix}enable_repair_content", isRepairContentEnabled)
        MMKVUtils.put("${prefix}enable_repair_location", isRepairLocationEnabled)
        MMKVUtils.put("${prefix}enable_community_name", isCommunityNameEnabled)
        MMKVUtils.put("${prefix}enable_building_info", isBuildingInfoEnabled)

        MMKVUtils.put("${prefix}repair_person", previewRepairPersonText)
        MMKVUtils.put("${prefix}repair_project", previewRepairProjectText)
        MMKVUtils.put("${prefix}property_unit", previewPropertyUnitText)
        MMKVUtils.put("${prefix}repair_content", previewRepairContentText)
        MMKVUtils.put("${prefix}repair_location", previewRepairLocationText)
        MMKVUtils.put("${prefix}community_name", previewCommunityNameText)
        MMKVUtils.put("${prefix}building_info", previewBuildingInfoText)
        
        // 保存其他内容字段文案
        MMKVUtils.put("${prefix}latlng_value", binding.tvLatLngValue.text?.toString().orEmpty())
        MMKVUtils.put("${prefix}altitude_value", binding.tvAltitudeValue.text?.toString().orEmpty())
        MMKVUtils.put("${prefix}remark_value", binding.tvRemarkValue.text?.toString().orEmpty())
        MMKVUtils.put("${prefix}weather_value", binding.tvWeatherValue.text?.toString().orEmpty())
            MMKVUtils.put("${prefix}location_value", binding.tvLocationValue.text?.toString().orEmpty())
            MMKVUtils.put("${prefix}title_value", binding.tvTitleValue.text?.toString().orEmpty())
            MMKVUtils.put("${prefix}shoot_time_value", binding.tvShootTimeValue.text?.toString().orEmpty())
            MMKVUtils.put("${prefix}modify_time_value", binding.tvModifyTimeValue.text?.toString().orEmpty())
            
            LogUtil.d(TAG, "saveWatermarkConfig mode=$currentWatermarkMode")
        syncSimpleMarkEntryForMode23()
    }

    private fun persistMode23ConfigIfNeeded(from: String) {
        if (currentWatermarkMode != 23) {
            return
        }
        if (isRestoringConfig) {
            LogUtil.d(TAG, "persistMode23ConfigIfNeeded skipped (restoring) from=$from mode=$currentWatermarkMode")
            return
        }
        saveWatermarkConfig()
        LogUtil.d(
            TAG,
            "persistMode23ConfigIfNeeded from=$from title=$isTitleEnabled time=$isShootTimeEnabled repairPerson=$isRepairPersonEnabled repairProject=$isRepairProjectEnabled propertyUnit=$isPropertyUnitEnabled"
        )
    }

    private fun syncSimpleMarkEntryForMode23() {
        if (currentWatermarkMode != 23) {
            return
        }

        val prefix = "watermark_${currentWatermarkMode}_"
        val key = getSimpleMarkKey()
        val existingJson = MMKVUtils.getString(key)
        val existing = try {
            if (existingJson.isNullOrBlank()) null else GsonTools.fromJson(existingJson, SimpleMarkRntry::class.java)
        } catch (e: Exception) {
            LogUtil.e(TAG, "syncSimpleMarkEntryForMode23 parse exception=${e.message}")
            null
        }

        val rawWeather =
            MMKVUtils.getString("${prefix}weather_value").orEmpty().ifBlank {
                binding.tvWeatherValue.text?.toString().orEmpty()
            }
        val weather = rawWeather
            .removePrefix("天气：")
            .removePrefix("天气:")
            .trim()

        val rawLocation =
            MMKVUtils.getString("${prefix}location_value").orEmpty().ifBlank {
                binding.tvLocationValue.text?.toString().orEmpty()
            }
        val address = rawLocation
            .removePrefix("地点：")
            .removePrefix("地点:")
            .trim()

        val rawLatLng =
            MMKVUtils.getString("${prefix}latlng_value").orEmpty().ifBlank {
                binding.tvLatLngValue.text?.toString().orEmpty()
            }
        val lat = rawLatLng
            .removePrefix("经纬度：")
            .removePrefix("经纬度:")
            .trim()

        val rawAltitude =
            MMKVUtils.getString("${prefix}altitude_value").orEmpty().ifBlank {
                binding.tvAltitudeValue.text?.toString().orEmpty()
            }
        val elevation = rawAltitude
            .removePrefix("海拔：")
            .removePrefix("海拔:")
            .trim()

        val rawRemark =
            MMKVUtils.getString("${prefix}remark_value").orEmpty().ifBlank {
                binding.tvRemarkValue.text?.toString().orEmpty()
            }
        val remark = rawRemark
            .removePrefix("备注：")
            .removePrefix("备注:")
            .trim()

        val showLat = binding.ivLatLngIcon.isChecked && lat.isNotBlank()
        val showElevation = binding.ivAltitudeIcon.isChecked && elevation.isNotBlank()
        val showRemark = binding.ivRemarkIcon.isChecked && remark.isNotBlank()

        val entry = (existing ?: SimpleMarkRntry(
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
            weight = currentScaleProgress.toString(),
            colorS = currentTextColor.toString()
        )).apply {
            this.weather = weather
            this.address = address
            this.lat = lat
            this.isLatShow = showLat
            this.elevation = elevation
            this.isShowElevation = showElevation
            this.remark = remark
            this.isShowRemark = showRemark

            // 保持样式同步
            this.weight = currentScaleProgress.toString()
            this.colorS = currentTextColor.toString()
        }

        val json = GsonTools.toJson(entry)
        MMKVUtils.put(key, json)
        LogUtil.d(
            TAG,
            "syncSimpleMarkEntryForMode23 mode=$currentWatermarkMode showLat=$showLat showElevation=$showElevation showRemark=$showRemark"
        )
    }

    private fun restoreWatermarkConfig() {
        isRestoringConfig = true
        try {
            val prefix = "watermark_${currentWatermarkMode}_"

        val defaultShowTitle = true
        val defaultShowShootTime = true
        val savedShowTitle = MMKVUtils.getBoolean("${prefix}show_title", defaultShowTitle)
        val savedShowShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", defaultShowShootTime)
        isTitleEnabled = savedShowTitle
        isShootTimeEnabled = savedShowShootTime
        applyTitleAndShootTimeToggleUi(from = "restoreWatermarkConfig")

        val defaultShowWeather = if (currentWatermarkMode == 23) false else binding.ivWeatherIcon.isChecked
        val defaultShowLocation = if (currentWatermarkMode == 23) false else binding.ivLocationIcon.isChecked
        val savedShowWeather =
            MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
        val savedShowLocation =
            MMKVUtils.getBoolean("${prefix}show_location", defaultShowLocation)
        val savedShowLatLng =
            MMKVUtils.getBoolean("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        val savedShowAltitude =
            MMKVUtils.getBoolean("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        val savedShowRemark =
            MMKVUtils.getBoolean("${prefix}show_remark", binding.ivRemarkIcon.isChecked)

        binding.ivWeatherIcon.isChecked = savedShowWeather
        binding.ivLocationIcon.isChecked = savedShowLocation
        binding.ivLatLngIcon.isChecked = savedShowLatLng
        binding.ivAltitudeIcon.isChecked = savedShowAltitude
        binding.ivRemarkIcon.isChecked = savedShowRemark

        val savedRepairPersonEnabled =
            MMKVUtils.getBoolean("${prefix}enable_repair_person", isRepairPersonEnabled)
        val savedRepairProjectEnabled =
            MMKVUtils.getBoolean("${prefix}enable_repair_project", isRepairProjectEnabled)
        val savedPropertyUnitEnabled =
            MMKVUtils.getBoolean("${prefix}enable_property_unit", isPropertyUnitEnabled)
        val savedRepairContentEnabled =
            MMKVUtils.getBoolean("${prefix}enable_repair_content", isRepairContentEnabled)
        val savedRepairLocationEnabled =
            MMKVUtils.getBoolean("${prefix}enable_repair_location", isRepairLocationEnabled)
        val savedCommunityNameEnabled =
            MMKVUtils.getBoolean("${prefix}enable_community_name", isCommunityNameEnabled)
        val savedBuildingInfoEnabled =
            MMKVUtils.getBoolean("${prefix}enable_building_info", isBuildingInfoEnabled)

        isRepairPersonEnabled = savedRepairPersonEnabled
        isRepairProjectEnabled = savedRepairProjectEnabled
        isPropertyUnitEnabled = savedPropertyUnitEnabled
        isRepairContentEnabled = savedRepairContentEnabled
        isRepairLocationEnabled = savedRepairLocationEnabled
        isCommunityNameEnabled = savedCommunityNameEnabled
        isBuildingInfoEnabled = savedBuildingInfoEnabled

        binding.ivProjectContentIcon.isChecked = savedRepairContentEnabled
        binding.ivProjectAreaIcon.isChecked = savedRepairPersonEnabled
        binding.ivLeaderIcon.isChecked = savedRepairProjectEnabled
        binding.ivBuildUnitIcon.isChecked = savedPropertyUnitEnabled
        binding.ivSupervisorIcon.isChecked = savedRepairLocationEnabled
        binding.ivMonitorUnitIcon.isChecked = savedCommunityNameEnabled
        binding.ivDesignUnitIcon.isChecked = savedBuildingInfoEnabled

        // 恢复内容字段文案
        MMKVUtils.getString("${prefix}latlng_value")?.let { if (it.isNotBlank()) binding.tvLatLngValue.text = it }
        MMKVUtils.getString("${prefix}altitude_value")?.let { if (it.isNotBlank()) binding.tvAltitudeValue.text = it }
        MMKVUtils.getString("${prefix}remark_value")?.let { if (it.isNotBlank()) binding.tvRemarkValue.text = it }
        MMKVUtils.getString("${prefix}weather_value")?.let { if (it.isNotBlank()) binding.tvWeatherValue.text = it }
        MMKVUtils.getString("${prefix}location_value")?.let { if (it.isNotBlank()) binding.tvLocationValue.text = it }
        latLngManuallyEdited =
            isLatLngManuallyEditedValue(binding.tvLatLngValue.text?.toString().orEmpty())
        MMKVUtils.getString("${prefix}title_value")?.let { if (it.isNotBlank()) binding.tvTitleValue.text = it }
        MMKVUtils.getString("${prefix}shoot_time_value")?.let { if (it.isNotBlank()) binding.tvShootTimeValue.text = it }
        MMKVUtils.getString("${prefix}modify_time_value")?.let { 
            if (it.isNotBlank()) {
                binding.tvModifyTimeValue.text = it
                // 从保存的修改时间中恢复预览时间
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

        // mode=23 不再强制“维修人/维修内容/物业单位”常显，交给开关控制并从配置恢复
        if (currentWatermarkMode == 23) {
            binding.ivProjectAreaIcon.isEnabled = true
            binding.ivLeaderIcon.isEnabled = true
            binding.ivBuildUnitIcon.isEnabled = true
            LogUtil.d(TAG, "restoreWatermarkConfig mode=23 toggles enabled for repair/person/unit")
        }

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

        MMKVUtils.getString("${prefix}repair_content")?.let { value ->
            if (value.isNotBlank()) {
                previewRepairContentText = value
                binding.tvProjectContentValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}repair_location")?.let { value ->
            if (value.isNotBlank()) {
                previewRepairLocationText = value
                binding.tvSupervisorValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}community_name")?.let { value ->
            if (value.isNotBlank()) {
                previewCommunityNameText = value
                binding.tvMonitorUnitValue.text = value
            }
        }

        MMKVUtils.getString("${prefix}building_info")?.let { value ->
            if (value.isNotBlank()) {
                previewBuildingInfoText = value
                binding.tvDesignUnitValue.text = value
            }
        }

        LogUtil.d(
            TAG,
            "restoreWatermarkConfig mode=$currentWatermarkMode showLatLng=$savedShowLatLng " +
                    "showAltitude=$savedShowAltitude showRemark=$savedShowRemark " +
                    "repairPersonEnabled=$savedRepairPersonEnabled repairProjectEnabled=$savedRepairProjectEnabled propertyUnitEnabled=$savedPropertyUnitEnabled " +
                    "repairContentEnabled=$savedRepairContentEnabled repairLocationEnabled=$savedRepairLocationEnabled communityNameEnabled=$savedCommunityNameEnabled buildingInfoEnabled=$savedBuildingInfoEnabled"
        )

        applyRepairPersonToPreview()
        applyRepairProjectToPreview()
        applyPropertyUnitToPreview()
        applyRepairContentToPreview()
        applyRepairLocationToPreview()
        applyCommunityNameToPreview()
        applyBuildingInfoToPreview()
            updatePreviewVisibility()
        } finally {
            isRestoringConfig = false
        }
    }

    /**
     * 应用标题到预览布局
     */
    private fun applyTitleToPreview() {
        if (dynamicHeaderTitleView == null) {
            return
        }
        val value = binding.tvTitleValue.text?.toString().orEmpty()
        dynamicHeaderTitleView?.text = value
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
     * 实现维修项目（维修内容）编辑与预览同步
     */
    private fun applyRepairProjectToPreview() {
        if (dynamicRepairProjectView == null) {
            return
        }
        val value = previewRepairProjectText
        if (value.isNotBlank()) {
            // 根据 XML 标签修改为“维修内容”
            dynamicRepairProjectView?.text = "维修内容： $value"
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

    /**
     * 实现报修人编辑与预览同步
     */
    private fun applyRepairContentToPreview() {
        if (dynamicRepairContentView == null) {
            return
        }
        val value = previewRepairContentText
        if (value.isNotBlank()) {
            // 根据 XML 标签修改为“报修人”
            dynamicRepairContentView?.text = "报修人： $value"
        }
    }

    /**
     * 应用维修位置到预览布局
     */
    private fun applyRepairLocationToPreview() {
        if (dynamicRepairLocationView == null) {
            return
        }
        val value = previewRepairLocationText
        if (value.isNotBlank()) {
            dynamicRepairLocationView?.text = "维修位置： $value"
        }
    }

    /**
     * 应用小区名称到预览布局
     */
    private fun applyCommunityNameToPreview() {
        if (dynamicCommunityNameView == null) {
            return
        }
        val value = previewCommunityNameText
        if (value.isNotBlank()) {
            dynamicCommunityNameView?.text = "小区名称： $value"
        }
    }

    /**
     * 应用楼宇门窗到预览布局
     */
    private fun applyBuildingInfoToPreview() {
        if (dynamicBuildingInfoView == null) {
            return
        }
        val value = previewBuildingInfoText
        if (value.isNotBlank()) {
            dynamicBuildingInfoView?.text = "楼宇门窗： $value"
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
                dynamicTimeView?.text = previewTimeText
                dynamicDateView?.text = previewDateText
                MMKVUtils.put("watermark_${currentWatermarkMode}_use_custom_time", true)
            }

            LogUtil.d(
                TAG,
                "showTimeSelectPopup confirm isShootTime=$isShootTime time=$selectedTime date=$selectedDate dateTime=$selectedDateTime"
            )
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

