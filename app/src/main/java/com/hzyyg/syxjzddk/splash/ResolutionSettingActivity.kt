package com.hzyyg.syxjzddk.splash

import android.view.View
import android.widget.Toast
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.utils.MMKVUtils
import com.hzyyg.syxjzddk.databinding.ActivityResolutionSettingBinding
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.utils.DataUtils
import com.hzyyg.syxjzddk.utils.VipHelper

class ResolutionSettingActivity : BaseActivity<ActivityResolutionSettingBinding>() {

    private enum class Option(val label: String, val value: String) {
        ULTRA("超清", "超清 (4160*3120)"),
        HIGH("高清", "高清 (3024*4032)"),
        NORMAL("一般", "一般 (1600*1200)"),
        LOW("低清", "低清 (640*480)")
    }

    override fun outNavigationBars(): View? = binding.root

    override fun initView() {
        binding.ivBack.setOnClickListener { finish() }
        syncSelectionUi()
    }

    override fun initData() {}

    override fun observeData() {}

    override fun setListeners() {
        binding.itemUltra.setOnClickListener {
            if (!VipHelper.isValidVip()) {
                Toast.makeText(this, "超清为会员专享，请先开通会员", Toast.LENGTH_SHORT).show()
                startActivityExt<VipShowActivity>()
                return@setOnClickListener
            }
            saveResolution(Option.ULTRA)
        }
        binding.itemHigh.setOnClickListener { saveResolution(Option.HIGH) }
        binding.itemNormal.setOnClickListener { saveResolution(Option.NORMAL) }
        binding.itemLow.setOnClickListener { saveResolution(Option.LOW) }
    }

    override fun showLoading() {}

    private fun saveResolution(option: Option) {
        MMKVUtils.put(DataUtils.PHOTO_RESOLUTION, option.value)
        syncSelectionUi()
    }

    private fun syncSelectionUi() {
        val current = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION, Option.HIGH.value)
        binding.ivUltraSelected.visibility = if (current == Option.ULTRA.value) View.VISIBLE else View.GONE
        binding.ivHighSelected.visibility = if (current == Option.HIGH.value) View.VISIBLE else View.GONE
        binding.ivNormalSelected.visibility = if (current == Option.NORMAL.value) View.VISIBLE else View.GONE
        binding.ivLowSelected.visibility = if (current == Option.LOW.value) View.VISIBLE else View.GONE
    }
}

