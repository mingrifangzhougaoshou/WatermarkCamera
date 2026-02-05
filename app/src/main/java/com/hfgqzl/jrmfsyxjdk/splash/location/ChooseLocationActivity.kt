package com.hfgqzl.jrmfsyxjdk.splash.location

import android.app.Activity
import android.content.Intent
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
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
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.SpUtil
import com.dream.baselib.utils.GsonTools
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.adapter.LocationAdapter
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityChooseLocationBinding
import com.hfgqzl.jrmfsyxjdk.entry.LocationItem
import com.hfgqzl.jrmfsyxjdk.utils.LocationHelper
import com.hfgqzl.jrmfsyxjdk.utils.SpContent

class ChooseLocationActivity : BaseActivity<ActivityChooseLocationBinding>(),
    PoiSearchV2.OnPoiSearchListener {

    companion object {
        private const val TAG = "ChooseLocationActivity"
        private const val KEY_FAVORITE_LOCATIONS = "favorite_locations"
    }

    // 当前定位信息
    private val curLocation =
        SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)

    // 附近地点列表数据
    private val nearbyLocationList = mutableListOf<LocationItem>()

    // 收藏地点列表数据
    private val favoriteLocationList = mutableListOf<LocationItem>()

    // 当前tab索引：0 附近地址 1 收藏地址 2 最近使用
    private var currentTabIndex: Int = 0

    // 当前选中的列表索引（0开始），-1 表示未选中
    private var currentSelectedIndex: Int = -1

    // 列表适配器
    private lateinit var locationAdapter: LocationAdapter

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
        initRecyclerView()
        updateTabSelection(0)
    }

    /**
     * 初始化地点列表RecyclerView和适配器
     */
    private fun initRecyclerView() {
        locationAdapter = LocationAdapter()
        binding.rvAddress.layoutManager = LinearLayoutManager(this)
        binding.rvAddress.adapter = locationAdapter
        locationAdapter.setOnItemClickListener { _, _, position ->
            LogUtil.d(
                TAG,
                "onItemClick position=$position currentTabIndex=$currentTabIndex"
            )
            currentSelectedIndex = position
            locationAdapter.setSelectedIndex(position)
        }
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

        // 恢复收藏地址列表
        restoreFavoriteLocations()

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

        binding.tvLock.setDebounceClickListener {
            LogUtil.d(TAG, "click tvLock")
            //锁定后隐藏编辑区域
            binding.llEdit.gone()
        }

        binding.tvCollect.setDebounceClickListener {
            LogUtil.d(TAG, "click tvCollect")
            handleCollectClick()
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

        binding.tvFinish.setDebounceClickListener {
            LogUtil.d(TAG, "click tvFinish complete choose location")
            finish()
        }
        binding.tvCity.setDebounceClickListener { 
            startActivityExt<SetAddressActivity>()
        }
    }

    private fun updateTabSelection(index: Int) {
        currentTabIndex = index
        val selectedColor = ContextCompat.getColor(this, R.color.color_288DFF)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabNearby.setTextColor(if (index == 0) selectedColor else normalColor)
        binding.tvTabFavorite.setTextColor(if (index == 1) selectedColor else normalColor)
        binding.tvTabRecent.setTextColor(if (index == 2) selectedColor else normalColor)
        LogUtil.d(TAG, "updateTabSelection index=$index currentTabIndex=$currentTabIndex")
        refreshListForCurrentTab()
    }

    // 根据当前tab刷新列表数据
    private fun refreshListForCurrentTab() {
        val data = when (currentTabIndex) {
            0 -> nearbyLocationList
            1 -> favoriteLocationList
            else -> nearbyLocationList
        }
        bindLocationList(data)
    }

    // 将数据绑定到RecyclerView列表中
    private fun bindLocationList(list: List<LocationItem>) {
        locationAdapter.setList(list.toMutableList())
        locationAdapter.updateFavorites(favoriteLocationList)
        if (list.isNotEmpty()) {
            currentSelectedIndex = 0
            locationAdapter.setSelectedIndex(0)
        } else {
            currentSelectedIndex = -1
            locationAdapter.setSelectedIndex(-1)
        }
        LogUtil.d(TAG, "bindLocationList size=${list.size} currentTabIndex=$currentTabIndex")
    }

    // 收藏按钮点击逻辑：再次点击可取消收藏，并同步本地存储
    private fun handleCollectClick() {
        val sourceList = when (currentTabIndex) {
            0 -> nearbyLocationList
            1 -> favoriteLocationList
            else -> null
        }
        if (sourceList == null) {
            "仅支持在附近地址或收藏地址列表中操作收藏".toast()
            LogUtil.d(TAG, "handleCollectClick unsupported tab currentTabIndex=$currentTabIndex")
            return
        }
        if (currentSelectedIndex !in sourceList.indices) {
            "请先选择要收藏的地址".toast()
            LogUtil.d(
                TAG,
                "handleCollectClick invalid index currentSelectedIndex=$currentSelectedIndex size=${sourceList.size}"
            )
            return
        }
        val item = sourceList[currentSelectedIndex]
        val favoriteIndex = favoriteLocationList.indexOfFirst {
            it.title == item.title && it.subTitle == item.subTitle
        }
        if (favoriteIndex >= 0) {
            favoriteLocationList.removeAt(favoriteIndex)
            saveFavoriteLocations()
            "已取消收藏".toast()
            LogUtil.d(
                TAG,
                "handleCollectClick remove favorite item=$item favoriteIndex=$favoriteIndex"
            )
            if (currentTabIndex == 1) {
                refreshListForCurrentTab()
            }
        } else {
            favoriteLocationList.add(item)
            saveFavoriteLocations()
            "已加入收藏".toast()
            LogUtil.d(TAG, "handleCollectClick add favorite item=$item")
            if (currentTabIndex == 0) {
                locationAdapter.updateFavorites(favoriteLocationList)
            }
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    // 将收藏地址列表持久化到本地
    private fun saveFavoriteLocations() {
        try {
            val json = GsonTools.toJson(favoriteLocationList)
            MMKVUtils.put(KEY_FAVORITE_LOCATIONS, json)
            LogUtil.d(TAG, "saveFavoriteLocations json=$json")
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveFavoriteLocations exception=${e.message}")
            e.printStackTrace()
        }
    }

    // 从本地恢复收藏地址列表
    private fun restoreFavoriteLocations() {
        val json = MMKVUtils.getString(KEY_FAVORITE_LOCATIONS)
        if (json.isNullOrBlank()) {
            LogUtil.d(TAG, "restoreFavoriteLocations empty")
            return
        }
        try {
            val arr = GsonTools.fromJson(json, Array<LocationItem>::class.java)
            if (arr != null) {
                favoriteLocationList.clear()
                favoriteLocationList.addAll(arr.toList())
                LogUtil.d(
                    TAG,
                    "restoreFavoriteLocations size=${favoriteLocationList.size} json=$json"
                )
                if (currentTabIndex == 1) {
                    refreshListForCurrentTab()
                }
            } else {
                LogUtil.d(TAG, "restoreFavoriteLocations parse result null")
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "restoreFavoriteLocations exception=${e.message}")
            e.printStackTrace()
        }
    }

    override fun onPoiSearched(result: PoiResultV2?, errorCode: Int) {
        LogUtil.d(TAG, "onPoiSearched errorCode=$errorCode result=$result")
        if (errorCode == 1000 && result != null) {
            val poiItems = result.pois ?: emptyList()
            LogUtil.e("搜索结果     $poiItems")
            val mappedList = poiItems.map { poi ->
                val title = poi.title ?: ""
                val sub = poi.snippet ?: ""
                LocationItem(
                    title = if (title.isNotEmpty()) title else sub,
                    subTitle = sub
                )
            }.filter { it.title.isNotEmpty() || it.subTitle.isNotEmpty() }
            nearbyLocationList.clear()
            nearbyLocationList.addAll(mappedList)
            LogUtil.d(
                TAG,
                "onPoiSearched nearbyLocationList size=${nearbyLocationList.size} mappedListSize=${mappedList.size}"
            )
            if (currentTabIndex == 0) {
                refreshListForCurrentTab()
            }
        } else {
            "POI搜索失败，错误码：$errorCode".toast()
        }
    }

    override fun onPoiItemSearched(p0: PoiItemV2?, p1: Int) {
        LogUtil.d(TAG, "onPoiItemSearched p0=$p0 code=$p1")
    }
}
