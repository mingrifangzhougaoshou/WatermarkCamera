package com.hzyyg.syxjzddk.home

import android.graphics.Color
import android.os.Build
import android.view.View
import androidx.core.view.WindowInsetsControllerCompat
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdManager
import com.dream.scaffold.splash.ui.BlankFragment
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityHomeBinding

class HomeActivity : BaseActivity<ActivityHomeBinding>() {

    override fun initView() {
        applyWhiteNavigationBar()
        if (supportFragmentManager.findFragmentById(R.id.homeFragmentContainer) == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.homeFragmentContainer, BlankFragment())
                .commit()
        }
    }

    override fun initData() {
        applyWhiteNavigationBar()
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

    override fun onResume() {
        super.onResume()
        applyWhiteNavigationBar()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            applyWhiteNavigationBar()
        }
    }

    override fun outNavigationBars(): View? {
        return null
    }

    private fun applyWhiteNavigationBar() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        window.navigationBarColor = Color.WHITE
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightNavigationBars = true
    }
}
