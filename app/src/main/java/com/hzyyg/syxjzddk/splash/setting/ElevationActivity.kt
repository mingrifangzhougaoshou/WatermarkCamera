package com.hzyyg.syxjzddk.splash.setting

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.databinding.ActivityElevationBinding
import com.hzyyg.syxjzddk.splash.watermark.AltitudeDisplayUtils

/**
 * 海拔修改页
 */
class ElevationActivity : BaseActivity<ActivityElevationBinding>() {

    companion object {
        private const val TAG = "ElevationActivity"
        const val EXTRA_INITIAL_VALUE = "extra_initial_value"
        const val EXTRA_RESULT_VALUE = "extra_result_value"
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }


    override fun initView() {
        AdManager.showHalfScreenAd("ad_elevation_fix_half", this)

        LogUtil.d(TAG, "initView")
        // 读取初始海拔文案并展示在输入框中
        val initial = intent.getStringExtra(EXTRA_INITIAL_VALUE).orEmpty()
        val normalizedInitial = AltitudeDisplayUtils.sanitize(initial)
        if (normalizedInitial.isNotBlank()) {
            binding.etInput.setText(AltitudeDisplayUtils.formatDisplay(normalizedInitial))
            binding.etInput.setSelection(normalizedInitial.length)
        }
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack finish ElevationActivity")
            finish()
        }

        binding.tvFinish.setOnClickListener {
            val raw = binding.etInput.text?.toString()?.trim().orEmpty()
            val resultText = AltitudeDisplayUtils.sanitize(raw).ifBlank { "0" }
            LogUtil.d(TAG, "click tvFinish resultText=$resultText")
            val intent = Intent().apply {
                putExtra(EXTRA_RESULT_VALUE, resultText)
            }
            setResult(Activity.RESULT_OK, intent)
            finish()
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }
}
