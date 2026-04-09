package com.hzyyg.syxjzddk.utils

import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.LogUtil
import com.hzyyg.syxjzddk.service.CountdownService
import com.hzyyg.syxjzddk.service.CountdownState
import com.manager.AccountManager

object VipSaleCountdownHelper {

    const val DEFAULT_SALE_COUNTDOWN_MS: Long = 30L * 60L * 1000L
    private const val TAG = "VipSaleCountdown"
    private const val SMALL_DURATION_AS_MINUTES_THRESHOLD = 60L
    private val DIGIT_REGEX = Regex("""\d+""")

    fun canUseSaleCountdown(): Boolean {
        return true
    }

    fun isSaleExpired(): Boolean {
        if (!hasPersistentUserScope()) return false
        val key = scopedKey(SpContent.VIP_SALE_COUNTDOWN_EXPIRED) ?: return false
        return MMKVUtils.getBoolean(key, false)
    }

    fun markSaleExpired() {
        if (!hasPersistentUserScope()) {
            DataUtils.Flag.countDownId = ""
            return
        }
        val expiredKey = scopedKey(SpContent.VIP_SALE_COUNTDOWN_EXPIRED) ?: return
        val endAtKey = scopedKey(SpContent.VIP_SALE_COUNTDOWN_END_AT) ?: return
        MMKVUtils.put(expiredKey, true)
        MMKVUtils.put(endAtKey, "0")
        saveCountdownId("")
    }

    fun resetSaleCountdownState(service: CountdownService? = null) {
        val countdownId = getCountdownId().trim()
        if (countdownId.isNotBlank()) {
            service?.endCountdown(countdownId)
        }
        if (!hasPersistentUserScope()) {
            DataUtils.Flag.countDownId = ""
            return
        }
        val expiredKey = scopedKey(SpContent.VIP_SALE_COUNTDOWN_EXPIRED) ?: return
        val endAtKey = scopedKey(SpContent.VIP_SALE_COUNTDOWN_END_AT) ?: return
        MMKVUtils.put(expiredKey, false)
        MMKVUtils.put(endAtKey, "0")
        saveCountdownId("")
    }

    fun getCountdownId(): String {
        if (!hasPersistentUserScope()) {
            return DataUtils.Flag.countDownId.trim()
        }
        val idKey = scopedKey(SpContent.VIP_SALE_COUNTDOWN_ID) ?: return ""
        val persisted = MMKVUtils.getString(idKey).orEmpty().trim()
        val id = persisted.ifBlank { DataUtils.Flag.countDownId }
        if (id.isNotBlank() && id != DataUtils.Flag.countDownId) {
            DataUtils.Flag.countDownId = id
        }
        return id
    }

    fun getRemainingTimeMs(): Long {
        if (!canUseSaleCountdown() || !hasPersistentUserScope()) return 0L
        if (isSaleExpired()) return 0L
        val endAt = getCountdownEndAtMs()
        if (endAt <= 0L) return 0L
        val remain = endAt - System.currentTimeMillis()
        return if (remain > 0L) remain else 0L
    }

    fun ensureCountdownTaskActive(
        service: CountdownService,
        durationMs: Long = DEFAULT_SALE_COUNTDOWN_MS
    ): CountdownState {
        if (!canUseSaleCountdown()) {
            DataUtils.Flag.countDownId = ""
            return CountdownState.NONE
        }
        if (!hasPersistentUserScope()) {
            var countdownId = DataUtils.Flag.countDownId.trim()
            if (countdownId.isBlank()) {
                countdownId = service.generateUniqueId()
                DataUtils.Flag.countDownId = countdownId
                service.startCountdown(countdownId, durationMs)
                return CountdownState.RUNNING(durationMs)
            }
            return when (val state = service.checkTaskState(countdownId)) {
                is CountdownState.RUNNING -> {
                    if ((state.remainingTime - durationMs).let { kotlin.math.abs(it) } > 1500L) {
                        service.endCountdown(countdownId)
                        service.startCountdown(countdownId, durationMs)
                        CountdownState.RUNNING(durationMs)
                    } else {
                        state
                    }
                }
                is CountdownState.PAUSED -> {
                    service.endCountdown(countdownId)
                    service.startCountdown(countdownId, durationMs)
                    CountdownState.RUNNING(durationMs)
                }
                is CountdownState.FINISHED, is CountdownState.NONE -> {
                    service.endCountdown(countdownId)
                    service.startCountdown(countdownId, durationMs)
                    CountdownState.RUNNING(durationMs)
                }
            }
        }
        if (isSaleExpired()) {
            return CountdownState.FINISHED
        }

        var endAt = getCountdownEndAtMs()
        val now = System.currentTimeMillis()
        if (endAt <= 0L) {
            endAt = now + durationMs
            saveCountdownEndAtMs(endAt)
        } else {
            val cachedRemaining = (endAt - now).coerceAtLeast(0L)
            if (durationMs > 0L && cachedRemaining > durationMs) {
                endAt = now + durationMs
                saveCountdownEndAtMs(endAt)
            }
        }

        val remaining = (endAt - now).coerceAtLeast(0L)
        if (remaining <= 0L) {
            markSaleExpired()
            return CountdownState.FINISHED
        }

        var countdownId = getCountdownId()
        if (countdownId.isBlank()) {
            countdownId = service.generateUniqueId()
            saveCountdownId(countdownId)
            service.startCountdown(countdownId, remaining)
            return CountdownState.RUNNING(remaining)
        }

        return when (val state = service.checkTaskState(countdownId)) {
            is CountdownState.RUNNING -> {
                if ((state.remainingTime - remaining).let { kotlin.math.abs(it) } > 1500L) {
                    service.endCountdown(countdownId)
                    service.startCountdown(countdownId, remaining)
                    CountdownState.RUNNING(remaining)
                } else {
                    state
                }
            }

            is CountdownState.PAUSED -> {
                service.endCountdown(countdownId)
                service.startCountdown(countdownId, remaining)
                CountdownState.RUNNING(remaining)
            }

            is CountdownState.FINISHED, is CountdownState.NONE -> {
                service.startCountdown(countdownId, remaining)
                CountdownState.RUNNING(remaining)
            }
        }
    }

