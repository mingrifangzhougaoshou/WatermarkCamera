package com.hfgqzl.jrmfsyxjdk.splash.setting

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityLatBinding

class LatActivity : BaseActivity<ActivityLatBinding>() {

    companion object {
        private const val TAG = "LatActivity"
        const val EXTRA_INITIAL_VALUE = "extra_initial_value"
        const val EXTRA_RESULT_VALUE = "extra_result_value"
    }

    private var optionViews: List<Pair<RelativeLayout, ImageView>> = emptyList()

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        LogUtil.d(TAG, "initView")
        optionViews = listOf(
            binding.rlLat1 to binding.ivLat1,
            binding.rlLat2 to binding.ivLat2,
            binding.rlLat3 to binding.ivLat3,
            binding.rlLat4 to binding.ivLat4
        )

        val initial = intent.getStringExtra(EXTRA_INITIAL_VALUE).orEmpty()
        binding.etInput.text = initial

        // 根据保存的经纬度文案构造几种展示格式
        val formats = buildLatFormats(initial)
        applyLatFormatsToUi(formats)
        updateSelectedOption(initial)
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
            LogUtil.d(TAG, "click ivBack finish LatActivity")
            finish()
        }

        optionViews.forEachIndexed { index, pair ->
            val layout = pair.first
            layout.setOnClickListener {
                val textView = layout.getChildAt(0) as? TextView
                val text = textView?.text?.toString().orEmpty()
                LogUtil.d(TAG, "click lat option index=$index text=$text")
                binding.etInput.text = text
                updateSelectedOption(text)
            }
        }

        binding.tvFinish.setOnClickListener {
            val result = binding.etInput.text?.toString()?.trim().orEmpty()
            LogUtil.d(TAG, "click tvFinish resultText=$result")
            val intent = Intent().apply {
                putExtra(EXTRA_RESULT_VALUE, result)
            }
            setResult(Activity.RESULT_OK, intent)
            finish()
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    private fun buildLatFormats(raw: String): List<String> {
        if (raw.isBlank()) {
            return listOf("暂无")
        }
        // 这里假设原始经纬度字符串已经是规范格式，例如 “68.686868°E, 68.686868°N”
        val list = mutableListOf<String>()
        list.add(raw)
        // 可以根据需要追加其他展示形式，这里仅简单返回原始值为主
        return list
    }

    private fun applyLatFormatsToUi(formats: List<String>) {
        optionViews.forEachIndexed { index, pair ->
            val layout = pair.first
            val icon = pair.second
            val textView = layout.getChildAt(0) as? TextView
            val text = formats.getOrNull(index).orEmpty()
            textView?.text = text
            icon.visibility = if (index == 0 && text.isNotBlank()) View.VISIBLE else View.GONE
        }
    }

    private fun updateSelectedOption(selectedText: String) {
        optionViews.forEach { (_, icon) ->
            icon.visibility = View.GONE
        }
        if (selectedText.isBlank()) {
            return
        }
        optionViews.forEach { (layout, icon) ->
            val textView = layout.getChildAt(0) as? TextView
            val text = textView?.text?.toString().orEmpty()
            if (text == selectedText) {
                icon.visibility = View.VISIBLE
            }
        }
    }
}
