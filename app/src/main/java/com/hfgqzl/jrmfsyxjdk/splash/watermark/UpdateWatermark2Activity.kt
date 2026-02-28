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
import com.dream.baselib.ext.gone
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
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityWatermark2Binding
import com.hfgqzl.jrmfsyxjdk.entry.WeatherInfo
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.SimpleMarkRntry
import com.hfgqzl.jrmfsyxjdk.splash.location.ChooseLocationActivity
import com.hfgqzl.jrmfsyxjdk.splash.setting.ElevationActivity
import com.hfgqzl.jrmfsyxjdk.splash.setting.LatActivity
import com.hfgqzl.jrmfsyxjdk.splash.setting.RemarkActivity
import com.hfgqzl.jrmfsyxjdk.splash.setting.UpdateWeatherActivity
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

class UpdateWatermark2Activity : BaseActivity<ActivityWatermark2Binding>() {

    companion object {
        private const val TAG = "WatermarkActivity"
        const val EXTRA_WATERMARK_MODE = "extra_watermark_mode"
    }

    private var currentWatermarkMode: Int = 1

    private var dynamicWatermarkView: View? = null
    private var dynamicTitleView: TextView? = null
    private var dynamicTimeView: TextView? = null
    private var dynamicDateView: TextView? = null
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

    private var previewTimeText: String = ""
    private var previewDateText: String = ""
    private var previewTitleText: String = ""
    private var previewProjectContentText: String = ""
    private var previewProjectAreaText: String = ""
    private var previewLeaderText: String = ""

    private var isProjectContentEnabled: Boolean = true
    private var isProjectAreaEnabled: Boolean = false
    private var isLeaderEnabled: Boolean = false
    private var isWeatherEnabled: Boolean = false
    private var isLocationEnabled: Boolean = false

