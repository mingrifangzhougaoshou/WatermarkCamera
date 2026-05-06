package com.hzyyg.syxjzddk.splash

import android.view.View
import android.widget.Toast
import android.util.TypedValue
import android.widget.ImageView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.AppUtils
import com.dream.baselib.utils.GlideUtils
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.common.adn.AdManager
import com.dream.common.manager.FeedbackManager
import com.dream.common.privacy.PrivacyManager
import com.dream.common.utils.AndroidIdHelper
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityMineBinding
import com.hzyyg.syxjzddk.pop.IosChoicePopup
import com.hzyyg.syxjzddk.pop.WatermarkOrientationBottomPopup
import com.hzyyg.syxjzddk.service.CountdownService
import com.hzyyg.syxjzddk.service.CountdownServiceConnector
import com.hzyyg.syxjzddk.service.CountdownState
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.utils.DataUtils
import com.hzyyg.syxjzddk.utils.LoginInitGuard
import com.hzyyg.syxjzddk.utils.VipGoodsDebugLogger
import com.hzyyg.syxjzddk.utils.VipHelper
import com.hzyyg.syxjzddk.utils.VipSaleCountdownHelper
import com.lxj.xpopup.XPopup
import com.manager.AccountManager
import com.manager.LoginResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import oooO0OOOoo.data.GoodsItem
import oooO0OOOoo.data.GoodsInfo
import oooO0OOOoo.data.UserInfo
import oooO0OOOoo.interfaces.login.LoginConstants.LOGIN_PHONE
import oooO0OOOoo.interfaces.login.LoginConstants.LOGIN_PHONE_ONE
import oooO0OOOoo.interfaces.login.LoginConstants.LOGIN_WECHAT
import java.text.SimpleDateFormat
import java.util.Locale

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
    }

    private lateinit var serviceConnector: CountdownServiceConnector
    private var countdownId: String = ""
    private var countdownInitialized: Boolean = false
    private var pendingOpenAccountAfterLogin: Boolean = false
    private var pendingSaleDurationMs: Long = 0L
    private var originalHeaderTopPadding: Int = 0
    private var originalScrollBottomPadding: Int = 0

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        originalHeaderTopPadding = binding.headerContainer.paddingTop
        originalScrollBottomPadding = binding.scrollContainer.paddingBottom
        applyHeaderTopInset()
        applyScrollBottomInset()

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

    private fun applyHeaderTopInset() {
        val updatedPaddingTop = originalHeaderTopPadding + getStatusBarHeight()
        binding.headerContainer.setPadding(
            binding.headerContainer.paddingLeft,
            updatedPaddingTop,
            binding.headerContainer.paddingRight,
            binding.headerContainer.paddingBottom
        )
    }

    private fun getStatusBarHeight(): Int {
        val insets = ViewCompat.getRootWindowInsets(window.decorView)
        insets?.let {
            return it.getInsets(WindowInsetsCompat.Type.systemBars()).top
        }
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) {
            resources.getDimensionPixelSize(resourceId)
        } else {
            (24 * resources.displayMetrics.density).toInt()
        }
    }

    private fun getNavigationBarHeight(): Int {
        val insets = ViewCompat.getRootWindowInsets(window.decorView)
        insets?.let {
            return it.getInsets(WindowInsetsCompat.Type.systemBars()).bottom
        }
        val resourceId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resourceId > 0) {
            resources.getDimensionPixelSize(resourceId)
        } else {
            0
        }
    }

    private fun applyScrollBottomInset() {
        binding.scrollContainer.setPadding(
            binding.scrollContainer.paddingLeft,
            binding.scrollContainer.paddingTop,
            binding.scrollContainer.paddingRight,
            originalScrollBottomPadding + getNavigationBarHeight()
        )
    }

    override fun initData() {
        AdManager.showHalfScreenAd("ad_mine_half",this)

        serviceConnector = CountdownServiceConnector(this)
        serviceConnector.bindService()
        lifecycleScope.launch {
            serviceConnector.serviceState.collect { service ->
                val countdownService = service ?: return@collect
                if (VipHelper.isMemberUser()) {
                    pendingSaleDurationMs = 0L
                    binding.rlSale.visibility = View.GONE
                    return@collect
                }
                if (!countdownInitialized) {
                    initCountdownListener(countdownService)
                } else {
                    syncSaleCountdownOnResume()
                }
            }
        }
        requestVipGoodsAndRefresh()
    }

    override fun onStart() {
        super.onStart()
        // 每次进入页面强制检查
        initUserInfo()
        requestVipGoodsAndRefresh()
        if (pendingOpenAccountAfterLogin && isRealAccountLogin()) {
            pendingOpenAccountAfterLogin = false
            binding.root.post { AccountManager.intoAccountManager(this) }
        }
    }

    override fun observeData() {
    }

    override fun setListeners() {


        // 顶部登录区域
        binding.headerContainer.setOnClickListener {
            LogUtil.d(TAG, "click headerContainer open account entry")
            openAccountEntryByLib()
        }
        binding.llLogin.setOnClickListener {
            LogUtil.d(TAG, "click llLogin open account entry")
            openAccountEntryByLib()
        }
        binding.tvLogin.setOnClickListener {
            LogUtil.d(TAG, "click tvLogin open account entry")
            openAccountEntryByLib()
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
            openAccountEntryByLib()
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
        val options = arrayOf("随屏幕旋转", "锁定水印方向")
        val current =
            MMKVUtils.getString(DataUtils.WATERMARK_DIRECTION) ?: DEFAULT_WATERMARK_ORIENTATION
        val checkedItem = if (current.contains("固定") || current.contains("锁定")) 1 else 0

        XPopup.Builder(this)
            .isDestroyOnDismiss(true)
            .asCustom(
                WatermarkOrientationBottomPopup(
                    context = this,
                    title = "水印方向",
                    options = options.toList(),
                    checkedIndex = checkedItem,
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
        binding.switchLogoWatermark.isChecked =
            MMKVUtils.getBoolean(DataUtils.RIGHT_LOGO, false)
        syncSaleCountdownOnResume()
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
        if (VipHelper.isMemberUser()) {
            binding.shimm.visibility = View.VISIBLE
            initVipWithValid()
        } else {
            binding.tvVipTime.visibility = View.GONE
        }
        if (userInfo != null && !VipHelper.isDeviceLogin()) {
            initUserWithLogin(userInfo)
        } else {
            initUserWithNotLogin()
        }
    }

    private fun requestVipGoodsAndRefresh() {
        lifecycleScope.launch {
            val goods = withContext(Dispatchers.IO) {
                AccountManager.vipGoodsInfo()
            }
            DataUtils.Flag.goodInfo = goods
            VipGoodsDebugLogger.logGoods(TAG, goods)
            initVipInfo()
        }
    }

    private fun initVipInfo() {
        // 1.有会员 -> 展示会员信息
        // 2.无会员有套餐 -> 展示套餐信息
        // 3.无会员无套餐 -> 展示默认会员模块
        val isVip = VipHelper.isMemberUser()

        if (isVip) {
            pendingSaleDurationMs = 0L
            binding.shimm.visibility = View.VISIBLE
            binding.rlSale.visibility = View.GONE
            initVipWithValid()
        } else {
            val goods = DataUtils.Flag.goodInfo
            val good = findSaleCountdownGoods(goods)
            if (good == null) {
                pendingSaleDurationMs = 0L
                binding.shimm.visibility = View.VISIBLE
                initVipWithDefault()
                renderSaleCountdownIfNeeded()
            } else {
                val countdownDurationMs =
                    VipSaleCountdownHelper.resolveBackendCountdownDurationMs(good.limitTime)
                pendingSaleDurationMs = countdownDurationMs
                binding.shimm.visibility = View.VISIBLE
                initVipWithNotValid(good)
                renderSaleCountdownIfNeeded()
                if (VipSaleCountdownHelper.canUseSaleCountdown() && countdownDurationMs > 0L) {
                    initSaleCountdown(good)
                }
            }
        }
    }

    private fun initUserWithLogin(userInfo: UserInfo) {
        val loginType = AccountManager.loginType().orEmpty().trim()
        val isPhoneLogin = loginType == LOGIN_PHONE || loginType == LOGIN_PHONE_ONE
        val isWechatLogin = loginType == LOGIN_WECHAT
        val avatarUrl = userInfo.avatarUrl.orEmpty().trim()
        val nickName = userInfo.nickName.orEmpty().trim()
        val userName = userInfo.username.orEmpty().trim()
        val displayName = when {
            isPhoneLogin -> DEFAULT_LOGIN_NAME
            nickName.isNotEmpty() -> nickName
            isWechatLogin && userName.isNotEmpty() -> userName
            else -> DEFAULT_LOGIN_NAME
        }
        binding.tvUserId.visibility = View.VISIBLE
        binding.tvUserId.text = "ID:${obtainUserId()}"
        if (!isPhoneLogin && avatarUrl.isNotEmpty()) {
            GlideUtils.loadCircleImage(this, avatarUrl, binding.ivAvatar)
            applyAvatarDisplay(useDefaultAvatar = false)
        } else {
            binding.ivAvatar.setImageResource(R.drawable.default_avatar)
            applyAvatarDisplay(useDefaultAvatar = true)
        }
        LogUtil.d(
            TAG,
            "initUserWithLogin loginType=$loginType id=${userInfo.id} avatarUrl=$avatarUrl nickName=$nickName userName=$userName displayName=$displayName"
        )
        binding.tvLogin.text = displayName
        binding.tvLoginDesc.text = "Hi 欢迎使用水印相机自助打卡"
        applyLoginHeaderStyle(isLogin = true)
        binding.ivVipTag.visibility = if (VipHelper.isMemberUser()) View.VISIBLE else View.GONE
        binding.llAccount.visibility = View.VISIBLE
        binding.viewLine.visibility = View.VISIBLE
        binding.llLogin.setOnClickListener {
            openAccountEntryByLib()
        }
    }

    private fun initUserWithNotLogin() {
        binding.tvUserId.visibility = View.VISIBLE
        binding.tvUserId.text = "ID:${obtainUserId()}"
        binding.ivAvatar.setImageResource(R.drawable.default_avatar)
        applyAvatarDisplay(useDefaultAvatar = true)
        binding.tvLogin.text = "点击登录"
        binding.tvLoginDesc.text = "登录享受更多权限"
        applyLoginHeaderStyle(isLogin = false)
        binding.ivVipTag.visibility = View.GONE
        binding.llAccount.visibility = View.VISIBLE
        binding.viewLine.visibility = View.VISIBLE
        binding.llLogin.setOnClickListener {
            openAccountEntryByLib()
        }
        binding.llAccount.setOnClickListener {
            openAccountEntryByLib()
        }
    }

    /**
     * 账号管理入口统一走依赖库：
     * 1. 已登录 -> 直接进入账号管理页
     * 2. 未登录 -> 先拉起依赖库登录，成功后进入账号管理页
     */
    private fun openAccountEntryByLib() {
        val isLogin = isRealAccountLogin()
        if (isLogin) {
            AccountManager.intoAccountManager(this)
            return
        }
        pendingOpenAccountAfterLogin = true
        LoginInitGuard.goLoginSafely(this, false, false) { result ->
            when (result) {
                is LoginResult.Success -> {
                    initUserInfo()
                    binding.root.post {
                        AccountManager.intoAccountManager(this)
                    }
                    pendingOpenAccountAfterLogin = false
                }

                is LoginResult.Cancel -> {
                    pendingOpenAccountAfterLogin = false
                    "已取消登录".toast()
                }

                is LoginResult.Failed -> {
                    pendingOpenAccountAfterLogin = false
                    "登录失败".toast()
                }
            }
        }
    }

    private fun isRealAccountLogin(): Boolean {
        return AccountManager.obtainUserInfo() != null && !VipHelper.isDeviceLogin()
    }

    private fun applyLoginHeaderStyle(isLogin: Boolean) {
        if (isLogin) {
            binding.llLogin.setBackgroundColor(0x00000000)
            binding.llLogin.setPadding(0, 0, 0, 0)
            updateAvatarSize(dp(60))
            binding.tvLoginDesc.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            binding.tvLoginDesc.setTextColor(0xFF999999.toInt())
        } else {
            binding.llLogin.background = null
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

    private fun applyAvatarDisplay(useDefaultAvatar: Boolean) {
        binding.ivAvatar.scaleType = if (useDefaultAvatar) {
            ImageView.ScaleType.CENTER_INSIDE
        } else {
            ImageView.ScaleType.CENTER_CROP
        }
        val inset = if (useDefaultAvatar) dp(2) else 0
        binding.ivAvatar.setPadding(inset, inset, inset, inset)
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun initVipWithValid() {
        binding.tvVipText.text = "尊贵的会员用户！"
        binding.tvGrantVip.visibility = View.GONE
        binding.tvVipTime.visibility = View.VISIBLE
        binding.tvVipTime.text = buildVipExpireText()
        pendingSaleDurationMs = 0L
        binding.rlSale.visibility = View.GONE
        binding.clVipBanner.setOnClickListener { "您已是超级会员".toast() }
        binding.shimm.stopShimmerAnimation()
    }

    private fun initVipWithNotValid(goodInfo: GoodsItem) {
        binding.tvVipText.text = "解锁会员权益！"
        binding.tvGrantVip.text = "9.9元起丨立即开通"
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
        if (VipHelper.isMemberUser()) {
            pendingSaleDurationMs = 0L
            binding.rlSale.visibility = View.GONE
            return
        }
        val service = serviceConnector.getService()
        val countdownDurationMs =
            VipSaleCountdownHelper.resolveBackendCountdownDurationMs(goodInfo.limitTime)
        pendingSaleDurationMs = countdownDurationMs
        LogUtil.d(
            TAG,
            "initSaleCountdown goodLimitTime=${goodInfo.limitTime} countdownDurationMs=$countdownDurationMs"
        )
        if (countdownDurationMs <= 0L) {
            renderSaleCountdownIfNeeded()
            return
        }
        if (VipSaleCountdownHelper.isSaleExpired()) {
            VipSaleCountdownHelper.resetSaleCountdownState(service)
        }
        renderSaleCountdownIfNeeded()
        if (service != null) {
            if (!countdownInitialized) {
                VipSaleCountdownHelper.resetGuestCountdownSession(service)
                initCountdownListener(service, countdownDurationMs)
            } else {
                syncSaleCountdownState(service, countdownDurationMs)
            }
        } else {
            renderSaleCountdownIfNeeded()
        }
    }

    private fun initCountdownListener(service: CountdownService, totalTime: Long? = null) {
        if (countdownInitialized) {
            return
        }
        if (VipHelper.isMemberUser()) {
            pendingSaleDurationMs = 0L
            binding.rlSale.visibility = View.GONE
            return
        }
        countdownInitialized = true
        countdownId = VipSaleCountdownHelper.getCountdownId()
        val durationMs = totalTime ?: VipSaleCountdownHelper.DEFAULT_SALE_COUNTDOWN_MS
        applySaleCountdownState(VipSaleCountdownHelper.ensureCountdownTaskActive(service, durationMs))

        service.countdownLiveData.observe(this) { map ->
            if (VipHelper.isMemberUser()) {
                pendingSaleDurationMs = 0L
                binding.rlSale.visibility = View.GONE
                return@observe
            }
            val latestCountdownId = VipSaleCountdownHelper.getCountdownId()
            if (latestCountdownId.isNotBlank() && latestCountdownId != countdownId) {
                syncSaleCountdownState(service, durationMs)
                return@observe
            }
            val state = map[countdownId]
            if (state == null) {
                syncSaleCountdownState(service, durationMs)
                return@observe
            }
            when (state) {
                is CountdownState.RUNNING -> {
                    applySaleCountdownState(state)
                }

                is CountdownState.FINISHED -> {
                    val latestIdAfterFinish = VipSaleCountdownHelper.getCountdownId()
                    if (latestIdAfterFinish.isNotBlank() && latestIdAfterFinish != countdownId) {
                        syncSaleCountdownState(service, durationMs)
                    } else {
                        VipSaleCountdownHelper.markSaleExpired()
                        pendingSaleDurationMs = 0L
                        binding.rlSale.visibility = View.GONE
                    }
                }

                is CountdownState.PAUSED -> {
                    applySaleCountdownState(VipSaleCountdownHelper.ensureCountdownTaskActive(service, durationMs))
                }

                is CountdownState.NONE -> {
                    applySaleCountdownState(VipSaleCountdownHelper.ensureCountdownTaskActive(service, durationMs))
                }

                else -> {
                }
            }
        }
        applySaleCountdownState(VipSaleCountdownHelper.ensureCountdownTaskActive(service, durationMs))
    }

    private fun applySaleCountdownState(state: CountdownState) {
        if (VipHelper.isMemberUser()) {
            pendingSaleDurationMs = 0L
            binding.rlSale.visibility = View.GONE
            return
        }
        when (state) {
            is CountdownState.RUNNING -> {
                countdownId = VipSaleCountdownHelper.getCountdownId()
                pendingSaleDurationMs = state.remainingTime
                showSaleCountdown(state.remainingTime)
            }

            is CountdownState.PAUSED -> {
                countdownId = VipSaleCountdownHelper.getCountdownId()
                pendingSaleDurationMs = state.remainingTime
                showSaleCountdown(state.remainingTime)
            }

            else -> {
                renderSaleCountdownIfNeeded()
            }
        }
    }

    private fun syncSaleCountdownState(service: CountdownService, durationMs: Long) {
        if (VipHelper.isMemberUser()) {
            pendingSaleDurationMs = 0L
            binding.rlSale.visibility = View.GONE
            return
        }
        val state = VipSaleCountdownHelper.ensureCountdownTaskActive(service, durationMs)
        countdownId = VipSaleCountdownHelper.getCountdownId()
        applySaleCountdownState(state)
    }

    private fun syncSaleCountdownOnResume() {
        if (VipHelper.isMemberUser()) {
            pendingSaleDurationMs = 0L
            binding.rlSale.visibility = View.GONE
            return
        }
        renderSaleCountdownIfNeeded()
        val good = findSaleCountdownGoods(DataUtils.Flag.goodInfo) ?: return
        initSaleCountdown(good)
    }

    private fun findSaleCountdownGoods(goods: GoodsInfo?): GoodsItem? {
        return goods
            ?.filterNotNull()
            ?.sortedByDescending { VipSaleCountdownHelper.resolveBackendCountdownDurationMs(it.limitTime) }
            ?.firstOrNull { VipSaleCountdownHelper.resolveBackendCountdownDurationMs(it.limitTime) > 0L }
    }

    private fun renderSaleCountdownIfNeeded(): Boolean {
        if (VipHelper.isMemberUser()) {
            binding.rlSale.visibility = View.GONE
            return false
        }
        if (!VipSaleCountdownHelper.canUseSaleCountdown() || VipSaleCountdownHelper.isSaleExpired()) {
            binding.rlSale.visibility = View.GONE
            return false
        }
        val remainingMs = resolveSaleCountdownMs()
        if (remainingMs <= 0L) {
            binding.rlSale.visibility = View.GONE
            return false
        }
        showSaleCountdown(remainingMs)
        return true
    }

    private fun resolveSaleCountdownMs(): Long {
        val persistedRemaining = VipSaleCountdownHelper.getRemainingTimeMs()
        return if (persistedRemaining > 0L) {
            persistedRemaining
        } else {
            pendingSaleDurationMs
        }
    }

    private fun showSaleCountdown(remainingMs: Long) {
        if (VipHelper.isMemberUser()) {
            pendingSaleDurationMs = 0L
            binding.rlSale.visibility = View.GONE
            return
        }
        binding.rlSale.visibility = View.VISIBLE
        binding.tvLimit.text = "限时特惠：${formatToHourMinSec(remainingMs)}"
    }

    private fun buildVipExpireText(): String {
        if (VipHelper.isPerpetualVip()) {
            return "终身会员"
        }
        val rawExpireTime = AccountManager.vipMexpireTime().orEmpty().trim()
        if (rawExpireTime.isNotEmpty()) {
            return "到期日：${formatVipExpireDate(rawExpireTime)}"
        }
        return "到期日：--"
    }

    private fun formatVipExpireDate(rawValue: String): String {
        val normalizedValue = rawValue.removePrefix("到期日：").trim()
        val patterns = listOf(
            "yyyy-MM-dd HH:mm:ss",
            "yyyy/MM/dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy/MM/dd HH:mm",
            "yyyy-MM-dd",
            "yyyy/MM/dd",
            "yyyy-M-d HH:mm:ss",
            "yyyy/M/d HH:mm:ss",
            "yyyy-M-d HH:mm",
            "yyyy/M/d HH:mm",
            "yyyy-M-d",
            "yyyy/M/d"
        )
        patterns.forEach { pattern ->
            runCatching {
                val parser = SimpleDateFormat(pattern, Locale.getDefault()).apply {
                    isLenient = false
                }
                val parsedDate = parser.parse(normalizedValue) ?: return@runCatching null
                SimpleDateFormat("yyyy/M/d", Locale.getDefault()).format(parsedDate)
            }.getOrNull()?.let { formatted ->
                return formatted
            }
        }
        return normalizedValue.split(" ").firstOrNull().orEmpty().replace("-", "/")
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
