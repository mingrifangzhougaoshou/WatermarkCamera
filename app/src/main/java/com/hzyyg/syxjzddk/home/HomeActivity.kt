package com.hzyyg.syxjzddk.home

import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdManager
import com.dream.scaffold.splash.ui.BlankFragment
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityHomeBinding

class HomeActivity : BaseActivity<ActivityHomeBinding>() {

    override fun initView() {
        if (supportFragmentManager.findFragmentById(R.id.homeFragmentContainer) == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.homeFragmentContainer, BlankFragment())
                .commit()
        }
    }

    override fun initData() {
        val queryExtInfo = AdManager.queryExtInfo("amap_key")
        LogUtil.d("queryExtInfo", "$queryExtInfo")
        LogUtil.d(TAG, "initData")
    }

    override fun setListeners() {
    }

    override fun observeData() {
    }

    override fun showLoading() {
    }

    override fun outNavigationBars(): View? {
        return null
    }
}
