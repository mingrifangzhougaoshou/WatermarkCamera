package com.hfgqzl.jrmfsyxjdk.splash

import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityWatermarkBinding

class WatermarkActivity : BaseActivity<ActivityWatermarkBinding>() {

    companion object {
        private const val TAG = "WatermarkActivity"
    }

    /**
     * 初始化水印编辑页面视图
     */
    override fun initView() {
        LogUtil.d(TAG, "initView")
        initPreviewSample()
        initOptionSample()
    }

    /**
     * 初始化示例预览文案
     */
    private fun initPreviewSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        val date = java.text.SimpleDateFormat("yyyy-MM-dd E", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        binding.tvPreviewTime.text = time
        binding.tvPreviewDate.text = date
        LogUtil.d(TAG, "initPreviewSample time=$time date=$date")
    }

    /**
     * 初始化选项区域示例数据
     */
    private fun initOptionSample() {
        val currentTimeMillis = System.currentTimeMillis()
        val dateTime = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
            .format(java.util.Date(currentTimeMillis))
        binding.switchWeather.isChecked = true
        binding.switchLocation.isChecked = true
        binding.switchLatLng.isChecked = true
        binding.switchAltitude.isChecked = true
        binding.switchRemark.isChecked = true
        binding.tvShootTimeValue.text = dateTime
        binding.tvModifyTimeValue.text = dateTime
        LogUtil.d(TAG, "initOptionSample dateTime=$dateTime")

        updatePreviewVisibility()
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    /**
     * 设置界面点击事件
     */
    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack finish WatermarkActivity")
            finish()
        }

        binding.tvTabContent.setOnClickListener {
            LogUtil.d(TAG, "click tvTabContent")
        }

        binding.tvTabStyle.setOnClickListener {
            LogUtil.d(TAG, "click tvTabStyle")
        }

        binding.tvModifyRefresh.setOnClickListener {
            val currentTimeMillis = System.currentTimeMillis()
            val dateTime =
                java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.getDefault())
                    .format(java.util.Date(currentTimeMillis))
            binding.tvModifyTimeValue.text = dateTime
            LogUtil.d(TAG, "click tvModifyRefresh newTime=$dateTime")
        }

        binding.itemWeather.setOnClickListener {
            val checked = !binding.switchWeather.isChecked
            binding.switchWeather.isChecked = checked
            LogUtil.d(TAG, "click itemWeather checked=$checked")
        }

        binding.switchWeather.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchWeather checked=$isChecked")
            updatePreviewVisibility()
        }

        binding.itemLocation.setOnClickListener {
            val checked = !binding.switchLocation.isChecked
            binding.switchLocation.isChecked = checked
            LogUtil.d(TAG, "click itemLocation checked=$checked")
        }

        binding.switchLocation.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchLocation checked=$isChecked")
            updatePreviewVisibility()
        }

        binding.itemLatLng.setOnClickListener {
            val checked = !binding.switchLatLng.isChecked
            binding.switchLatLng.isChecked = checked
            LogUtil.d(TAG, "click itemLatLng checked=$checked")
        }

        binding.switchLatLng.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchLatLng checked=$isChecked")
            updatePreviewVisibility()
        }

        binding.itemAltitude.setOnClickListener {
            val checked = !binding.switchAltitude.isChecked
            binding.switchAltitude.isChecked = checked
            LogUtil.d(TAG, "click itemAltitude checked=$checked")
        }

        binding.switchAltitude.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchAltitude checked=$isChecked")
            updatePreviewVisibility()
        }

        binding.itemRemark.setOnClickListener {
            val checked = !binding.switchRemark.isChecked
            binding.switchRemark.isChecked = checked
            LogUtil.d(TAG, "click itemRemark checked=$checked")
        }

        binding.switchRemark.setOnCheckedChangeListener { _, isChecked ->
            LogUtil.d(TAG, "switchRemark checked=$isChecked")
            updatePreviewVisibility()
        }
    }

    private fun updatePreviewVisibility() {
        val showWeather = binding.switchWeather.isChecked
        val showLocation = binding.switchLocation.isChecked
        val showLatLng = binding.switchLatLng.isChecked
        val showAltitude = binding.switchAltitude.isChecked
        val showRemark = binding.switchRemark.isChecked

        binding.tvPreviewWeather.visibility = if (showWeather) View.VISIBLE else View.GONE
        binding.tvPreviewLocation.visibility = if (showLocation) View.VISIBLE else View.GONE
        binding.tvPreviewLatLng.visibility = if (showLatLng) View.VISIBLE else View.GONE
        binding.tvPreviewAltitude.visibility = if (showAltitude) View.VISIBLE else View.GONE
        binding.tvPreviewRemark.visibility = if (showRemark) View.VISIBLE else View.GONE
        LogUtil.d(
            TAG,
            "updatePreviewVisibility weather=$showWeather location=$showLocation latlng=$showLatLng altitude=$showAltitude remark=$showRemark"
        )
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }
}
