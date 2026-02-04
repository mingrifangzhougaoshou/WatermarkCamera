package com.hfgqzl.jrmfsyxjdk.splash.setting

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.SpUtil
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityLatBinding
import com.hfgqzl.jrmfsyxjdk.entry.LatEntry
import com.hfgqzl.jrmfsyxjdk.utils.LocationHelper
import com.hfgqzl.jrmfsyxjdk.utils.SpContent

class LatActivity : BaseActivity<ActivityLatBinding>() {

    companion object {
        private const val TAG = "LatActivity"
        const val EXTRA_INITIAL_VALUE = "extra_initial_value"
        const val EXTRA_RESULT_VALUE = "extra_result_value"
    }

    private var optionViews: List<Pair<RelativeLayout, ImageView>> = emptyList()
    val curLocation = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)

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

        if (curLocation!=null){
            binding.etLat.setText("${curLocation.latitude}")
            binding.etLng.setText("${curLocation.longitude}")
        }

        // 根据保存的经纬度文案构造几种展示格式
        val formats = buildLatFormats()
        applyLatFormatsToUi(formats)
        updateSelectedOption(formats)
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
//                binding.etInput.text = text
//                updateSelectedOption(text)
            }
        }

        binding.tvFinish.setOnClickListener {
//            val result = binding.etInput.text?.toString()?.trim().orEmpty()
//            LogUtil.d(TAG, "click tvFinish resultText=$result")
//            val intent = Intent().apply {
//                putExtra(EXTRA_RESULT_VALUE, result)
//            }
//            setResult(Activity.RESULT_OK, intent)
            finish()
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    private fun buildLatFormats(): List<String> {
        val list = mutableListOf<String>()
        if (curLocation!=null){
            list.add("${curLocation.latitude}°E,${curLocation.longitude}°N")
            list.add("${curLocation.latitude}E,${curLocation.longitude}N")
            list.add("东经${curLocation.latitude},北纬${curLocation.longitude}")
            list.add("${curLocation.latitude},${curLocation.longitude}")
        }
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

    private fun updateSelectedOption(formats: List<String>) {
        val selectedText = formats[0]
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
