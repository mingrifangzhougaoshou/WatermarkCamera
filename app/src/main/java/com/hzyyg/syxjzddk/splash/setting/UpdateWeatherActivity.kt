package com.hzyyg.syxjzddk.splash.setting

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.ImageView
import android.widget.RelativeLayout
import android.widget.TextView
import androidx.activity.viewModels
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.databinding.ActivityUpdateWeatherBinding
import com.hzyyg.syxjzddk.entry.CombinedWeatherData
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils.apiTypeToTennkiStr
import com.hzyyg.syxjzddk.utils.ToolUtils.getWindDirectionText
import com.hzyyg.syxjzddk.utils.ToolUtils.speedToWindLevel
import com.hzyyg.syxjzddk.utils.ToolUtils.toAirQualityLabel
import com.hzyyg.syxjzddk.vm.MainViewModel
import java.util.Calendar
import kotlin.math.roundToInt

class UpdateWeatherActivity : BaseActivity<ActivityUpdateWeatherBinding>() {

    companion object {
        private const val TAG = "UpdateWeatherActivity"
        const val EXTRA_INITIAL_VALUE = "extra_initial_value"
        const val EXTRA_RESULT_VALUE = "extra_result_value"
    }

    private var optionViews: List<Pair<RelativeLayout, ImageView>> = emptyList()
    private val mainViewModel: MainViewModel by viewModels()
    private var appliedRealtimeWeather = false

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

