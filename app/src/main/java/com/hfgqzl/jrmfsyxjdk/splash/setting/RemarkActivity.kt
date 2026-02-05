package com.hfgqzl.jrmfsyxjdk.splash.setting

import android.app.Activity
import android.content.Intent
import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdManager
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityRemarkBinding

/**
 * 备注修改页
 */
class RemarkActivity : BaseActivity<ActivityRemarkBinding>() {

    companion object {
        private const val TAG = "RemarkActivity"
        const val EXTRA_INITIAL_VALUE = "extra_initial_value"
        const val EXTRA_RESULT_VALUE = "extra_result_value"
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("ad_remark_fix_half", this)

        LogUtil.d(TAG, "initView")
        // 读取初始备注文案并展示在输入框中（“点击添加”视为无内容）
        val initial = intent.getStringExtra(EXTRA_INITIAL_VALUE).orEmpty()
        if (initial.isNotBlank() && initial != "点击添加") {
            binding.etInput.setText(initial)
            binding.etInput.setSelection(initial.length)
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
            LogUtil.d(TAG, "click ivBack finish RemarkActivity")
            finish()
        }

        binding.tvFinish.setOnClickListener {
            val raw = binding.etInput.text?.toString()?.trim().orEmpty()
            LogUtil.d(TAG, "click tvFinish resultText=$raw")
            val intent = Intent().apply {
                putExtra(EXTRA_RESULT_VALUE, raw)
            }
            setResult(Activity.RESULT_OK, intent)
            finish()
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }
}
