package com.hfgqzl.jrmfsyxjdk.splash

import android.content.Intent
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
import com.hfgqzl.jrmfsyxjdk.MainActivity
import com.hfgqzl.jrmfsyxjdk.databinding.ActivitySplashBinding
import com.hfgqzl.jrmfsyxjdk.splash.vip.VipShowActivity
import com.hfgqzl.jrmfsyxjdk.utils.VipHelper
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : BaseActivity<ActivitySplashBinding>() {
    val totalDuration = 15000L // 总时长15秒
    val updateInterval = 10L   // 每10毫秒更新一次
    val totalSteps = totalDuration / updateInterval//总步数
    lateinit var progressJob: Job
    override fun initData() {
    }

    override fun initView() {
        binding.progressBar.max = totalSteps.toInt()
        //todo 把null换成你主页Activity(一般是启动页后的第一个activity)
        UninstallRetainManager.registerHomeIntentResolver(intent) { ctx ->
            Intent(
                ctx,
                MainActivity::class.java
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
            progressJob.start()
            showFullScreenAd()

            AMapLocationClient.updatePrivacyShow(this, true, true)
            AMapLocationClient.updatePrivacyAgree(this, true)
            AMapUtilCoreApi.setCollectInfoEnable(false);
        }
    }

    private fun showFullScreenAd() {

        if (!AdManager.showFullScreenAd(AdConstant.SPLASH_AD, this, object : SplashAdCallback {
                override fun adShowState(adShowState: Boolean) {
                    if (!adShowState)
                        intoHome()
                    else
                        progressJob.cancel()
                }

                override fun adClose(enum: SplashAdCloseEnum) {
                    intoHome()
                }

                override fun task() {
//                    intoHome()
                }

            })
        ) {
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
        progressJob.cancel()
        val stringExtra = intent.getStringExtra("type")
        LogUtil.d(TAG, "intoHome: $stringExtra ")
        if (UninstallRetainManager.shouldNavigateToRetain()) {
            UninstallRetainManager.navigateToRetain(this)
        } else if (stringExtra != "Foreground") {
            // 所有图片显示完毕，跳转到HomeActivity
            if (AdManager.isReviewMode()) {
                startActivityExt<MainActivity>()
            } else {
                if (VipHelper.isValidVip()) {
                    startActivityExt<MainActivity>()
                } else {
                    val isShow = MMKVUtils.getBoolean("IS_SHOW_GUIDE_POPUP", true)
                    if (isShow) {
                        startActivityExt<CarouselActivity>()
                        MMKVUtils.put("IS_SHOW_GUIDE_POPUP", false)
                    } else {
                        startActivityExt<MainActivity>()
                    }
                }
            }
        }
        finish()
    }
}