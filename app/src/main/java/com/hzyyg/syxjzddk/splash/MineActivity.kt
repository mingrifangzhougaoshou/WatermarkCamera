package com.hzyyg.syxjzddk.splash

import android.view.View
import android.widget.Toast
import android.util.TypedValue
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.gone
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.AppUtils
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.common.adn.AdManager
import com.dream.common.manager.FeedbackManager
import com.dream.common.privacy.PrivacyManager
import com.dream.common.utils.AndroidIdHelper
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityMineBinding
import com.hzyyg.syxjzddk.pop.IosChoicePopup
import com.hzyyg.syxjzddk.service.CountdownService
import com.hzyyg.syxjzddk.service.CountdownServiceConnector
import com.hzyyg.syxjzddk.service.CountdownState
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.utils.DataUtils
import com.hzyyg.syxjzddk.utils.VipHelper
import com.lxj.xpopup.XPopup
import com.manager.AccountManager
import kotlinx.coroutines.launch
import oooO0OOOoo.data.GoodsItem
import oooO0OOOoo.data.UserInfo

class MineActivity : BaseActivity<ActivityMineBinding>() {

    companion object {
        private const val TAG = "MineActivity"
        private const val DEFAULT_LOGIN_NAME = "飞翔的企鹅"
        // 照片分辨率默认值
        private const val DEFAULT_PHOTO_RESOLUTION = "高清 (3024*4032)"
        // 水印方向默认值
        private const val DEFAULT_WATERMARK_ORIENTATION = "随屏幕旋转"
        // 网格线依然使用本地 key
        private const val KEY_GRID_LINE = "SETTING_GRID_LINE"
        private const val SALE_COUNTDOWN_MS = 24L * 60L * 60L * 1000L
    }

    private lateinit var serviceConnector: CountdownServiceConnector
    private var countdownId: String = ""
    private var countdownInitialized: Boolean = false

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        // 初始化版本文案
        val versionName = AppUtils.getAppVersionName(this)
        binding.tvVersion.text = "V$versionName"
        LogUtil.d(TAG, "initView versionName=$versionName")

        // 读取本地配置初始化开关状态（相机设置）
        val burstMode = MMKVUtils.getBoolean(DataUtils.BURST_MODE, true)
        val saveOriginal = MMKVUtils.getBoolean(DataUtils.PRESERVE_BASE_IMAGE, false)
        val logoWatermark = MMKVUtils.getBoolean(DataUtils.RIGHT_LOGO, false)
        val shutterSound = MMKVUtils.getBoolean(DataUtils.PHOTO_SOUND, false)
        val gridLine = MMKVUtils.getBoolean(KEY_GRID_LINE, false)

