package com.hzyyg.syxjzddk.splash.location

import android.animation.ObjectAnimator
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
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
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.adapter.LocationAdapter
import com.hzyyg.syxjzddk.databinding.ActivityChooseLocationBinding
import com.hzyyg.syxjzddk.entry.LocationItem
import com.hzyyg.syxjzddk.pop.LoadingTipPopup
import com.hzyyg.syxjzddk.pop.WarmTipPopup
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.VipHelper
import com.lxj.xpopup.XPopup

class ChooseLocationActivity : BaseActivity<ActivityChooseLocationBinding>(),
    PoiSearchV2.OnPoiSearchListener {

    companion object {
        private const val TAG = "ChooseLocationActivity"
        private const val KEY_FAVORITE_LOCATIONS = "favorite_locations"
        private const val KEY_RECENT_LOCATIONS = "recent_locations"
        private const val KEY_LOCATION_PANEL_LOCKED = "location_panel_locked"
    }

    // 当前定位信息
    private val curLocation =
        SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)

    /**
     * 页面内使用的“工作定位信息”：支持刷新定位后先预览，点击【完成】或退出时选择【保存】才写入缓存。
     */
    private var workingLocationInfo: LocationHelper.LocationInfo? = curLocation

    private var refreshLocationLoadingPopup: LoadingTipPopup? = null
    private val refreshLoadingHandler = Handler(Looper.getMainLooper())
    private val refreshLoadingTimeoutRunnable = Runnable {
        if (isFinishing || isDestroyed) {
            return@Runnable
        }
        dismissRefreshLocationLoadingPopup()
        "刷新定位超时，请重试".toast()
        LogUtil.d(TAG, "refresh location loading timeout auto dismiss")
    }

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

    // 顶部地址是否处于编辑态
    private var isCurrentLocationEditing: Boolean = false

    // 编辑态下用于恢复背景
    private var currentLocationNormalBackground: android.graphics.drawable.Drawable? = null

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

    // Address prefix selected in SetAddressActivity (e.g. ??? / ???)
    private var currentAddressPrefix: String = ""

    // Current place name (POI title / manual input) without prefix
    private var currentAddressName: String = ""

    // Last selected location item (nearby/favorite/recent/search)
    private var currentSelectedLocationItem: LocationItem? = null

    private fun maybeJumpVipPage(trigger: String): Boolean {
        if (AdManager.isReviewMode()) {
            LogUtil.d(TAG, "maybeJumpVipPage skip because reviewMode=true trigger=$trigger")
            return false
        }
        val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
        LogUtil.d(TAG, "maybeJumpVipPage check trigger=$trigger isVip=$isVip")
        if (isVip) return false

        LogUtil.d(TAG, "maybeJumpVipPage launch VipShowActivity trigger=$trigger")
        startActivityExt<VipShowActivity> {
            putInt("vip_from", 0)
        }
        finish()
        return true
    }

    private val setAddressLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                LogUtil.d(
                    TAG,
                    "setAddressLauncher canceled or resultCode=${result.resultCode}"
                )
                return@registerForActivityResult
            }
            val prefixValue =
                result.data?.getStringExtra(SetAddressActivity.EXTRA_SELECTED_ADDRESS).orEmpty()
            LogUtil.d(TAG, "setAddressLauncher prefixValue=$prefixValue")
            if (prefixValue.isBlank()) {
                return@registerForActivityResult
            }

            val oldPrefix = currentAddressPrefix
            currentAddressPrefix = prefixValue.trim()
            updateCityHintText(currentAddressPrefix)

            // Apply prefix right before the address name
            val currentText = binding.tvCurrentLocation.text?.toString().orEmpty()
            val stripped = stripPrefix(stripPrefix(currentText, oldPrefix), currentAddressPrefix)
            val nameCandidate = if (currentAddressName.isNotBlank()) currentAddressName else stripped
            currentAddressName = normalizeAddressName(nameCandidate)
            if (currentAddressName.isNotBlank()) {
                val headerText = composeDisplayAddress(currentAddressPrefix, currentAddressName)
                binding.tvCurrentLocation.setText(headerText)
                LogUtil.d(TAG, "setAddressLauncher update header headerText=$headerText")
            }
            updateCollectButtonState()
        }

    private fun updateCityHintText(prefix: String) {
        val hint = "可设置省/市/区/镇"
        val prefixText = prefix.trim()
        if (prefixText.isEmpty()) {
            binding.tvCity.text = hint
            return
        }
        val text = "$prefixText > $hint"
        val spannable = SpannableString(text)
        val end = text.indexOf(">")
        if (end > 0) {
            val color = ContextCompat.getColor(this, R.color.color_FFC13B)
            spannable.setSpan(
                ForegroundColorSpan(color),
                0,
                end + 1,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        binding.tvCity.text = spannable
    }

    /**
     * 从地址文案中提取“市”级别文案，用于 tvCity 默认展示。
     * 兼容部分地址不含 city 字段的场景（例如手动保存的地址只存 address）。
     */
    private fun extractCityFromText(text: String): String {
        val t = text.trim()
        if (t.isEmpty() || t == "暂无定位信息") return ""

        val patterns = listOf(
            Regex("([\\u4e00-\\u9fa5]{2,12}市)"),
            Regex("([\\u4e00-\\u9fa5]{2,12}自治州)"),
            Regex("([\\u4e00-\\u9fa5]{2,12}地区)")
        )
        for (regex in patterns) {
            val match = regex.find(t) ?: continue
            val city = match.groupValues.getOrNull(1).orEmpty().trim()
            if (city.isNotEmpty()) return city
        }
        return ""
    }

    private fun resolveCityForTvCity(
        selectedItem: LocationItem?,
        locationInfo: LocationHelper.LocationInfo?,
        addressText: String
    ): String {
        val itemCity = selectedItem?.city?.trim().orEmpty()
        if (itemCity.isNotEmpty()) return itemCity

        val cityFromTitle = extractCityFromText(selectedItem?.title.orEmpty())
        if (cityFromTitle.isNotEmpty()) return cityFromTitle
        val cityFromSubTitle = extractCityFromText(selectedItem?.subTitle.orEmpty())
        if (cityFromSubTitle.isNotEmpty()) return cityFromSubTitle

        val infoCity = locationInfo?.city?.trim().orEmpty()
        if (infoCity.isNotEmpty()) return infoCity

        return extractCityFromText(addressText)
    }

    private fun normalizeAddressName(text: String): String {
        val t = text.trim()
        return if (t.isEmpty() || t == "暂无定位信息") "" else t
    }

    private fun extractAddressNameFromItem(item: LocationItem): String {
        val raw = normalizeAddressName(item.title.ifBlank { item.subTitle })
        if (raw.isBlank()) return ""

        val province = item.province.trim()
        val city = item.city.trim()
        val district = item.district.trim()

        val candidates = listOf(
            province + city + district,
            city + district,
            province + city,
            city,
            district,
            province
        ).filter { it.isNotBlank() }.distinct().sortedByDescending { it.length }

        for (prefix in candidates) {
            if (raw.startsWith(prefix)) {
                return normalizeAddressName(raw.removePrefix(prefix).trimStart())
            }
        }
        return raw
    }

    private fun stripPrefix(text: String, prefix: String): String {
        val t = text.trim()
        val p = prefix.trim()
        if (p.isNotEmpty() && t.startsWith(p)) {
            return t.removePrefix(p).trimStart()
        }
        return t
    }

    private fun composeDisplayAddress(prefix: String, name: String): String {
        val p = prefix.trim()
        val n = name.trim()
        if (p.isEmpty()) return n
        if (n.isEmpty()) return p
        return if (n.startsWith(p)) n else p + n
    }

    private fun buildLocationKey(item: LocationItem): String {
        return "${item.title.trim()}|${item.subTitle.trim()}"
    }

    private fun normalizeSavedItem(item: LocationItem): LocationItem {
        val province = item.province.trim()
        val city = item.city.trim().ifBlank { extractCityFromText(item.title) }
        val district = item.district.trim()
        val address = item.address.trim()

        val rawTitle = item.title.trim()
        val rawSubTitle = item.subTitle.trim()

        val titleCandidate = normalizeAddressName(rawTitle.ifBlank { rawSubTitle })
        val detailCandidate = normalizeAddressName(
            rawSubTitle.ifBlank { address.ifBlank { province + city + district } }
        )
        val titleName = if (titleCandidate.isNotBlank()) {
            extractAddressNameFromItem(
                LocationItem(
                    title = titleCandidate,
                    subTitle = detailCandidate,
                    province = province,
                    city = city,
                    district = district,
                    address = address
                )
            )
        } else {
            ""
        }
        val finalTitle = titleName.ifBlank { titleCandidate }
        val finalSubTitle = if (detailCandidate == finalTitle) {
            normalizeAddressName((province + city + district).ifBlank { "" })
        } else {
            detailCandidate
        }
        val normalized = LocationItem(
            title = finalTitle,
            subTitle = finalSubTitle,
            province = province,
            city = city,
            district = district,
            address = address.ifBlank { finalSubTitle }
        )
        if (normalized != item) {
            LogUtil.d(TAG, "normalizeSavedItem before=$item after=$normalized")
        }
        return normalized
    }

    private fun normalizeSavedItemList(list: MutableList<LocationItem>, listName: String): Boolean {
        if (list.isEmpty()) return false
        val before = list.toList()
        val after = before.map { normalizeSavedItem(it) }
        val changed = before != after
        if (changed) {
            list.clear()
            list.addAll(after)
            LogUtil.d(TAG, "normalizeSavedItemList name=$listName size=${list.size}")
        }
        return changed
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
        restoreLockState()
        initCurrentLocationEditUi()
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
            // 收藏不等于选中：点击收藏图标不改变列表选中态
            handleCollectClick(item)
        }
        binding.rvAddress.layoutManager = LinearLayoutManager(this)
        binding.rvAddress.adapter = locationAdapter
        locationAdapter.setOnItemClickListener { _, _, position ->
            LogUtil.d(
                TAG,
                "onItemClick position=$position currentTabIndex=$currentTabIndex"
            )
            currentSelectedIndex = position
            val item = locationAdapter.data.getOrNull(position)
            if (item != null) {
                // 列表点击后同步地址到顶部当前定位文案
                currentSelectedLocationItem = item
                locationAdapter.setSelectedLocation(item)
                val cityDisplay = resolveCityForTvCity(item, workingLocationInfo, item.title)
                currentAddressPrefix = cityDisplay
                updateCityHintText(currentAddressPrefix)
                currentAddressName = extractAddressNameFromItem(item)
                val headerText = composeDisplayAddress(currentAddressPrefix, currentAddressName)
                binding.tvCurrentLocation.setText(headerText)
                
                LogUtil.d(
                    TAG,
                    "onItemClick sync header title=${item.title} subTitle=${item.subTitle} cityDisplay=$cityDisplay prefix=$currentAddressPrefix name=$currentAddressName"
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
                currentSelectedLocationItem = item
                currentSelectedIndex = -1
                searchAdapter.setSelectedLocation(item)
                locationAdapter.setSelectedLocation(item)
                val cityDisplay = resolveCityForTvCity(item, workingLocationInfo, item.title)
                currentAddressPrefix = cityDisplay
                updateCityHintText(currentAddressPrefix)
                currentAddressName = extractAddressNameFromItem(item)
                val headerText = composeDisplayAddress(currentAddressPrefix, currentAddressName)
                binding.tvCurrentLocation.setText(headerText)
                LogUtil.d(
                    TAG,
                    "onSearchItemClick sync header title=${item.title} subTitle=${item.subTitle} cityDisplay=$cityDisplay prefix=$currentAddressPrefix name=$currentAddressName"
                )
            }
            updateCollectButtonState()
        }
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
        workingLocationInfo = curLocation
        val addressText = LocationHelper.formatLocationAddress(workingLocationInfo)
        val headerText = if (addressText.isNotEmpty()) addressText else "暂无定位信息"
        binding.tvCurrentLocation.setText(headerText)
        initialHeaderText = headerText.trim()

        val cityDisplay = resolveCityForTvCity(null, workingLocationInfo, initialHeaderText)
        currentAddressPrefix = cityDisplay
        updateCityHintText(currentAddressPrefix)
        currentAddressName = normalizeAddressName(stripPrefix(initialHeaderText, currentAddressPrefix))

        LogUtil.d(
            TAG,
            "initData curLocation=$curLocation addressText=$addressText cityDisplay=$cityDisplay initialHeaderText=$initialHeaderText"
        )

        // 恢复收藏地址列表
        restoreFavoriteLocations()
        // 恢复最近使用地址列表
        restoreRecentLocations()
        updateCollectButtonState()

        if (workingLocationInfo != null) {
            val centerLatLng = LatLng(workingLocationInfo!!.latitude, workingLocationInfo!!.longitude)

            LogUtil.e("中心坐标    $centerLatLng ")
            val query = PoiSearchV2.Query("", "", workingLocationInfo!!.cityCode)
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
                }
            }
        )

        binding.ivBack.setDebounceClickListener {
            LogUtil.d(TAG, "click ivBack finish ChooseLocationActivity")
            maybeSaveOnExit()
        }

        binding.tvSearch.setDebounceClickListener {
            // 根据关键词在当前城市搜索 POI
            val keyword = binding.etSearch.text.toString().trim()
            if (keyword.isEmpty()) {
                "请输入搜索关键词".toast()
                LogUtil.d(TAG, "click tvSearch but keyword empty")
                return@setDebounceClickListener
            }
            val cityCode = workingLocationInfo?.cityCode.orEmpty()
            if (cityCode.isEmpty()) {
                "当前城市信息缺失，无法搜索".toast()
                LogUtil.d(TAG, "click tvSearch but cityCode empty workingLocationInfo=$workingLocationInfo curLocation=$curLocation")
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
            if (!isCurrentLocationEditing) {
                LogUtil.d(TAG, "click tvEditLocation enter edit mode")
                enterCurrentLocationEdit()
            } else {
                LogUtil.d(TAG, "click tvEditLocation commit edit")
                commitCurrentLocationEdit()
            }
        }

        binding.llLock.setDebounceClickListener {
            LogUtil.d(TAG, "click llLock")
            toggleLockState()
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
            if (maybeJumpVipPage("tvFinish")) {
                return@setDebounceClickListener
            }
            addCurrentAddressToRecent()
            saveWatermarkAddressOnFinish()
            finish()
        }
        binding.tvCity.setDebounceClickListener {
            val currentPrefix = currentAddressPrefix.trim()
            val selectedItem = currentSelectedLocationItem

            val province = selectedItem?.province?.trim().takeIf { !it.isNullOrEmpty() }
                ?: workingLocationInfo?.province?.trim().takeIf { !it.isNullOrEmpty() }
                ?: ""
            val city = selectedItem?.city?.trim().takeIf { !it.isNullOrEmpty() }
                ?: workingLocationInfo?.city?.trim().takeIf { !it.isNullOrEmpty() }
                ?: currentPrefix
            val district = selectedItem?.district?.trim().takeIf { !it.isNullOrEmpty() }
                ?: workingLocationInfo?.district?.trim().takeIf { !it.isNullOrEmpty() }
                ?: ""

            val detailAddress =
                selectedItem?.address?.trim().takeIf { !it.isNullOrEmpty() }
                    ?: LocationHelper.formatLocationAddress(workingLocationInfo)

            val intent = Intent(this, SetAddressActivity::class.java).apply {
                putExtra(SetAddressActivity.EXTRA_PROVINCE, province)
                putExtra(SetAddressActivity.EXTRA_CITY, city)
                putExtra(SetAddressActivity.EXTRA_DISTRICT, district)
                putExtra(SetAddressActivity.EXTRA_DETAIL_ADDRESS, detailAddress)
                putExtra(SetAddressActivity.EXTRA_CURRENT_ADDRESS, currentPrefix)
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
        val selectedColor = ContextCompat.getColor(this, R.color.color_333333)
        val normalColor = ContextCompat.getColor(this, R.color.color_999999)
        binding.tvTabNearby.setTextColor(if (index == 0) selectedColor else normalColor)
        binding.tvTabFavorite.setTextColor(if (index == 1) selectedColor else normalColor)
        binding.tvTabRecent.setTextColor(if (index == 2) selectedColor else normalColor)
        LogUtil.d(TAG, "updateTabSelection index=$index currentTabIndex=$currentTabIndex")
        refreshListForCurrentTab()
    }

    private fun maybeSaveOnExit() {
        val headerText = binding.tvCurrentLocation.text?.toString()?.trim().orEmpty()
        val changed = headerText != initialHeaderText
        if (!changed) {
            LogUtil.d(TAG, "maybeSaveOnExit skip, header not changed headerText=$headerText")
            if (maybeJumpVipPage("exit_no_change")) {
                return
            }
            finish()
            return
        }
        LogUtil.d(TAG, "maybeSaveOnExit header changed, show save confirm headerText=$headerText initialHeaderText=$initialHeaderText")

        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "是否保存当前地址修改？",
                    cancelText = "不保存",
                    confirmText = "保存",
                    cancelTextColor = ContextCompat.getColor(this, R.color.color_333333),
                    confirmTextColor = ContextCompat.getColor(this, R.color.color_FFC13B),
                    onCancel = onCancel@{
                        LogUtil.d(TAG, "maybeSaveOnExit click cancel, exit without saving")
                        if (maybeJumpVipPage("exit_popup_cancel")) {
                            return@onCancel
                        }
                        finish()
                    },
                    onConfirm = onConfirm@{
                        LogUtil.d(TAG, "maybeSaveOnExit click confirm, save and exit")
                        if (maybeJumpVipPage("exit_popup_confirm")) {
                            return@onConfirm
                        }
                        addCurrentAddressToRecent()
                        saveWatermarkAddressOnFinish()
                        finish()
                    }
                )
            )
            .show()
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
        val selected = currentSelectedLocationItem
        val selectedIndex = if (selected != null) {
            val key = buildLocationKey(selected)
            list.indexOfFirst { buildLocationKey(it) == key }
        } else {
            -1
        }
        val shouldKeepSelection = selectedIndex >= 0
        if (disableAutoSelect && selected == null) {
            currentSelectedIndex = -1
            locationAdapter.setSelectedLocation(null)
        } else {
            currentSelectedIndex = selectedIndex
            locationAdapter.setSelectedLocation(selected?.takeIf { shouldKeepSelection })
        }
        LogUtil.d(
            TAG,
            "bindLocationList size=${list.size} currentTabIndex=$currentTabIndex disableAutoSelect=$disableAutoSelect selectedIndex=$selectedIndex selected=$selected"
        )
        updateEmptyState(list)
    }

    // 收藏按钮点击逻辑：再次点击可取消收藏，并同步本地存储
    private fun handleCollectClick(item: LocationItem) {
        if (currentTabIndex != 0 && currentTabIndex != 1) {
            "仅支持在附近地址或收藏地址列表中操作收藏".toast()
            LogUtil.d(TAG, "handleCollectClick unsupported tab currentTabIndex=$currentTabIndex")
            return
        }
        val canonicalItem = normalizeSavedItem(item)
        val favoriteIndex = favoriteLocationList.indexOfFirst {
            it.title == canonicalItem.title && it.subTitle == canonicalItem.subTitle
        }
        if (favoriteIndex >= 0) {
            favoriteLocationList.removeAt(favoriteIndex)
            saveFavoriteLocations()
            "已取消收藏".toast()
            LogUtil.d(
                TAG,
                "handleCollectClick remove favorite item=$canonicalItem favoriteIndex=$favoriteIndex"
            )
        } else {
            favoriteLocationList.add(canonicalItem)
            saveFavoriteLocations()
            "已加入收藏".toast()
            LogUtil.d(TAG, "handleCollectClick add favorite item=$canonicalItem")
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
        val raw = currentSelectedLocationItem ?: LocationItem(
            title = headerText,
            subTitle = "",
            province = workingLocationInfo?.province.orEmpty(),
            city = currentAddressPrefix.trim(),
            district = workingLocationInfo?.district.orEmpty(),
            address = workingLocationInfo?.address.orEmpty()
        )
        val canonical = normalizeSavedItem(raw)
        val isFavorite = canonical.title.isNotEmpty() && favoriteLocationList.any {
            it.title == canonical.title && it.subTitle == canonical.subTitle
        }
        val iconColor = if (isFavorite) {
            ContextCompat.getColor(this, R.color.color_FFC13B)
        } else {
            ContextCompat.getColor(this, R.color.color_BFBFBF)
        }
        binding.ivCollectIcon.setColorFilter(iconColor)
        // 按设计稿：收藏态仅高亮星标，文案始终保持深色
        binding.tvCollect.setTextColor(ContextCompat.getColor(this, R.color.color_333333))
        LogUtil.d(
            TAG,
            "updateCollectButtonState isFavorite=$isFavorite headerText=$headerText canonical=$canonical"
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
        val raw = currentSelectedLocationItem ?: LocationItem(
            title = headerText,
            subTitle = "",
            province = workingLocationInfo?.province.orEmpty(),
            city = currentAddressPrefix.trim(),
            district = workingLocationInfo?.district.orEmpty(),
            address = workingLocationInfo?.address.orEmpty()
        )
        val canonical = normalizeSavedItem(raw)
        val index = favoriteLocationList.indexOfFirst {
            it.title == canonical.title && it.subTitle == canonical.subTitle
        }
        if (index >= 0) {
            favoriteLocationList.removeAt(index)
            saveFavoriteLocations()
            "已取消收藏当前定位".toast()
            LogUtil.d(TAG, "toggleHeaderFavorite remove header favorite canonical=$canonical index=$index")
        } else {
            favoriteLocationList.add(canonical)
            saveFavoriteLocations()
            "已收藏当前定位".toast()
            LogUtil.d(TAG, "toggleHeaderFavorite add header favorite canonical=$canonical")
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
            showRefreshLocationLoadingPopup()
            requestLocationOnce()
        }else{
            LogUtil.d(TAG, "requestLocationPermission launch")
            PermissionUtils.requestLocationPermission(this) { list, agree ->
                if (list.size >= 1 || agree) {
                    showRefreshLocationLoadingPopup()
                    requestLocationOnce()
                }else{
                    dismissRefreshLocationLoadingPopup()
                    "请先打开定位权限".toast()
                }
            }
        }
    }

    private fun showRefreshLocationLoadingPopup() {
        runOnUiThread {
            refreshLoadingHandler.removeCallbacks(refreshLoadingTimeoutRunnable)
            try {
                refreshLocationLoadingPopup?.dismiss()
            } catch (_: Exception) {
            }
            val popup = LoadingTipPopup(this, "刷新定位中...")
            refreshLocationLoadingPopup = popup
            XPopup.Builder(this)
                .dismissOnTouchOutside(false)
                .dismissOnBackPressed(false)
                .isDestroyOnDismiss(true)
                .asCustom(popup)
                .show()
            // 兜底：定位回调异常时，15s 后自动关闭，避免弹窗常驻
            refreshLoadingHandler.postDelayed(refreshLoadingTimeoutRunnable, 15_000L)
        }
    }

    private fun dismissRefreshLocationLoadingPopup() {
        runOnUiThread {
            refreshLoadingHandler.removeCallbacks(refreshLoadingTimeoutRunnable)
            try {
                refreshLocationLoadingPopup?.dismiss()
            } catch (_: Exception) {
            }
            refreshLocationLoadingPopup = null
        }
    }

    private fun requestLocationOnce() {
        LogUtil.d(TAG, "requestLocationOnce use AMap LocationHelper")
        // 使用高德 LocationHelper 主动请求单次定位（含地址与海拔）
        LocationHelper.getInstance(this).startSingleLocationInfo { info ->
            dismissRefreshLocationLoadingPopup()
            if (info == null) {
                val err = LocationHelper.getLastErrorMessage()
                LogUtil.d(TAG, "requestLocationOnce AMap location info null err=$err")
                if (err.isNotBlank()) {
                    "刷新定位失败：$err".toast()
                } else {
                    "刷新定位失败，请稍后重试".toast()
                }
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
            // 刷新位置仅更新本页预览，避免用户未点击【完成】就退出时直接污染 LOCATION_ADDRESS 缓存
            workingLocationInfo = info
            if (!addressText.isNullOrEmpty()) {
                val cityDisplay = resolveCityForTvCity(null, info, addressText)
                currentAddressPrefix = cityDisplay
                updateCityHintText(currentAddressPrefix)
                LogUtil.d(TAG, "requestLocationOnce sync tvCity cityDisplay=$cityDisplay")
                binding.tvCurrentLocation.setText(addressText)
                currentSelectedLocationItem = null
                currentAddressName = normalizeAddressName(stripPrefix(addressText, currentAddressPrefix))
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

    private fun disableCurrentLocationEdit() {
        try {
            binding.tvCurrentLocation.isCursorVisible = false
            binding.tvCurrentLocation.isFocusable = false
            binding.tvCurrentLocation.isFocusableInTouchMode = false
            binding.tvCurrentLocation.clearFocus()
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
            imm?.hideSoftInputFromWindow(binding.tvCurrentLocation.windowToken, 0)
            LogUtil.d(TAG, "disableCurrentLocationEdit success")
        } catch (e: Exception) {
            LogUtil.e(TAG, "disableCurrentLocationEdit exception=${e.message}")
        }
    }

    private fun initCurrentLocationEditUi() {
        if (currentLocationNormalBackground == null) {
            currentLocationNormalBackground = binding.tvCurrentLocation.background
        }
        // 默认非编辑态
        binding.tvEditLocation.text = "编辑"
        binding.tvCurrentLocation.background = currentLocationNormalBackground
        disableCurrentLocationEdit()
        isCurrentLocationEditing = false
    }

    private fun enterCurrentLocationEdit() {
        isCurrentLocationEditing = true
        binding.tvEditLocation.text = "完成"
        // 进入编辑态时，输入框使用更明显的描边背景
        binding.tvCurrentLocation.setBackgroundResource(R.drawable.shape_black_line_4)
        LogUtil.d(TAG, "enterCurrentLocationEdit set background=shape_black_line_4")
        enableCurrentLocationEdit()
    }

    private fun commitCurrentLocationEdit() {
        val headerText = binding.tvCurrentLocation.text.toString().trim()
        if (headerText.isEmpty()) {
            "请输入地点".toast()
            LogUtil.d(TAG, "commitCurrentLocationEdit skip, headerText empty")
            return
        }
        val cityFromHeader = extractCityFromText(headerText)
        if (cityFromHeader.isNotEmpty() && cityFromHeader != currentAddressPrefix) {
            currentAddressPrefix = cityFromHeader
            updateCityHintText(currentAddressPrefix)
            LogUtil.d(TAG, "commitCurrentLocationEdit sync tvCity cityFromHeader=$cityFromHeader")
        }
        // 保存并同步到水印可读取的数据源
        currentAddressName = normalizeAddressName(stripPrefix(headerText, currentAddressPrefix))
        currentSelectedLocationItem = null
        addCurrentAddressToRecent()
        saveWatermarkAddressOnFinish()
        initialHeaderText = headerText
        updateCollectButtonState()

        // 退出编辑态
        isCurrentLocationEditing = false
        binding.tvEditLocation.text = "编辑"
        binding.tvCurrentLocation.background = currentLocationNormalBackground
        disableCurrentLocationEdit()
    }

    private fun restoreLockState() {
        val locked = MMKVUtils.getBoolean(KEY_LOCATION_PANEL_LOCKED, false)
        applyLockState(locked, save = false)
    }

    private fun toggleLockState() {
        val locked = MMKVUtils.getBoolean(KEY_LOCATION_PANEL_LOCKED, false)
        applyLockState(!locked, save = true)
    }

    private fun applyLockState(locked: Boolean, save: Boolean) {
        binding.tvLock.text = if (locked) "解锁" else "锁定"
        binding.llEdit.visibility = if (locked) View.GONE else View.VISIBLE
        // 按设计稿：锁定态隐藏“刷新位置”，解锁后恢复显示
        binding.llRefuse.visibility = if (locked) View.GONE else View.VISIBLE
        binding.llRefuse.isEnabled = !locked
        binding.llRefuse.isClickable = !locked
        binding.llRefuse.alpha = if (locked) 0.4f else 1f
        binding.tvRefresh.setTextColor(
            ContextCompat.getColor(
                this,
                if (locked) R.color.color_999999 else R.color.color_FFC13B
            )
        )
        if (save) {
            MMKVUtils.put(KEY_LOCATION_PANEL_LOCKED, locked)
        }
        LogUtil.d(TAG, "applyLockState locked=$locked save=$save")
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    override fun onDestroy() {
        dismissRefreshLocationLoadingPopup()
        super.onDestroy()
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
                val normalized = normalizeSavedItemList(favoriteLocationList, "favorite")
                if (normalized) {
                    saveFavoriteLocations()
                }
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
        val fieldItem = currentSelectedLocationItem ?: selectedItem
        val itemTitle = fieldItem?.title?.trim().orEmpty()
        val itemSubTitle = fieldItem?.subTitle?.trim().orEmpty()

        val title = when {
            headerText.isNotEmpty() && headerText != "暂无定位信息" -> headerText
            itemTitle.isNotEmpty() -> itemTitle
            itemSubTitle.isNotEmpty() -> itemSubTitle
            else -> ""
        }.trim()
        if (title.isEmpty() || title == "暂无定位信息") {
            LogUtil.d(TAG, "addCurrentAddressToRecent ignore empty title headerText=$headerText itemTitle=$itemTitle")
            return
        }

        val raw = if (fieldItem != null) {
            LocationItem(
                title = title,
                subTitle = fieldItem.subTitle,
                province = fieldItem.province,
                city = fieldItem.city,
                district = fieldItem.district,
                address = fieldItem.address
            )
        } else {
            LocationItem(
                title = title,
                subTitle = "",
                province = workingLocationInfo?.province.orEmpty(),
                city = currentAddressPrefix.trim(),
                district = workingLocationInfo?.district.orEmpty(),
                address = workingLocationInfo?.address.orEmpty()
            )
        }
        val canonical = normalizeSavedItem(raw)

        val existIndex = recentLocationList.indexOfFirst {
            it.title == canonical.title && it.subTitle == canonical.subTitle
        }
        if (existIndex >= 0) {
            recentLocationList.removeAt(existIndex)
        }
        recentLocationList.add(0, canonical)

        // 限制最近使用列表长度，例如最多20条
        if (recentLocationList.size > 20) {
            recentLocationList.removeAt(recentLocationList.size - 1)
        }

        saveRecentLocations()
        LogUtil.d(TAG, "addCurrentAddressToRecent success headerText=$headerText canonical=$canonical totalSize=${recentLocationList.size}")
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
                val normalized = normalizeSavedItemList(recentLocationList, "recent")
                if (normalized) {
                    saveRecentLocations()
                }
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
            // Prefer the last user-selected item (nearby/favorite/recent/search) to keep province/city/district.
            val fieldItem = currentSelectedLocationItem ?: selectedItem
            val itemTitle = fieldItem?.title?.trim().orEmpty()
            val itemSubTitle = fieldItem?.subTitle?.trim().orEmpty()

            val title = when {
                headerText.isNotEmpty() && headerText != "暂无定位信息" -> headerText
                itemTitle.isNotEmpty() -> itemTitle
                itemSubTitle.isNotEmpty() -> itemSubTitle
                else -> ""
            }.trim()

            if (title.isEmpty() || title == "暂无定位信息") {
                LogUtil.d(
                    TAG,
                    "saveWatermarkAddressOnFinish skip title=$title headerText=$headerText itemTitle=$itemTitle currentTabIndex=$currentTabIndex index=$currentSelectedIndex"
                )
                return
            }
            val baseInfo = workingLocationInfo
                ?: SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
                ?: curLocation

            val itemProvince = fieldItem?.province?.trim().orEmpty()
            val itemCity = fieldItem?.city?.trim().orEmpty()
            val itemDistrict = fieldItem?.district?.trim().orEmpty()

            val provinceForSave = itemProvince.ifBlank { baseInfo?.province?.trim().orEmpty() }
                .trim()
                .takeIf { it.isNotEmpty() }
            val cityForSave = itemCity.ifBlank { baseInfo?.city?.trim().orEmpty() }
                .ifBlank { currentAddressPrefix.trim() }
                .trim()
                .takeIf { it.isNotEmpty() }
            val districtForSave = itemDistrict.ifBlank { baseInfo?.district?.trim().orEmpty() }
                .trim()
                .takeIf { it.isNotEmpty() }

            val now = System.currentTimeMillis()
            val newInfo = if (baseInfo != null) {
                LocationHelper.LocationInfo(
                    latitude = baseInfo.latitude,
                    longitude = baseInfo.longitude,
                    country = baseInfo.country,
                    province = provinceForSave,
                    city = cityForSave,
                    district = districtForSave,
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
                // Allow saving manual address even without location permission/history.
                LocationHelper.LocationInfo(
                    latitude = 0.0,
                    longitude = 0.0,
                    country = null,
                    province = provinceForSave,
                    city = cityForSave,
                    district = districtForSave,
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
            workingLocationInfo = newInfo
            setResult(Activity.RESULT_OK)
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
            val sortedPoiItems = sortPoisByDistanceIfPossible(poiItems)
            val mappedList = sortedPoiItems.map { poi ->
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

    private data class PoiDistanceHolder(
        val originalIndex: Int,
        val distanceMeters: Float?,
        val poi: PoiItemV2
    )

    private fun sortPoisByDistanceIfPossible(pois: List<PoiItemV2>): List<PoiItemV2> {
        if (pois.isEmpty()) return pois
        val baseInfo = workingLocationInfo ?: curLocation
        val baseLat = baseInfo?.latitude
        val baseLon = baseInfo?.longitude
        if (baseLat == null || baseLon == null) {
            LogUtil.d(TAG, "sortPoisByDistanceIfPossible skip, baseInfo is null")
            return pois
        }
        // 避免手动地址（经纬度=0）导致距离计算无意义
        if (baseLat == 0.0 && baseLon == 0.0) {
            LogUtil.d(TAG, "sortPoisByDistanceIfPossible skip, base lat/lon are 0")
            return pois
        }

        return pois.mapIndexed { index, poi ->
            val distance = calculateDistanceMeters(
                baseLat = baseLat,
                baseLon = baseLon,
                target = poi.latLonPoint
            )
            PoiDistanceHolder(index, distance, poi)
        }.sortedWith(
            compareBy<PoiDistanceHolder> { it.distanceMeters ?: Float.MAX_VALUE }.thenBy { it.originalIndex }
        ).map { it.poi }
    }

    private fun calculateDistanceMeters(baseLat: Double, baseLon: Double, target: LatLonPoint?): Float? {
        if (target == null) return null
        return try {
            val results = FloatArray(1)
            android.location.Location.distanceBetween(
                baseLat,
                baseLon,
                target.latitude,
                target.longitude,
                results
            )
            results[0]
        } catch (e: Exception) {
            LogUtil.e(TAG, "calculateDistanceMeters exception=${e.message}")
            null
        }
    }
}
