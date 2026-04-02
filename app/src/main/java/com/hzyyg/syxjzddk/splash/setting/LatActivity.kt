package com.hzyyg.syxjzddk.splash.setting

import android.app.Activity
import android.content.Intent
import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.databinding.ActivityLatBinding
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.SpContent

class LatActivity : BaseActivity<ActivityLatBinding>() {

    companion object {
        private const val TAG = "LatActivity"
        const val EXTRA_INITIAL_VALUE = "extra_initial_value"
        const val EXTRA_RESULT_VALUE = "extra_result_value"
    }

    private val curLocation = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
    private val defaultFormatIndex = LatLngFormat.DEGREE.index

    private enum class LatLngFormat(val index: Int) {
        DEGREE(1),
        LETTER(2),
        CN_PREFIX(3),
        PLAIN(4)
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("ad_lat_fix_half", this)


        LogUtil.d(TAG, "initView")

        val initialValue = intent.getStringExtra(EXTRA_INITIAL_VALUE).orEmpty().trim()
        val parsed = parseInitialLatLng(initialValue)
        if (parsed != null) {
            binding.etLat.setText(parsed.first)
            binding.etLng.setText(parsed.second)
            val detected = detectFormatIndex(parsed.first, parsed.second)
            setSelectedFormat(detected)
            LogUtil.d(TAG, "initView restore from EXTRA_INITIAL_VALUE format=$detected value=$initialValue")
        } else if (curLocation != null) {
            val (latText, lngText) = formatLatLngFromLocation(curLocation)
            // 没有“更新选项/已选格式”时：默认选中第一个，并同步到输入框
            applyFormatToInputs(defaultFormatIndex, latText, lngText)
            setSelectedFormat(defaultFormatIndex)
        } else {
            // 无定位数据时仍保持默认选中第一个（仅影响底部勾选态，不强制覆盖输入框）
            setSelectedFormat(defaultFormatIndex)
        }

        // 根据定位经纬度构造几种展示格式（底部格式示例）
        val formats = buildLatFormats(curLocation)
        applyLatFormatsToUi(formats)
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

        binding.rlLat1.setDebounceClickListener { applySelection(LatLngFormat.DEGREE.index) }
        binding.rlLat2.setDebounceClickListener { applySelection(LatLngFormat.LETTER.index) }
        binding.rlLat3.setDebounceClickListener { applySelection(LatLngFormat.CN_PREFIX.index) }
        binding.rlLat4.setDebounceClickListener { applySelection(LatLngFormat.PLAIN.index) }

