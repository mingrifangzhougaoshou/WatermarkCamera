package com.hfgqzl.jrmfsyxjdk.splash.location

import android.app.Activity
import android.content.Intent
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.amap.api.maps.model.LatLng
import com.amap.api.maps.model.MarkerOptions
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.core.PoiItemV2
import com.amap.api.services.poisearch.PoiResultV2
import com.amap.api.services.poisearch.PoiSearchV2
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.gone
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.SpUtil
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityChooseLocationBinding
import com.hfgqzl.jrmfsyxjdk.utils.LocationHelper
import com.hfgqzl.jrmfsyxjdk.utils.SpContent

class ChooseLocationActivity : BaseActivity<ActivityChooseLocationBinding>(),PoiSearchV2.OnPoiSearchListener {

    companion object {
        private const val TAG = "ChooseLocationActivity"
    }

    private val curLocation =
        SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)

    private val setAddressLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                LogUtil.d(
                    TAG,
                    "setAddressLauncher canceled or resultCode=${result.resultCode}"
                )
                return@registerForActivityResult
            }
            val data = result.data
            val value =
                data?.getStringExtra(SetAddressActivity.EXTRA_SELECTED_ADDRESS).orEmpty()
            LogUtil.d(TAG, "setAddressLauncher value=$value")
            if (value.isNotBlank()) {
                binding.tvCity.text = "$value > 可设置省/市/区/镇"
            }
        }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        LogUtil.d(TAG, "initView")
        binding.tvTitle.text = "选择地点"
        updateTabSelection(0)
        updateItemSelection(1)
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
        val addressText = LocationHelper.formatLocationAddress(curLocation)
        val city = curLocation?.city ?: ""
        val cityDisplay = if (city.isNotEmpty()) city else addressText
        binding.tvCurrentLocation.text =
            if (addressText.isNotEmpty()) addressText else "暂无定位信息"
        binding.tvCity.text =
            if (cityDisplay.isNotEmpty()) "$cityDisplay > 可设置省/市/区/镇" else "可设置省/市/区/镇"
        LogUtil.d(
            TAG,
            "initData curLocation=$curLocation addressText=$addressText cityDisplay=$cityDisplay"
        )

        val centerLatLng = LatLng(curLocation!!.latitude, curLocation!!.longitude)

        LogUtil.e("中心坐标    $centerLatLng ")
        val query = PoiSearchV2.Query("", "", curLocation.cityCode)
        query.pageSize = 20
        query.pageNum = 1
        query.cityLimit = true

        val poiSearch = PoiSearchV2(this, query)
        poiSearch.setOnPoiSearchListener(this)

        poiSearch.bound = PoiSearchV2.SearchBound(
            LatLonPoint(centerLatLng.latitude, centerLatLng.longitude),
            2000,
            false
        )
        poiSearch.searchPOIAsyn()
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        binding.ivBack.setDebounceClickListener {
            LogUtil.d(TAG, "click ivBack finish ChooseLocationActivity")
            finish()
        }

        binding.tvRefresh.setDebounceClickListener {
            LogUtil.d(TAG, "click tvRefresh request refresh location")
        }

        binding.tvEditLocation.setDebounceClickListener {
            LogUtil.d(TAG, "click tvEditLocation edit current location")
            val intent = Intent(this, SetAddressActivity::class.java)
            setAddressLauncher.launch(intent)
        }

        binding.apply {
            tvLock.setDebounceClickListener {
                LogUtil.d(TAG, "click tvLock")
                //锁定
                llEdit.gone()
            }
        }

        binding.tvCollect.setDebounceClickListener {
            LogUtil.d(TAG, "click tvCollect")
        }

        binding.tvTabNearby.setDebounceClickListener {
            LogUtil.d(TAG, "click tvTabNearby")
            updateTabSelection(0)
        }

        binding.tvTabFavorite.setDebounceClickListener {
            LogUtil.d(TAG, "click tvTabFavorite")
            updateTabSelection(1)
        }

        binding.tvTabRecent.setDebounceClickListener {
            LogUtil.d(TAG, "click tvTabRecent")
            updateTabSelection(2)
        }

        binding.itemLocation1.setDebounceClickListener {
            LogUtil.d(TAG, "click itemLocation1")
            updateItemSelection(1)
        }

        binding.itemLocation2.setDebounceClickListener {
            LogUtil.d(TAG, "click itemLocation2")
            updateItemSelection(2)
        }

        binding.itemLocation3.setDebounceClickListener {
            LogUtil.d(TAG, "click itemLocation3")
            updateItemSelection(3)
        }

        binding.tvFinish.setDebounceClickListener {
            LogUtil.d(TAG, "click tvFinish complete choose location")
            finish()
        }
        binding.tvCity.setDebounceClickListener { 
            startActivityExt<SetAddressActivity>()
        }
    }

    private fun updateTabSelection(index: Int) {
        val selectedColor = ContextCompat.getColor(this, R.color.color_288DFF)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabNearby.setTextColor(if (index == 0) selectedColor else normalColor)
        binding.tvTabFavorite.setTextColor(if (index == 1) selectedColor else normalColor)
        binding.tvTabRecent.setTextColor(if (index == 2) selectedColor else normalColor)
        LogUtil.d(TAG, "updateTabSelection index=$index")
    }

    private fun updateItemSelection(index: Int) {
        binding.ivSelected1.visibility = if (index == 1) View.VISIBLE else View.GONE
        binding.ivSelected2.visibility = if (index == 2) View.VISIBLE else View.GONE
        binding.ivSelected3.visibility = if (index == 3) View.VISIBLE else View.GONE
        LogUtil.d(TAG, "updateItemSelection index=$index")
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    override fun onPoiSearched(result: PoiResultV2?, errorCode: Int) {
        if (errorCode == 1000 && result != null) {
            val poiItems = result.pois
            LogUtil.e("搜索结果     $poiItems")
            val poiIds = poiItems?.map { it.poiId }?.toList() ?: emptyList()

        } else {
            "POI搜索失败，错误码：$errorCode".toast()
        }
    }

    override fun onPoiItemSearched(p0: PoiItemV2?, p1: Int) {

    }
}
