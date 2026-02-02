package com.hfgqzl.jrmfsyxjdk.splash.watermark

import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityWatermark2Binding
import com.lxj.xpopup.XPopup

class UpdateWatermark2Activity : BaseActivity<ActivityWatermark2Binding>() {

    companion object {
        private const val TAG = "WatermarkActivity"
        const val EXTRA_WATERMARK_MODE = "extra_watermark_mode"
    }

    // 当前编辑的水印样式模式 id
    private var currentWatermarkMode: Int = 1


    override fun outNavigationBars(): View? {
        return binding.root
    }

    /**
     * 初始化水印编辑页面视图
     */
    override fun initView() {
        LogUtil.d(TAG, "initView start")
        // 读取从水印列表弹窗传递过来的当前水印样式
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        LogUtil.d(TAG, "initView currentWatermarkMode=$currentWatermarkMode")
        inflatePreviewWatermark()
    }

    private fun getLayoutResIdForWatermarkMode(mode: Int): Int {
        val templateIndex = when {
            mode in 1..8 -> mode
            mode in 9..14 -> mode - 8
            mode in 15..20 -> mode - 14
            mode in 21..26 -> mode - 20
            else -> 1
        }
        return when {
            mode in 1..8 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_1
                    2 -> R.layout.layout_watermark_2
                    3 -> R.layout.layout_watermark_3
                    4 -> R.layout.layout_watermark_4
                    5 -> R.layout.layout_watermark_5
                    6 -> R.layout.layout_watermark_6
                    7 -> R.layout.layout_watermark_7
                    8 -> R.layout.layout_watermark_8
                    else -> R.layout.layout_watermark_1
                }
            }
            mode in 9..14 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_1_1
                    2 -> R.layout.layout_watermark_1_2
                    3 -> R.layout.layout_watermark_1_3
                    4 -> R.layout.layout_watermark_1_4
                    5 -> R.layout.layout_watermark_1_5
                    6 -> R.layout.layout_watermark_1_6
                    else -> R.layout.layout_watermark_1_1
                }
            }
            mode in 15..20 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_2_1
                    2 -> R.layout.layout_watermark_2_2
                    3 -> R.layout.layout_watermark_2_3
                    4 -> R.layout.layout_watermark_2_4
                    5 -> R.layout.layout_watermark_2_5
                    6 -> R.layout.layout_watermark_2_6
                    else -> R.layout.layout_watermark_2_1
                }
            }
            mode in 21..26 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_3_1
                    2 -> R.layout.layout_watermark_3_2
                    3 -> R.layout.layout_watermark_3_3
                    4 -> R.layout.layout_watermark_3_4
                    5 -> R.layout.layout_watermark_3_5
                    6 -> R.layout.layout_watermark_3_6
                    else -> R.layout.layout_watermark_3_1
                }
            }
            else -> R.layout.layout_watermark_1
        }
    }

    private fun inflatePreviewWatermark() {
        val layoutResId = getLayoutResIdForWatermarkMode(currentWatermarkMode)
        LogUtil.d(TAG, "inflatePreviewWatermark mode=$currentWatermarkMode layoutResId=$layoutResId")
        val container = binding.flDynamicWatermark
        container.removeAllViews()
        val view = layoutInflater.inflate(layoutResId, container, false)
        val layoutParams = android.widget.FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.CENTER
        }
        container.addView(view, layoutParams)

    }

    override fun initData() {

    }

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")
        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack finish Watermark2Activity")
            finish()
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

}
