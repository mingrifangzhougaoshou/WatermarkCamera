package com.hfgqzl.jrmfsyxjdk.splash.location

import android.app.Activity
import android.content.Intent
import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdManager
import com.hfgqzl.jrmfsyxjdk.databinding.ActivitySetAddressBinding

class SetAddressActivity : BaseActivity<ActivitySetAddressBinding>() {

    companion object {
        private const val TAG = "SetAddressActivity"
        const val EXTRA_SELECTED_ADDRESS = "extra_selected_address"
        const val EXTRA_CURRENT_ADDRESS = "extra_current_address"
        const val EXTRA_PROVINCE = "extra_province"
        const val EXTRA_CITY = "extra_city"
        const val EXTRA_DISTRICT = "extra_district"
        const val EXTRA_DETAIL_ADDRESS = "extra_detail_address"
    }

    private val optionList = mutableListOf<String>()
    private var selectedIndex: Int = 0

    override fun initView() {
        AdManager.showHalfScreenAd("ad_set_location_half",this)
        LogUtil.d(TAG, "initView")
        binding.tvTitle.text = "设置地址显示"
        loadAddressOptions()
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
            LogUtil.d(TAG, "click ivBack finish SetAddressActivity")
            finish()
        }

        binding.itemOption1.setOnClickListener {
            LogUtil.d(TAG, "click itemOption1")
            onOptionClicked(0)
        }
        binding.itemOption2.setOnClickListener {
            LogUtil.d(TAG, "click itemOption2")
            onOptionClicked(1)
        }
        binding.itemOption3.setOnClickListener {
            LogUtil.d(TAG, "click itemOption3")
            onOptionClicked(2)
        }
        binding.itemOption4.setOnClickListener {
            LogUtil.d(TAG, "click itemOption4")
            onOptionClicked(3)
        }
        binding.itemOption5.setOnClickListener {
            LogUtil.d(TAG, "click itemOption5")
            onOptionClicked(4)
        }
        binding.itemOption6.setOnClickListener {
            LogUtil.d(TAG, "click itemOption6")
            onOptionClicked(5)
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    // 构造完整的地址描述，并处理前缀重复的情况
    private fun buildFullAddress(vararg parts: String): String {
        val builder = StringBuilder()
        for (part in parts) {
            val trimmed = part.trim()
            if (trimmed.isEmpty()) continue
            
            val current = builder.toString()
            if (current.isEmpty()) {
                builder.append(trimmed)
            } else {
                // 如果当前已有内容，且新部分不包含已有内容的末尾，或者已有内容不包含新部分的开头，则拼接
                // 这里的逻辑比较简单：如果新部分已经以当前内容结尾，或者新部分已经包含了当前内容，就不重复拼接
                if (!trimmed.startsWith(current) && !current.endsWith(trimmed)) {
                    // 检查是否有重叠
                    val overlap = findOverlap(current, trimmed)
                    builder.append(trimmed.substring(overlap))
                } else if (trimmed.length > current.length && trimmed.startsWith(current)) {
                    builder.setLength(0)
                    builder.append(trimmed)
                }
            }
        }
        return builder.toString()
    }

    private fun findOverlap(s1: String, s2: String): Int {
        val minLen = minOf(s1.length, s2.length)
        for (len in minLen downTo 1) {
            if (s1.endsWith(s2.substring(0, len))) {
                return len
            }
        }
        return 0
    }

    private fun loadAddressOptions() {
        val currentAddress = intent.getStringExtra(EXTRA_CURRENT_ADDRESS).orEmpty()
        val province = intent.getStringExtra(EXTRA_PROVINCE).orEmpty()
        val city = intent.getStringExtra(EXTRA_CITY).orEmpty()
        val district = intent.getStringExtra(EXTRA_DISTRICT).orEmpty()
        val detailAddress = intent.getStringExtra(EXTRA_DETAIL_ADDRESS).orEmpty()

        optionList.clear()

        // 1. 市
        if (city.isNotEmpty()) optionList.add(city)
        // 2. 区
        if (district.isNotEmpty()) optionList.add(district)
        // 3. 省市
        if (province.isNotEmpty() && city.isNotEmpty()) {
            optionList.add(buildFullAddress(province, city))
        }
        // 4. 市区
        if (city.isNotEmpty() && district.isNotEmpty()) {
            optionList.add(buildFullAddress(city, district))
        }
        // 5. 市区地址（不带省）
        val fullWithoutProvince = buildFullAddress(city, district, detailAddress)
        if (fullWithoutProvince.isNotEmpty()) optionList.add(fullWithoutProvince)
        // 6. 省市区地址（带省）
        val fullWithProvince = buildFullAddress(province, city, district, detailAddress)
        if (fullWithProvince.isNotEmpty()) optionList.add(fullWithProvince)

        // 7. 当前地址（如果不在列表中且有效）
        if (currentAddress.isNotEmpty() && !optionList.contains(currentAddress) && currentAddress != "暂无定位信息") {
            optionList.add(0, currentAddress)
        }

        val distinctOptions = optionList.filter { it.isNotEmpty() && it != "暂无定位信息" }.distinct()
        optionList.clear()
        optionList.addAll(distinctOptions)

        if (optionList.isEmpty()) {
            optionList.add("暂无定位信息")
        }

        bindOptionsToViews()

        // 默认选中当前正在使用的那个，如果没匹配上，选中第一项
        val index = if (currentAddress.isNotEmpty()) {
            val found = optionList.indexOf(currentAddress)
            if (found >= 0) found else 0
        } else {
            0
        }
        updateSelection(index)

        LogUtil.d(
            TAG,
            "loadAddressOptions province=$province city=$city district=$district detail=$detailAddress options=$optionList"
        )
    }

    private fun bindOptionsToViews() {
        val views = listOf(
            binding.tvOption1,
            binding.tvOption2,
            binding.tvOption3,
            binding.tvOption4,
            binding.tvOption5,
            binding.tvOption6
        )
        val containers = listOf(
            binding.itemOption1,
            binding.itemOption2,
            binding.itemOption3,
            binding.itemOption4,
            binding.itemOption5,
            binding.itemOption6
        )
        for (i in views.indices) {
            if (i < optionList.size) {
                views[i].text = optionList[i]
                containers[i].visibility = View.VISIBLE
            } else {
                containers[i].visibility = View.GONE
            }
        }
    }

    private fun updateSelection(index: Int) {
        selectedIndex = index
        val checks = listOf(
            binding.ivCheck1,
            binding.ivCheck2,
            binding.ivCheck3,
            binding.ivCheck4,
            binding.ivCheck5,
            binding.ivCheck6
        )
        for (i in checks.indices) {
            checks[i].visibility =
                if (i == selectedIndex && i < optionList.size) View.VISIBLE else View.GONE
        }
        LogUtil.d(TAG, "updateSelection index=$index")
    }

    private fun onOptionClicked(index: Int) {
        if (index < 0 || index >= optionList.size) {
            LogUtil.d(TAG, "onOptionClicked index out of range index=$index size=${optionList.size}")
            return
        }
        updateSelection(index)
        val value = optionList[index]
        LogUtil.d(TAG, "onOptionClicked selectedIndex=$index value=$value")
        val intent = Intent().apply {
            putExtra(EXTRA_SELECTED_ADDRESS, value)
        }
        setResult(Activity.RESULT_OK, intent)
        finish()
    }
}
