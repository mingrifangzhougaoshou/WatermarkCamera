package com.hfgqzl.jrmfsyxjdk.splash.setting

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.GsonTools
import com.dream.common.adn.AdManager
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityUpdateWeatherBinding
import com.hfgqzl.jrmfsyxjdk.entry.WeatherInfo
import com.hfgqzl.jrmfsyxjdk.utils.SpContent

class UpdateWeatherActivity : BaseActivity<ActivityUpdateWeatherBinding>() {

    companion object {
        private const val TAG = "UpdateWeatherActivity"
        const val EXTRA_INITIAL_VALUE = "extra_initial_value"
        const val EXTRA_RESULT_VALUE = "extra_result_value"
    }

    private var optionViews: List<Pair<RelativeLayout, ImageView>> = emptyList()

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("ad_weather_fix_half", this)

        LogUtil.d(TAG, "initView")
        optionViews = listOf(
            binding.rlWeather1 to binding.ivWeather1,
            binding.rlWeather2 to binding.ivWeather2,
            binding.rlWeather3 to binding.ivWeather3,
            binding.rlWeather4 to binding.ivWeather4,
            binding.rlWeather5 to binding.ivWeather5,
            binding.rlWeather6 to binding.ivWeather6
        )

        // 先根据 WEATHER_INFO 生成候选格式
        val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
        val info = try {
            if (weatherJson.isNullOrBlank()) {
                null
            } else {
                GsonTools.fromJson(weatherJson, WeatherInfo::class.java)
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "initView parse WEATHER_INFO exception=${e.message}")
            e.printStackTrace()
            null
        }

        val formats = buildWeatherFormats(info)
        applyWeatherFormatsToUi(formats)

        // 顶部输入框初始内容：优先使用外部传入的天气文案，其次使用第一条格式
        val initialFromCaller = intent.getStringExtra(EXTRA_INITIAL_VALUE)
        val defaultText = formats.firstOrNull().orEmpty()
        val initialText = when {
            !initialFromCaller.isNullOrBlank() -> initialFromCaller
            defaultText.isNotBlank() -> defaultText
            else -> ""
        }
        binding.etInput.setText(initialText)
        if (initialText.isNotBlank()) {
            binding.etInput.setSelection(initialText.length)
        }

        // 根据当前输入文本选择列表项
        updateSelectedOption(initialText)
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
            LogUtil.d(TAG, "click ivBack finish UpdateWeatherActivity")
            finish()
        }

        optionViews.forEachIndexed { index, pair ->
            val layout = pair.first
            layout.setOnClickListener {
                val textView = layout.getChildAt(0) as? TextView
                val text = textView?.text?.toString().orEmpty()
                LogUtil.d(TAG, "click weather option index=$index text=$text")
                binding.etInput.setText(text)
                if (text.isNotBlank()) {
                    binding.etInput.setSelection(text.length)
                }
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

    private fun buildWeatherFormats(info: WeatherInfo?): List<String> {
        if (info == null) {
            return listOf("暂无")
        }
        val base = info.temperature.ifBlank { "" }.let { temp ->
            if (info.weather.isBlank()) temp else "${info.weather} ${temp}"
        }.ifBlank { "暂无" }

        val list = mutableListOf<String>()
        list.add(base)
        if (info.wind.isNotBlank()) {
            list.add("$base ${info.wind}")
        }
        if (info.humidity.isNotBlank()) {
            list.add("$base 湿度${info.humidity}")
        }
        if (info.airValue.isNotBlank()) {
            list.add("$base 空气质量${info.airValue}")
        }
        if (info.wind.isNotBlank() && info.humidity.isNotBlank()) {
            list.add("$base ${info.wind} 湿度${info.humidity}")
        }
        if (info.wind.isNotBlank() && info.humidity.isNotBlank() && info.airValue.isNotBlank()) {
            list.add("$base ${info.wind} 湿度${info.humidity} 空气质量${info.airValue}")
        }
        return list
    }

    private fun applyWeatherFormatsToUi(formats: List<String>) {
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
