package com.hfgqzl.jrmfsyxjdk.splash.location

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import com.amap.api.maps.model.LatLng
import com.amap.api.services.core.LatLonPoint
import com.amap.api.services.core.PoiItemV2
import com.amap.api.services.poisearch.PoiResultV2
import com.amap.api.services.poisearch.PoiSearchV2
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.gone
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.ext.toast
import com.dream.baselib.ext.visible
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.PermissionUtils
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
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
        private const val KEY_RECENT_LOCATIONS = "recent_locations"
    }

    // 当前定位信息
    private val curLocation =
        SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)

    // 附近地点列表数据
    private val nearbyLocationList = mutableListOf<LocationItem>()

    // 收藏地点列表数据
    private val favoriteLocationList = mutableListOf<LocationItem>()

    // 最近使用地点列表数据
    private val recentLocationList = mutableListOf<LocationItem>()

    // 当前tab索引：0 附近地址 1 收藏地址 2 最近使用
    private var currentTabIndex: Int = 0

    // 进入页面时顶部地址文案，用于判断是否发生变化
    private var initialHeaderText: String = ""

    // 是否处于搜索模式（用于控制附近地址搜索时的空布局显示）
    private var isSearchMode: Boolean = false

    // 搜索结果列表数据
    private val searchLocationList = mutableListOf<LocationItem>()

    // 搜索结果适配器
    private lateinit var searchAdapter: LocationAdapter

    // 当前选中的列表索引（0开始），-1 表示未选中
    private var currentSelectedIndex: Int = -1

    // 是否已经完成附近地址的首次数据加载，用于控制默认进入时不选中
    private var hasInitializedNearby: Boolean = false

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
            val cityValue =
                data?.getStringExtra(SetAddressActivity.EXTRA_SELECTED_ADDRESS).orEmpty()
            LogUtil.d(TAG, "setAddressLauncher cityValue=$cityValue")
            if (cityValue.isNotBlank()) {
                binding.tvCity.text = "$cityValue > 可设置省/市/区/镇"
                
                // 获取当前列表选中的数据作为基准，以便拼接详细地址
                val sourceList = when (currentTabIndex) {
                    0 -> nearbyLocationList
                    1 -> favoriteLocationList
                    2 -> recentLocationList
                    else -> nearbyLocationList
                }
                val selectedItem = if (currentSelectedIndex in sourceList.indices) {
                    sourceList[currentSelectedIndex]
                } else {
                    null
                }
                
                // 拼接显示逻辑：如果选中的项有标题，衔接选中的标题
                val baseTitle = selectedItem?.title ?: ""
                val displayAddress = if (baseTitle.isNotEmpty()) {
                    // 如果标题已经包含了选择的城市，则直接显示标题；否则衔接
                    if (baseTitle.startsWith(cityValue)) {
                        baseTitle
                    } else {
                        "$cityValue $baseTitle"
                    }
                } else {
                    cityValue
                }
                
                binding.tvCurrentLocation.setText(displayAddress)
                LogUtil.d(
                    TAG,
                    "setAddressLauncher update header displayAddress=$displayAddress cityValue=$cityValue baseTitle=$baseTitle"
                )
                updateCollectButtonState()
            }
        }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("ad_choose_address_half",this)
        
        LogUtil.d(TAG, "initView")
        binding.tvTitle.text = "选择地点"
        initRecyclerView()
        updateTabSelection(0)
    }

    /**
     * 初始化地点列表RecyclerView和适配器
     */
    private fun initRecyclerView() {
        locationAdapter = LocationAdapter { item, position ->
            LogUtil.d(
                TAG,
                "onFavoriteIconClick position=$position title=${item.title} currentTabIndex=$currentTabIndex"
            )
            currentSelectedIndex = position
            locationAdapter.setSelectedIndex(position)
            handleCollectClick()
        }
        binding.rvAddress.layoutManager = LinearLayoutManager(this)
        binding.rvAddress.adapter = locationAdapter
        locationAdapter.setOnItemClickListener { _, _, position ->
            LogUtil.d(
                TAG,
                "onItemClick position=$position currentTabIndex=$currentTabIndex"
            )
            currentSelectedIndex = position
            locationAdapter.setSelectedIndex(position)
            val item = locationAdapter.data.getOrNull(position)
            if (item != null) {
                // 列表点击后同步地址到顶部当前定位文案
                binding.tvCurrentLocation.setText(item.title)
                
                // 同步更新 tvCity 的城市显示
                val city = item.city.ifEmpty { curLocation?.city.orEmpty() }
                if (city.isNotEmpty()) {
                    binding.tvCity.text = "$city > 可设置省/市/区/镇"
                }
                
                LogUtil.d(
                    TAG,
                    "onItemClick sync header location title=${item.title} subTitle=${item.subTitle} city=$city"
                )
            }
            updateCollectButtonState()
        }

        // 搜索结果列表：仅展示搜索出来的地点，不包含收藏图标
        searchAdapter = LocationAdapter(null)
        binding.rvSearch.layoutManager = LinearLayoutManager(this)
        binding.rvSearch.adapter = searchAdapter
        searchAdapter.setOnItemClickListener { _, _, position ->
            val item = searchAdapter.data.getOrNull(position)
            if (item != null) {
                binding.tvCurrentLocation.setText(item.title)
                val city = item.city.ifEmpty { curLocation?.city.orEmpty() }
                if (city.isNotEmpty()) {
                    binding.tvCity.text = "$city > 可设置省/市/区/镇"
                }
                LogUtil.d(
                    TAG,
                    "onSearchItemClick sync header location title=${item.title} subTitle=${item.subTitle} city=$city"
                )
            }
            updateCollectButtonState()
        }
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
        val addressText = LocationHelper.formatLocationAddress(curLocation)
        val city = curLocation?.city ?: ""
        val cityDisplay = if (city.isNotEmpty()) city else addressText
        binding.tvCurrentLocation.setText(if (addressText.isNotEmpty()) addressText else "暂无定位信息")
        initialHeaderText = binding.tvCurrentLocation.text?.toString()?.trim().orEmpty()

        binding.tvCity.text =
            if (cityDisplay.isNotEmpty()) "$cityDisplay > 可设置省/市/区/镇" else "可设置省/市/区/镇"
        LogUtil.d(
            TAG,
            "initData curLocation=$curLocation addressText=$addressText cityDisplay=$cityDisplay initialHeaderText=$initialHeaderText"
        )

        // 恢复收藏地址列表
        restoreFavoriteLocations()
        // 恢复最近使用地址列表
        restoreRecentLocations()

        if (curLocation!=null){
            val centerLatLng = LatLng(curLocation.latitude, curLocation.longitude)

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

        binding.etSearch.addTextChangedListener(object :TextWatcher{
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                
            }

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                
            }

            override fun afterTextChanged(s: Editable?) {
                if (s.toString().isNotEmpty()){
                    binding.tvSearch.visible()
                    binding.llTab.gone()
                    binding.llrSearch.visible()
                }else{
                    binding.tvSearch.gone()
                    binding.llTab.visible()
                    binding.llrSearch.gone()
                    // 清空搜索结果
                    searchLocationList.clear()
                    searchAdapter.setList(mutableListOf())
                    binding.rvSearch.visibility = View.GONE
                    binding.llEmptySearch.visibility = View.GONE
                }
            }
        })
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    LogUtil.d(TAG, "onBackPressedDispatcher handle back, maybe save current address")
                    maybeSaveOnExit()
                    finish()
                }
            }
        )

        binding.ivBack.setDebounceClickListener {
            LogUtil.d(TAG, "click ivBack finish ChooseLocationActivity")
            maybeSaveOnExit()
            finish()
        }

        binding.tvSearch.setDebounceClickListener {
            // 根据关键词在当前城市搜索 POI
            val keyword = binding.etSearch.text.toString().trim()
            if (keyword.isEmpty()) {
                "请输入搜索关键词".toast()
                LogUtil.d(TAG, "click tvSearch but keyword empty")
                return@setDebounceClickListener
            }
            val cityCode = curLocation?.cityCode.orEmpty()
            if (cityCode.isEmpty()) {
                "当前城市信息缺失，无法搜索".toast()
                LogUtil.d(TAG, "click tvSearch but cityCode empty curLocation=$curLocation")
                return@setDebounceClickListener
            }

            // 隐藏软键盘，进入搜索模式
            try {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                imm?.hideSoftInputFromWindow(binding.etSearch.windowToken, 0)
            } catch (e: Exception) {
                LogUtil.e(TAG, "click tvSearch hide keyboard exception=${e.message}")
            }

            isSearchMode = true
            // 搜索结果统一展示在“附近地址”列表下
            if (currentTabIndex != 0) {
                updateTabSelection(0)
            }

            try {
                val query = PoiSearchV2.Query(keyword, "", cityCode)
                query.pageSize = 20
                query.pageNum = 1
                query.cityLimit = true

                val poiSearch = PoiSearchV2(this, query)
                poiSearch.setOnPoiSearchListener(this)
                LogUtil.d(
                    TAG,
                    "click tvSearch start POI search keyword=$keyword cityCode=$cityCode pageSize=${query.pageSize}"
                )
                poiSearch.searchPOIAsyn()
            } catch (e: Exception) {
                LogUtil.e(TAG, "click tvSearch start POI search exception=${e.message}")
                e.printStackTrace()
                "启动搜索失败，请稍后重试".toast()
            }
        }

        binding.llRefuse.setDebounceClickListener {
            LogUtil.d(TAG, "click ll_refuse refresh location and play animation")
            playRefreshAnimationAndUpdateLocation()
        }

        binding.tvEditLocation.setDebounceClickListener {
            LogUtil.d(TAG, "click tvEditLocation enable edit for tvCurrentLocation")
            enableCurrentLocationEdit()
        }

        binding.tvLock.setDebounceClickListener {
            LogUtil.d(TAG, "click tvLock")
            //锁定后隐藏编辑区域
            binding.llEdit.gone()
        }

        binding.llCollect.setDebounceClickListener {
            LogUtil.d(TAG, "click llCollect toggle header favorite")
            toggleHeaderFavorite()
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
            addCurrentAddressToRecent()
            saveWatermarkAddressOnFinish()
            finish()
        }
        binding.tvCity.setDebounceClickListener {
            val headerText = binding.tvCurrentLocation.text.toString().trim()
            val sourceList = when (currentTabIndex) {
                0 -> nearbyLocationList
                1 -> favoriteLocationList
                2 -> recentLocationList
                else -> nearbyLocationList
            }
            val selectedItem = if (currentSelectedIndex in sourceList.indices) {
                sourceList[currentSelectedIndex]
            } else {
                null
            }

            val intent = Intent(this, SetAddressActivity::class.java).apply {
                if (selectedItem != null) {
                    putExtra(SetAddressActivity.EXTRA_PROVINCE, selectedItem.province)
                    putExtra(SetAddressActivity.EXTRA_CITY, selectedItem.city)
                    putExtra(SetAddressActivity.EXTRA_DISTRICT, selectedItem.district)
                    putExtra(SetAddressActivity.EXTRA_DETAIL_ADDRESS, selectedItem.address)
                    putExtra(SetAddressActivity.EXTRA_CURRENT_ADDRESS, headerText)
                } else if (curLocation != null) {
                    putExtra(SetAddressActivity.EXTRA_PROVINCE, curLocation.province)
                    putExtra(SetAddressActivity.EXTRA_CITY, curLocation.city)
                    putExtra(SetAddressActivity.EXTRA_DISTRICT, curLocation.district)
                    putExtra(SetAddressActivity.EXTRA_DETAIL_ADDRESS, LocationHelper.formatLocationAddress(curLocation))
                    putExtra(SetAddressActivity.EXTRA_CURRENT_ADDRESS, headerText)
                } else {
                    putExtra(SetAddressActivity.EXTRA_CURRENT_ADDRESS, headerText)
                }
            }
            LogUtil.d(
                TAG,
                "click tvCity open SetAddressActivity selectedItem=$selectedItem curLocation=$curLocation"
            )
            setAddressLauncher.launch(intent)
        }
    }

    private fun updateTabSelection(index: Int) {
        currentTabIndex = index
        // 切换 tab 时退出搜索模式，恢复默认空布局规则
        if (isSearchMode) {
            isSearchMode = false
            LogUtil.d(TAG, "updateTabSelection reset search mode index=$index")
        }
        val selectedColor = ContextCompat.getColor(this, R.color.color_288DFF)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabNearby.setTextColor(if (index == 0) selectedColor else normalColor)
        binding.tvTabFavorite.setTextColor(if (index == 1) selectedColor else normalColor)
        binding.tvTabRecent.setTextColor(if (index == 2) selectedColor else normalColor)
        LogUtil.d(TAG, "updateTabSelection index=$index currentTabIndex=$currentTabIndex")
        refreshListForCurrentTab()
    }

    private fun maybeSaveOnExit() {
        val headerText = binding.tvCurrentLocation.text?.toString()?.trim().orEmpty()
        val changed = headerText.isNotBlank() && headerText != initialHeaderText
        if (!changed) {
            LogUtil.d(TAG, "maybeSaveOnExit skip, header not changed headerText=$headerText")
            return
        }

        // 离开页面时如果顶部地址已被修改（例如从“设置省/市/区”返回后直接点返回），也保存到水印可读的 LOCATION_ADDRESS
        addCurrentAddressToRecent()
        saveWatermarkAddressOnFinish()
        LogUtil.d(TAG, "maybeSaveOnExit saved headerText=$headerText initialHeaderText=$initialHeaderText")
    }

    // 根据当前tab刷新列表数据
    private fun refreshListForCurrentTab(disableAutoSelect: Boolean = false) {
        val data = when (currentTabIndex) {
            0 -> nearbyLocationList
            1 -> favoriteLocationList
            else -> recentLocationList
        }
        bindLocationList(data, disableAutoSelect)
    }

    // 将数据绑定到RecyclerView列表中
    private fun bindLocationList(list: List<LocationItem>, disableAutoSelect: Boolean = false) {
        locationAdapter.setList(list.toMutableList())
        locationAdapter.updateFavorites(favoriteLocationList)
        if (list.isNotEmpty() && !disableAutoSelect) {
            currentSelectedIndex = 0
            locationAdapter.setSelectedIndex(0)
        } else {
            currentSelectedIndex = -1
            locationAdapter.setSelectedIndex(-1)
        }
        LogUtil.d(
            TAG,
            "bindLocationList size=${list.size} currentTabIndex=$currentTabIndex disableAutoSelect=$disableAutoSelect"
        )
        updateEmptyState(list)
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
        } else {
            favoriteLocationList.add(item)
            saveFavoriteLocations()
            "已加入收藏".toast()
            LogUtil.d(TAG, "handleCollectClick add favorite item=$item")
        }
        if (currentTabIndex == 0) {
            locationAdapter.updateFavorites(favoriteLocationList)
        } else if (currentTabIndex == 1) {
            refreshListForCurrentTab()
        }
        updateCollectButtonState()
    }

    private fun updateCollectButtonState() {
        val headerText = binding.tvCurrentLocation.text.toString().trim()
        val isFavorite = headerText.isNotEmpty() && favoriteLocationList.any {
            it.title == headerText && it.subTitle.isNullOrEmpty()
        }
        val iconColor = if (isFavorite) {
            ContextCompat.getColor(this, R.color.color_288DFF)
        } else {
            ContextCompat.getColor(this, R.color.color_333333)
        }
        binding.ivCollectIcon.setColorFilter(iconColor)
        LogUtil.d(
            TAG,
            "updateCollectButtonState isFavorite=$isFavorite headerText=$headerText"
        )
    }

    private fun updateEmptyState(list: List<LocationItem>) {
        // 收藏 / 最近使用列表为空时显示空布局
        val isEmptyListTab = currentTabIndex == 1 || currentTabIndex == 2
        val showEmpty = isEmptyListTab && list.isEmpty()
        binding.rvAddress.visibility = if (showEmpty) View.GONE else View.VISIBLE
        binding.llEmpty.visibility = if (showEmpty) View.VISIBLE else View.GONE
        LogUtil.d(
            TAG,
            "updateEmptyState showEmpty=$showEmpty currentTabIndex=$currentTabIndex listSize=${list.size}"
        )
    }

    private fun toggleHeaderFavorite() {
        val headerText = binding.tvCurrentLocation.text.toString().trim()
        if (headerText.isEmpty()) {
            "暂无定位信息，无法收藏".toast()
            LogUtil.d(TAG, "toggleHeaderFavorite headerText empty")
            return
        }
        val index = favoriteLocationList.indexOfFirst {
            it.title == headerText && it.subTitle.isNullOrEmpty()
        }
        if (index >= 0) {
            favoriteLocationList.removeAt(index)
            saveFavoriteLocations()
            "已取消收藏当前定位".toast()
            LogUtil.d(TAG, "toggleHeaderFavorite remove header favorite headerText=$headerText index=$index")
        } else {
            val item = LocationItem(title = headerText, subTitle = "")
            favoriteLocationList.add(item)
            saveFavoriteLocations()
            "已收藏当前定位".toast()
            LogUtil.d(TAG, "toggleHeaderFavorite add header favorite item=$item")
        }
        locationAdapter.updateFavorites(favoriteLocationList)
        if (currentTabIndex == 1) {
            refreshListForCurrentTab()
        }
        updateCollectButtonState()
    }

    private fun playRefreshAnimationAndUpdateLocation() {
        try {
            val animator = ObjectAnimator.ofFloat(binding.ivRefu, "rotation", 0f, 720f)
            animator.duration = 600
            animator.start()
        } catch (e: Exception) {
            LogUtil.e(TAG, "playRefreshAnimationAndUpdateLocation animation exception=${e.message}")
        }

        if (PermissionUtils.isGrantedPermission(this,PermissionUtils.PermissionType.ACCESS_COARSE_LOCATION)) {
            LogUtil.d(TAG, "requestLocationPermission already granted")
            requestLocationOnce()
        }else{
            LogUtil.d(TAG, "requestLocationPermission launch")
            PermissionUtils.requestLocationPermission(this) { list, agree ->
                if (list.size >= 1 || agree) {
                    requestLocationOnce()
                }else{
                    "请先打开定位权限".toast()
                }
            }
        }
    }

    private fun requestLocationOnce() {
        LogUtil.d(TAG, "requestLocationOnce use AMap LocationHelper")
        // 使用高德 LocationHelper 主动请求单次定位（含地址与海拔）
        LocationHelper.getInstance(this).startSingleLocationInfo { info ->
            if (info == null) {
                LogUtil.d(TAG, "requestLocationOnce AMap location info null")
                return@startSingleLocationInfo
            }
            LogUtil.d(
                TAG,
                "requestLocationOnce AMap success lat=${info.latitude} lon=${info.longitude} altitude=${info.altitude}"
            )
            val addressText = LocationHelper.formatLocationAddress(info)
            LogUtil.d(
                TAG,
                "playRefreshAnimationAndUpdateLocation latestLocation=$info addressText=$addressText"
            )
            SpUtil.putObject(SpContent.LOCATION_ADDRESS,info)
            if (!addressText.isNullOrEmpty()) {
                binding.tvCurrentLocation.setText(addressText)
            }
            updateCollectButtonState()
        }
    }

    private fun enableCurrentLocationEdit() {
        try {
            binding.tvCurrentLocation.isFocusable = true
            binding.tvCurrentLocation.isFocusableInTouchMode = true
            binding.tvCurrentLocation.isCursorVisible = true
            binding.tvCurrentLocation.requestFocus()
            val imm =
                getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.showSoftInput(binding.tvCurrentLocation, InputMethodManager.SHOW_IMPLICIT)
            LogUtil.d(TAG, "enableCurrentLocationEdit success")
        } catch (e: Exception) {
            LogUtil.e(TAG, "enableCurrentLocationEdit exception=${e.message}")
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

    // 将当前选择的地址加入最近使用列表并持久化
    private fun addCurrentAddressToRecent() {
        val headerText = binding.tvCurrentLocation.text.toString().trim()
        if (headerText.isEmpty() || headerText == "暂无定位信息") {
            LogUtil.d(TAG, "addCurrentAddressToRecent ignore empty headerText")
            return
        }

        // 获取当前选中的 subTitle（如果有），以便保存完整数据
        val sourceList = when (currentTabIndex) {
            0 -> nearbyLocationList
            1 -> favoriteLocationList
            2 -> recentLocationList
            else -> nearbyLocationList
        }
        val selectedItem = if (currentSelectedIndex in sourceList.indices) {
            sourceList[currentSelectedIndex]
        } else {
            null
        }

        // 查找是否已存在相同标题的记录
        val existIndex = recentLocationList.indexOfFirst { it.title == headerText }
        if (existIndex >= 0) {
            recentLocationList.removeAt(existIndex)
        }

        // 构造新的最近使用项，保留原有的结构化信息
        val item = LocationItem(
            title = headerText,
            subTitle = selectedItem?.subTitle.orEmpty(),
            province = selectedItem?.province.orEmpty(),
            city = selectedItem?.city.orEmpty(),
            district = selectedItem?.district.orEmpty(),
            address = selectedItem?.address.orEmpty()
        )
        recentLocationList.add(0, item)

        // 限制最近使用列表长度，例如最多20条
        if (recentLocationList.size > 20) {
            recentLocationList.removeAt(recentLocationList.size - 1)
        }

        saveRecentLocations()
        LogUtil.d(TAG, "addCurrentAddressToRecent success headerText=$headerText subTitle=${item.subTitle} totalSize=${recentLocationList.size}")
    }

    // 保存最近使用地点列表到本地
    private fun saveRecentLocations() {
        try {
            val json = GsonTools.toJson(recentLocationList)
            MMKVUtils.put(KEY_RECENT_LOCATIONS, json)
            LogUtil.d(TAG, "saveRecentLocations json=$json")
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveRecentLocations exception=${e.message}")
            e.printStackTrace()
        }
    }

    // 从本地恢复最近使用地点列表
    private fun restoreRecentLocations() {
        val json = MMKVUtils.getString(KEY_RECENT_LOCATIONS)
        if (json.isNullOrBlank()) {
            LogUtil.d(TAG, "restoreRecentLocations empty")
            return
        }
        try {
            val arr = GsonTools.fromJson(json, Array<LocationItem>::class.java)
            if (arr != null) {
                recentLocationList.clear()
                recentLocationList.addAll(arr.toList())
                LogUtil.d(
                    TAG,
                    "restoreRecentLocations size=${recentLocationList.size} json=$json"
                )
                if (currentTabIndex == 2) {
                    refreshListForCurrentTab(disableAutoSelect = true)
                }
            } else {
                LogUtil.d(TAG, "restoreRecentLocations parse result null")
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "restoreRecentLocations exception=${e.message}")
            e.printStackTrace()
        }
    }

    // 完成选择时将当前选择的地址写入 LOCATION_ADDRESS，供水印模块读取
    private fun saveWatermarkAddressOnFinish() {
        try {
            val headerText = binding.tvCurrentLocation.text.toString().trim()
            val sourceList = when (currentTabIndex) {
                0 -> nearbyLocationList
                1 -> favoriteLocationList
                2 -> recentLocationList
                else -> nearbyLocationList
            }
            val selectedItem = if (currentSelectedIndex in sourceList.indices) {
                sourceList[currentSelectedIndex]
            } else {
                null
            }
            val title = if (headerText.isNotEmpty()) {
                headerText
            } else {
                selectedItem?.title?.trim().orEmpty()
            }
            if (title.isEmpty() || title == "暂无定位信息") {
                LogUtil.d(
                    TAG,
                    "saveWatermarkAddressOnFinish skip title=$title headerText=$headerText currentTabIndex=$currentTabIndex index=$currentSelectedIndex"
                )
                return
            }
            val baseInfo =
                SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
            val now = System.currentTimeMillis()
            val newInfo = if (baseInfo != null) {
                LocationHelper.LocationInfo(
                    latitude = baseInfo.latitude,
                    longitude = baseInfo.longitude,
                    country = baseInfo.country,
                    province = baseInfo.province,
                    city = null,
                    district = null,
                    street = null,
                    streetNumber = null,
                    address = title,
                    cityCode = baseInfo.cityCode,
                    adCode = baseInfo.adCode,
                    altitude = baseInfo.altitude,
                    accuracy = baseInfo.accuracy,
                    provider = "manual",
                    time = now
                )
            } else {
                // 允许无定位权限/无历史定位时，仍可保存手动地址供水印展示
                LocationHelper.LocationInfo(
                    latitude = 0.0,
                    longitude = 0.0,
                    country = null,
                    province = null,
                    city = null,
                    district = null,
                    street = null,
                    streetNumber = null,
                    address = title,
                    cityCode = null,
                    adCode = null,
                    altitude = 0.0,
                    accuracy = 0f,
                    provider = "manual",
                    time = now
                )
            }
            SpUtil.putObject(SpContent.LOCATION_ADDRESS, newInfo)
            LogUtil.d(
                TAG,
                "saveWatermarkAddressOnFinish save new LOCATION_ADDRESS title=$title subTitle=${selectedItem?.subTitle} baseInfoNull=${baseInfo == null} newInfo=$newInfo"
            )
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveWatermarkAddressOnFinish exception=${e.message}")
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
                    subTitle = sub,
                    province = poi.provinceName ?: "",
                    city = poi.cityName ?: "",
                    district = poi.adName ?: "",
                    address = sub
                )
            }.filter { it.title.isNotEmpty() || it.subTitle.isNotEmpty() }
            if (isSearchMode) {
                // 搜索模式：结果写入搜索列表 llrSearch
                searchLocationList.clear()
                searchLocationList.addAll(mappedList)
                searchAdapter.setList(searchLocationList.toMutableList())
                val showEmptySearch = searchLocationList.isEmpty()
                binding.rvSearch.visibility = if (showEmptySearch) View.GONE else View.VISIBLE
                binding.llEmptySearch.visibility =
                    if (showEmptySearch) View.VISIBLE else View.GONE
                LogUtil.d(
                    TAG,
                    "onPoiSearched searchMode size=${searchLocationList.size} mappedListSize=${mappedList.size}"
                )
            } else {
                // 非搜索模式：结果仍写入附近地址列表
                nearbyLocationList.clear()
                nearbyLocationList.addAll(mappedList)
                LogUtil.d(
                    TAG,
                    "onPoiSearched nearbyLocationList size=${nearbyLocationList.size} mappedListSize=${mappedList.size}"
                )
                if (currentTabIndex == 0) {
                    if (!hasInitializedNearby) {
                        // 首次进入附近地址时不默认选中，后续刷新保持原有行为
                        refreshListForCurrentTab(disableAutoSelect = true)
                        hasInitializedNearby = true
                        LogUtil.d(TAG, "onPoiSearched first nearby load without auto select")
                    } else {
                        refreshListForCurrentTab()
                    }
                }
            }
        } else {
            "POI搜索失败，错误码：$errorCode".toast()
        }
    }

    override fun onPoiItemSearched(p0: PoiItemV2?, p1: Int) {
        LogUtil.d(TAG, "onPoiItemSearched p0=$p0 code=$p1")
    }
}