        // 照片分辨率，若本地无值则写入默认值
        val savedPhotoResolution = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION)
        val photoResolution = if (savedPhotoResolution.isNullOrEmpty()) {
            LogUtil.d(TAG, "initView use default photoResolution=$DEFAULT_PHOTO_RESOLUTION")
            MMKVUtils.put(DataUtils.PHOTO_RESOLUTION, DEFAULT_PHOTO_RESOLUTION)
            DEFAULT_PHOTO_RESOLUTION
        } else {
            savedPhotoResolution
        }

        // 水印方向，若本地无值则写入默认值
        val savedWatermarkOrientation = MMKVUtils.getString(DataUtils.WATERMARK_DIRECTION)
        val watermarkOrientation = if (savedWatermarkOrientation.isNullOrEmpty()) {
            LogUtil.d(TAG, "initView use default watermarkOrientation=$DEFAULT_WATERMARK_ORIENTATION")
            MMKVUtils.put(DataUtils.WATERMARK_DIRECTION, DEFAULT_WATERMARK_ORIENTATION)
            DEFAULT_WATERMARK_ORIENTATION
        } else {
            savedWatermarkOrientation
        }

        binding.switchBurstMode.isChecked = burstMode
        binding.switchSaveOriginal.isChecked = saveOriginal
        binding.switchLogoWatermark.isChecked = logoWatermark
        binding.switchShutterSound.isChecked = shutterSound
        binding.switchGridLine.isChecked = gridLine
        binding.tvPhotoResolution.text = "$photoResolution >"
        binding.tvWatermarkOrientation.text = "$watermarkOrientation >"
        disableOptionPressEffect()

        LogUtil.d(
            TAG,
            "initView burstMode=$burstMode saveOriginal=$saveOriginal logoWatermark=$logoWatermark shutterSound=$shutterSound gridLine=$gridLine photoResolution=$photoResolution watermarkOrientation=$watermarkOrientation"
        )
    }

    override fun initData() {
        AdManager.showHalfScreenAd("ad_mine_half",this)

        serviceConnector = CountdownServiceConnector(this)
        serviceConnector.bindService()
        lifecycleScope.launch {
            serviceConnector.serviceState.collect { service ->
                val countdownService = service ?: return@collect
                if (!countdownInitialized) {
                    initCountdownListener(countdownService)
                }
            }
        }
    }

    override fun onStart() {
        super.onStart()
        // 每次进入页面强制检查
        initUserInfo()
        initVipInfo()
    }

    override fun observeData() {
    }

    override fun setListeners() {
        // 关闭按钮
        binding.ivClose.setOnClickListener {
            LogUtil.d(TAG, "click ivClose finish MineActivity")
            finish()
        }

        // 顶部登录区域
        binding.headerContainer.setOnClickListener {
            LogUtil.d(TAG, "click headerContainer to login")
            // 预留跳转登录页面
        }


        // 连拍模式开关
        binding.itemBurstMode.setOnClickListener {
            binding.switchBurstMode.isChecked = !binding.switchBurstMode.isChecked
        }
        binding.switchBurstMode.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchBurstMode checked=$isChecked")
            MMKVUtils.put(DataUtils.BURST_MODE, isChecked)
        }

        // 保存原图开关
        binding.itemSaveOriginal.setOnClickListener {
            binding.switchSaveOriginal.isChecked = !binding.switchSaveOriginal.isChecked
        }
        binding.switchSaveOriginal.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchSaveOriginal checked=$isChecked")
            MMKVUtils.put(DataUtils.PRESERVE_BASE_IMAGE, isChecked)
        }

        // 右下角 logo 水印
        binding.itemLogoWatermark.setOnClickListener {
            binding.switchLogoWatermark.isChecked = !binding.switchLogoWatermark.isChecked
        }
        binding.switchLogoWatermark.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchLogoWatermark checked=$isChecked")
            MMKVUtils.put(DataUtils.RIGHT_LOGO, isChecked)
        }

        // 拍照声音
        binding.itemShutterSound.setOnClickListener {
            binding.switchShutterSound.isChecked = !binding.switchShutterSound.isChecked
        }
        binding.switchShutterSound.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchShutterSound checked=$isChecked")
            MMKVUtils.put(DataUtils.PHOTO_SOUND, isChecked)
        }

        // 网格线
        binding.itemGridLine.setOnClickListener {
            binding.switchGridLine.isChecked = !binding.switchGridLine.isChecked
        }
        binding.switchGridLine.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchGridLine checked=$isChecked")
            MMKVUtils.put(KEY_GRID_LINE, isChecked)
        }

        // 照片分辨率
        binding.itemPhotoResolution.setOnClickListener {
            LogUtil.d(TAG, "click itemPhotoResolution current=${binding.tvPhotoResolution.text}")
            startActivityExt<ResolutionSettingActivity>()
        }

        // 水印方向
        binding.itemWatermarkOrientation.setOnClickListener {
            LogUtil.d(TAG, "click itemWatermarkOrientation current=${binding.tvWatermarkOrientation.text}")
            showWatermarkOrientationDialog()
            // 预留后续弹出方向选择，选择后需要写回 DataUtils.WATERMARK_DIRECTION
        }

        // 账户管理
        binding.llAccount.setDebounceClickListener {
            AccountManager.intoAccountManager(this)
        }

        // 关于我们
        binding.llAbout.setOnClickListener {
            LogUtil.d(TAG, "click itemContactUs")
            openAbout()
        }

        // 意见反馈
        binding.llOpinion.setOnClickListener {
            LogUtil.d(TAG, "click itemFeedback")
            // 预留跳转意见反馈
            openFeedback()
        }

        // 隐私声明
        binding.llPrivacy.setOnClickListener {
            LogUtil.d(TAG, "click itemPrivacy")
            // 预留跳转隐私声明
            openPrivacyPolicy()
        }
    }

    private fun showResolutionDialog() {
        val options = arrayOf("低清 (640*480)", "一般 (1600*1200)", "高清 (2560*1920)", "超清 (4160*3120)")
        val current = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION) ?: DEFAULT_PHOTO_RESOLUTION
        var checkedItem = options.indexOfFirst { it.contains(current.split(" ").last()) }
        if (checkedItem == -1) checkedItem = 2 // 默认高清

        XPopup.Builder(this)
            .isDestroyOnDismiss(true)
            .asCustom(
                IosChoicePopup(
                    context = this,
                    title = "照片分辨率",
                    options = options.toList(),
                    checkedIndex = checkedItem,
                    cancelText = "取消"
                ) { _, option ->
                    val selected = option.toString()
                    MMKVUtils.put(DataUtils.PHOTO_RESOLUTION, selected)
                    binding.tvPhotoResolution.text = "$selected >"
                    LogUtil.d(TAG, "Resolution changed to: $selected")
                }
            )
            .show()
    }

    private fun showWatermarkOrientationDialog() {
        val options = arrayOf("随屏幕旋转", "固定方向")
        val current =
            MMKVUtils.getString(DataUtils.WATERMARK_DIRECTION) ?: DEFAULT_WATERMARK_ORIENTATION
        val checkedItem = if (current.contains("固定")) 1 else 0

        XPopup.Builder(this)
            .isDestroyOnDismiss(true)
            .asCustom(
                IosChoicePopup(
                    context = this,
                    title = "水印方向",
                    options = options.toList(),
                    checkedIndex = checkedItem,
                    cancelText = "取消"
                ) { _, option ->
                    val selected = option.toString()
                    MMKVUtils.put(DataUtils.WATERMARK_DIRECTION, selected)
                    binding.tvWatermarkOrientation.text = "$selected >"
                    LogUtil.d(TAG, "Watermark orientation changed to: $selected")
                }
            )
            .show()
    }

    override fun showLoading() {
    }

    private fun disableOptionPressEffect() {
        val optionRows = listOf(
            binding.itemBurstMode,
            binding.itemSaveOriginal,
            binding.itemLogoWatermark,
            binding.itemShutterSound,
            binding.itemGridLine,
            binding.itemPhotoResolution,
            binding.itemWatermarkOrientation
        )
        optionRows.forEach { row ->
            row.background = null
            row.foreground = null
            row.isHapticFeedbackEnabled = false
            row.isSoundEffectsEnabled = false
        }

        val switches = listOf(
            binding.switchBurstMode,
            binding.switchSaveOriginal,
            binding.switchLogoWatermark,
            binding.switchShutterSound,
            binding.switchGridLine
        )
        switches.forEach { switchView ->
            // 行点击统一处理切换，关闭开关控件自身点击态视觉反馈
            switchView.isClickable = false
            switchView.isFocusable = false
            switchView.isHapticFeedbackEnabled = false
            switchView.isSoundEffectsEnabled = false
        }
    }

    override fun onResume() {
        super.onResume()
        val current = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION, DEFAULT_PHOTO_RESOLUTION)
            ?: DEFAULT_PHOTO_RESOLUTION
        binding.tvPhotoResolution.text = "$current >"
    }

    //投诉反馈
    private fun openFeedback() {
        FeedbackManager.intoNewFeedback(this)
    }

    //关于我们
    private fun openAbout() {
        FeedbackManager.intoAbout(this)
    }

    private fun openPrivacyPolicy() {
        // 跳转到隐私清单页面
        PrivacyManager.intoPrivacyList(this)
    }

    private fun checkForUpdates() {
        // 这里可以检查应用更新
        "暂无新版本".toast(this, Toast.LENGTH_SHORT)
    }

    /**
     * 获取用户id用于展示
     *
     * @return
     */
    private fun obtainUserId(): String = AndroidIdHelper.get8DigitAndroidId(this)


    private fun initUserInfo() {
        val userInfo = AccountManager.obtainUserInfo()
        if (userInfo != null && !VipHelper.isDeviceLogin()) {
            initUserWithLogin(userInfo)
        } else {
            initUserWithNotLogin()
        }
    }

    private fun initVipInfo() {
        // 1.有会员 -> 展示会员信息
        // 2.无会员有套餐 -> 展示套餐信息
        // 3.无会员无套餐 -> 展示默认会员模块
        val isVip = VipHelper.isValidVip()
        val validTime = AccountManager.vipMexpireTime()

        if (isVip && validTime != null) {
            binding.shimm.visibility = View.VISIBLE
            binding.rlSale.visibility = View.GONE
            initVipWithValid()
        } else {
            val goods = DataUtils.Flag.goodInfo
            val good = goods?.getOrNull(2)
            if (good == null) {
                binding.shimm.visibility = View.VISIBLE
                binding.rlSale.visibility = View.GONE
                initVipWithDefault()
            } else {
                binding.shimm.visibility = View.VISIBLE
                binding.rlSale.visibility = View.VISIBLE
                initVipWithNotValid(good)
                initSaleCountdown(good)
            }
        }
    }

    private fun initUserWithLogin(userInfo: UserInfo) {
        binding.tvUserId.text = "ID:"  + userInfo.id
        binding.ivAvatar.setImageResource(R.drawable.tab3_icon_avatar)
        binding.tvLogin.text = DEFAULT_LOGIN_NAME
        binding.tvLoginDesc.text = "Hi 欢迎使用" + getString(R.string.app_name)
        applyLoginHeaderStyle(isLogin = true)
        binding.ivVipTag.visibility = if (VipHelper.isValidVip()) View.VISIBLE else View.GONE
        binding.llAccount.visibility = View.VISIBLE
        binding.viewLine.visibility = View.VISIBLE
        binding.llLogin.setOnClickListener {
            // 会员支付登录 回首页
            // 登录显示账号管理
        }
    }

    private fun initUserWithNotLogin() {
        binding.tvUserId.visibility = View.INVISIBLE
        binding.ivAvatar.setImageResource(R.drawable.default_avatar)
        binding.tvLogin.text = "点击登录"
        binding.tvLoginDesc.text = "登录享受更多权限"
        applyLoginHeaderStyle(isLogin = false)
        binding.ivVipTag.visibility = View.GONE
        binding.llAccount.visibility = View.VISIBLE
        binding.viewLine.visibility = View.VISIBLE
        binding.llLogin.setOnClickListener {
            val isBind = false
            AccountManager.goLogin(isBind, false) {

            }
        }
        binding.llAccount.setOnClickListener {
            val isBind = false
            AccountManager.goLogin(isBind, false) {}
        }
    }

    private fun applyLoginHeaderStyle(isLogin: Boolean) {
        if (isLogin) {
            binding.llLogin.setBackgroundColor(0x00000000)
            binding.llLogin.setPadding(0, 0, 0, 0)
            updateAvatarSize(dp(60))
            binding.tvLoginDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            binding.tvLoginDesc.setTextColor(0xFF999999.toInt())
        } else {
            binding.llLogin.setBackgroundResource(R.drawable.bg_mine_unlogin_card)
            binding.llLogin.setPadding(dp(16), dp(12), dp(16), dp(12))
            updateAvatarSize(dp(56))
            binding.tvLoginDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            binding.tvLoginDesc.setTextColor(0xFF8C8C8C.toInt())
        }
    }

    private fun updateAvatarSize(sizePx: Int) {
        val params = binding.ivAvatar.layoutParams
        params.width = sizePx
        params.height = sizePx
        binding.ivAvatar.layoutParams = params
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun initVipWithValid() {
        binding.tvVipText.text = "尊贵的会员用户！"
        binding.tvGrantVip.visibility = View.GONE
        binding.tvVipTime.visibility = View.VISIBLE
        if (VipHelper.isPerpetualVip()) {
            binding.tvVipTime.text = "到期日：永久会员"
        } else {
            val raw = VipHelper.getVipValidTime().orEmpty().trim()
            binding.tvVipTime.text =
                if (raw.startsWith("到期日")) raw else "到期日：$raw"
        }
        binding.rlSale.gone()
        binding.clVipBanner.setOnClickListener { "您已是超级会员".toast() }
        binding.shimm.stopShimmerAnimation()
    }

    private fun initVipWithNotValid(goodInfo: GoodsItem) {
        binding.tvVipText.text = "解锁会员权益！"
        // 每年价格
        val price = "%.1f".format(goodInfo.realPrice / 100.0)
        binding.tvGrantVip.text = "${price}元起丨立即开通"
        binding.shimm.startShimmerAnimation()
        binding.tvVipTime.visibility = View.GONE
        binding.tvGrantVip.visibility = View.VISIBLE
        binding.clVipBanner.setOnClickListener { startActivityExt<VipShowActivity>() }
    }

    private fun initVipWithDefault() {
        binding.tvVipText.text = "解锁会员权益！"
        binding.tvVipTime.visibility = View.GONE
        binding.tvGrantVip.visibility = View.VISIBLE
        binding.tvGrantVip.text = "9.9元起丨立即开通"
        binding.clVipBanner.setOnClickListener { startActivityExt<VipShowActivity>() }
    }


    private fun initSaleCountdown(goodInfo: GoodsItem) {
        val service = serviceConnector.getService()
        if (service != null && !countdownInitialized) {
            initCountdownListener(service)
        }
    }

    private fun initCountdownListener(service: CountdownService, totalTime: Long? = null) {
        if (countdownInitialized) {
            return
        }
        val timeMs = SALE_COUNTDOWN_MS
        countdownInitialized = true
        countdownId = DataUtils.Flag.countDownId
        service.countdownLiveData.observe(this) { map ->
            val state = map[countdownId]
            when (state) {
                is CountdownState.RUNNING -> {
                    binding.tvLimit.text = "限时特惠：${formatToHourMinSec(state.remainingTime)}"
                }

                is CountdownState.FINISHED -> {
                    binding.rlSale.visibility = View.GONE
                    countdownId = service.generateUniqueId()
                    DataUtils.Flag.countDownId = countdownId
                    service.startCountdown(countdownId, timeMs)
                }

                is CountdownState.PAUSED -> {
                }

                is CountdownState.NONE -> {
                    binding.rlSale.visibility = View.GONE
                }

                else -> {
                }
            }
        }
        if (countdownId.isEmpty()) {
            countdownId = service.generateUniqueId()
            DataUtils.Flag.countDownId = countdownId
            service.startCountdown(countdownId, timeMs)
        }
    }

    private fun formatToHourMinSec(totalMillis: Long): String {
        val totalSeconds = (totalMillis / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format("%02d时%02d分%02d", hours, minutes, seconds)
    }

    override fun onDestroy() {
        super.onDestroy()
        if (this::serviceConnector.isInitialized) {
            serviceConnector.unbindService()
        }
    }
}
