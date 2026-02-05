package com.hfgqzl.jrmfsyxjdk.utils

import com.dream.baselib.utils.LogUtil
import com.manager.AccountManager
import oooO0OOOoo.interfaces.login.LoginConstants.LOGIN_DEV

object VipHelper {
    /**
     * 是否为未过期会员
     */
    fun isValidVip(): Boolean {
        return AccountManager.vipStatu() && AccountManager.vipMexpireStatus() == false
    }

    /**
     * 是否是永久会员
     */
    fun isPerpetualVip(): Boolean {
        return AccountManager.vipType() == "0"
    }

    /**
     * 获取会员有效期
     */
    fun getVipValidTime(): String {
        val validTime = AccountManager.vipMexpireTime()
        val cc = validTime?.split(" ")?.first() ?: validTime
        LogUtil.e("测试: ${validTime?.split(" ")}")
        return "到期日：$cc"
    }

    /**
     * 是否是设备登录
     */
    fun isDeviceLogin(): Boolean {
        return AccountManager.loginType() == LOGIN_DEV
    }
}