        // 顶部输入框初始内容：优先使用当前定位天气+温度（第一条格式），避免被旧的自定义文本覆盖
        val initialFromCaller = intent.getStringExtra(EXTRA_INITIAL_VALUE)
        val defaultText = formats.firstOrNull().orEmpty()
        val initialText = when {
            defaultText.isNotBlank() -> defaultText
            !initialFromCaller.isNullOrBlank() -> initialFromCaller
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
        requestRealtimeWeather()
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
        mainViewModel.weatherDayList.observe(this) { list ->
            if (list.isNullOrEmpty()) return@observe
            val weatherInfo = buildWeatherInfoFromDaily(list.first())
            val weatherJson = GsonTools.toJson(weatherInfo)
            MMKVUtils.put(SpContent.WEATHER_INFO, weatherJson)
            LogUtil.d(TAG, "observeData realtime WEATHER_INFO json=$weatherJson")

            val formats = buildWeatherFormats(weatherInfo)
            applyWeatherFormatsToUi(formats)
            val top = formats.firstOrNull().orEmpty()
            if (top.isNotBlank()) {
                appliedRealtimeWeather = true
                binding.etInput.setText(top)
                binding.etInput.setSelection(top.length)
                updateSelectedOption(top)
            }
        }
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

    private fun requestRealtimeWeather() {
        val locationInfo = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (locationInfo == null) {
            "请先完成定位再获取天气".toast()
            LogUtil.e(TAG, "requestRealtimeWeather failed: location info is null")
            return
        }
        val lon = locationInfo.longitude.toString()
        val lat = locationInfo.latitude.toString()
        LogUtil.d(TAG, "requestRealtimeWeather request lon=$lon lat=$lat")
        mainViewModel.getWeatherDayList(lon, lat, "15")
    }

    private fun buildWeatherInfoFromDaily(today: CombinedWeatherData): WeatherInfo {
        val now = Calendar.getInstance()
        val hour = now.get(Calendar.HOUR_OF_DAY)
        val minute = now.get(Calendar.MINUTE)
        val dayWeather = today.daytimeWeather.value.apiTypeToTennkiStr()
        val nightWeather = today.eveningWeather.value.apiTypeToTennkiStr()
        val weatherText = if (hour in 8..19) {
            if (dayWeather.isNotBlank()) dayWeather else nightWeather
        } else {
            if (nightWeather.isNotBlank()) nightWeather else dayWeather
        }
        val tempInt = estimateCurrentValue(
            minValue = today.surfaceTemperature.min,
            maxValue = today.surfaceTemperature.max,
            hour = hour,
            minute = minute,
            inverseInDaytime = false
        ).roundToInt()
        val windAvg = today.windSpeed.avg
        val windLevel = speedToWindLevel(windAvg.speed)
        val windDirectionText = getWindDirectionText(windAvg.direction)
        val windText = "${windDirectionText}风${windLevel}级"
        val humidityRaw = estimateCurrentValue(
            minValue = today.humidity.min,
            maxValue = today.humidity.max,
            hour = hour,
            minute = minute,
            inverseInDaytime = true
        )
        val humidityPercent = if (humidityRaw <= 1.0) {
            (humidityRaw * 100).roundToInt()
        } else {
            humidityRaw.roundToInt()
        }
        return WeatherInfo(
            weather = weatherText,
            temperature = "${tempInt}℃",
            wind = windText,
            humidity = "${humidityPercent}%",
            airValue = toAirQualityLabel(today.airQuality)
        )
    }

    /**
     * 按当前时刻估算日级 min/max 的瞬时值：
     * - 06:00~15:00 从 min 线性升到 max
     * - 15:00~24:00 从 max 线性回落
     * - 00:00~06:00 继续靠近夜间低值
     * inverseInDaytime=true 时用于湿度（白天通常反向变化）
     */
    private fun estimateCurrentValue(
        minValue: Double,
        maxValue: Double,
        hour: Int,
        minute: Int,
        inverseInDaytime: Boolean
    ): Double {
        val min = kotlin.math.min(minValue, maxValue)
        val max = kotlin.math.max(minValue, maxValue)
        val delta = max - min
        if (delta <= 0.0) return min

        val time = hour + (minute / 60.0)
        val dayFactor = when {
            time in 6.0..15.0 -> (time - 6.0) / 9.0
            time in 15.0..24.0 -> 1.0 - ((time - 15.0) / 9.0)
            else -> {
                // 00:00~06:00：维持低值附近，轻微波动
                0.08 + (time / 6.0) * 0.07
            }
        }.coerceIn(0.0, 1.0)

        val factor = if (inverseInDaytime) 1.0 - dayFactor else dayFactor
        return min + delta * factor
    }

    private fun buildWeatherFormats(info: WeatherInfo?): List<String> {
        val weatherText = info?.weather.orEmpty().trim()
        val tempText = normalizeTemperature(info?.temperature.orEmpty())
        val base = joinParts(weatherText, tempText)
        val windText = info?.wind.orEmpty().trim().ifBlank { "风力--" }
        val humidityText = normalizeHumidity(info?.humidity.orEmpty())
        val humiditySegment = "湿度${humidityText.ifBlank { "--" }}"
        val airText = toAirQualityLabel(info?.airValue).ifBlank { "--" }
        val airSegment = "空气质量$airText"

        // 与设计图一致的 6 个格式：
        // 1) 需要参数：天气、温度
        // 2) 需要参数：天气、温度、风向风级
        // 3) 需要参数：天气、温度、湿度
        // 4) 需要参数：天气、温度、空气质量
        // 5) 需要参数：天气、温度、风向风级、湿度
        // 6) 需要参数：天气、温度、风向风级、空气质量
        return listOf(
            base,
            joinParts(base, windText),
            joinParts(base, humiditySegment),
            joinParts(base, airSegment),
            joinParts(base, windText, humiditySegment),
            joinParts(base, windText, airSegment)
        )
    }

    private fun normalizeTemperature(raw: String): String {
        val value = raw.trim()
        if (value.isBlank()) return ""
        if (value.contains("°")) return value
        if (value.contains("℃")) return value.replace("℃", "°")
        return "$value°"
    }

    private fun normalizeHumidity(raw: String): String {
        val value = raw.trim()
        if (value.isBlank()) return ""
        if (value.contains("%")) return value
        return "$value%"
    }

    private fun joinParts(vararg parts: String?): String {
        return parts
            .map { it.orEmpty().trim() }
            .filter { it.isNotBlank() }
            .joinToString(" ")
    }

    private fun applyWeatherFormatsToUi(formats: List<String>) {
        optionViews.forEachIndexed { index, pair ->
            val layout = pair.first
            val icon = pair.second
            val textView = layout.getChildAt(0) as? TextView
            val text = formats.getOrNull(index).orEmpty()
            textView?.text = text
            icon.visibility = View.GONE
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
                return
            }
        }
    }
}
