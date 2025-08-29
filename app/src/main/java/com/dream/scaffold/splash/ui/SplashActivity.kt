package com.dream.scaffold.splash.ui

import android.content.Intent
import androidx.lifecycle.lifecycleScope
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
import com.dream.scaffold.databinding.ActivitySplashBinding
import com.dream.scaffold.splash.HomeActivity
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * @author    许鹏飞
 * 创建时间   2025/7/7 20:50
 * 描述
 *
 * 更新者     $
 * 更新时间   $
 * 更新描述
 */
class SplashActivity : BaseActivity<ActivitySplashBinding>() {
    val totalDuration = 15000L // 总时长15秒
    val updateInterval = 10L   // 每10毫秒更新一次
    val totalSteps = totalDuration / updateInterval//总步数
    lateinit var progressJob: Job
    override fun initData() {
    }

    override fun initView() {
        binding.progressBar.max= totalSteps.toInt()
        //todo 把null换成你主页Activity(一般是启动页后的第一个activity)
        UninstallRetainManager.registerHomeIntentResolver(intent) { ctx -> Intent(ctx, null::class.java) }
        // 使用协程实现匀速进度条，每10毫秒更新一次，总共持续15秒
        progressJob = lifecycleScope.launch(start= CoroutineStart.LAZY) {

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
            //todo 隐私权限同意后,下次启动app,这里要注意application中的这个回调和这里的回调都会执行,执行一些初始化或任务要注意不要重复执行了


            progressJob.start()

            //todo 这里自己去获取变量,是否第一次启动app拉去了配置
            val boolean = MMKVUtils.getBoolean("FirstLaunch", true)
//            val boolean = ControlConfig.getFirstLaunch()
            if(boolean){
                lifecycleScope.launch {
                    //todo 第一次启动可能拉不到数据,直接进入主页,后面优化,临时过度记录,延迟2-3秒
                    delay(3000)
                    showFullScreenAd()
                    //todo 这里自己去记录变量,是否第一次启动app拉去了配置
                    MMKVUtils.put("FirstLaunch", false)
//                    ControlConfig.saveFirstLaunch(false)
                }
            }else{
                showFullScreenAd()
            }

        }
    }
    private fun showFullScreenAd(){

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
        }else if (stringExtra != "Foreground"){
            startActivityExt<HomeActivity>()
        }
        finish()
    }
}