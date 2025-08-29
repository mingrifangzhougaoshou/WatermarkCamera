package com.dream.scaffold

import com.dream.baselib.base.BaseApplication
import com.dream.baselib.ext.startActivityTaskExt
import com.dream.baselib.utils.AppBackgroundUtils
import com.dream.baselib.utils.LogUtil
import com.dream.common.ConfigInit
import com.dream.common.adn.AdConstant
import com.dream.common.adn.AdManager
import com.dream.common.privacy.PrivacyManager
import com.dream.scaffold.splash.ui.SplashActivity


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
    override fun onCreate() {
        super.onCreate()

        var isDebug = resources.getBoolean(R.bool.is_debug)
        isDebug=false//todo 开发模式下切换到线上环境,打包上架时需要注释掉这一行
        ConfigInit.preInit(this, isDebug)
        PrivacyManager.showPrivacyDialogWithLinks {
            //todo 用户同意隐私权限后,每次启动这里会执行
        }
        LogUtil.init(true)//todo isDebug=false后,log不打印,这里调用log继续打印,打包上架时需要注释掉这一行
        AppBackgroundUtils.observeAppState(
            onForeground = {
                if (PrivacyManager.isPrivacyAgreed() && AdManager.queryKeyState(AdConstant.BG_SPLASH_AD)) {
                    //跳转全屏广告
                    startActivityTaskExt<SplashActivity>{
                        putString("type","Foreground")
                    }
                }
            },
            onBackground = {

            }
        )
    }

}