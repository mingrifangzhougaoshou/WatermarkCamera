package com.hzyyg.syxjzddk

import com.amap.api.location.AMapLocationClient
import com.amap.api.maps.MapsInitializer
import com.dream.baselib.base.BaseApplication
import com.dream.baselib.ext.startActivityTaskExt
import com.dream.baselib.utils.AppBackgroundUtils
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.common.ConfigInit
import com.dream.common.adn.AdConstant
import com.dream.common.adn.AdManager
import com.dream.common.privacy.PrivacyManager
import com.hzyyg.syxjzddk.splash.SplashActivity
import com.hzyyg.syxjzddk.utils.LoginInitGuard


/**
 * @author    许鹏飞
 * 创建时间   2025/7/7 20:55
 * 描述
 *
 * 更新者     $
 * 更新时间   $
 * 更新描述
 */
class App : BaseApplication() {
    companion object {
        private const val LOCAL_AMAP_KEY_FALLBACK = "321afd9dbebcc8f0b4253409a993a5eb"

        // 关闭“应用回到前台时再次弹开屏广告”，避免进入首页时被二次拉起 Splash。
        private const val ENABLE_FOREGROUND_SPLASH = false
    }

    override fun onCreate() {
        super.onCreate()

        var isDebug = resources.getBoolean(R.bool.is_debug)
//        isDebug=false//todo 开发模式下切换到线上环境,打包上架时需要注释掉这一行
        ConfigInit.preInit(this, isDebug)
        LoginInitGuard.warmUp()
//        LogUtil.init(true)//todo isDebug=false后,log不打印,这里调用log继续打印,打包上架时需要注释掉这一行

        // 全局提前初始化高德 Key，避免未进入 MainActivity 前定位失败
        val extInfo = AdManager.queryExtInfo("amap_key").orEmpty().trim()
        val cachedKey = MMKVUtils.getString("amap_key").orEmpty().trim()
        val amapKey = when {
            extInfo.isNotEmpty() -> extInfo
            cachedKey.isNotEmpty() -> cachedKey
            else -> LOCAL_AMAP_KEY_FALLBACK
        }
        if (amapKey.isNotEmpty()) {
            MMKVUtils.put("amap_key", amapKey)
            AMapLocationClient.setApiKey(amapKey)
            MapsInitializer.setApiKey(amapKey)
            LogUtil.d("App", "init amap key success")
        } else {
            LogUtil.e("App", "init amap key failed: empty")
        }
        AppBackgroundUtils.observeAppState(
            onForeground = {
                if (
                    ENABLE_FOREGROUND_SPLASH &&
                    PrivacyManager.isPrivacyAgreed() &&
                    AdManager.queryKeyState(AdConstant.BG_SPLASH_AD)
                ) {
                    //跳转全屏广告
                    startActivityTaskExt<SplashActivity> {
                        putString("type", "Foreground")
                    }
                }
            },
            onBackground = {

            }
        )
    }

}