    fun resolveBackendCountdownDurationMs(rawValue: Any?): Long {
        val rawText = rawValue?.toString()?.trim().orEmpty()
        val lowerRawText = rawText.lowercase()
        val raw = when (rawValue) {
            null -> 0L
            is Number -> rawValue.toLong()
            else -> rawText.toLongOrNull() ?: 0L
        }
        if (raw <= 0L) {
            LogUtil.d(TAG, "resolveBackendCountdownDurationMs rawValue=$rawValue parsedRaw=$raw -> 0")
            return 0L
        }
        val now = System.currentTimeMillis()
        // epoch seconds compatibility
        if (raw in 1_000_000_000L..9_999_999_999L) {
            val remain = (raw * 1000L - now).coerceAtLeast(0L)
            LogUtil.d(
                TAG,
                "resolveBackendCountdownDurationMs rawValue=$rawValue parsedRaw=$raw mode=timestamp_seconds now=$now remainMs=$remain"
            )
            return remain
        }
        if (raw > now / 2L) {
            val remain = (raw - now).coerceAtLeast(0L)
            LogUtil.d(
                TAG,
                "resolveBackendCountdownDurationMs rawValue=$rawValue parsedRaw=$raw mode=timestamp now=$now remainMs=$remain"
            )
            return remain
        }
        val explicitNumber = DIGIT_REGEX.find(rawText)?.value?.toLongOrNull() ?: raw
        val durationMs = when {
            lowerRawText.contains("分钟") || lowerRawText.contains("min") || lowerRawText.contains("minute") -> {
                explicitNumber * 60_000L
            }
            lowerRawText.contains("秒") || lowerRawText.contains("sec") || lowerRawText.contains("second") -> {
                explicitNumber * 1000L
            }
            lowerRawText.contains("毫秒") || lowerRawText.contains("ms") -> {
                explicitNumber
            }
            // backend contract: plain small number represents minutes (e.g. 30 -> 30min)
            raw <= SMALL_DURATION_AS_MINUTES_THRESHOLD -> {
                raw * 60_000L
            }
            raw.toString().length <= 6 -> {
                raw * 1000L
            }
            else -> {
                raw
            }
        }
        LogUtil.d(
            TAG,
            "resolveBackendCountdownDurationMs rawValue=$rawValue parsedRaw=$raw mode=duration durationMs=$durationMs"
        )
        return durationMs
    }

    fun resetGuestCountdownSession(service: CountdownService? = null) {
        if (hasPersistentUserScope()) return
        val countdownId = DataUtils.Flag.countDownId.trim()
        if (countdownId.isNotBlank()) {
            service?.endCountdown(countdownId)
        }
        DataUtils.Flag.countDownId = ""
    }

    private fun getCountdownEndAtMs(): Long {
        val endAtKey = scopedKey(SpContent.VIP_SALE_COUNTDOWN_END_AT) ?: return 0L
        return MMKVUtils.getString(endAtKey)
            .orEmpty()
            .trim()
            .toLongOrNull()
            ?: 0L
    }

    private fun saveCountdownEndAtMs(value: Long) {
        val endAtKey = scopedKey(SpContent.VIP_SALE_COUNTDOWN_END_AT) ?: return
        MMKVUtils.put(endAtKey, value.toString())
    }

    private fun saveCountdownId(id: String) {
        DataUtils.Flag.countDownId = id
        val idKey = scopedKey(SpContent.VIP_SALE_COUNTDOWN_ID) ?: return
        MMKVUtils.put(idKey, id)
    }

    private fun hasPersistentUserScope(): Boolean {
        return currentUserScopeKey() != null
    }

    private fun currentUserScopeKey(): String? {
        val userInfo = AccountManager.obtainUserInfo() ?: return null
        if (VipHelper.isDeviceLogin()) return null
        return userInfo.id?.toString()?.trim()?.takeIf { it.isNotBlank() }
    }

    private fun scopedKey(base: String): String? {
        val userKey = currentUserScopeKey() ?: return null
        return "${base}_$userKey"
    }
}
