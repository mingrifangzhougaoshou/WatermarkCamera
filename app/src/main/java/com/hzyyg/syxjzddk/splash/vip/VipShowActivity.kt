package com.hzyyg.syxjzddk.splash.vip

import android.text.Html
import android.text.Spannable
import android.text.SpannableString
import android.text.style.StrikethroughSpan
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.gone
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.ext.toast
import com.dream.baselib.ext.visible
import com.dream.baselib.utils.LogUtil
import com.dream.senalib.advanced_popup.CenterConfirmPopup
import com.dream.senalib.advanced_popup.tools.quickShow
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityVipShowBinding
import com.hzyyg.syxjzddk.home.HomeActivity
import com.hzyyg.syxjzddk.service.CountdownService
import com.hzyyg.syxjzddk.service.CountdownServiceConnector
import com.hzyyg.syxjzddk.service.CountdownState
import com.hzyyg.syxjzddk.utils.DataUtils
import com.hzyyg.syxjzddk.utils.LoginInitGuard
import com.hzyyg.syxjzddk.utils.VipGoodsDebugLogger
import com.hzyyg.syxjzddk.utils.VipHelper
import com.hzyyg.syxjzddk.utils.VipSaleCountdownHelper
import com.manager.AccountManager
import com.manager.LoginResult
import com.dream.common.manager.PreferenceManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import oooO0OOOoo.api.ApiManager
import oooO0OOOoo.data.GoodsInfo
import oooO0OOOoo.data.GoodsItem
import oooO0OOOoo.interfaces.login.LoginConstants.LOGIN_DEV
import oooO0OOOoo.interfaces.pay.PayResult
import oooO0OOOoo.interfaces.pay.PaymentType
import java.text.DecimalFormat
import java.util.Locale

class VipShowActivity : BaseActivity<ActivityVipShowBinding>() {

    private lateinit var serviceConnector: CountdownServiceConnector
    private var mId = ""
    private var mGoods = mutableListOf<GoodsItem>()
    private var selectPos = 0

    private lateinit var selectInfo: GoodsInfo
    private var payType = PaymentType.WECHAT //支付方式
    private var goodsSelect: Int = 0//商品
    private var fromStart = 0
    private var activeCountdownDurationMs: Long = 0L
    private var originalHeaderPaddingTop: Int = 0
    private var originalScrollPaddingBottom: Int = 0
    private var pendingVipPayRecovery = false
    private var isRecoveringVipPayState = false
    private var hasShownPendingPayToast = false

    override fun initView() {
        originalHeaderPaddingTop = binding.headMain.paddingTop
        originalScrollPaddingBottom = binding.scrollContainer.paddingBottom
        applySystemBarInsets()
        fromStart = intent.getIntExtra("vip_from", 0)

        initHeaderView()
    }

    private fun initHeaderView() {
        binding.title.text = "会员中心"
    }

    override fun initData() {
        updateALYPay(false)

        // 初始化Service连接器
        serviceConnector = CountdownServiceConnector(this)
        serviceConnector.bindService()

        // 监听Service连接
        lifecycleScope.launch {
            serviceConnector.serviceState.collect { service ->
                service?.let {
                    VipSaleCountdownHelper.resetGuestCountdownSession(it)
                    val goods = withContext(Dispatchers.IO) {
                        AccountManager.vipGoodsInfo()
                    }
                    VipGoodsDebugLogger.logGoods("VipShowActivity", goods)
                    if (goods?.size != 3) {
                        initGoodsWithError()
                    } else {
                        initGoodsWithGoods(goods)
                        initPay()
                        initListenerAfterConnect(it)
                        restartSelectedCountdown()
                    }
                }
            }
        }

    }

    override fun onResume() {
        super.onResume()
        if (pendingVipPayRecovery && !isRecoveringVipPayState) {
            lifecycleScope.launch {
                tryRecoverVipStateAfterExternalPay(
                    rawMessage = "",
                    source = "onResume",
                    showFailureToast = false
                )
            }
        }
    }

    private fun initListenerAfterConnect(service: CountdownService) {
        mId = VipSaleCountdownHelper.getCountdownId()
        service.countdownLiveData.observe(this) {
            val countDownState = it[mId]
            when (countDownState) {
                is CountdownState.RUNNING -> {
                    binding.tvLimit.text = formatToMinSecCenti(countDownState.remainingTime)
                    binding.llLimit.visible()
                }

                is CountdownState.FINISHED -> {
                    binding.llLimit.gone()
                    activeCountdownDurationMs = 0L
                    VipSaleCountdownHelper.markSaleExpired()
                    updateUI(mGoods)
                }

                is CountdownState.PAUSED -> {

                }

                is CountdownState.NONE -> {

                }

                else -> {

                }

            }
        }
    }

