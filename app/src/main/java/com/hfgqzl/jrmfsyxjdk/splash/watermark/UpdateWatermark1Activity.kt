package com.hfgqzl.jrmfsyxjdk.splash.watermark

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
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityWatermark1Binding
import com.hfgqzl.jrmfsyxjdk.entry.WeatherInfo
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.GCMarkEntry
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.SimpleMarkRntry
import com.hfgqzl.jrmfsyxjdk.splash.setting.ElevationActivity
import com.hfgqzl.jrmfsyxjdk.splash.setting.LatActivity
import com.hfgqzl.jrmfsyxjdk.splash.setting.RemarkActivity
import com.hfgqzl.jrmfsyxjdk.splash.setting.UpdateWeatherActivity
import com.hfgqzl.jrmfsyxjdk.splash.location.ChooseLocationActivity
import com.hfgqzl.jrmfsyxjdk.splash.vip.VipShowActivity
import com.hfgqzl.jrmfsyxjdk.utils.LocationHelper
import com.hfgqzl.jrmfsyxjdk.utils.SpContent
import com.hfgqzl.jrmfsyxjdk.utils.ToolUtils
import com.hfgqzl.jrmfsyxjdk.utils.VipHelper
import com.lxj.xpopup.XPopup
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
    private var dynamicWeatherView: TextView? = null
    private var dynamicExtraView: TextView? = null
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
    // 拍摄时间是否在预览中展示（始终展示）
    private var isShootTimeEnabled: Boolean = true
    // 工程字段是否在预览中展示
    private var isProjectContentEnabled: Boolean = true
    private var isProjectAreaEnabled: Boolean = false
    private var isLeaderEnabled: Boolean = false
    private var isSupervisorEnabled: Boolean = false
    private var isBuildUnitEnabled: Boolean = false
    private var isMonitorUnitEnabled: Boolean = false
    private var isDesignUnitEnabled: Boolean = false

    // 样式编辑相关状态
    private var currentScaleProgress: Int = 50
    private var currentTextColor: Int = 0
    private var isStyleTab: Boolean = false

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
                applyWeatherToPreview(value)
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
                    startActivity(Intent(this, ChooseLocationActivity::class.java))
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
        // 读取从水印列表弹窗传递过来的当前水印样式
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        LogUtil.d(TAG, "initView: currentWatermarkMode=$currentWatermarkMode") // 添加关键 Log
        initPreviewSample()
        inflateDynamicWatermark()
        initOptionSample()
        restoreSimpleMarkStyle()
        initStylePanel()
    }

    // 初始化示例时间和日期文案
    private fun initPreviewSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        val date = java.text.SimpleDateFormat("yyyy-MM-dd E", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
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
        val layoutParams = android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER
        }
        container.addView(view, layoutParams)

        dynamicWatermarkView = view
        dynamicTitleView = view.findViewById(R.id.tvHeaderTitle)
        dynamicTimeView = view.findViewById(R.id.tvPreviewTime)
        dynamicDateView = view.findViewById(R.id.tvPreviewDate)
        dynamicLocationView = view.findViewById(R.id.tvPreviewLocation)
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
        dynamicLeaderView = view.findViewById(R.id.tvPreviewLeader)
        dynamicSupervisorView = view.findViewById(R.id.tvPreviewSupervisor)
        dynamicBuildUnitView = view.findViewById(R.id.tvPreviewBuildUnit)
        dynamicMonitorUnitView = view.findViewById(R.id.tvPreviewMonitorUnit)
        dynamicDesignUnitView = view.findViewById(R.id.tvPreviewDesignUnit)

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
                    "remarkView=${dynamicRemarkView != null} weatherView=${dynamicWeatherView != null} extraView=${dynamicExtraView != null}"
        )

        updatePreviewVisibility()
    }

    /**
     * 初始化选项区域示例数据
     */
    private fun initOptionSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val dateTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))

        // 天气、地点常显但允许点击进入编辑
        binding.itemWeather.isEnabled = true
        binding.itemLocation.isEnabled = true

        // 标题常显，禁止手动关闭
        binding.ivTitleIcon.isChecked = true
        binding.ivTitleIcon.isEnabled = false

        // 经纬度、海拔、备注默认关闭
        binding.ivLatLngIcon.isChecked = false
        binding.ivAltitudeIcon.isChecked = false
        binding.ivRemarkIcon.isChecked = false

        // 拍摄时间常显，不参与显隐控制，仅显示当前时间
        isShootTimeEnabled = true
        binding.ivShootTimeIcon.setImageResource(R.drawable.icon_xx_none)

        // 工程字段默认不在预览中展示
        isProjectContentEnabled = true
        isProjectAreaEnabled = false
        isLeaderEnabled = false
        isSupervisorEnabled = false
        isBuildUnitEnabled = false
        isMonitorUnitEnabled = false
        isDesignUnitEnabled = false
        binding.ivProjectContentIcon.isChecked = false
        binding.ivProjectAreaIcon.isChecked = false
        binding.ivLeaderIcon.isChecked = false
        binding.ivSupervisorIcon.isChecked = false
        binding.ivBuildUnitIcon.isChecked = false
        binding.ivMonitorUnitIcon.isChecked = false
        binding.ivDesignUnitIcon.isChecked = false

        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime
        binding.tvTitleValue.text = previewTitleText
        LogUtil.d(TAG, "initOptionSample dateTime=$dateTime")

        restoreWatermarkConfig()
    }

    override fun onResume() {
        super.onResume()
        val savedAddress = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (savedAddress != null) {
            val locationText = LocationHelper.formatLocationAddress(savedAddress)
            binding.tvLocationValue.text = locationText
            LogUtil.d(TAG, "onResume apply LOCATION_ADDRESS locationText=$locationText savedAddress=$savedAddress")
            updatePreviewVisibility()
        } else {
            LogUtil.d(TAG, "onResume LOCATION_ADDRESS is null, skip apply")
        }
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
        binding.tvLatLngValue.text = latLngText
        LogUtil.d(
            TAG,
            "refreshLatLngAndAltitudeOnEnter set latlng=$latLngText city=${locationInfo.city} district=${locationInfo.district} provider=${locationInfo.provider}"
        )
        updatePreviewVisibility()

        lifecycleScope.launch {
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

            val elevationText = "${elevation.roundToInt()}m"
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
            LogUtil.d(TAG, "click ivBack finish WatermarkActivity")
            finish()
        }

        binding.tvsave.setOnClickListener {
            LogUtil.d(TAG, "点击保存：更新 GCMarkEntry，删除旧水印并保存新水印")
            saveGCMarkEntry()
            saveWatermarkConfig()

            // 删除原水印配置，保存新的水印配置
            val key = getSimpleMarkKey()
            MMKVUtils.removeKey(key)
            saveSimpleMarkStyle()

            notifyWatermarkConfigChanged()
            finish()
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
            val dateTime =
                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(currentTimeMillis))
            binding.tvModifyTimeValue.text = dateTime
            LogUtil.d(TAG, "click tvModifyRefresh newTime=$dateTime")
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
                startActivity(Intent(this, ChooseLocationActivity::class.java))
            } else {
                val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                LogUtil.d(TAG, "click itemLocation reviewMode=false isVip=$isVip")
                if (isVip) {
                    startActivity(Intent(this, ChooseLocationActivity::class.java))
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


        // 仅点击 CheckBox 本身触发切换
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

        // 标题常显，不再响应勾选逻辑

        // 工程字段仅点击文案区域弹出输入框，勾选框单独控制显隐
        binding.ivProjectContentIcon.setOnCheckedChangeListener { _, isChecked ->
            // 施工内容常显，勾选框仅作为视觉提示，不参与显隐控制
            isProjectContentEnabled = true
            LogUtil.d(TAG, "check ivProjectContentIcon isChecked=$isChecked ignoreVisibleControl")
            updatePreviewVisibility()
        }
        binding.itemProjectContent.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectContent")
            val current = binding.tvProjectContentValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("施工内容", current) { value ->
                previewProjectContentText = value
                binding.tvProjectContentValue.text = if (value.isBlank()) "请输入内容" else value
                applyProjectContentToPreview()
            }
        }

        binding.ivProjectAreaIcon.setOnCheckedChangeListener { _, isChecked ->
            isProjectAreaEnabled = isChecked
            LogUtil.d(TAG, "check ivProjectAreaIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemProjectArea.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectArea")
            val current = binding.tvProjectAreaValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("施工区域", current) { value ->
                previewProjectAreaText = value
                binding.tvProjectAreaValue.text = if (value.isBlank()) "点击添加" else value
                applyProjectAreaToPreview()
            }
        }

        binding.ivLeaderIcon.setOnCheckedChangeListener { _, isChecked ->
            isLeaderEnabled = isChecked
            LogUtil.d(TAG, "check ivLeaderIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemLeader.setOnClickListener {
            LogUtil.d(TAG, "click itemLeader")
            val current = binding.tvLeaderValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("施工负责人", current) { value ->
                previewLeaderText = value
                binding.tvLeaderValue.text = if (value.isBlank()) "点击添加" else value
                applyLeaderToPreview()
            }
        }

        binding.ivSupervisorIcon.setOnCheckedChangeListener { _, isChecked ->
            isSupervisorEnabled = isChecked
            LogUtil.d(TAG, "check ivSupervisorIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemSupervisor.setOnClickListener {
            LogUtil.d(TAG, "click itemSupervisor")
            val current = binding.tvSupervisorValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("监理负责人", current) { value ->
                previewSupervisorText = value
                binding.tvSupervisorValue.text = if (value.isBlank()) "点击添加" else value
                applySupervisorToPreview()
            }
        }

        binding.ivBuildUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isBuildUnitEnabled = isChecked
            LogUtil.d(TAG, "check ivBuildUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemBuildUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemBuildUnit")
            val current = binding.tvBuildUnitValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("建设单位", current) { value ->
                previewBuildUnitText = value
                binding.tvBuildUnitValue.text = if (value.isBlank()) "点击添加" else value
                applyBuildUnitToPreview()
            }
        }

        binding.ivMonitorUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isMonitorUnitEnabled = isChecked
            LogUtil.d(TAG, "check ivMonitorUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemMonitorUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemMonitorUnit")
            val current = binding.tvMonitorUnitValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("监理单位", current) { value ->
                previewMonitorUnitText = value
                binding.tvMonitorUnitValue.text = if (value.isBlank()) "点击添加" else value
                applyMonitorUnitToPreview()
            }
        }

        binding.ivDesignUnitIcon.setOnCheckedChangeListener { _, isChecked ->
            isDesignUnitEnabled = isChecked
            LogUtil.d(TAG, "check ivDesignUnitIcon isChecked=$isChecked")
            updatePreviewVisibility()
        }
        binding.itemDesignUnit.setOnClickListener {
            LogUtil.d(TAG, "click itemDesignUnit")
            val current = binding.tvDesignUnitValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("设计单位", current) { value ->
                previewDesignUnitText = value
                binding.tvDesignUnitValue.text = if (value.isBlank()) "点击添加" else value
                applyDesignUnitToPreview()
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

    private fun updatePreviewVisibility() {
        // 读取各个可配置项当前的选中状态
        val showShootTime = true
        val showTitle = true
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

        applyWeatherToPreview(weatherText)

        // 同步标题与基础信息到预览布局
        dynamicTitleView?.text = binding.tvTitleValue.text?.toString().orEmpty()
        dynamicLocationView?.text = locationText
        dynamicLatLngView?.text = latLngText
        dynamicAltitudeView?.text = altitudeText
        dynamicRemarkView?.text = remarkText

        // 同步拍摄时间行的显隐（拍摄时间始终展示）
        dynamicTimeView?.visibility = View.VISIBLE
        dynamicDateView?.visibility = View.VISIBLE

        // 同步工程字段到预览布局
        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()
        applySupervisorToPreview()
        applyBuildUnitToPreview()
        applyMonitorUnitToPreview()
        applyDesignUnitToPreview()

        // 控制标题与其他基础字段显隐（标题、地点常显）
        dynamicTitleView?.visibility = if (dynamicTitleView != null) View.VISIBLE else View.GONE
        dynamicLocationView?.visibility = View.VISIBLE
        dynamicLatLngView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        dynamicLatLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 控制工程字段行显隐
        dynamicProjectContentView?.visibility =
            if (dynamicProjectContentView != null) View.VISIBLE else View.GONE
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
            "updatePreviewVisibility shootTime=$showShootTime title=$showTitle " +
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
        val selectedColor = ContextCompat.getColor(this, R.color.color_288DFF)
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
        val selectedColor = ContextCompat.getColor(this, R.color.color_288DFF)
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
        previewDateText = entry.data
        dynamicTimeView?.text = previewTimeText
        dynamicDateView?.text = previewDateText

        val restoredWeather = if (entry.weather.isBlank()) getCachedWeatherText() else entry.weather
        binding.tvWeatherValue.text = restoredWeather
        binding.tvLocationValue.text = entry.address
        binding.tvLatLngValue.text = entry.lat
        binding.tvAltitudeValue.text = entry.elevation
        binding.tvRemarkValue.text = if (entry.remark.isBlank()) "点击添加" else entry.remark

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
            dynamicWeatherView?.text = display
            dynamicWeatherView?.visibility = View.VISIBLE
            LogUtil.d(TAG, "applyWeatherToPreview use tvPreviewWeather weather=$display")
            return
        }

        val shouldApplyToExtra = dynamicExtraView != null && dynamicExtraView != dynamicProjectAreaView
        if (shouldApplyToExtra) {
            dynamicExtraView?.text = finalWeather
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
            .asInputConfirm(title, current) { text ->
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
        val value = previewProjectContentText
        if (value.isNotBlank()) {
            dynamicProjectContentView?.text = "施工内容： $value"
        }
    }

    private fun applyProjectAreaToPreview() {
        if (dynamicProjectAreaView == null) {
            return
        }
        val value = previewProjectAreaText
        if (value.isNotBlank()) {
            dynamicProjectAreaView?.text = "施工区域： $value"
        }
    }

    private fun applyLeaderToPreview() {
        if (dynamicLeaderView == null) {
            return
        }
        val value = previewLeaderText
        if (value.isNotBlank()) {
            dynamicLeaderView?.text = "施工负责人： $value"
        }
    }

    private fun applySupervisorToPreview() {
        if (dynamicSupervisorView == null) {
            return
        }
        val value = previewSupervisorText
        if (value.isNotBlank()) {
            dynamicSupervisorView?.text = "监理负责人： $value"
        }
    }

    private fun applyBuildUnitToPreview() {
        if (dynamicBuildUnitView == null) {
            return
        }
        val value = previewBuildUnitText
        if (value.isNotBlank()) {
            dynamicBuildUnitView?.text = "建设单位： $value"
        }
    }

    private fun applyMonitorUnitToPreview() {
        if (dynamicMonitorUnitView == null) {
            return
        }
        val value = previewMonitorUnitText
        if (value.isNotBlank()) {
            dynamicMonitorUnitView?.text = "监理单位： $value"
        }
    }

    private fun applyDesignUnitToPreview() {
        if (dynamicDesignUnitView == null) {
            return
        }
        val value = previewDesignUnitText
        if (value.isNotBlank()) {
            dynamicDesignUnitView?.text = "设计单位： $value"
        }
    }

    private fun saveWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"
        MMKVUtils.put("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        MMKVUtils.put("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        MMKVUtils.put("${prefix}show_remark", binding.ivRemarkIcon.isChecked)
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
        LogUtil.d(TAG, "saveWatermarkConfig mode=$currentWatermarkMode")
    }

    private fun restoreWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"

        // 优先从 SimpleMarkRntry 中恢复天气/地点/经纬度/海拔/备注等基础字段
        restoreSimpleMarkEntry()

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
            // 选择时间后，仅更新“修改时间”，拍摄时间保持不变
            val selectedTime = java.text.SimpleDateFormat(
                "HH:mm",
                java.util.Locale.getDefault()
            ).format(calendar.time)
            val selectedDate = java.text.SimpleDateFormat(
                "yyyy-MM-dd E",
                java.util.Locale.getDefault()
            ).format(calendar.time)
            val selectedDateTime = java.text.SimpleDateFormat(
                "yyyy-MM-dd HH:mm",
                java.util.Locale.getDefault()
            ).format(calendar.time)

            previewTimeText = selectedTime
            previewDateText = selectedDate
            binding.tvModifyTimeValue.text = selectedDateTime
            dynamicTimeView?.text = previewTimeText
            dynamicDateView?.text = previewDateText

            LogUtil.d(
                TAG,
                "showTimeSelectPopup confirm time=$selectedTime date=$selectedDate dateTime=$selectedDateTime"
            )
        }
        pop.quickShow(this)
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
