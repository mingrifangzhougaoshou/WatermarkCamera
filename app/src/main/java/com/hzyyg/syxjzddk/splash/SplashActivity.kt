package com.hzyyg.syxjzddk.splash

import android.content.Intent
import android.view.View
import androidx.lifecycle.lifecycleScope
import com.amap.api.location.AMapLocationClient
import com.amap.apis.utils.core.api.AMapUtilCoreApi
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.common.adn.AdConstant
import com.dream.common.adn.AdManager
import com.dream.common.adn.SplashAdCallback
import com.dream.common.adn.enums.SplashAdCloseEnum
import com.dream.common.manager.UninstallRetainManager
import com.dream.common.privacy.PrivacyManager
import com.hzyyg.syxjzddk.home.HomeActivity
import com.hzyyg.syxjzddk.databinding.ActivitySplashBinding
import com.hzyyg.syxjzddk.utils.VipHelper
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : BaseActivity<ActivitySplashBinding>() {
    val totalDuration = 15000L // 总时长15秒
    val updateInterval = 10L   // 每10毫秒更新一次
    val totalSteps = totalDuration / updateInterval//总步数
    lateinit var progressJob: Job
    private var splashAdWatchdogJob: Job? = null
    private var privacyFlowWatchdogJob: Job? = null
    private var hasNavigatedHome = false
    private var launchFlowStarted = false
    override fun initData() {
    }

    override fun outNavigationBars(): View? = binding.root

    override fun initView() {
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        @Suppress("DEPRECATION")
        run {
            window.decorView.systemUiVisibility =
                window.decorView.systemUiVisibility or
                    View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
                    View.SYSTEM_UI_FLAG_LAYOUT_STABLE
        }
        binding.progressBar.max = totalSteps.toInt()
        //todo 把null换成你主页Activity(一般是启动页后的第一个activity)
        UninstallRetainManager.registerHomeIntentResolver(intent) { ctx ->
            Intent(
                ctx,
                HomeActivity::class.java
            )
        }
        // 使用协程实现匀速进度条，每10毫秒更新一次，总共持续15秒
        progressJob = lifecycleScope.launch(start = CoroutineStart.LAZY) {

            repeat(totalSteps.toInt()) {
                binding.progressBar.progress = it
                delay(updateInterval)
            }
            // 确保进度条到达最大值
            binding.progressBar.progress = totalSteps.toInt()
            intoHome()
        }
        PrivacyManager.showPrivacyDialogWithLinks(this) {
            //todo 第一次下载app,这里会弹窗,用户同意隐私权限后,每次启动这里会执行
            onPrivacyAgreed()
        }
        privacyFlowWatchdogJob?.cancel()
        privacyFlowWatchdogJob = lifecycleScope.launch {
            delay(6000L)
            if (hasNavigatedHome || launchFlowStarted) {
                return@launch
            }
            val agreed = PrivacyManager.isPrivacyAgreed()
            LogUtil.e(TAG, "privacyFlow watchdog trigger agreed=$agreed")
            if (agreed) {
                onPrivacyAgreed()
            }
        }
    }

    private fun onPrivacyAgreed() {
        if (launchFlowStarted) {
            return
        }
        launchFlowStarted = true
        privacyFlowWatchdogJob?.cancel()
        if (!progressJob.isActive && !progressJob.isCompleted && !progressJob.isCancelled) {
            progressJob.start()
        }
        AMapLocationClient.updatePrivacyShow(this, true, true)
        AMapLocationClient.updatePrivacyAgree(this, true)
        AMapUtilCoreApi.setCollectInfoEnable(false)

        runCatching { showFullScreenAd() }
            .onFailure {
                LogUtil.e(TAG, "showFullScreenAd exception=${it.message}")
                intoHome()
            }
    }

    private fun showFullScreenAd() {
        splashAdWatchdogJob?.cancel()
        splashAdWatchdogJob = lifecycleScope.launch {
            delay(6000L)
            if (!hasNavigatedHome) {
                LogUtil.e(TAG, "showFullScreenAd timeout fallback intoHome")
                intoHome()
            }
        }

        if (!AdManager.showFullScreenAd(AdConstant.SPLASH_AD, this, object : SplashAdCallback {
                override fun adShowState(adShowState: Boolean) {
                    if (!adShowState) {
                        splashAdWatchdogJob?.cancel()
                        intoHome()
                    } else {
                        // 广告展示时不再取消进度条动画，避免“进度条不动”的视觉问题
                        LogUtil.d(TAG, "adShowState=true keep progress animating")
                    }
                }

                override fun adClose(enum: SplashAdCloseEnum) {
                    splashAdWatchdogJob?.cancel()
                    intoHome()
                }

                override fun task() {
                    splashAdWatchdogJob?.cancel()
                }

            })
        ) {
            splashAdWatchdogJob?.cancel()
            intoHome()
        }
    }

    override fun observeData() {
    }

    override fun setListeners() {
    }

    override fun showLoading() {
    }

    fun intoHome() {
        if (hasNavigatedHome) {
            return
        }
        hasNavigatedHome = true
        privacyFlowWatchdogJob?.cancel()
        splashAdWatchdogJob?.cancel()
        if (this::progressJob.isInitialized) {
            progressJob.cancel()
        }
        val stringExtra = intent.getStringExtra("type")
        LogUtil.d(TAG, "intoHome: $stringExtra ")
        if (UninstallRetainManager.shouldNavigateToRetain()) {
            UninstallRetainManager.navigateToRetain(this)
        } else if (stringExtra != "Foreground") {
            if (AdManager.isReviewMode()) {
                startActivityExt<HomeActivity>()
                finish()
                return
            }

            // 非审核模式首次启动展示引导页
            val shouldShowGuide = MMKVUtils.getBoolean("IS_SHOW_GUIDE_POPUP", true)
            if (shouldShowGuide) {
                MMKVUtils.put("IS_SHOW_GUIDE_POPUP", false)
                startActivityExt<CarouselActivity>()
                finish()
                return
            }

            // 非首次：按既有业务进入首页
            if (VipHelper.isValidVip()) {
                startActivityExt<HomeActivity>()
            } else {
                startActivityExt<HomeActivity>()
            }
        }
        finish()
    }
}
