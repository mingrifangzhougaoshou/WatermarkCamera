package com.hzyyg.syxjzddk.utils

import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.logDebug
import com.manager.AccountManager
import oooO0OOOoo.interfaces.login.LoginConstants.LOGIN_DEV
import java.text.SimpleDateFormat
import java.util.Locale

object VipHelper {

    private const val TAG = "VipHelper"

    /**
     * 是否为未过期会员
     */
    fun isValidVip(): Boolean {
        val accountVipStatus = AccountManager.vipStatu()
        val accountExpireStatus = AccountManager.vipMexpireStatus()
        val accountVipType = AccountManager.vipType().orEmpty().trim()
        val accountExpireTime = AccountManager.vipMexpireTime().orEmpty().trim()
        val userInfo = AccountManager.obtainUserInfo()
        val userVipStatus = userInfo?.mStatus ?: false
        val userExpireStatus = userInfo?.mExpireStatus
        val userVipType = userInfo?.mType.orEmpty().trim()
        val userExpireTime = userInfo?.expireTime.orEmpty().trim()

        val isPerpetualType = accountVipType == "0" || userVipType == "0"
        if (isPerpetualType) {
            logVipStatus(
                "isValidVip perpetual",
                accountVipStatus,
                accountExpireStatus,
                accountVipType,
                accountExpireTime,
                userVipStatus,
                userExpireStatus,
                userVipType,
                userExpireTime
            )
            return true
        }

        val hasActiveAccountVip = accountVipStatus && accountExpireStatus != true
        val hasActiveUserVip = userVipStatus && userExpireStatus != true
        val hasFutureExpireTime = isFutureTime(accountExpireTime) || isFutureTime(userExpireTime)
        val result = hasActiveAccountVip || hasActiveUserVip || hasFutureExpireTime

        logVipStatus(
            "isValidVip result=$result",
            accountVipStatus,
            accountExpireStatus,
            accountVipType,
            accountExpireTime,
            userVipStatus,
            userExpireStatus,
            userVipType,
            userExpireTime
        )
        return result
    }

    /**
     * 是否是永久会员
     */
    fun isPerpetualVip(): Boolean {
        val accountVipType = AccountManager.vipType().orEmpty().trim()
        val userVipType = AccountManager.obtainUserInfo()?.mType.orEmpty().trim()
        return accountVipType == "0" || userVipType == "0"
    }

    /**
     * 是否是会员用户（含永久会员）
     */
    fun isMemberUser(): Boolean {
        return isValidVip() || isPerpetualVip()
    }

    /**
     * 获取会员有效期
     */
    fun getVipValidTime(): String {
        if (isPerpetualVip()) {
            return "永久会员"
        }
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

    private fun isFutureTime(rawValue: String): Boolean {
        val normalizedValue = rawValue.trim()
        if (normalizedValue.isEmpty()) return false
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
                val parsedDate = parser.parse(normalizedValue) ?: return@runCatching false
                parsedDate.time > System.currentTimeMillis()
            }.getOrNull()?.let { isFuture ->
                if (isFuture) return true
            }
        }
        return false
    }

    private fun logVipStatus(
        prefix: String,
        accountVipStatus: Boolean,
        accountExpireStatus: Boolean?,
        accountVipType: String,
        accountExpireTime: String,
        userVipStatus: Boolean,
        userExpireStatus: Boolean?,
        userVipType: String,
        userExpireTime: String
    ) {
        LogUtil.d(
            TAG,
            "$prefix accountVipStatus=$accountVipStatus accountExpireStatus=$accountExpireStatus accountVipType=$accountVipType accountExpireTime=$accountExpireTime userVipStatus=$userVipStatus userExpireStatus=$userExpireStatus userVipType=$userVipType userExpireTime=$userExpireTime"
        )
    }
}
