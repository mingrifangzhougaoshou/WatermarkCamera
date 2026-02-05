package com.hfgqzl.jrmfsyxjdk.splash.location

import android.app.Activity
import android.content.Intent
import android.view.View
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.SpUtil
import com.hfgqzl.jrmfsyxjdk.databinding.ActivitySetAddressBinding
import com.hfgqzl.jrmfsyxjdk.utils.LocationHelper
import com.hfgqzl.jrmfsyxjdk.utils.SpContent

class SetAddressActivity : BaseActivity<ActivitySetAddressBinding>() {

    companion object {
        private const val TAG = "SetAddressActivity"
        const val EXTRA_SELECTED_ADDRESS = "extra_selected_address"
    }

    private val optionList = mutableListOf<String>()
    private var selectedIndex: Int = 0

    override fun initView() {
        LogUtil.d(TAG, "initView")
        binding.tvTitle.text = "设置地址显示"
        loadAddressOptions()
        updateSelection(0)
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

    private fun loadAddressOptions() {
        val locationInfo =
            SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (locationInfo == null) {
            LogUtil.d(TAG, "loadAddressOptions locationInfo is null")
            optionList.clear()
            optionList.add("暂无定位信息")
            bindOptionsToViews()
            return
        }
        LogUtil.d(TAG, "loadAddressOptions locationInfo=$locationInfo")
        val options = buildOptionsFromLocation(locationInfo)
        optionList.clear()
        optionList.addAll(options)
        bindOptionsToViews()
    }

    private fun buildOptionsFromLocation(info: LocationHelper.LocationInfo): List<String> {
        // 解析定位信息中的行政区划与街道信息
        val province = info.province ?: ""
        val city = info.city ?: ""
        val district = info.district ?: ""
        val street = info.street ?: ""
        val streetNumber = info.streetNumber ?: ""

        // 市区地址（不带省，例如：合肥市蜀山区软件开发园二期）
        val fullWithoutProvince = LocationHelper.formatLocationAddress(info)

        // 省市区地址（带省，例如：安徽省合肥市蜀山区软件开发园二期）
        val fullWithProvinceBuilder = StringBuilder()
        if (province.isNotEmpty()) {
            fullWithProvinceBuilder.append(province)
        }
        if (city.isNotEmpty()) {
            fullWithProvinceBuilder.append(city)
        }
        if (district.isNotEmpty()) {
            fullWithProvinceBuilder.append(district)
        }
        if (street.isNotEmpty()) {
            fullWithProvinceBuilder.append(street)
        }
        if (streetNumber.isNotEmpty()) {
            fullWithProvinceBuilder.append(streetNumber)
        }
        val fullWithProvince = if (fullWithProvinceBuilder.isNotEmpty()) {
            fullWithProvinceBuilder.toString()
        } else {
            fullWithoutProvince
        }

        // 按需求顺序构建六行内容：
        // 第一行：市
        // 第二行：区
        // 第三行：省市
        // 第四行：市区
        // 第五行：市区地址（不带省）
        // 第六行：省市区地址（带省）
        val list = mutableListOf<String>()

        // 第一行：市
        if (city.isNotEmpty()) {
            list.add(city)
        }
        // 第二行：区
        if (district.isNotEmpty()) {
            list.add(district)
        }
        // 第三行：省市
        if (province.isNotEmpty() && city.isNotEmpty()) {
            list.add(province + city)
        }
        // 第四行：市区
        if (city.isNotEmpty() && district.isNotEmpty()) {
            list.add(city + district)
        }
        // 第五行：市区地址（不带省）
        if (fullWithoutProvince.isNotEmpty()) {
            list.add(fullWithoutProvince)
        }
        // 第六行：省市区地址（带省）
        if (fullWithProvince.isNotEmpty() && fullWithProvince != fullWithoutProvince) {
            list.add(fullWithProvince)
        }

        val result = list.filter { it.isNotEmpty() }.distinct()
        LogUtil.d(TAG, "buildOptionsFromLocation final options=$result")
        return result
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
