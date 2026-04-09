package com.hzyyg.syxjzddk.utils

import android.app.Activity
import android.widget.Toast
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdController
import com.dream.common.privacy.PrivacyManager
import com.manager.AccountManager
import com.manager.LoginResult

object LoginInitGuard {

    private const val TAG = "LoginInitGuard"
    private const val LOGIN_MANAGER_CLASS = "oooO0OOOoo.AggregationLoginManager"

    private val requiredMapKeys = listOf("wxId", "qqId", "wxSecret", "businessKey")
    private val requiredFieldNames = listOf("wxid", "qqid", "wxSecret", "businessKey")
    private val requiredGetterNames = listOf("getWxid", "getQqid", "getWxSecret", "getBusinessKey")

    fun warmUp() {
        tryInitFromAdConfig()
        ensureRequiredFieldsInitialized()
    }

    fun goLoginSafely(
        activity: Activity,
        isBind: Boolean = false,
        isPhone: Boolean = false,
        callback: (LoginResult) -> Unit
    ) {
        ensureLoginSdkInitialized(activity) { ready ->
            if (!ready) {
                if (!activity.isFinishing && !activity.isDestroyed) {
                    activity.runOnUiThread {
                        Toast.makeText(activity, "登录配置加载中，请稍后重试", Toast.LENGTH_SHORT).show()
                    }
                }
                return@ensureLoginSdkInitialized
            }

            if (activity.isFinishing || activity.isDestroyed) {
                return@ensureLoginSdkInitialized
            }
            activity.runOnUiThread {
                AccountManager.goLogin(isBind, isPhone, callback)
            }
        }
    }

    private fun ensureLoginSdkInitialized(activity: Activity, onDone: (Boolean) -> Unit) {
        if (hasRequiredFieldsInitialized()) {
            onDone(true)
            return
        }
        if (tryInitFromAdConfig()) {
            onDone(true)
            return
        }

        PrivacyManager.agreePrivacyInit(activity) {
            val ready = tryInitFromAdConfig() || ensureRequiredFieldsInitialized()
            if (!ready) {
                LogUtil.e(TAG, "ensureLoginSdkInitialized failed after agreePrivacyInit")
            }
            onDone(ready)
        }
    }

    private fun tryInitFromAdConfig(): Boolean {
        val loginMap = runCatching { AdController.obtainLogin() }
            .onFailure { LogUtil.e(TAG, "obtainLogin failed: ${it.message}") }
            .getOrNull()
            ?: return false

        val hasAllRequiredMapKeys = requiredMapKeys.all { !loginMap[it].isNullOrBlank() }
        if (!hasAllRequiredMapKeys) {
            return false
        }

        val invokeSuccess = runCatching {
            val clazz = Class.forName(LOGIN_MANAGER_CLASS)
            val instance = clazz.getField("INSTANCE").get(null)
            val preInit = clazz.getDeclaredMethod("preInit", Map::class.java)
            preInit.isAccessible = true
            preInit.invoke(instance, loginMap)
            true
        }.onFailure {
            LogUtil.e(TAG, "invoke preInit failed: ${it.message}")
        }.getOrDefault(false)

        return invokeSuccess && hasRequiredFieldsInitialized()
    }

    private fun ensureRequiredFieldsInitialized(): Boolean {
        return runCatching {
            val clazz = Class.forName(LOGIN_MANAGER_CLASS)
            requiredFieldNames.forEach { fieldName ->
                val field = clazz.getDeclaredField(fieldName)
                field.isAccessible = true
                val value = field.get(null) as? String
                if (value == null) {
                    field.set(null, "")
                }
            }
            hasRequiredFieldsInitialized()
        }.onFailure {
            LogUtil.e(TAG, "ensureRequiredFieldsInitialized failed: ${it.message}")
        }.getOrDefault(false)
    }

    private fun hasRequiredFieldsInitialized(): Boolean {
        return runCatching {
            val clazz = Class.forName(LOGIN_MANAGER_CLASS)
            val instance = clazz.getField("INSTANCE").get(null)
            requiredGetterNames.all { getterName ->
                val getter = clazz.getDeclaredMethod(getterName)
                getter.isAccessible = true
                getter.invoke(instance) is String
            }
        }.getOrDefault(false)
    }
}