    private var currentScaleProgress: Int = 50
    private var currentTextColor: Int = 0
    private var isStyleTab: Boolean = false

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
                updatePreviewVisibility()
            }
        }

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

    private val locationEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            LogUtil.d(TAG, "locationEditLauncher resultCode=${result.resultCode}")
            // ChooseLocationActivity 会在内部保存 LOCATION_ADDRESS，但不会 setResult(RESULT_OK)。
            // 因此这里不根据 resultCode 判断，直接刷新缓存的地点信息即可。
            refreshLocationFromCache()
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

        LogUtil.d(TAG, "initView start")
        // 读取从水印列表弹窗传递过来的当前水印样式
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
            else -> R.layout.layout_watermark_1
        }
    }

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

        // 绑定预览布局中的各个文本控件
        dynamicWatermarkView = view
        val headerTitleView = view.findViewById<TextView?>(R.id.tvHeaderTitle)
        val titleTagView = view.findViewById<TextView?>(R.id.tv_ti)
        dynamicTitleView = headerTitleView ?: titleTagView
        dynamicTimeView = view.findViewById(R.id.tvPreviewTime)
        dynamicDateView = view.findViewById(R.id.tvPreviewDate)
        dynamicLocationView = view.findViewById(R.id.tvPreviewLocation)
        dynamicWeatherView = view.findViewById(R.id.tvPreviewWeather)
        dynamicLatLngView = view.findViewById(R.id.tv_jw)
        dynamicAltitudeView = view.findViewById(R.id.tv_hb)
        dynamicRemarkView = view.findViewById(R.id.tv_bz)
        dynamicProjectContentView = view.findViewById(R.id.tvPreviewContent)

        val previewExtraView = view.findViewById<TextView?>(R.id.tvPreviewExtra)
        val previewAreaWqView = view.findViewById<TextView?>(R.id.tvPreviewWq)
        dynamicProjectAreaView = when {
            previewAreaWqView != null -> {
                LogUtil.d(TAG, "inflatePreviewWatermark use tvPreviewWq as projectAreaView")
                previewAreaWqView
            }
            previewExtraView != null && (previewExtraView.text?.startsWith("施工区域") == true || previewExtraView.text?.startsWith("问题描述") == true) -> {
                LogUtil.d(TAG, "inflatePreviewWatermark reuse tvPreviewExtra as projectAreaView")
                previewExtraView
            }
            else -> {
                LogUtil.d(TAG, "inflatePreviewWatermark no projectAreaView in current template")
                null
            }
        }
        dynamicLeaderView = view.findViewById(R.id.tvPreviewLeader)
        dynamicOtherContainer = view.findViewById(R.id.ll_other)
        dynamicLatLngContainer = view.findViewById(R.id.ll_jwd)
        dynamicAltitudeContainer = view.findViewById(R.id.ll_hb)
        dynamicRemarkContainer = view.findViewById(R.id.ll_bz)

        val inspectorNameView = view.findViewById<TextView?>(R.id.tv_name)
        when (currentWatermarkMode) {
            21 -> {
                // 21 号模板：常显标题与巡检类型
                headerTitleView?.visibility = View.VISIBLE
            }
            22 -> {
                // 22 号模板：不显示标题栏，巡检人常显
                binding.itemTitle.gone()
                titleTagView.text = "安保巡查"
                if (inspectorNameView != null) {
                    dynamicLeaderView = inspectorNameView
                }
            }
        }

        // 将示例时间和日期写入当前水印布局
        dynamicTitleView?.text = previewTitleText
        dynamicTimeView?.text = previewTimeText
        dynamicDateView?.text = previewDateText

        LogUtil.d(
            TAG,
            "inflatePreviewWatermark bindViews hasOther=${dynamicOtherContainer != null} " +
                    "latLngView=${dynamicLatLngView != null} altitudeView=${dynamicAltitudeView != null} " +
                    "remarkView=${dynamicRemarkView != null}"
        )

        updatePreviewVisibility()
    }

    // 初始化示例时间和工程字段默认值
    private fun initPreviewSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        val date = java.text.SimpleDateFormat("yyyy-MM-dd E", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        previewTimeText = time
        previewDateText = date
        previewTitleText = when (currentWatermarkMode) {
            21 -> "物业巡检水印"
            22 -> "安保巡检"
            else -> "物业巡检水印"
        }
        previewProjectContentText = ""
        previewProjectAreaText = ""
        previewLeaderText = ""
        LogUtil.d(TAG, "initPreviewSample time=$time date=$date")
    }

    // 初始化选项区域示例数据
    private fun initOptionSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val dateTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))

        // 物业模板中天气、地点默认不选中，可通过开关开启
        isWeatherEnabled = false
        isLocationEnabled = false
        binding.itemWeather.isEnabled = true
        binding.itemLocation.isEnabled = true
        binding.ivWeatherIcon.setImageResource(R.drawable.icon_xx_unselect)
        binding.ivLocationIcon.setImageResource(R.drawable.icon_xx_unselect)

        // 经纬度、海拔、备注默认关闭
        binding.ivLatLngIcon.isChecked = false
        binding.ivAltitudeIcon.isChecked = false
        binding.ivRemarkIcon.isChecked = false

        // 工程字段默认不在预览中展示
        isProjectContentEnabled = true
        isProjectAreaEnabled = false
        isLeaderEnabled = false
        binding.ivProjectContentIcon.isChecked = false
        binding.ivProjectAreaIcon.isChecked = false
        binding.ivLeaderIcon.isChecked = false

        // 巡检人在 21, 22 号模板中常显，勾选状态固定为选中
        if (currentWatermarkMode == 21) {
            // ID 21: 标题，拍摄时间，巡检类型，问题描述，巡检人常显
            binding.ivTitleIcon.isChecked = true
            binding.ivTitleIcon.isEnabled = false
            
            binding.ivProjectContentIcon.isChecked = true
            binding.ivProjectContentIcon.isEnabled = false
            isProjectContentEnabled = true
            
            binding.ivProjectAreaIcon.isChecked = true
            binding.ivProjectAreaIcon.isEnabled = false
            isProjectAreaEnabled = true
            
            isLeaderEnabled = true
            binding.ivLeaderIcon.isChecked = true
            binding.ivLeaderIcon.isEnabled = false
            
            LogUtil.d(TAG, "initOptionSample force enable fields for mode 21")
        } else if (currentWatermarkMode == 22) {
            // ID 22: 时间，地点，备注常显
            isLocationEnabled = true
            binding.ivLocationIcon.setImageResource(R.drawable.icon_xx_select)
            binding.itemLocation.isEnabled = false
            
            binding.ivRemarkIcon.isChecked = true
            binding.ivRemarkIcon.isEnabled = false
            
            LogUtil.d(TAG, "initOptionSample force enable fields for mode 22")
        } else {
            binding.ivLeaderIcon.isEnabled = true
        }

        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime
        binding.tvTitleValue.text = previewTitleText
        LogUtil.d(TAG, "initOptionSample dateTime=$dateTime")

        restoreWatermarkConfig()
        applyWeatherAndLocationDefaults()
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
                LocationHelper.lookupElevationFromLocalJson(this@UpdateWatermark2Activity, locationInfo)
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
            LogUtil.d(TAG, "click ivBack finish Watermark2Activity")
            finish()
        }

        binding.tvsave.setOnClickListener {
            LogUtil.d(TAG, "click tvsave save Watermark2Activity config")
            saveWatermarkConfig()
            saveSimpleMarkStyle()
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

        // 标题行点击弹出输入框
        binding.itemTitle.setOnClickListener {
            LogUtil.d(TAG, "click itemTitle edit title")
            val current = binding.tvTitleValue.text?.toString().orEmpty()
            XPopup.Builder(this)
                .autoOpenSoftInput(true)
                .dismissOnBackPressed(true)
                .dismissOnTouchOutside(true)
                .asInputConfirm("编辑标题", current) { text ->
                    val value = text.trim()
                    LogUtil.d(TAG, "itemTitle confirm value=$value")
                    if (value.isEmpty()) {
                        return@asInputConfirm
                    }
                    previewTitleText = value
                    binding.tvTitleValue.text = value
                    dynamicTitleView?.text = value
                }
                .show()
        }

        // “修改时间”条目点击弹出时间选择弹窗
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

        // 天气、地点图标点击切换展示状态，整行点击跳转编辑
        binding.ivWeatherIcon.setOnClickListener {
            isWeatherEnabled = !isWeatherEnabled
            val iconRes = if (isWeatherEnabled) R.drawable.icon_xx_select else R.drawable.icon_xx_unselect
            binding.ivWeatherIcon.setImageResource(iconRes)
            LogUtil.d(TAG, "click ivWeatherIcon toggle isWeatherEnabled=$isWeatherEnabled")
            updatePreviewVisibility()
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

        binding.ivLocationIcon.setOnClickListener {
            isLocationEnabled = !isLocationEnabled
            val iconRes =
                if (isLocationEnabled) R.drawable.icon_xx_select else R.drawable.icon_xx_none
            binding.ivLocationIcon.setImageResource(iconRes)
            LogUtil.d(TAG, "click ivLocationIcon toggle isLocationEnabled=$isLocationEnabled")
            updatePreviewVisibility()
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

        // 仅点击 CheckBox 本身触发切换基础字段显隐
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

        // 工程字段仅点击文案区域弹出输入框，勾选框控制显隐
        binding.ivProjectContentIcon.setOnCheckedChangeListener { _, isChecked ->
            isProjectContentEnabled = true
            LogUtil.d(TAG, "check ivProjectContentIcon isChecked=$isChecked ignoreVisibleControl")
            updatePreviewVisibility()
        }
        binding.itemProjectContent.setOnClickListener {
            LogUtil.d(TAG, "click itemProjectContent")
            val current = binding.tvProjectContentValue.text?.toString().orEmpty()
            showProjectFieldInputDialog("巡检类型", current) { value ->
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
            showProjectFieldInputDialog("问题描述", current) { value ->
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
            showProjectFieldInputDialog("巡检人", current) { value ->
                previewLeaderText = value
                binding.tvLeaderValue.text = if (value.isBlank()) "点击添加" else value
                applyLeaderToPreview()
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

    // 根据当前选项同步预览布局显隐与文案
    private fun updatePreviewVisibility() {
        // 获取各个选项的开关状态
        var showLatLng = binding.ivLatLngIcon.isChecked
        var showAltitude = binding.ivAltitudeIcon.isChecked
        var showRemark = binding.ivRemarkIcon.isChecked
        var showProjectContent = isProjectContentEnabled
        var showProjectArea = isProjectAreaEnabled
        var showLeader = isLeaderEnabled
        var showLocation = isLocationEnabled
        var showWeather = isWeatherEnabled

        // 根据水印 ID 强制显示部分字段（可修改不可隐藏逻辑）
        if (currentWatermarkMode == 21) {
            // ID 21: 标题，拍摄时间，巡检类型，问题描述，巡检人常显
            showProjectContent = true
            showProjectArea = true
            showLeader = true
            LogUtil.d(TAG, "updatePreviewVisibility force show fields for mode 21")
        } else if (currentWatermarkMode == 22) {
            // ID 22: 时间，地点，备注常显
            showLocation = true
            showRemark = true
            LogUtil.d(TAG, "updatePreviewVisibility force show fields for mode 22")
        }

        // 获取当前显示的文案
        val locationText = binding.tvLocationValue.text?.toString().orEmpty()
        val weatherText = binding.tvWeatherValue.text?.toString().orEmpty()
        val latLngText = binding.tvLatLngValue.text?.toString().orEmpty()
        val altitudeText = binding.tvAltitudeValue.text?.toString().orEmpty()
        val remarkText = binding.tvRemarkValue.text?.toString().orEmpty()

        // 更新预览布局中的文案，添加前缀
        dynamicLocationView?.text = if (locationText.startsWith("地点：")) locationText else "地点：$locationText"
        dynamicWeatherView?.text = if (weatherText.startsWith("天气：")) weatherText else "天气：$weatherText"
        dynamicLatLngView?.text = if (latLngText.startsWith("经纬度：")) latLngText else "经纬度：$latLngText"
        dynamicAltitudeView?.text = if (altitudeText.startsWith("海拔：")) altitudeText else "海拔：$altitudeText"
        dynamicRemarkView?.text = if (remarkText.startsWith("备注：")) remarkText else "备注：$remarkText"

        // 时间和日期在这些模板中通常是常显的
        dynamicTimeView?.visibility = View.VISIBLE
        dynamicDateView?.visibility = View.VISIBLE

        // 更新工程字段预览
        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()

        // 控制各个字段在预览中的显隐
        dynamicLocationView?.visibility =
            if (showLocation && dynamicLocationView != null) View.VISIBLE else View.GONE
        dynamicWeatherView?.visibility =
            if (showWeather && dynamicWeatherView != null) View.VISIBLE else View.GONE
        dynamicLatLngView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 容器显隐控制
        dynamicLatLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        dynamicAltitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        dynamicRemarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        dynamicProjectContentView?.visibility =
            if (showProjectContent && dynamicProjectContentView != null) View.VISIBLE else View.GONE
        dynamicProjectAreaView?.visibility =
            if (showProjectArea && dynamicProjectAreaView != null) View.VISIBLE else View.GONE
        dynamicLeaderView?.visibility =
            if (showLeader && dynamicLeaderView != null) View.VISIBLE else View.GONE

        // 只有当有额外信息显示时，才显示“其他”容器
        val anyExtraVisible = showLatLng || showAltitude || showRemark
        dynamicOtherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "updatePreviewVisibility mode=$currentWatermarkMode latlng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "content=$showProjectContent area=$showProjectArea leader=$showLeader " +
                    "location=$showLocation weather=$showWeather anyExtraVisible=$anyExtraVisible"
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

    // 水印缩放逻辑，统一使用 ToolUtils.applyWatermarkScale 保证各页面一致行为
    private fun applyCurrentStyleToPreview() {
        applyScaleToPreview(currentScaleProgress)
        applyTextColorToPreview(currentTextColor)
    }

    private fun applyScaleToPreview(progress: Int) {
        // 统一水印缩放实现，避免各页面重复代码和行为差异
        ToolUtils.applyWatermarkScale(dynamicWatermarkView, progress, logTag = TAG)
    }

    // 应用文本颜色到预览中的所有文本，参考 UpdateWatermarkActivity 并补充物业字段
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
        dynamicProjectContentView?.setTextColor(color)
        dynamicProjectAreaView?.setTextColor(color)
        dynamicLeaderView?.setTextColor(color)
        setTextColorForAllTextViews(dynamicWatermarkView, color)
        LogUtil.d(TAG, "applyTextColorToPreview color=$color")
    }

    // 遍历预览布局中所有 TextView，统一设置字体颜色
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
            dynamicProjectContentView?.text = "巡检类型： $value"
        }
    }

    private fun applyProjectAreaToPreview() {
        if (dynamicProjectAreaView == null) {
            return
        }
        val value = previewProjectAreaText
        if (value.isNotBlank()) {
            dynamicProjectAreaView?.text = "问题描述： $value"
        }
    }

    private fun applyLeaderToPreview() {
        if (dynamicLeaderView == null) {
            return
        }
        val value = previewLeaderText
        if (value.isNotBlank()) {
            dynamicLeaderView?.text = "巡检人： $value"
        }
    }

    // 弹出底部时间选择弹窗，仅修改“修改时间”和预览时间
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

    /**
     * 使用定位和天气缓存初始化天气、地点、经纬度、海拔和备注文案
     */
    private fun applyWeatherAndLocationDefaults() {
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
                        "applyWeatherAndLocationDefaults use WEATHER_INFO weather=${info.weather} temp=${info.temperature}"
                    )
                }
            } catch (e: Exception) {
                LogUtil.e(
                    TAG,
                    "applyWeatherAndLocationDefaults parse WEATHER_INFO exception=${e.message}"
                )
                e.printStackTrace()
            }
        } else {
            binding.tvWeatherValue.text = "暂无"
            LogUtil.d(TAG, "applyWeatherAndLocationDefaults no WEATHER_INFO, use default weather=暂无")
        }

        val savedAddress = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (savedAddress != null) {
            val locationText = LocationHelper.formatLocationAddress(savedAddress)
            binding.tvLocationValue.text = locationText
            binding.tvAltitudeValue.text = "${savedAddress.altitude}米"
            binding.tvLatLngValue.text = "${savedAddress.latitude}、${savedAddress.longitude}"
            LogUtil.d(
                TAG,
                "applyWeatherAndLocationDefaults use LOCATION_ADDRESS=$savedAddress"
            )
        } else {
            binding.tvLocationValue.text = "请开启定位"
            binding.tvAltitudeValue.text = "0m"
            binding.tvLatLngValue.text = "暂无"
            LogUtil.d(
                TAG,
                "applyWeatherAndLocationDefaults no LOCATION_ADDRESS, use default location=请开启定位"
            )
        }

        binding.tvRemarkValue.text = "点击添加"
        updatePreviewVisibility()
    }

    private fun launchChooseLocation() {
        val intent = Intent(this, ChooseLocationActivity::class.java)
        locationEditLauncher.launch(intent)
    }

    private fun refreshLocationFromCache() {
        val savedAddress = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (savedAddress != null) {
            val locationText = LocationHelper.formatLocationAddress(savedAddress)
            binding.tvLocationValue.text = locationText
            binding.tvAltitudeValue.text = "${savedAddress.altitude}米"
            binding.tvLatLngValue.text = "${savedAddress.latitude}、${savedAddress.longitude}"
            LogUtil.d(TAG, "refreshLocationFromCache use LOCATION_ADDRESS=$savedAddress")
        } else {
            binding.tvLocationValue.text = "请开启定位"
            binding.tvAltitudeValue.text = "0m"
            binding.tvLatLngValue.text = "暂无"
            LogUtil.d(
                TAG,
                "refreshLocationFromCache no LOCATION_ADDRESS, use default location=请开启定位"
            )
        }
        updatePreviewVisibility()
    }

    private fun saveWatermarkConfig() {
        val prefix = "watermark_${currentWatermarkMode}_"
        MMKVUtils.put("${prefix}show_latlng", binding.ivLatLngIcon.isChecked)
        MMKVUtils.put("${prefix}show_altitude", binding.ivAltitudeIcon.isChecked)
        MMKVUtils.put("${prefix}show_remark", binding.ivRemarkIcon.isChecked)
        MMKVUtils.put("${prefix}show_location", isLocationEnabled)
        MMKVUtils.put("${prefix}show_weather", isWeatherEnabled)
        MMKVUtils.put("${prefix}enable_project_content", isProjectContentEnabled)
        MMKVUtils.put("${prefix}enable_project_area", isProjectAreaEnabled)
        MMKVUtils.put("${prefix}enable_leader", isLeaderEnabled)
        MMKVUtils.put("${prefix}title", previewTitleText)
        MMKVUtils.put("${prefix}project_content", previewProjectContentText)
        MMKVUtils.put("${prefix}project_area", previewProjectAreaText)
        MMKVUtils.put("${prefix}leader", previewLeaderText)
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
        val savedShowLocation =
            MMKVUtils.getBoolean("${prefix}show_location", isLocationEnabled)
        val savedShowWeather =
            MMKVUtils.getBoolean("${prefix}show_weather", isWeatherEnabled)

        binding.ivLatLngIcon.isChecked = savedShowLatLng
        binding.ivAltitudeIcon.isChecked = savedShowAltitude
        binding.ivRemarkIcon.isChecked = if (currentWatermarkMode == 22) true else savedShowRemark
        if (currentWatermarkMode == 22) {
            binding.ivRemarkIcon.isEnabled = false
        } else {
            binding.ivRemarkIcon.isEnabled = true
        }

        isLocationEnabled = if (currentWatermarkMode == 22) true else savedShowLocation
        isWeatherEnabled = savedShowWeather
        binding.ivLocationIcon.setImageResource(if (isLocationEnabled) R.drawable.icon_xx_select else R.drawable.icon_xx_unselect)
        if (currentWatermarkMode == 22) {
            binding.itemLocation.isEnabled = false
        } else {
            binding.itemLocation.isEnabled = true
        }
        binding.ivWeatherIcon.setImageResource(if (isWeatherEnabled) R.drawable.icon_xx_select else R.drawable.icon_xx_unselect)

        val savedProjectContentEnabled =
            MMKVUtils.getBoolean("${prefix}enable_project_content", isProjectContentEnabled)
        val savedProjectAreaEnabled =
            MMKVUtils.getBoolean("${prefix}enable_project_area", isProjectAreaEnabled)
        val savedLeaderEnabled =
            MMKVUtils.getBoolean("${prefix}enable_leader", isLeaderEnabled)

        isProjectContentEnabled = if (currentWatermarkMode == 21) true else savedProjectContentEnabled
        isProjectAreaEnabled = if (currentWatermarkMode == 21) true else savedProjectAreaEnabled
        isLeaderEnabled = if (currentWatermarkMode == 21 || currentWatermarkMode == 22) true else savedLeaderEnabled
        
        binding.ivProjectContentIcon.isChecked = isProjectContentEnabled
        binding.ivProjectAreaIcon.isChecked = isProjectAreaEnabled
        binding.ivLeaderIcon.isChecked = isLeaderEnabled

        if (currentWatermarkMode == 21) {
            binding.ivProjectContentIcon.isEnabled = false
            binding.ivProjectAreaIcon.isEnabled = false
            binding.ivLeaderIcon.isEnabled = false
            binding.ivTitleIcon.isEnabled = false
        } else if (currentWatermarkMode == 22) {
            // ID 22: 时间，地点，备注常显
            isLocationEnabled = true
            binding.ivLocationIcon.setImageResource(R.drawable.icon_xx_select)
            binding.itemLocation.isEnabled = false
            
            binding.ivRemarkIcon.isChecked = true
            binding.ivRemarkIcon.isEnabled = false
            
            // 其他字段由开关控制，恢复默认值或从配置中恢复
            isLeaderEnabled = savedLeaderEnabled
            binding.ivLeaderIcon.isChecked = savedLeaderEnabled
            binding.ivLeaderIcon.isEnabled = true
            
            isProjectContentEnabled = savedProjectContentEnabled
            binding.ivProjectContentIcon.isChecked = savedProjectContentEnabled
            binding.ivProjectContentIcon.isEnabled = true
            
            isProjectAreaEnabled = savedProjectAreaEnabled
            binding.ivProjectAreaIcon.isChecked = savedProjectAreaEnabled
            binding.ivProjectAreaIcon.isEnabled = true

            LogUtil.d(TAG, "restoreWatermarkConfig force enable fields for mode 22")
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
                    "locationEnabled=$isLocationEnabled weatherEnabled=$isWeatherEnabled " +
                    "contentEnabled=$savedProjectContentEnabled areaEnabled=$savedProjectAreaEnabled leaderEnabled=$isLeaderEnabled"
        )

        applyProjectContentToPreview()
        applyProjectAreaToPreview()
        applyLeaderToPreview()
        updatePreviewVisibility()
    }
}
