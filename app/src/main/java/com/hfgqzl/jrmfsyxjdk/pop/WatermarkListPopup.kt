package com.hfgqzl.jrmfsyxjdk.pop

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.MMKVUtils
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.adapter.WatermarkListAdapter
import com.hfgqzl.jrmfsyxjdk.entry.StatusItem
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.GCMarkEntry
import com.hfgqzl.jrmfsyxjdk.utils.DataUtils
import com.hfgqzl.jrmfsyxjdk.utils.SpContent
import com.hfgqzl.jrmfsyxjdk.utils.GridSpacingItemDecoration
import com.hfgqzl.jrmfsyxjdk.splash.watermark.UpdateWatermarkActivity
import com.hfgqzl.jrmfsyxjdk.splash.watermark.UpdateWatermark1Activity
import com.hfgqzl.jrmfsyxjdk.splash.watermark.UpdateWatermark2Activity
import com.hfgqzl.jrmfsyxjdk.splash.watermark.UpdateWatermark3Activity
import com.hfgqzl.jrmfsyxjdk.splash.watermark.UpdateWatermark4Activity
import com.hfgqzl.jrmfsyxjdk.splash.watermark.UpdateWatermark5Activity
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.SimpleMarkRntry
import com.hfgqzl.jrmfsyxjdk.utils.ToolUtils
import com.lxj.xpopup.core.BottomPopupView
import com.lxj.xpopup.util.XPopupUtils


