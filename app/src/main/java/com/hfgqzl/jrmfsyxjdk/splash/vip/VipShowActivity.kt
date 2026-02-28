package com.hfgqzl.jrmfsyxjdk.splash.vip

import android.text.Html
import android.text.Spannable
import android.text.SpannableString
import android.text.style.StrikethroughSpan
import android.view.View
import androidx.lifecycle.lifecycleScope
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.gone
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.ext.toast
import com.dream.baselib.ext.visible
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdManager
import com.dream.senalib.advanced_popup.CenterConfirmPopup
import com.dream.senalib.advanced_popup.tools.quickShow
import com.hfgqzl.jrmfsyxjdk.MainActivity
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityVipShowBinding
import com.hfgqzl.jrmfsyxjdk.service.CountdownService
import com.hfgqzl.jrmfsyxjdk.service.CountdownServiceConnector
import com.hfgqzl.jrmfsyxjdk.service.CountdownState
import com.hfgqzl.jrmfsyxjdk.utils.DataUtils
import com.hfgqzl.jrmfsyxjdk.utils.VipHelper
import com.manager.AccountManager
import com.manager.LoginResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import oooO0OOOoo.data.GoodsInfo
import oooO0OOOoo.data.GoodsItem
import oooO0OOOoo.interfaces.login.LoginConstants.LOGIN_DEV
import oooO0OOOoo.interfaces.pay.PayResult
import oooO0OOOoo.interfaces.pay.PaymentType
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

    override fun initView() {
        AdManager.showHalfScreenAd("ad_vip_center_half", this)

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
                    val goods = withContext(Dispatchers.IO) {
                        AccountManager.vipGoodsInfo()
                    }
                    if (goods?.size != 3) {
                        initGoodsWithError()
                    } else {
                        initGoodsWithGoods(goods)
                        initPay()
                        goods.getOrNull(2)?.limitTime?.toLong()?.let { time ->
                            if (time > 60) {
                                initListenerAfterConnect(it, time * 1000L)
                            }
                        }
                    }
                }
            }
        }

    }

    private fun initListenerAfterConnect(service: CountdownService, time: Long) {
        mId = DataUtils.Flag.countDownId
        service.countdownLiveData.observe(this) {
            val countDownState = it[mId]
            when (countDownState) {
                is CountdownState.RUNNING -> {
                    binding.tvLimit.text =
                        "限时 " + formatToMinSecCenti(countDownState.remainingTime)
                    // 显示倒计时，隐藏文案
                    binding.llLimit.visible()
                    binding.tvForeverTips.gone()
                }

                is CountdownState.FINISHED -> {
                    // 倒计时结束，隐藏布局，显示文案
                    binding.llLimit.gone()
                    binding.tvForeverTips.visible()
                    mId = service.generateUniqueId()
                    DataUtils.Flag.countDownId = mId
                    service.startCountdown(mId, time)
                }

                is CountdownState.PAUSED -> {

                }

                is CountdownState.NONE -> {

                }

                else -> {

                }

            }
        }
        if (mId.isEmpty()) {
            mId = service.generateUniqueId()
            DataUtils.Flag.countDownId = mId
            service.startCountdown(mId, time)
        }
    }

    private fun formatToMinSecCenti(totalCentiSeconds: Long): String {
        // 215999 厘秒 = 59分钟 59秒 99厘秒
        val totalSeconds = totalCentiSeconds / 1000      // 总秒数
        val minutes = totalSeconds / 60                 // 分钟
        val seconds = totalSeconds % 60                 // 秒
        val mill = totalCentiSeconds % 1000
        val a = mill / 100
        val centiSeconds = a * 10 + ((mill - a * 100) % 10)      // 厘秒（百分之一秒）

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
        var selectTab = 0
        goods.forEachIndexed { index, item ->
            if (item.selectedSwitch) {
                selectTab = index
            }
        }
        selectPos = selectTab
        updateSelect(selectPos)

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
            AccountManager.pay(
                payType = type,
                id = good.id,
                price = good.realPrice,
                reducedSwitch = true
            ) { result ->
                LogUtil.e("测试: 支付结果: $result")
                when (result) {
                    is PayResult.Success -> {
                        "支付成功".toast()
                        if (fromStart == 1) {
                            startActivityExt<MainActivity>()
                            finish()
                        } else {
                            setResult(RESULT_OK)
                            finish()
                        }
                    }

                    is PayResult.Failed -> {
                        "支付失败".toast()
                    }

                    is PayResult.Cancel -> {
                        "支付取消".toast()
                    }
                }
            }
        }
    }

    private fun payAfterLogin(type: PaymentType, good: GoodsItem) {
        AccountManager.goLogin(false, false) { result ->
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
                            startActivityExt<MainActivity>()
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

    private fun updateUI(vipInfos: GoodsInfo?) {
        binding.apply {
            if (vipInfos != null) {
                if (vipInfos.size == 3) {
                    val monthInfo = vipInfos[0]
                    val yearInfo = vipInfos[1]
                    val foreverInfo = vipInfos[2]

                    tvName1.text = monthInfo.name
                    tvMonthOriginal.text =
                        createStrikethroughText("¥${monthInfo.originalPrice}/月")
                    tvMonthReal.text = monthInfo.realPrice.toString()
                    tvMonthTips.text = buildVipTipText(
                        bottomCopy = monthInfo.bottomCopy,
                        fallbackPrefix = "每天仅",
                        fallbackValue = parsePriceDouble(monthInfo.realPrice) / 30.0
                    )

                    tvName2.text = yearInfo.name
                    tvYearOriginal.text =
                        createStrikethroughText("¥${yearInfo.originalPrice}/年")
                    tvYearReal.text = yearInfo.realPrice.toString()
                    tvYearTips.text = buildVipTipText(
                        bottomCopy = yearInfo.bottomCopy,
                        fallbackPrefix = "每月仅",
                        fallbackValue = parsePriceDouble(yearInfo.realPrice) / 12.0
                    )

                    tvName3.text = foreverInfo.name
                    tvForeverOriginal.text =
                        createStrikethroughText("¥${foreverInfo.originalPrice}")
                    val foreverRealPrice = calculateForeverRealPrice(foreverInfo)
                    tvForeverReal.text = foreverRealPrice.toString()
                    tvForeverTips.text = buildVipTipText(
                        bottomCopy = foreverInfo.bottomCopy,
                        fallbackPrefix = "每年仅",
                        fallbackValue = foreverRealPrice / 99.0
                    )

                }
            }
        }
    }

    private fun buildVipTipText(bottomCopy: String?, fallbackPrefix: String, fallbackValue: Double): String {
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

    private fun updateSelect(select: Int) {
        binding.apply {
            when (select) {
                0 -> {
                    llMonth.setBackgroundResource(R.drawable.shape_letter_v_line_14)
                    llYear.setBackgroundResource(R.drawable.shape_letter_v_14)
                    llForever.setBackgroundResource(R.drawable.shape_letter_v_14)
                    goodsSelect = 0
                    selectPos = goodsSelect
                }

                1 -> {
                    llYear.setBackgroundResource(R.drawable.shape_letter_v_line_14)
                    llMonth.setBackgroundResource(R.drawable.shape_letter_v_14)
                    llForever.setBackgroundResource(R.drawable.shape_letter_v_14)
                    goodsSelect = 1
                    selectPos = goodsSelect
                }

                else -> {
                    llForever.setBackgroundResource(R.drawable.shape_letter_v_line_14)
                    llYear.setBackgroundResource(R.drawable.shape_letter_v_14)
                    llMonth.setBackgroundResource(R.drawable.shape_letter_v_14)
                    goodsSelect = 2
                    selectPos = goodsSelect
                }
            }
        }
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
                startActivityExt<MainActivity>()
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
                updateSelect(0)
            }
            llYear.setDebounceClickListener {
                updateSelect(1)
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
            startActivityExt<MainActivity>()
            finish()
        } else {
            finish()
        }
    }

}
