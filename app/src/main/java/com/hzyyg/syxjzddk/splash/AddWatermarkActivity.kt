package com.hzyyg.syxjzddk.splash

import com.dream.baselib.utils.LogUtil

class AddWatermarkActivity : ImageIngActivity() {

    companion object {
        private const val TAG = "AddWatermarkActivity"
    }

    override fun initData() {
        intent.putExtra(EXTRA_EDIT_MODE, true)
        LogUtil.d(TAG, "force edit mode true")
        super.initData()
    }
}