class WatermarkListPopup(
    context: Context,
    curMarkMode: Int,
    isShowWaterMark: Boolean,
    private val previewTime: String,
    private val previewDate: String,
    private val previewLocation: String,
    private val previewExtra: String,
    private val useBenchmark: Boolean = false
) : BottomPopupView(context) {

    companion object {
        private const val TAG = "WatermarkListPopup"
        private const val CATEGORY_COMMON = 0
        private const val CATEGORY_CHECKIN = 1
        private const val CATEGORY_PROJECT = 2
        private const val CATEGORY_PROPERTY = 3
    }

    private var mCurMarkMode = curMarkMode

    private var mIsShowWatermark = isShowWaterMark
    private var mOnItemClickListener: ((mode: Int) -> Unit)? = null
    private var mOnEditClickListener: (() -> Unit)? = null
    private var mOnWatermarkStatusChangeListener: ((isShow: Boolean) -> Unit)? = null

    private lateinit var tvTabAll: TextView
    private lateinit var tvTabRecent: TextView
    private lateinit var tvCategoryCommon: TextView
    private lateinit var tvCategoryCheckin: TextView
    private lateinit var tvCategoryProject: TextView
    private lateinit var tvCategoryProperty: TextView
    private lateinit var recyclerView: RecyclerView
    private lateinit var flPreviewWatermark: FrameLayout
    private var llPreviewWatermark: LinearLayout? = null
    private var tvPreviewTime: TextView? = null
    private var tvPreviewDate: TextView? = null
    private var tvPreviewLocation: TextView? = null
    private var tvPreviewExtra: TextView? = null
    private val watermarkAdapter = WatermarkListAdapter()
    private var currentCategory: Int = -1
    private var selectedItemId: Int = -1
    private var isRecentMode: Boolean = false

    override fun getImplLayoutId(): Int {
        return R.layout.popup_watermark_list
    }

    override fun onCreate() {
        super.onCreate()
        findViewById<ImageView>(R.id.iv_close).setOnClickListener {
            mIsShowWatermark = !mIsShowWatermark
            LogUtil.d(TAG, "click iv_close isShow=$mIsShowWatermark")
            mOnWatermarkStatusChangeListener?.invoke(mIsShowWatermark)
            dismiss()
        }
        findViewById<ImageView>(R.id.iv_down_arrow).setOnClickListener {
            LogUtil.d(TAG, "click iv_down_arrow dismiss popup")
            dismiss()
        }

        tvTabAll = findViewById(R.id.tvTabAll)
        tvTabRecent = findViewById(R.id.tvTabRecent)
        tvCategoryCommon = findViewById(R.id.tvCategoryCommon)
        tvCategoryCheckin = findViewById(R.id.tvCategoryCheckin)
        tvCategoryProject = findViewById(R.id.tvCategoryProject)
        tvCategoryProperty = findViewById(R.id.tvCategoryProperty)
        recyclerView = findViewById(R.id.recycler_view)
        flPreviewWatermark = findViewById(R.id.flPreviewWatermark)

        LogUtil.d(
            TAG,
            "onCreate preview data time=$previewTime date=$previewDate location=$previewLocation extra=$previewExtra"
        )

        recyclerView.layoutManager = GridLayoutManager(context, 2)
        recyclerView.addItemDecoration(GridSpacingItemDecoration(10))
        recyclerView.adapter = watermarkAdapter

        watermarkAdapter.setOnItemClickListener { _, _, position ->
            val item = watermarkAdapter.getItemOrNull(position)
            if (item != null) {
                selectedItemId = item.id
                mCurMarkMode = item.id
                LogUtil.d(
                    TAG,
                    "click watermark item id=${item.id} category=$currentCategory mode=$mCurMarkMode"
                )
                watermarkAdapter.setSelectedId(selectedItemId)
                applyPreviewStyleForItem(item)
                mOnItemClickListener?.invoke(mCurMarkMode)
                if (!mIsShowWatermark) {
                    mIsShowWatermark = true
                    LogUtil.d(
                        TAG,
                        "click watermark item force enable watermark mIsShowWatermark=$mIsShowWatermark"
                    )
                    mOnWatermarkStatusChangeListener?.invoke(true)
                }
            }
        }

        watermarkAdapter.setOnItemChildClickListener { _, view, position ->
            val item = watermarkAdapter.getItemOrNull(position)
            if (view.id == R.id.iv_edit && item != null) {
                LogUtil.d(
                    TAG,
                    "click edit item id=${item.id} category=$currentCategory isRecent=$isRecentMode position=$position"
                )
                val category = if (isRecentMode) getCategoryForItem(item.id) else currentCategory
                // 根据分类和条目序号，跳转到不同的编辑页面
                val intent = when (category) {
                    // 通用&考勤打卡：统一使用通用编辑页
                    CATEGORY_COMMON, CATEGORY_CHECKIN -> {
                        Intent(context, UpdateWatermarkActivity::class.java).apply {
                            putExtra(UpdateWatermarkActivity.EXTRA_WATERMARK_MODE, item.id)
                        }
                    }
                    // 工程记录：使用工程记录编辑页
                    CATEGORY_PROJECT -> {
                        Intent(context, UpdateWatermark1Activity::class.java).apply {
                            putExtra(UpdateWatermark1Activity.EXTRA_WATERMARK_MODE, item.id)
                        }
                    }
                    // 物业管理：根据条目序号分别跳转不同编辑页
                    CATEGORY_PROPERTY -> {
                        val templateIndex = getTemplateIndexForItem(item.id) ?: (position + 1)
                        LogUtil.d(
                            TAG,
                            "property edit templateIndex=$templateIndex itemId=${item.id}"
                        )
                        when (templateIndex) {
                            // 第一个、第二个：UpdateWatermark2Activity
                            1, 2 -> {
                                Intent(context, UpdateWatermark2Activity::class.java).apply {
                                    putExtra(
                                        UpdateWatermark2Activity.EXTRA_WATERMARK_MODE,
                                        item.id
                                    )
                                }
                            }
                            // 第三个：UpdateWatermark3Activity
                            3 -> {
                                Intent(context, UpdateWatermark3Activity::class.java).apply {
                                    putExtra(
                                        UpdateWatermark3Activity.EXTRA_WATERMARK_MODE,
                                        item.id
                                    )
                                }
                            }
                            // 第四个、第五个：UpdateWatermark4Activity
                            4, 5 -> {
                                Intent(context, UpdateWatermark4Activity::class.java).apply {
                                    putExtra(
                                        UpdateWatermark4Activity.EXTRA_WATERMARK_MODE,
                                        item.id
                                    )
                                }
                            }
                            // 第六个：UpdateWatermark5Activity
                            6 -> {
                                Intent(context, UpdateWatermark5Activity::class.java).apply {
                                    putExtra(
                                        UpdateWatermark5Activity.EXTRA_WATERMARK_MODE,
                                        item.id
                                    )
                                }
                            }
                            // 兜底：仍然走物业巡检编辑页2
                            else -> {
                                Intent(context, UpdateWatermark2Activity::class.java).apply {
                                    putExtra(
                                        UpdateWatermark2Activity.EXTRA_WATERMARK_MODE,
                                        item.id
                                    )
                                }
                            }
                        }
                    }
                    // 未知分类：回退到通用编辑页
                    else -> {
                        Intent(context, UpdateWatermarkActivity::class.java).apply {
                            putExtra(UpdateWatermarkActivity.EXTRA_WATERMARK_MODE, item.id)
                        }
                    }
                }
                LogUtil.d(
                    TAG,
                    "start edit activity=${intent.component} mode=${item.id} category=$category"
                )
                context.startActivity(intent)
            }
        }

        tvTabAll.setOnClickListener {
            updateTopTab(true)
        }
        tvTabRecent.setOnClickListener {
            updateTopTab(false)
        }
        updateTopTab(true)

        tvCategoryCommon.setOnClickListener {
            LogUtil.d(TAG, "click tvCategoryCommon")
            switchCategory(CATEGORY_COMMON)
        }
        tvCategoryCheckin.setOnClickListener {
            LogUtil.d(TAG, "click tvCategoryCheckin")
            switchCategory(CATEGORY_CHECKIN)
        }
        tvCategoryProject.setOnClickListener {
            LogUtil.d(TAG, "click tvCategoryProject")
            switchCategory(CATEGORY_PROJECT)
        }
        tvCategoryProperty.setOnClickListener {
            LogUtil.d(TAG, "click tvCategoryProperty")
            switchCategory(CATEGORY_PROPERTY)
        }

        switchCategory(CATEGORY_COMMON)
    }

    private fun switchCategory(category: Int) {
        if (currentCategory == category) {
            return
        }
        currentCategory = category
        updateCategoryTabs()
        updateWatermarkList()
    }

    private fun updateCategoryTabs() {
        val selectedColor = ContextCompat.getColor(context, R.color.color_288DFF)
        val normalColor = ContextCompat.getColor(context, R.color.color_999999)
        tvCategoryCommon.setTextColor(if (currentCategory == CATEGORY_COMMON) selectedColor else normalColor)
        tvCategoryCheckin.setTextColor(if (currentCategory == CATEGORY_CHECKIN) selectedColor else normalColor)
        tvCategoryProject.setTextColor(if (currentCategory == CATEGORY_PROJECT) selectedColor else normalColor)
        tvCategoryProperty.setTextColor(if (currentCategory == CATEGORY_PROPERTY) selectedColor else normalColor)
        LogUtil.d(TAG, "updateCategoryTabs currentCategory=$currentCategory")
    }

    private fun updateWatermarkList() {
        if (isRecentMode) {
            val recentList = loadRecentWatermarks()
            LogUtil.d(TAG, "updateWatermarkList recent mode size=${recentList.size}")
            watermarkAdapter.setList(recentList)
            if (recentList.isEmpty()) {
                return
            }
            val targetItem = recentList.firstOrNull { it.id == mCurMarkMode } ?: recentList.first()
            selectedItemId = targetItem.id
            watermarkAdapter.setSelectedId(selectedItemId)
            applyPreviewStyleForItem(targetItem)
            return
        }

        val list: List<StatusItem> = when (currentCategory) {
            CATEGORY_COMMON -> DataUtils.nomberWMList
            CATEGORY_CHECKIN -> DataUtils.daWMList
            CATEGORY_PROJECT -> DataUtils.gongWMList
            CATEGORY_PROPERTY -> DataUtils.wuWMList
            else -> DataUtils.nomberWMList
        }
        LogUtil.d(TAG, "updateWatermarkList currentCategory=$currentCategory size=${list.size}")
        watermarkAdapter.setList(list)
        if (list.isEmpty()) {
            LogUtil.d(TAG, "updateWatermarkList list is empty")
            return
        }

        // 优先使用主界面传入的当前水印模式；如果无效再退回列表第一个
        val targetFromMainId = if (mCurMarkMode > 0) mCurMarkMode else -1
        val targetItem = list.firstOrNull { it.id == targetFromMainId } ?: list.first()

        selectedItemId = targetItem.id
        LogUtil.d(
            TAG,
            "updateWatermarkList select id=$selectedItemId fromMainId=$targetFromMainId category=$currentCategory"
        )
        watermarkAdapter.setSelectedId(selectedItemId)
        applyPreviewStyleForItem(targetItem)
    }

    private fun loadRecentWatermarks(): List<StatusItem> {
        val recentJson = MMKVUtils.getString(SpContent.RECENT_WATERMARKS)
        if (recentJson.isNullOrBlank()) return emptyList()

        return try {
            val recentIds = GsonTools.fromJson(recentJson, Array<Int>::class.java)
            val allWatermarks = DataUtils.nomberWMList + DataUtils.daWMList + DataUtils.gongWMList + DataUtils.wuWMList
            recentIds.mapNotNull { id ->
                allWatermarks.find { it.id == id }
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "loadRecentWatermarks error: ${e.message}")
            emptyList()
        }
    }

    private fun getTemplateIndexForItem(itemId: Int): Int? {
        // 根据水印模式 id 计算模板序号，统一映射到 1-6 模板
        return when {
            itemId in 1..8 -> itemId
            itemId in 9..14 -> itemId - 8
            itemId in 15..20 -> itemId - 14
            itemId in 21..26 -> itemId - 20
            else -> null
        }
    }

    private fun getCategoryForItem(itemId: Int): Int {
        return when (itemId) {
            in 1..8 -> CATEGORY_COMMON
            in 9..14 -> CATEGORY_CHECKIN
            in 15..20 -> CATEGORY_PROJECT
            in 21..26 -> CATEGORY_PROPERTY
            else -> CATEGORY_COMMON
        }
    }

    private fun getLayoutResIdForItem(item: StatusItem): Int {
        // 按分类和模板序号选择对应的水印布局
        val templateIndex = getTemplateIndexForItem(item.id)
        val category = if (isRecentMode) getCategoryForItem(item.id) else currentCategory
        return when (category) {
            CATEGORY_COMMON -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_1
                    2 -> R.layout.layout_watermark_2
                    3 -> R.layout.layout_watermark_3
                    4 -> R.layout.layout_watermark_4
                    5 -> R.layout.layout_watermark_5
                    6 -> R.layout.layout_watermark_6
                    7 -> R.layout.layout_watermark_7
                    8 -> R.layout.layout_watermark_8
                    else -> {
                        LogUtil.d(TAG, "getLayoutResIdForItem common fallback id=${item.id}")
                        R.layout.layout_watermark_1
                    }
                }
            }
            CATEGORY_CHECKIN -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_1_1
                    2 -> R.layout.layout_watermark_1_2
                    3 -> R.layout.layout_watermark_1_3
                    4 -> R.layout.layout_watermark_1_4
                    5 -> R.layout.layout_watermark_1_5
                    6 -> R.layout.layout_watermark_1_6
                    else -> {
                        LogUtil.d(TAG, "getLayoutResIdForItem checkin fallback id=${item.id}")
                        R.layout.layout_watermark_1_1
                    }
                }
            }
            CATEGORY_PROJECT -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_2_1
                    2 -> R.layout.layout_watermark_2_2
                    3 -> R.layout.layout_watermark_2_3
                    4 -> R.layout.layout_watermark_2_4
                    5 -> R.layout.layout_watermark_2_5
                    6 -> R.layout.layout_watermark_2_6
                    else -> {
                        LogUtil.d(TAG, "getLayoutResIdForItem project fallback id=${item.id}")
                        R.layout.layout_watermark_2_1
                    }
                }
            }
            CATEGORY_PROPERTY -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_3_1
                    2 -> R.layout.layout_watermark_3_2
                    3 -> R.layout.layout_watermark_3_3
                    4 -> R.layout.layout_watermark_3_4
                    5 -> R.layout.layout_watermark_3_5
                    6 -> R.layout.layout_watermark_3_6
                    else -> {
                        LogUtil.d(TAG, "getLayoutResIdForItem property fallback id=${item.id}")
                        R.layout.layout_watermark_3_1
                    }
                }
            }
            else -> {
                LogUtil.d(TAG, "getLayoutResIdForItem unknown category=$category id=${item.id}")
                R.layout.layout_watermark_1
            }
        }
    }

    private fun inflatePreviewLayout(layoutResId: Int) {
        // 动态加载预览水印布局，并绑定预览文案
        flPreviewWatermark.removeAllViews()
        val view = View.inflate(context, layoutResId, null)
        val layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
        }
        flPreviewWatermark.addView(view, layoutParams)

        llPreviewWatermark = view.findViewById(R.id.llPreviewWatermark)
        tvPreviewTime = view.findViewById(R.id.tvPreviewTime)
        tvPreviewDate = view.findViewById(R.id.tvPreviewDate)
        tvPreviewLocation = view.findViewById(R.id.tvPreviewLocation)
        tvPreviewExtra = view.findViewById(R.id.tvPreviewExtra)

        tvPreviewTime?.text = previewTime
        tvPreviewDate?.text = previewDate
        tvPreviewLocation?.text = previewLocation
        tvPreviewExtra?.text = previewExtra

        LogUtil.d(
            TAG,
            "inflatePreviewLayout layoutResId=$layoutResId time=$previewTime date=$previewDate location=$previewLocation extra=$previewExtra"
        )
    }

    private fun applyPreviewStyleForItem(item: StatusItem) {
        // 根据选中项刷新预览布局
        val layoutResId = getLayoutResIdForItem(item)
        LogUtil.d(
            TAG,
            "applyPreviewStyleForItem id=${item.id} category=$currentCategory layoutResId=$layoutResId"
        )
        inflatePreviewLayout(layoutResId)
        applySimpleMarkEntryToPreview(item.id)
    }

    private fun getSimpleMarkKeyForMode(mode: Int): String {
        // 不同水印id单独保存配置，避免互相覆盖
        return "simple_mark_entry_$mode"
    }

    private fun loadSimpleMarkEntryForMode(mode: Int): SimpleMarkRntry? {
        val key = getSimpleMarkKeyForMode(mode)
        val json = MMKVUtils.getString(key)
        if (json.isNullOrBlank()) {
            LogUtil.d(TAG, "loadSimpleMarkEntryForMode empty key=$key")
            return null
        }
        return try {
            val entry = GsonTools.fromJson(json, SimpleMarkRntry::class.java)
            LogUtil.d(TAG, "loadSimpleMarkEntryForMode success mode=$mode entry=$entry")
            entry
        } catch (e: Exception) {
            LogUtil.e(TAG, "loadSimpleMarkEntryForMode exception=${e.message}")
            e.printStackTrace()
            null
        }
    }

    private fun applySimpleMarkEntryToPreview(mode: Int) {
        val entry = loadSimpleMarkEntryForMode(mode) ?: return
        val root = llPreviewWatermark ?: return

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        val latView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkView = root.findViewById<TextView?>(R.id.tv_bz)

        val showLat = entry.isLatShow && entry.lat.isNotBlank()
        val showAltitude = entry.isShowElevation && entry.elevation.isNotBlank()
        val showRemark = entry.isShowRemark && entry.remark.isNotBlank()

        latView?.text = entry.lat
        altitudeView?.text = entry.elevation
        remarkView?.text = entry.remark

        latLngContainer?.visibility = if (showLat) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLat || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        // 对于工程记录类水印，从 GCMarkEntry 中恢复工程字段到预览
        val category = getCategoryForItem(mode)
        if (category == CATEGORY_PROJECT) {
            applyGCMarkEntryToPreview(mode, root)
        }

        // 对于 21 号物业巡检水印，问题描述字段（tvPreviewProblem）展示 entry.remark
        if (mode == 21) {
            val tvExtra = root.findViewById<TextView?>(R.id.tvPreviewProblem)
            if (tvExtra != null) {
                val remark = if (entry.remark.isNotBlank()) entry.remark else "输入问题备注"
                tvExtra.text = "问题描述： $remark"
                LogUtil.d(TAG, "applySimpleMarkEntryToPreview mode=21 override tvPreviewExtra with remark=$remark")
            }
        }

        applyStyleToPreviewRoot(root, entry)

        LogUtil.d(
            TAG,
            "applySimpleMarkEntryToPreview mode=$mode showLat=$showLat showAltitude=$showAltitude showRemark=$showRemark weight=${entry.weight} colorS=${entry.colorS}"
        )
    }

    private fun getGCMarkKeyForMode(mode: Int): String {
        return "gc_mark_entry_$mode"
    }

    private fun applyGCMarkEntryToPreview(mode: Int, root: View) {
        val key = getGCMarkKeyForMode(mode)
        val json = MMKVUtils.getString(key)
        if (json.isNullOrBlank()) {
            LogUtil.d(TAG, "applyGCMarkEntryToPreview empty key=$key")
            return
        }
        try {
            val entry = GsonTools.fromJson(json, GCMarkEntry::class.java)
            if (entry == null) {
                LogUtil.d(TAG, "applyGCMarkEntryToPreview parse null key=$key")
                return
            }

            val contentView = root.findViewById<TextView?>(R.id.tvPreviewContent)
            val areaWqView = root.findViewById<TextView?>(R.id.tvPreviewWq)
            val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)

            val areaView = when {
                areaWqView != null -> areaWqView
                extraView != null && extraView.text?.startsWith("施工区域") == true -> extraView
                else -> null
            }

            val leaderView = root.findViewById<TextView?>(R.id.tvPreviewLeader)
            val supervisorView = root.findViewById<TextView?>(R.id.tvPreviewSupervisor)
            val buildUnitView = root.findViewById<TextView?>(R.id.tvPreviewBuildUnit)
            val monitorUnitView = root.findViewById<TextView?>(R.id.tvPreviewMonitorUnit)
            val designUnitView = root.findViewById<TextView?>(R.id.tvPreviewDesignUnit)

            if (entry.sgConten.isNotBlank()) {
                contentView?.text = "施工内容： ${entry.sgConten}"
            }
            if (entry.sgArea.isNotBlank()) {
                areaView?.text = "施工区域： ${entry.sgArea}"
            }
            if (entry.leader.isNotBlank()) {
                leaderView?.text = "施工负责人： ${entry.leader}"
            }
            if (entry.supervisor.isNotBlank()) {
                supervisorView?.text = "监理负责人： ${entry.supervisor}"
            }
            if (entry.buildUnit.isNotBlank()) {
                buildUnitView?.text = "建设单位： ${entry.buildUnit}"
            }
            if (entry.monitorUnit.isNotBlank()) {
                monitorUnitView?.text = "监理单位： ${entry.monitorUnit}"
            }
            if (entry.designUnit.isNotBlank()) {
                designUnitView?.text = "设计单位： ${entry.designUnit}"
            }

            LogUtil.d(TAG, "applyGCMarkEntryToPreview mode=$mode entry=$entry")
        } catch (e: Exception) {
            LogUtil.e(TAG, "applyGCMarkEntryToPreview exception=${e.message}")
            e.printStackTrace()
        }
    }

    private fun applyStyleToPreviewRoot(root: View, entry: SimpleMarkRntry) {
        val weightValue = entry.weight
        val colorValue = entry.colorS

        if (!weightValue.isNullOrBlank()) {
            try {
                val progress = weightValue.toInt()
                // 统一使用公共缩放方法，保持左下角缩放锚点
                ToolUtils.applyWatermarkScale(
                    view = root,
                    progress = progress,
                    useBottomLeftPivot = true,
                    useBenchmark = useBenchmark,
                    logTag = TAG
                )
            } catch (e: Exception) {
                LogUtil.e(TAG, "applyStyleToPreviewRoot parse weight exception=${e.message}")
            }
        }

        if (!colorValue.isNullOrBlank()) {
            try {
                val color = colorValue.toInt()
                setTextColorForAllTextViews(root, color)
                LogUtil.d(TAG, "applyStyleToPreviewRoot color=$color")
            } catch (e: Exception) {
                LogUtil.e(TAG, "applyStyleToPreviewRoot parse colorS exception=${e.message}")
            }
        }
    }

    private fun setTextColorForAllTextViews(view: View?, color: Int) {
        if (view == null || color == 0) {
            return
        }
        if (view is TextView) {
            view.setTextColor(color)
            return
        }
        if (view is ViewGroup) {
            val childCount = view.childCount
            for (i in 0 until childCount) {
                setTextColorForAllTextViews(view.getChildAt(i), color)
            }
        }
    }

    fun setOnItemClickListener(listener: (mode: Int) -> Unit) {
        mOnItemClickListener = listener
        LogUtil.d(TAG, "setOnItemClickListener set listener")
    }

    fun setOnWatermarkStatusChangeListener(listener: (isShow: Boolean) -> Unit) {
        mOnWatermarkStatusChangeListener = listener
        LogUtil.d(TAG, "setOnWatermarkStatusChangeListener set listener")
    }

    fun updateTopTab(selectedAll: Boolean) {
        isRecentMode = !selectedAll
        val selectedColor = ContextCompat.getColor(context, R.color.color_288DFF)
        val normalColor = ContextCompat.getColor(context, R.color.color_999999)
        tvTabAll.setTextColor(if (selectedAll) selectedColor else normalColor)
        tvTabRecent.setTextColor(if (selectedAll) normalColor else selectedColor)

        // 切换全部分类 tab 的可见性
        val llCategoryTabs = findViewById<View>(R.id.llCategoryTabs)
        llCategoryTabs.visibility = if (selectedAll) View.VISIBLE else View.GONE

        LogUtil.d(TAG, "updateTopTab selectedAll=$selectedAll isRecentMode=$isRecentMode")
        updateWatermarkList()
    }

    override fun doAfterShow() {
        super.doAfterShow()
        val decorView = this.hostWindow?.decorView
        decorView?.apply {
            ViewCompat.setOnApplyWindowInsetsListener(this) { view, insets ->
                val system = insets.getInsets(WindowInsetsCompat.Type.systemBars())
                this@WatermarkListPopup.setPadding(
                    system.left,
                    0,
                    system.right,
                    system.bottom
                )
                insets
            }
            requestApplyInsets()
        }
    }
}