    private fun formatToMinSecCenti(totalCentiSeconds: Long): String {
        val totalMillis = totalCentiSeconds.coerceAtLeast(0L)
        val totalSeconds = totalMillis / 1000L
        val minutes = totalSeconds / 60L
        val seconds = totalSeconds % 60L
        val centiSeconds = (totalMillis % 1000L) / 10L
        return String.format("%02d:%02d:%02d", minutes, seconds, centiSeconds)
    }

    override fun onDestroy() {
        super.onDestroy()
        serviceConnector.unbindService()
    }


    private fun initGoodsWithError() {
    }

    private fun initGoodsWithGoods(goods: GoodsInfo) {
        mGoods = goods
        var selectedGoodsIndex = 0
        goods.forEachIndexed { index, item ->
            if (item.selectedSwitch) {
                selectedGoodsIndex = index
            }
        }
        selectPos = selectedGoodsIndex
        updateSelect(mapGoodsIndexToCardIndex(selectedGoodsIndex))

        updateUI(goods)
    }

    private fun initPay() {
        binding.tvOpen.setOnClickListener {
            val good = mGoods.getOrNull(selectPos)
            good?.let {
                pay(payType, it)
            }
        }
    }

    private fun paySingle(type: PaymentType, good: GoodsItem) {
        lifecycleScope.launch {
            val reducedSwitch = good.reducedSwitch ?: true
            val payTypeValue = resolvePayGoodsType(good)
            val payNameValue = resolvePayGoodsName(good)
            val priceValue = parsePriceDouble(good.realPrice)
            val oneTimePayment = shouldUseOneTimePayment(good)
            // 通道兼容：会员商品在微信/支付宝都禁用 one-time 标记，避免服务端误判失败。
            val payOneTime = when (type) {
                PaymentType.ALIPAY, PaymentType.WECHAT -> false
                else -> oneTimePayment
            }
            if (good.id <= 0L || priceValue <= 0.0) {
                LogUtil.e(
                    "VipShowActivity",
                    "paySingle invalid goods id=${good.id} realPrice=${good.realPrice} parsedPrice=$priceValue good=$good"
                )
                "支付商品信息异常，请稍后重试".toast()
                return@launch
            }
                LogUtil.d(
                    "VipShowActivity",
                    "start real pay type=$type goodsId=${good.id} price=${good.realPrice} reducedSwitch=$reducedSwitch goodsType=$payTypeValue " +
                        "goodsName=$payNameValue oneTimePayment=$oneTimePayment payOneTime=$payOneTime " +
                        "memberType=${good.memberType} renewalType=${good.renewalType} groupId=${good.groupId} androidGoodId=${good.androidGoodId}"
                )
            pendingVipPayRecovery = true
                AccountManager.pay(
                    payType = type,
                    id = good.id,
                    price = good.realPrice,
                    reducedSwitch = reducedSwitch,
                    //不要传type
                    name = payNameValue,
                    isOneTimePayment = payOneTime
                ) { result ->
                LogUtil.e("测试: 支付结果: $result")
                when (result) {
                    is PayResult.Success -> {
                        lifecycleScope.launch {
                            pendingVipPayRecovery = false
                            isRecoveringVipPayState = false
                            refreshMemberStateAfterPay()
                            "支付成功".toast()
                            handleVipPaySuccessExit()
                        }
                    }

                    is PayResult.Failed -> {
                        LogUtil.e(
                            "VipShowActivity",
                            "pay failed type=$type goodsId=${good.id} price=${good.realPrice} reducedSwitch=$reducedSwitch " +
                                "goodsType=$payTypeValue memberType=${good.memberType} renewalType=${good.renewalType} groupId=${good.groupId} " +
                                "goodsName=$payNameValue oneTimePayment=$oneTimePayment payOneTime=$payOneTime message=${result.message}"
                        )
                        lifecycleScope.launch {
                            tryRecoverVipStateAfterExternalPay(
                                rawMessage = result.message,
                                source = "failed",
                                showFailureToast = false
                            )
                        }
                    }

                    is PayResult.Cancel -> {
                        lifecycleScope.launch {
                            tryRecoverVipStateAfterExternalPay(
                                rawMessage = "支付取消",
                                source = "cancel",
                                showFailureToast = false
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun tryRecoverVipStateAfterExternalPay(
        rawMessage: String,
        source: String,
        showFailureToast: Boolean
    ): Boolean {
        if (isRecoveringVipPayState) {
            LogUtil.d(
                "VipShowActivity",
                "tryRecoverVipStateAfterExternalPay skip source=$source because recovering"
            )
            return false
        }
        isRecoveringVipPayState = true
        return try {
            val recovered = recoverVipStateAfterNonSuccess(rawMessage, source)
            if (recovered) {
                pendingVipPayRecovery = false
                hasShownPendingPayToast = false
                true
            } else {
                if (showFailureToast) {
                    (rawMessage.takeIf { it.isNotBlank() } ?: "支付失败").toast()
                    pendingVipPayRecovery = false
                    hasShownPendingPayToast = false
                } else if (!hasShownPendingPayToast) {
                    hasShownPendingPayToast = true
                    "正在确认支付结果，请稍候".toast()
                }
                false
            }
        } finally {
            isRecoveringVipPayState = false
        }
    }

    private suspend fun recoverVipStateAfterNonSuccess(
        rawMessage: String,
        source: String
    ): Boolean {
        repeat(20) { attempt ->
            refreshMemberStateAfterPay()
            val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
            LogUtil.d(
                "VipShowActivity",
                "recoverVipStateAfterNonSuccess source=$source attempt=$attempt isVip=$isVip message=$rawMessage"
            )
            if (isVip) {
                "支付成功".toast()
                handleVipPaySuccessExit()
                return true
            }
            if (attempt < 19) {
                delay(1500L)
            }
        }
        return false
    }

    private fun handleVipPaySuccessExit() {
        if (fromStart == 1) {
            startActivityExt<HomeActivity>()
            finish()
        } else {
            setResult(RESULT_OK)
            finish()
        }
    }

    private fun resolvePayGoodsType(good: GoodsItem): String {
        fun normalize(value: String?): String? {
            val v = value?.trim().orEmpty()
            if (v.isBlank()) return null
            // 后端部分接口会把 "0" 视为非法类型，优先过滤后再兜底到可用字段
            if (v == "0") return null
            return v
        }
        return normalize(good.memberType)
            ?: normalize(good.renewalType)
            ?: normalize(good.groupId)
            ?: good.id.toString()
    }


    private fun resolvePayGoodsName(good: GoodsItem): String {
        return good.name
            ?.takeIf { it.isNotBlank() }
            ?: good.subject?.takeIf { it.isNotBlank() }
            ?: good.payPageCopy?.takeIf { it.isNotBlank() }
            ?: "vip_${good.id}"
    }

    private fun shouldUseOneTimePayment(good: GoodsItem): Boolean {
        val memberType = good.memberType.orEmpty().trim()
        val renewalType = good.renewalType.orEmpty().trim()
        val groupId = good.groupId.orEmpty().trim()
        return memberType == "0" ||
                renewalType == "0" ||
                groupId == "0"
    }

    private fun payAfterLogin(type: PaymentType, good: GoodsItem) {
        LoginInitGuard.goLoginSafely(this, false, false) { result ->
            when (result) {
                is LoginResult.Cancel -> {
                    "登录取消".toast()
                }

                is LoginResult.Failed -> {
                    "登录失败".toast()
                }

                is LoginResult.Success -> {
                    if (VipHelper.isPerpetualVip()) {
                        // 永久会员退出支付
                        if (fromStart == 1) {
                            startActivityExt<HomeActivity>()
                            finish()
                        } else {
                            setResult(RESULT_OK)
                            finish()
                        }
                    } else {
                        paySingle(type, good)
                    }
                }
            }
        }
    }

    private fun pay(type: PaymentType, good: GoodsItem) {
        val userInfo = AccountManager.obtainUserInfo()
        if (userInfo != null && AccountManager.loginType() != LOGIN_DEV) {
            paySingle(type, good)
        } else {
            payAfterLogin(type, good)
        }
    }

    private fun updateUI(vipInfos: List<GoodsItem>?) {
        binding.apply {
            if (vipInfos != null) {
                if (vipInfos.size == 3) {
                    val monthInfo = vipInfos[0]
                    val yearInfo = vipInfos[1]
                    val foreverInfo = vipInfos[2]

                    tvName1.text = monthInfo.name
                    val monthUseOriginal = shouldUseOriginalPrice(goodsIndex = 0, info = monthInfo)
                    tvMonthOriginal.text = createStrikethroughText("¥${monthInfo.originalPrice}/月")
                    tvMonthOriginal.visibility = if (monthUseOriginal) View.GONE else View.VISIBLE
                    tvMonthReal.text = formatPriceValue(resolveDisplayPrice(monthInfo, 0))
                    tvMonthTips.text = buildVipTipText(
                        bottomCopy = if (monthUseOriginal) null else monthInfo.bottomCopy,
                        fallbackPrefix = "每天仅",
                        fallbackValue = resolveDisplayPrice(monthInfo, 0) / 30.0
                    )

                    tvName2.text = yearInfo.name
                    val yearUseOriginal = shouldUseOriginalPrice(goodsIndex = 1, info = yearInfo)
                    tvYearOriginal.text = createStrikethroughText("¥${yearInfo.originalPrice}/年")
                    tvYearOriginal.visibility = if (yearUseOriginal) View.GONE else View.VISIBLE
                    tvYearReal.text = formatPriceValue(resolveDisplayPrice(yearInfo, 1))
                    tvYearTips.text = buildVipTipText(
                        bottomCopy = if (yearUseOriginal) null else yearInfo.bottomCopy,
                        fallbackPrefix = "每月仅",
                        fallbackValue = resolveDisplayPrice(yearInfo, 1) / 12.0
                    )

                    tvName3.text = foreverInfo.name
                    val foreverUseOriginal =
                        shouldUseOriginalPrice(goodsIndex = 2, info = foreverInfo)
                    tvForeverOriginal.text =
                        createStrikethroughText("¥${foreverInfo.originalPrice}")
                    tvForeverOriginal.visibility =
                        if (foreverUseOriginal) View.GONE else View.VISIBLE
                    val foreverRealPrice = resolveDisplayPrice(foreverInfo, 2)
                    tvForeverReal.text = formatPriceValue(foreverRealPrice)
                    tvForeverTips.text = buildVipTipText(
                        bottomCopy = if (foreverUseOriginal) null else foreverInfo.bottomCopy,
                        fallbackPrefix = "每年仅",
                        fallbackValue = foreverRealPrice / 99.0
                    )

                }
            }
        }
    }

    private fun buildVipTipText(
        bottomCopy: String?,
        fallbackPrefix: String,
        fallbackValue: Double
    ): String {
        val trimmed = bottomCopy?.trim().orEmpty()
        if (trimmed.isNotEmpty()) {
            return trimmed
        }
        val formatted = String.format(Locale.getDefault(), "%.2f", fallbackValue.coerceAtLeast(0.0))
        val tip = "$fallbackPrefix$formatted" + "元"
        LogUtil.d("VipShowActivity", "buildVipTipText bottomCopy empty, fallback=$tip")
        return tip
    }

    private fun parsePriceDouble(value: Any?): Double {
        return when (value) {
            null -> 0.0
            is Number -> value.toDouble()
            else -> value.toString().toDoubleOrNull() ?: 0.0
        }
    }

    private fun calculateForeverRealPrice(info: GoodsItem): Double {
        val real = parsePriceDouble(info.realPrice)
        val reducedSwitch = info.reducedSwitch == true
        if (!reducedSwitch) return real
        val reduced = parsePriceDouble(info.reducedPrice)
        val finalPrice = (real - reduced).coerceAtLeast(0.0)
        LogUtil.d(
            "VipShowActivity",
            "calculateForeverRealPrice reducedSwitch=true real=$real reduced=$reduced final=$finalPrice"
        )
        return finalPrice
    }

    private fun shouldUseOriginalPrice(goodsIndex: Int, info: GoodsItem): Boolean {
        if (goodsIndex != 2 || !hasCountdown(info)) return false
        return !VipSaleCountdownHelper.canUseSaleCountdown() || VipSaleCountdownHelper.isSaleExpired()
    }

    private fun hasCountdown(info: GoodsItem): Boolean {
        return VipSaleCountdownHelper.resolveBackendCountdownDurationMs(info.limitTime) > 0L
    }

    private fun resolveDisplayPrice(info: GoodsItem, goodsIndex: Int): Double {
        return if (shouldUseOriginalPrice(goodsIndex, info)) {
            parsePriceDouble(info.originalPrice)
        } else if (goodsIndex == 2) {
            calculateForeverRealPrice(info)
        } else {
            parsePriceDouble(info.realPrice)
        }
    }

    private fun formatPriceValue(value: Double): String {
        return DecimalFormat("0.##").format(value)
    }

    private fun updateSelect(select: Int) {
        val selectedGoodsIndex = mapCardIndexToGoodsIndex(select)
        binding.apply {
            when (select) {
                0 -> {
                    llYear.setBackgroundResource(R.drawable.bg_vip_plan_card_selected)
                    llMonth.setBackgroundResource(R.drawable.bg_vip_plan_card_normal)
                    llForever.setBackgroundResource(R.drawable.bg_vip_plan_card_normal)
                }

                1 -> {
                    llMonth.setBackgroundResource(R.drawable.bg_vip_plan_card_selected)
                    llYear.setBackgroundResource(R.drawable.bg_vip_plan_card_normal)
                    llForever.setBackgroundResource(R.drawable.bg_vip_plan_card_normal)
                }

                else -> {
                    llForever.setBackgroundResource(R.drawable.bg_vip_plan_card_selected)
                    llYear.setBackgroundResource(R.drawable.bg_vip_plan_card_normal)
                    llMonth.setBackgroundResource(R.drawable.bg_vip_plan_card_normal)
                }
            }
            goodsSelect = selectedGoodsIndex
            selectPos = selectedGoodsIndex
        }
        moveCountdownBadgeToSelectedCard(select)
        restartSelectedCountdown()
    }

    private fun updateALYPay(isAl: Boolean) {
        binding.apply {
            imgZfb.isSelected = isAl
            imgWx.isSelected = !isAl
            payType = if (isAl) PaymentType.ALIPAY else PaymentType.WECHAT
        }
    }


    override fun setListeners() {
        binding.imgReturn.setOnClickListener {
            if (fromStart == 1) {
                startActivityExt<HomeActivity>()
            } else {
                finish()
            }
        }
        binding.tvPayPrivacy.setOnClickListener {
            showPayPrivacy()
        }
        binding.llZfb.setOnClickListener {
            updateALYPay(true)
        }
        binding.llWx.setOnClickListener {
            updateALYPay(false)
        }
        binding.apply {
            llMonth.setDebounceClickListener {
                updateSelect(1)
            }
            llYear.setDebounceClickListener {
                updateSelect(0)
            }
            llForever.setDebounceClickListener {
                updateSelect(2)
            }
        }
        binding.llOpen.setDebounceClickListener {
            val good = mGoods.getOrNull(selectPos)
            good?.let {
                pay(payType, it)
            }
        }
    }

    private fun showPayPrivacy() {
        lifecycleScope.launch(Dispatchers.Main) {
            val h5Text = withContext(Dispatchers.IO) {
                AccountManager.getVipAgreementH5Text()
            }
            val html =
                runCatching { Html.fromHtml(h5Text, Html.FROM_HTML_MODE_LEGACY) }.getOrDefault("")
            CenterConfirmPopup(this@VipShowActivity, R.layout.popup_pay_pricy).apply {
                setContent(html.toString())
            }.quickShow(this@VipShowActivity)
            LogUtil.e("测试: $h5Text")
        }
    }

    override fun observeData() {
    }

    override fun showLoading() {
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    private fun applySystemBarInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.headMain.setPadding(
                binding.headMain.paddingLeft,
                originalHeaderPaddingTop + systemBars.top,
                binding.headMain.paddingRight,
                binding.headMain.paddingBottom
            )
            binding.scrollContainer.setPadding(
                binding.scrollContainer.paddingLeft,
                binding.scrollContainer.paddingTop,
                binding.scrollContainer.paddingRight,
                originalScrollPaddingBottom + systemBars.bottom
            )
            insets
        }
        binding.root.requestApplyInsets()
    }

    private fun createStrikethroughText(content: String): SpannableString {
        val spannableString = SpannableString(content)

        // 添加删除线
        spannableString.setSpan(
            StrikethroughSpan(),
            0,
            spannableString.length,
            Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
        )

        return spannableString
    }

    override fun onBackPressed() {
        super.onBackPressed()
        if (fromStart == 1) {
            startActivityExt<HomeActivity>()
            finish()
        } else {
            finish()
        }
    }

    private fun mapGoodsIndexToCardIndex(goodsIndex: Int): Int {
        return when (goodsIndex) {
            1 -> 0
            0 -> 1
            else -> 2
        }
    }

    private fun mapCardIndexToGoodsIndex(cardIndex: Int): Int {
        return when (cardIndex) {
            0 -> 1
            1 -> 0
            else -> 2
        }
    }

    private fun moveCountdownBadgeToSelectedCard(cardIndex: Int) {
        val targetCard = binding.llForever
        val currentParent = binding.llLimit.parent as? ViewGroup
        if (currentParent != targetCard) {
            currentParent?.removeView(binding.llLimit)
            targetCard.addView(binding.llLimit)
        }
        (binding.llLimit.layoutParams as? FrameLayout.LayoutParams)?.let { params ->
            params.gravity = android.view.Gravity.TOP or android.view.Gravity.START
            binding.llLimit.layoutParams = params
        }
    }

    private fun restartSelectedCountdown() {
        val service = serviceConnector.getService()
        val foreverInfo = mGoods.getOrNull(2)
        val countdownDurationMs = VipSaleCountdownHelper.resolveBackendCountdownDurationMs(
            foreverInfo?.limitTime
        )
        LogUtil.d(
            "VipShowActivity",
            "restartSelectedCountdown foreverLimitTime=${foreverInfo?.limitTime} countdownDurationMs=$countdownDurationMs"
        )
        val hasSaleCountdown = countdownDurationMs > 0L
        if (!VipSaleCountdownHelper.canUseSaleCountdown() || !hasSaleCountdown || VipSaleCountdownHelper.isSaleExpired()) {
            binding.llLimit.gone()
            if (mId.isNotEmpty()) {
                service?.endCountdown(mId)
            }
            updateUI(mGoods)
            return
        }
        if (service != null) {
            when (val state =
                VipSaleCountdownHelper.ensureCountdownTaskActive(service, countdownDurationMs)) {
                is CountdownState.RUNNING -> {
                    mId = VipSaleCountdownHelper.getCountdownId()
                    activeCountdownDurationMs = state.remainingTime
                    binding.llLimit.visible()
                    binding.tvLimit.text = formatToMinSecCenti(state.remainingTime)
                }

                is CountdownState.PAUSED -> {
                    mId = VipSaleCountdownHelper.getCountdownId()
                    activeCountdownDurationMs = state.remainingTime
                    binding.llLimit.visible()
                    binding.tvLimit.text = formatToMinSecCenti(state.remainingTime)
                }

                else -> {
                    binding.llLimit.gone()
                    VipSaleCountdownHelper.markSaleExpired()
                    updateUI(mGoods)
                }
            }
        } else {
            activeCountdownDurationMs = VipSaleCountdownHelper.getRemainingTimeMs()
            if (activeCountdownDurationMs > 0L) {
                binding.llLimit.visible()
                binding.tvLimit.text = formatToMinSecCenti(activeCountdownDurationMs)
            } else {
                binding.llLimit.gone()
            }
        }
    }

    private fun parseLongValue(value: Any?): Long {
        return when (value) {
            null -> 0L
            is Number -> value.toLong()
            else -> value.toString().trim().toLongOrNull() ?: 0L
        }
    }

    private suspend fun refreshMemberStateAfterPay() {
        runCatching {
            val latestUserInfo = withContext(Dispatchers.IO) {
                // 先触发一次会员商品接口，促使账号 SDK 内部状态与服务端保持同步。
                runCatching { AccountManager.vipGoodsInfo() }.onFailure {
                    LogUtil.e(
                        "VipShowActivity",
                        "refreshMemberStateAfterPay vipGoodsInfo sync failed message=${it.message}"
                    )
                }
                ApiManager.userInfo()
            }
            if (latestUserInfo != null) {
                PreferenceManager.saveUserInfo(latestUserInfo)
            }
            LogUtil.d(
                "VipShowActivity",
                "refreshMemberStateAfterPay userInfoNull=${latestUserInfo == null} mStatus=${latestUserInfo?.mStatus} mExpireStatus=${latestUserInfo?.mExpireStatus} mType=${latestUserInfo?.mType} expireTime=${latestUserInfo?.expireTime}"
            )
        }.onFailure { throwable ->
            LogUtil.e(
                "VipShowActivity",
                "refreshMemberStateAfterPay failed message=${throwable.message}"
            )
        }
    }

}