        binding.tvFinish.setOnClickListener {
            val r = binding.etLat.text?.toString()?.trim().orEmpty()
            val r2 = binding.etLng.text?.toString()?.trim().orEmpty()
            val result = "${r},${r2}"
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

    private fun applySelection(formatIndex: Int) {
        val locationInfo = curLocation
        if (locationInfo == null) {
            "请先开启定位".toast()
            return
        }
        val (latText, lngText) = formatLatLngFromLocation(locationInfo)
        applyFormatToInputs(formatIndex, latText, lngText)
        setSelectedFormat(formatIndex)
    }

    private fun parseInitialLatLng(value: String): Pair<String, String>? {
        val trimmed = value
            .trim()
            .removePrefix("经纬度：")
            .removePrefix("经纬度:")
            .trim()
        if (trimmed.isBlank() || trimmed == "暂无" || trimmed == "暂无经纬度") {
            return null
        }
        val delimiter = when {
            trimmed.contains('、') -> '、'
            trimmed.contains('，') -> '，'
            trimmed.contains(',') -> ','
            else -> null
        } ?: return null

        val parts = trimmed.split(delimiter, limit = 2).map { it.trim() }
        if (parts.size != 2) {
            return null
        }
        val first = parts[0]
        val second = parts[1]
        if (first.isBlank() || second.isBlank()) {
            return null
        }
        return Pair(first, second)
    }

    private fun detectFormatIndex(latText: String, lngText: String): Int {
        val lat = latText.trim()
        val lng = lngText.trim()
        return when {
            lat.contains("北纬") || lat.contains("南纬") || lng.contains("东经") || lng.contains("西经") -> LatLngFormat.CN_PREFIX.index
            lat.contains('\u00B0') || lng.contains('\u00B0') || lat.contains('°') || lng.contains('°') -> LatLngFormat.DEGREE.index
            lat.endsWith("N", ignoreCase = true) || lat.endsWith("S", ignoreCase = true) ||
                    lng.endsWith("E", ignoreCase = true) || lng.endsWith("W", ignoreCase = true) ||
                    lat.endsWith("E", ignoreCase = true) || lng.endsWith("N", ignoreCase = true) -> LatLngFormat.LETTER.index
            else -> LatLngFormat.PLAIN.index
        }
    }

    private fun setSelectedFormat(formatIndex: Int) {
        binding.ivLat1.visibility = if (formatIndex == LatLngFormat.DEGREE.index) View.VISIBLE else View.GONE
        binding.ivLat2.visibility = if (formatIndex == LatLngFormat.LETTER.index) View.VISIBLE else View.GONE
        binding.ivLat3.visibility = if (formatIndex == LatLngFormat.CN_PREFIX.index) View.VISIBLE else View.GONE
        binding.ivLat4.visibility = if (formatIndex == LatLngFormat.PLAIN.index) View.VISIBLE else View.GONE
        LogUtil.d(TAG, "setSelectedFormat index=$formatIndex")
    }

    private fun formatLatLngFromLocation(info: LocationHelper.LocationInfo): Pair<String, String> {
        val lngText = String.format(java.util.Locale.getDefault(), "%.6f", info.longitude)
        val latText = String.format(java.util.Locale.getDefault(), "%.6f", info.latitude)
        // first=经度, second=纬度
        return Pair(lngText, latText)
    }

    private fun applyFormatToInputs(formatIndex: Int, lngText: String, latText: String) {
        val degreeSymbol = '\u00B0'
        when (formatIndex) {
            LatLngFormat.DEGREE.index -> {
                binding.etLat.setText("${lngText}${degreeSymbol}E")
                binding.etLng.setText("${latText}${degreeSymbol}N")
            }
            LatLngFormat.LETTER.index -> {
                binding.etLat.setText("${lngText}E")
                binding.etLng.setText("${latText}N")
            }
            LatLngFormat.CN_PREFIX.index -> {
                binding.etLat.setText("东经${lngText}")
                binding.etLng.setText("北纬${latText}")
            }
            else -> {
                binding.etLat.setText(lngText)
                binding.etLng.setText(latText)
            }
        }
    }

    private fun buildLatFormats(locationInfo: LocationHelper.LocationInfo?): List<String> {
        val (lngText, latText) = if (locationInfo != null) {
            formatLatLngFromLocation(locationInfo)
        } else {
            Pair("", "")
        }
        val degreeSymbol = '\u00B0'
        val lngDms = decimalToDms(lngText)
        val latDms = decimalToDms(latText)
        return listOf(
            "${lngText}${degreeSymbol}E, ${latText}${degreeSymbol}N",
            "${lngDms}E, ${latDms}N",
            "东经${lngDms}， 北纬${latDms}",
            "${lngText} , ${latText}${degreeSymbol}"
        )
    }

    private fun decimalToDms(value: String): String {
        val v = value.toDoubleOrNull() ?: return value
        val degree = v.toInt()
        val minFloat = (v - degree) * 60
        val minute = minFloat.toInt()
        val second = ((minFloat - minute) * 60).toInt()
        return "${degree}°${minute}'${second}\""
    }

    private fun applyLatFormatsToUi(formats: List<String>) {
        binding.apply {
            tvLat1.text = formats.getOrNull(0).orEmpty()
            tvLat2.text = formats.getOrNull(1).orEmpty()
            tvLat3.text = formats.getOrNull(2).orEmpty()
            tvLat4.text = formats.getOrNull(3).orEmpty()
        }
    }
}
