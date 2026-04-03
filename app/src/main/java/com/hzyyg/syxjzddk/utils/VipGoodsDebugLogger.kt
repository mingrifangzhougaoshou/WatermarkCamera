package com.hzyyg.syxjzddk.utils

import com.dream.baselib.utils.LogUtil
import oooO0OOOoo.data.GoodsInfo

object VipGoodsDebugLogger {

    fun logGoods(tag: String, goods: GoodsInfo?) {
        if (goods == null) {
            LogUtil.d(tag, "vipGoodsInfo result=null")
            return
        }
        LogUtil.d(tag, "vipGoodsInfo size=${goods.size} full=$goods")
        goods.forEachIndexed { index, item ->
            LogUtil.d(tag, "vipGoodsInfo[$index]=$item")
            val countdownMs = VipSaleCountdownHelper.resolveBackendCountdownDurationMs(item.limitTime)
            LogUtil.d(
                tag,
                "vipGoodsSummary[$index] id=${item.id} name=${item.name} limitTime=${item.limitTime} countdownMs=$countdownMs"
            )
        }
    }
}
