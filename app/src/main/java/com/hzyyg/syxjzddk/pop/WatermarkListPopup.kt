package com.hzyyg.syxjzddk.pop

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Typeface
import android.view.Gravity
import android.view.LayoutInflater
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
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.adapter.WatermarkListAdapter
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.entry.StatusItem
import com.hzyyg.syxjzddk.entry.waterEntry.GCMarkEntry
import com.hzyyg.syxjzddk.utils.DataUtils
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.GridSpacingItemDecoration
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermarkActivity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark1Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark2Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark3Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark4Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark42Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark5Activity
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.lxj.xpopup.core.BottomPopupView
import kotlin.math.roundToInt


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
    private var mOnPopupShowListener: (() -> Unit)? = null
    private var mOnPopupDismissListener: (() -> Unit)? = null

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
    private var tvPreviewWeek: TextView? = null
    private var tvPreviewLocation: TextView? = null
    private var tvPreviewExtra: TextView? = null
    private var tvPreviewWeather: TextView? = null
    private var previewWeekPrefix: String = ""
    private val watermarkAdapter = WatermarkListAdapter()
    private var currentCategory: Int = -1
    private var selectedItemId: Int = -1
    private var isRecentMode: Boolean = false
    private var configChangedReceiver: BroadcastReceiver? = null

    override fun getImplLayoutId(): Int {
        return R.layout.popup_watermark_list
    }

    override fun onCreate() {
        super.onCreate()
        mOnPopupShowListener?.invoke()
        registerConfigChangedReceiver()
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
                            // 第四个：UpdateWatermark4Activity
                            4 -> {
                                Intent(context, UpdateWatermark4Activity::class.java).apply {
                                    putExtra(
                                        UpdateWatermark4Activity.EXTRA_WATERMARK_MODE,
                                        item.id
                                    )
                                }
                            }
                            // 第五个：UpdateWatermark42Activity
                            5 -> {
                                Intent(context, UpdateWatermark42Activity::class.java).apply {
                                    putExtra(
                                        UpdateWatermark42Activity.EXTRA_WATERMARK_MODE,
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
                LogUtil.d(TAG, "dismiss popup after start edit mode=${item.id} category=$category")
                dismiss()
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

        // 打开弹窗时，默认切换到当前选中水印所在的分类，避免每次都落到第一个水印
        val initCategory = getCategoryForItem(mCurMarkMode)
        LogUtil.d(TAG, "onCreate initCategory=$initCategory curMarkMode=$mCurMarkMode")
        switchCategory(initCategory)
    }

    override fun onDismiss() {
        super.onDismiss()
        mOnPopupDismissListener?.invoke()
        unregisterConfigChangedReceiver()
    }

    fun setOnPopupShowListener(listener: (() -> Unit)?) {
        mOnPopupShowListener = listener
    }

    fun setOnPopupDismissListener(listener: (() -> Unit)?) {
        mOnPopupDismissListener = listener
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
        val selectedColor = android.graphics.Color.parseColor("#FFC13B")
        val normalColor = ContextCompat.getColor(context, R.color.color_999999)
        applyCategoryTabStyle(
            tvCategoryCommon,
            isSelected = currentCategory == CATEGORY_COMMON,
            selectedColor = selectedColor,
            normalColor = normalColor
        )
        applyCategoryTabStyle(
            tvCategoryCheckin,
            isSelected = currentCategory == CATEGORY_CHECKIN,
            selectedColor = selectedColor,
            normalColor = normalColor
        )
        applyCategoryTabStyle(
            tvCategoryProject,
            isSelected = currentCategory == CATEGORY_PROJECT,
            selectedColor = selectedColor,
            normalColor = normalColor
        )
        applyCategoryTabStyle(
            tvCategoryProperty,
            isSelected = currentCategory == CATEGORY_PROPERTY,
            selectedColor = selectedColor,
            normalColor = normalColor
        )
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

        // 切换分类时不要自动修改当前选中水印：
        // - 仅当当前选中 id 属于该分类时，列表高亮选中项
        // - 预览始终展示当前选中的水印（mCurMarkMode），除非找不到才兜底该分类的第一个
        val belongsToCategory = list.any { it.id == mCurMarkMode }
        selectedItemId = if (belongsToCategory) mCurMarkMode else -1
        LogUtil.d(
            TAG,
            "updateWatermarkList keep selection cur=$mCurMarkMode currentCategory=$currentCategory belongsToCategory=$belongsToCategory selectedItemId=$selectedItemId"
        )
        watermarkAdapter.setSelectedId(selectedItemId)

        val previewItem = findWatermarkById(mCurMarkMode) ?: list.first()
        applyPreviewStyleForItem(previewItem)
    }

    private fun findWatermarkById(id: Int): StatusItem? {
        if (id <= 0) return null
        val allWatermarks =
            DataUtils.nomberWMList + DataUtils.daWMList + DataUtils.gongWMList + DataUtils.wuWMList
        return allWatermarks.firstOrNull { it.id == id }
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
        val category = getCategoryForItem(item.id)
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

    private fun inflatePreviewLayout(layoutResId: Int, mode: Int) {
        // 动态加载预览水印布局，并绑定预览文案
        flPreviewWatermark.removeAllViews()
        // 修复：部分模板预览布局本身在 XML 里定义了固定宽度（如物业管理模板 id=22、23/24/25/26），
        // 如果使用 null parent inflate，会丢失根布局的 layout_width，最终按内容 WRAP_CONTENT 计算，
        // 在部分机型/字体（如 vivo）上会出现预览块过窄或宽度抖动。
        // 对这些模板使用 parent inflate 复用 XML 的固定宽度，确保弹窗预览宽度稳定一致。
        val needFixedWidth = mode == 22 || mode == 23 || mode == 24 || mode == 25 || mode == 26
        val view = if (needFixedWidth) {
            LayoutInflater.from(context).inflate(layoutResId, flPreviewWatermark, false)
        } else {
            View.inflate(context, layoutResId, null)
        }
        val layoutParams = (view.layoutParams as? FrameLayout.LayoutParams) ?: FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        layoutParams.gravity = Gravity.BOTTOM
        flPreviewWatermark.addView(view, layoutParams)
        if (needFixedWidth) {
            LogUtil.d(
                TAG,
                "inflatePreviewLayout(fixedWidth) mode=$mode lpWidth=${layoutParams.width} lpHeight=${layoutParams.height} layoutResId=$layoutResId"
            )
        }
        ToolUtils.applyMainWatermarkOtherInfoAlignment(view, mode)
        applyOtherInfoLeftAlignForMode(view, mode)

        llPreviewWatermark = view.findViewById(R.id.llPreviewWatermark)
        tvPreviewTime = view.findViewById(R.id.tvPreviewTime)
        tvPreviewDate = view.findViewById(R.id.tvPreviewDate)
        tvPreviewWeek = view.findViewById(R.id.tvPreviewWeek)
        tvPreviewLocation = view.findViewById(R.id.tvPreviewLocation)
        tvPreviewExtra = view.findViewById(R.id.tvPreviewExtra)
        tvPreviewWeather = view.findViewById(R.id.tvPreviewWeather)

        previewWeekPrefix = WatermarkDateTimeUtils.detectWeekPrefix(tvPreviewWeek?.text)
        val dateForMode = WatermarkDateTimeUtils.normalizeDateTextForMode(mode, previewDate)
        applyDateTimeToPreviewRoot(view, timeText = previewTime, dateText = dateForMode, weekText = "")
        val itemCategory = getCategoryForItem(mode)
        val locationText = if (itemCategory == CATEGORY_COMMON || itemCategory == CATEGORY_CHECKIN || itemCategory == CATEGORY_PROJECT) {
            val stripped = stripLocationPrefix(previewLocation)
            if (stripped != previewLocation) {
                LogUtil.d(TAG, "inflatePreviewLayout strip location prefix mode=$mode before=$previewLocation after=$stripped")
            }
            stripped
        } else {
            previewLocation
        }
        tvPreviewLocation?.text =
            wrapTextByCharCount(locationText, maxCharsPerLine = 14, tag = "popup_location")
        tvPreviewExtra?.text = wrapTextByCharCount(previewExtra, maxCharsPerLine = 14, tag = "popup_extra")

        LogUtil.d(
            TAG,
            "inflatePreviewLayout layoutResId=$layoutResId time=$previewTime date=$previewDate location=$previewLocation extra=$previewExtra"
        )
    }

    private fun applyOtherInfoLeftAlignForMode(root: View, mode: Int) {
        if (mode != 2 && mode != 9) {
            return
        }

        val other = root.findViewById<View?>(R.id.ll_other)
        if (other == null) {
            LogUtil.d(TAG, "applyOtherInfoLeftAlignForMode(skip) ll_other missing mode=$mode")
            return
        }

        val paddingStartPx = (10f * resources.displayMetrics.density).roundToInt()
        other.setPaddingRelative(paddingStartPx, other.paddingTop, other.paddingEnd, other.paddingBottom)

        val otherLp = other.layoutParams
        when (otherLp) {
            is LinearLayout.LayoutParams -> {
                otherLp.gravity = Gravity.START
                other.layoutParams = otherLp
            }
            is FrameLayout.LayoutParams -> {
                otherLp.gravity = Gravity.START
                other.layoutParams = otherLp
            }
        }

        val latLngView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkView = root.findViewById<TextView?>(R.id.tvPreviewRemark) ?: root.findViewById(R.id.tv_bz)

        latLngView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        altitudeView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        remarkView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }

        LogUtil.d(
            TAG,
            "applyOtherInfoLeftAlignForMode(done) mode=$mode paddingStart=$paddingStartPx " +
                "latLngView=${latLngView?.id} altitudeView=${altitudeView?.id} remarkView=${remarkView?.id}"
        )
    }

    private fun applyDateTimeToPreviewRoot(
        root: View,
        timeText: String,
        dateText: String,
        weekText: String
    ) {
        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val dateView = root.findViewById<TextView?>(R.id.tvPreviewDate)
        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)

        val normalized = WatermarkDateTimeUtils.normalizeDateAndWeek(
            dateText = dateText,
            weekText = weekText
        )

        timeView?.text = timeText
        if (weekView != null) {
            val prefix = previewWeekPrefix.ifBlank { WatermarkDateTimeUtils.detectWeekPrefix(weekView.text) }
            if (previewWeekPrefix.isBlank()) {
                previewWeekPrefix = prefix
            }
            dateView?.text = normalized.date
            val week = normalized.week.trim()
            weekView.text = if (week.isBlank()) "" else "${prefix}${week}"
        } else {
            dateView?.text = WatermarkDateTimeUtils.formatDateWithWeek(normalized.date, normalized.week)
        }
    }

    private fun stripLocationPrefix(text: String): String {
        val t = text.trim()
        return when {
            t.startsWith("地点：") -> t.removePrefix("地点：").trimStart()
            t.startsWith("地点:") -> t.removePrefix("地点:").trimStart()
            else -> t
        }
    }

    private fun applyPreviewStyleForItem(item: StatusItem) {
        // 根据选中项刷新预览布局
        val layoutResId = getLayoutResIdForItem(item)
        val itemCategory = getCategoryForItem(item.id)
        LogUtil.d(
            TAG,
            "applyPreviewStyleForItem id=${item.id} itemCategory=$itemCategory currentCategory=$currentCategory layoutResId=$layoutResId"
        )
        inflatePreviewLayout(layoutResId, item.id)
        applySimpleMarkEntryToPreview(item.id)
        applyMaintainModeConfigToPreview(item.id)
        applyCheckModeConfigToPreview(item.id)
    }

    private fun applyMaintainModeConfigToPreview(mode: Int) {
        if (mode != 26) {
            return
        }
        val root = llPreviewWatermark ?: return
        val prefix = "watermark_${mode}_"

        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        // mode=26：默认只展示“检查项目/日期/检查人/地点”，天气默认不展示（与编辑页一致）
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", false)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", true)
        val showLatLng = MMKVUtils.getBoolean("${prefix}show_latlng", false)
        val showAltitude = MMKVUtils.getBoolean("${prefix}show_altitude", false)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", false)
        val showProjectContent = MMKVUtils.getBoolean("${prefix}enable_project_content", true)
        val showProjectArea = MMKVUtils.getBoolean("${prefix}enable_project_area", false)
        val showLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val timeRow = timeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        } else {
            timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.visibility =
            if (showLocation) View.VISIBLE else View.GONE

        val projectContentText = MMKVUtils.getString("${prefix}project_content").orEmpty()
        val projectAreaText = MMKVUtils.getString("${prefix}project_area").orEmpty()
        val leaderText = MMKVUtils.getString("${prefix}leader").orEmpty()

        val headerTitleView =
            root.findViewById<TextView?>(R.id.tv_name) ?: root.findViewById(R.id.tvHeaderTitle)
        if (projectContentText.isNotBlank()) {
            // mode=26：未编辑前保持模板默认文案（如“检查项目”），避免首屏变成“请输入内容”
            headerTitleView?.text = projectContentText
        }
        headerTitleView?.visibility = if (showProjectContent) View.VISIBLE else View.GONE

        val areaView = root.findViewById<TextView?>(R.id.tvPreviewExtra) ?: root.findViewById(R.id.tvPreviewArea)
        if (projectAreaText.isNotBlank()) {
            areaView?.text = "养护区域： ${projectAreaText.trim()}"
        }
        areaView?.visibility = if (showProjectArea) View.VISIBLE else View.GONE

        val leaderView =
            root.findViewById<TextView?>(R.id.tvPreviewLeader) ?: root.findViewById(R.id.tvPreviewContent)
        if (leaderText.isNotBlank()) {
            // mode=26：检查人（与编辑页一致）
            leaderView?.text = "检查人： ${leaderText.trim()}"
        }
        leaderView?.visibility = if (showLeader) View.VISIBLE else View.GONE

        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: root.findViewById(R.id.tvPreviewExtra)
        weatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE

        val latLngValue = MMKVUtils.getString("${prefix}latlng_value").orEmpty()
        val altitudeValue = MMKVUtils.getString("${prefix}altitude_value").orEmpty()
        val remarkValue = MMKVUtils.getString("${prefix}remark_value").orEmpty()

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)

        val latLineView = root.findViewById<TextView?>(R.id.tvPreviewLatLng)
        val altitudeLineView = root.findViewById<TextView?>(R.id.tvPreviewAltitude)
        val remarkLineView = root.findViewById<TextView?>(R.id.tvPreviewRemark)

        val hasValueLayout =
            otherContainer != null || latLngContainer != null || altitudeContainer != null || remarkContainer != null
        val hasValueViews = latValueView != null || altitudeValueView != null || remarkValueView != null
        val shouldUseValueLayout = hasValueLayout && hasValueViews

        val latDisplay = latLngValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" }
            .orEmpty()
        val altitudeDisplay = altitudeValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" }
            .orEmpty()
        val remarkDisplay = remarkValue.trim()
            .takeIf { it.isNotBlank() && it != "点击添加" && it != "请输入备注" && it != "请输入内容" }
            .orEmpty()

        val latPrefixCn = "经纬度："
        val latPrefixEn = "经纬度:"
        val altitudePrefixCn = "海拔："
        val altitudePrefixEn = "海拔:"
        val altitudePrefixSpacedCn = "海   拔："
        val altitudePrefixSpacedEn = "海   拔:"
        val remarkPrefixCn = "备注："
        val remarkPrefixEn = "备注:"
        val remarkPrefixSpacedCn = "备   注："
        val remarkPrefixSpacedEn = "备   注:"

        val latHasSeparateLabel = (latLngContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val altitudeHasSeparateLabel = (altitudeContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val remarkHasSeparateLabel = (remarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true

        if (shouldUseValueLayout) {
            if (latDisplay.isNotBlank()) {
                latValueView?.let {
                    val raw = latDisplay.trimStart()
                    val displayText = if (latHasSeparateLabel) {
                        raw.removePrefix(latPrefixCn).removePrefix(latPrefixEn).trimStart()
                    } else {
                        if (raw.startsWith(latPrefixCn) || raw.startsWith(latPrefixEn)) raw else "$latPrefixCn $raw"
                    }
                    it.text = wrapTextByCharCount(displayText, maxCharsPerLine = 14, tag = "popup_latlng_26_value")
                }
            }
            if (altitudeDisplay.isNotBlank()) {
                altitudeValueView?.let {
                    val raw = altitudeDisplay.trimStart()
                    val stripped = raw
                        .removePrefix(altitudePrefixCn)
                        .removePrefix(altitudePrefixEn)
                        .removePrefix(altitudePrefixSpacedCn)
                        .removePrefix(altitudePrefixSpacedEn)
                        .trimStart()
                    val displayText = if (altitudeHasSeparateLabel) {
                        stripped
                    } else {
                        if (
                            raw.startsWith(altitudePrefixCn) ||
                            raw.startsWith(altitudePrefixEn) ||
                            raw.startsWith(altitudePrefixSpacedCn) ||
                            raw.startsWith(altitudePrefixSpacedEn)
                        ) {
                            raw
                        } else {
                            "$altitudePrefixCn $raw"
                        }
                    }
                    it.text = wrapTextByCharCount(displayText, maxCharsPerLine = 14, tag = "popup_altitude_26_value")
                }
            }
            if (remarkDisplay.isNotBlank()) {
                remarkValueView?.let {
                    val raw = remarkDisplay.trimStart()
                    val stripped = raw
                        .removePrefix(remarkPrefixCn)
                        .removePrefix(remarkPrefixEn)
                        .removePrefix(remarkPrefixSpacedCn)
                        .removePrefix(remarkPrefixSpacedEn)
                        .trimStart()
                    val displayText = if (remarkHasSeparateLabel) {
                        stripped
                    } else {
                        if (
                            raw.startsWith(remarkPrefixCn) ||
                            raw.startsWith(remarkPrefixEn) ||
                            raw.startsWith(remarkPrefixSpacedCn) ||
                            raw.startsWith(remarkPrefixSpacedEn)
                        ) {
                            raw
                        } else {
                            "$remarkPrefixCn $raw"
                        }
                    }
                    it.text = wrapTextByCharCount(displayText, maxCharsPerLine = 14, tag = "popup_remark_26_value")
                }
            }

            latLineView?.visibility = View.GONE
            altitudeLineView?.visibility = View.GONE
            remarkLineView?.visibility = View.GONE
        } else {
            latLineView?.apply {
                if (latDisplay.isNotBlank()) {
                    val raw = latDisplay.trimStart()
                    val valueText =
                        raw.removePrefix(latPrefixCn).removePrefix(latPrefixEn).trimStart()
                    if (valueText.isNotBlank()) {
                        text = wrapTextByCharCount("$latPrefixCn $valueText", maxCharsPerLine = 14, tag = "popup_latlng_26_line")
                    }
                }
                visibility = if (showLatLng) View.VISIBLE else View.GONE
            }
            altitudeLineView?.apply {
                if (altitudeDisplay.isNotBlank()) {
                    val raw = altitudeDisplay.trimStart()
                    val valueText = raw
                        .removePrefix(altitudePrefixCn)
                        .removePrefix(altitudePrefixEn)
                        .removePrefix(altitudePrefixSpacedCn)
                        .removePrefix(altitudePrefixSpacedEn)
                        .trimStart()
                    if (valueText.isNotBlank()) {
                        text = wrapTextByCharCount("$altitudePrefixCn $valueText", maxCharsPerLine = 14, tag = "popup_altitude_26_line")
                    }
                }
                visibility = if (showAltitude) View.VISIBLE else View.GONE
            }
            remarkLineView?.apply {
                if (remarkDisplay.isNotBlank()) {
                    val raw = remarkDisplay.trimStart()
                    val valueText = raw
                        .removePrefix(remarkPrefixCn)
                        .removePrefix(remarkPrefixEn)
                        .removePrefix(remarkPrefixSpacedCn)
                        .removePrefix(remarkPrefixSpacedEn)
                        .trimStart()
                    if (valueText.isNotBlank()) {
                        text = wrapTextByCharCount("$remarkPrefixCn $valueText", maxCharsPerLine = 14, tag = "popup_remark_26_line")
                    }
                }
                visibility = if (showRemark) View.VISIBLE else View.GONE
            }
        }

        latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyMaintainModeConfigToPreview mode=$mode time=$showShootTime location=$showLocation weather=$showWeather latlng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "content=$showProjectContent area=$showProjectArea leader=$showLeader anyExtraVisible=$anyExtraVisible useValueLayout=$shouldUseValueLayout"
        )
    }

    private fun applyCheckModeConfigToPreview(mode: Int) {
        if (mode != 24 && mode != 25) {
            return
        }
        val root = llPreviewWatermark ?: return
        val prefix = "watermark_${mode}_"

        val defaultShowTitle = true
        val defaultShowShootTime = true
        val defaultShowWeather = false
        val defaultShowLocation = mode == 24

        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", defaultShowTitle)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", defaultShowShootTime)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", defaultShowLocation)
        val showLatLng = MMKVUtils.getBoolean("${prefix}show_latlng", false)
        val showAltitude = MMKVUtils.getBoolean("${prefix}show_altitude", false)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", false)
        val showProjectContent = MMKVUtils.getBoolean("${prefix}enable_project_content", false)
        val showProjectArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode == 25)
        val showLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

        val titleText = MMKVUtils.getString("${prefix}project_title").orEmpty()
        val projectContentText = MMKVUtils.getString("${prefix}project_content").orEmpty()
        val projectAreaText = MMKVUtils.getString("${prefix}project_area").orEmpty()
        val leaderText = MMKVUtils.getString("${prefix}leader").orEmpty()

        val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle) ?: root.findViewById(R.id.tv_name)
        val headerContainer = headerTitleView?.parent as? View ?: headerTitleView
        headerContainer?.visibility = if (showTitle) View.VISIBLE else View.GONE

        if (mode == 24) {
            if (projectContentText.isNotBlank()) {
                headerTitleView?.text = projectContentText.trim()
            }
        } else {
            if (titleText.isNotBlank()) {
                headerTitleView?.text = titleText.trim()
            } else if (headerTitleView != null && headerTitleView.text.isNullOrBlank()) {
                headerTitleView.text = "消防检查"
            }
        }

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val timeRow = timeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        } else {
            timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewWeather)?.visibility =
            if (showWeather) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.visibility =
            if (showLocation) View.VISIBLE else View.GONE

        val projectContentView = root.findViewById<TextView?>(R.id.tvPreviewNo)
        if (projectContentText.isNotBlank()) {
            projectContentView?.text = "检查项目： ${projectContentText.trim()}"
        }
        projectContentView?.visibility =
            if (mode == 24) View.GONE else if (showProjectContent) View.VISIBLE else View.GONE

        val projectAreaView = root.findViewById<TextView?>(R.id.tvPreviewArea)
        if (projectAreaText.isNotBlank()) {
            projectAreaView?.text = "检查区域： ${projectAreaText.trim()}"
        }
        projectAreaView?.visibility = if (showProjectArea) View.VISIBLE else View.GONE

        val leaderView = root.findViewById<TextView?>(R.id.tvPreviewContent)
        if (leaderText.isNotBlank()) {
            leaderView?.text = "检查人： ${leaderText.trim()}"
        }
        leaderView?.visibility = if (showLeader) View.VISIBLE else View.GONE

        val latLngValue = MMKVUtils.getString("${prefix}latlng_value").orEmpty()
        val altitudeValue = MMKVUtils.getString("${prefix}altitude_value").orEmpty()
        val remarkValue = MMKVUtils.getString("${prefix}remark_value").orEmpty()

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)
        val latLineView = root.findViewById<TextView?>(R.id.tvPreviewLatLng)
        val altitudeLineView = root.findViewById<TextView?>(R.id.tvPreviewAltitude)
        val remarkLineView = root.findViewById<TextView?>(R.id.tvPreviewRemark)

        val latPrefixCn = "\u7ecf\u7eac\u5ea6\uff1a"
        val latPrefixEn = "\u7ecf\u7eac\u5ea6:"
        val altitudePrefixCn = "\u6d77\u62d4\uff1a"
        val altitudePrefixEn = "\u6d77\u62d4:"
        val altitudePrefixSpacedCn = "\u6d77   \u62d4\uff1a"
        val altitudePrefixSpacedEn = "\u6d77   \u62d4:"
        val remarkPrefixCn = "\u5907\u6ce8\uff1a"
        val remarkPrefixEn = "\u5907\u6ce8:"
        val remarkPrefixSpacedCn = "\u5907   \u6ce8\uff1a"
        val remarkPrefixSpacedEn = "\u5907   \u6ce8:"

        val latDisplay = latLngValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" }
            .orEmpty()
        val altitudeDisplay = altitudeValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" }
            .orEmpty()
        val remarkDisplay = remarkValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" && it != "请输入备注" }
            .orEmpty()

        val latTrimmed = latDisplay.trimStart()
        val altitudeTrimmed = altitudeDisplay.trimStart()
        val remarkTrimmed = remarkDisplay.trimStart()

        val latHasSeparateLabel = (latLngContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val altitudeHasSeparateLabel = (altitudeContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val remarkHasSeparateLabel = (remarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true

        if (latDisplay.isNotBlank()) {
            val latValueText = if (latHasSeparateLabel) {
                latTrimmed.removePrefix(latPrefixCn).removePrefix(latPrefixEn).trimStart()
            } else {
                if (latTrimmed.startsWith(latPrefixCn) || latTrimmed.startsWith(latPrefixEn)) latTrimmed else latPrefixCn + latTrimmed
            }
            latValueView?.text = latValueText
            latLineView?.text = "经纬度：$latDisplay"
        }
        if (altitudeDisplay.isNotBlank()) {
            val altitudeValueText = if (altitudeHasSeparateLabel) {
                altitudeTrimmed
                    .removePrefix(altitudePrefixCn)
                    .removePrefix(altitudePrefixEn)
                    .removePrefix(altitudePrefixSpacedCn)
                    .removePrefix(altitudePrefixSpacedEn)
                    .trimStart()
            } else {
                if (
                    altitudeTrimmed.startsWith(altitudePrefixCn) ||
                    altitudeTrimmed.startsWith(altitudePrefixEn) ||
                    altitudeTrimmed.startsWith(altitudePrefixSpacedCn) ||
                    altitudeTrimmed.startsWith(altitudePrefixSpacedEn)
                ) {
                    altitudeTrimmed
                } else {
                    altitudePrefixCn + altitudeTrimmed
                }
            }
            altitudeValueView?.text = altitudeValueText
            altitudeLineView?.text = "海拔：$altitudeDisplay"
        }
        if (remarkDisplay.isNotBlank()) {
            val remarkValueText = if (remarkHasSeparateLabel) {
                remarkTrimmed
                    .removePrefix(remarkPrefixCn)
                    .removePrefix(remarkPrefixEn)
                    .removePrefix(remarkPrefixSpacedCn)
                    .removePrefix(remarkPrefixSpacedEn)
                    .trimStart()
            } else {
                if (
                    remarkTrimmed.startsWith(remarkPrefixCn) ||
                    remarkTrimmed.startsWith(remarkPrefixEn) ||
                    remarkTrimmed.startsWith(remarkPrefixSpacedCn) ||
                    remarkTrimmed.startsWith(remarkPrefixSpacedEn)
                ) {
                    remarkTrimmed
                } else {
                    remarkPrefixCn + remarkTrimmed
                }
            }
            remarkValueView?.text = remarkValueText
            remarkLineView?.text = "备注：$remarkDisplay"
        }

        latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE
        latLineView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeLineView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkLineView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyCheckModeConfigToPreview mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation content=$showProjectContent area=$showProjectArea leader=$showLeader latlng=$showLatLng altitude=$showAltitude remark=$showRemark"
        )
    }

    private fun getSimpleMarkKeyForMode(mode: Int): String {
        // 不同水印id单独保存配置，避免互相覆盖
        return "simple_mark_entry_$mode"
    }

    private fun getLegacySimpleMarkKeysForMode(mode: Int): List<String> {
        val keys = mutableListOf<String>()
        keys.add("simple_mark_style_mode_$mode")

        val category = getCategoryForItem(mode)
        if (category == CATEGORY_PROJECT) {
            val gcKey = getGCMarkKeyForMode(mode)
            val hasGc = !MMKVUtils.getString(gcKey).isNullOrBlank()
            if (hasGc) {
                val templateIndex = getTemplateIndexForItem(mode)
                if (templateIndex != null && templateIndex in 1..6) {
                    keys.add("simple_mark_entry_$templateIndex")
                }
            }
        }
        return keys
    }

    private fun loadSimpleMarkEntryForMode(mode: Int): SimpleMarkRntry? {
        val primaryKey = getSimpleMarkKeyForMode(mode)
        val keyCandidates = mutableListOf(primaryKey).apply {
            addAll(getLegacySimpleMarkKeysForMode(mode))
        }

        for (key in keyCandidates.distinct()) {
            val json = MMKVUtils.getString(key)
            if (json.isNullOrBlank()) {
                continue
            }
            try {
                val entry = GsonTools.fromJson(json, SimpleMarkRntry::class.java)
                if (entry == null) {
                    LogUtil.d(TAG, "loadSimpleMarkEntryForMode parse null key=$key mode=$mode")
                    continue
                }

                val templateIndex = getTemplateIndexForItem(mode)
                val isLegacyProjectEntry = getCategoryForItem(mode) == CATEGORY_PROJECT &&
                        templateIndex != null &&
                        entry.id == templateIndex &&
                        entry.week.isBlank()

                val originId = entry.id
                if (isLegacyProjectEntry && entry.id != mode) {
                    // 旧版本工程水印可能以模板序号(1-6)作为 id 保存，这里统一归一为真实 mode(15-20)
                    entry.id = mode
                }

                val accept = entry.id == mode
                if (!accept) {
                    LogUtil.d(
                        TAG,
                        "loadSimpleMarkEntryForMode ignore mismatched entryId=${entry.id} originId=$originId key=$key mode=$mode templateIndex=$templateIndex"
                    )
                    continue
                }

                val normalizedJson = if (originId != entry.id) {
                    GsonTools.toJson(entry)
                } else {
                    json
                }

                if (key != primaryKey || originId != entry.id) {
                    MMKVUtils.put(primaryKey, normalizedJson)
                    LogUtil.d(TAG, "loadSimpleMarkEntryForMode migrate key=$key -> $primaryKey mode=$mode")
                }

                LogUtil.d(TAG, "loadSimpleMarkEntryForMode success mode=$mode key=$key entry=$entry")
                return entry
            } catch (e: Exception) {
                LogUtil.e(TAG, "loadSimpleMarkEntryForMode exception key=$key mode=$mode msg=${e.message}")
                e.printStackTrace()
            }
        }

        LogUtil.d(TAG, "loadSimpleMarkEntryForMode empty keys mode=$mode candidates=$keyCandidates")
        return null
    }

    private fun applySimpleMarkEntryToPreview(mode: Int) {
        val root = llPreviewWatermark ?: return
        val entry = loadSimpleMarkEntryForMode(mode)

        // 天气优先使用该水印模式保存的数据；没有则使用首页缓存的 WEATHER_INFO
        applyWeatherToPreview(mode, root, entry)

        if (entry == null) {
            LogUtil.d(TAG, "applySimpleMarkEntryToPreview no entry, only apply weather mode=$mode")
            if (mode == 23) {
                applyPropertyMode23ConfigToPreview(root)
            }
            if (mode == 21 || mode == 22) {
                val prefix = "watermark_${mode}_"
                val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
                val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
                // mode=21：初始条目不默认展示天气（仅在用户打开开关后展示）
                val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", false)
                val showLocation = MMKVUtils.getBoolean("${prefix}show_location", mode == 22)
                val showRemarkToggle = MMKVUtils.getBoolean("${prefix}show_remark", mode == 22)

                val headerTitleView =
                    root.findViewById<TextView>(R.id.tvHeaderTitle) ?: root.findViewById<TextView>(R.id.tv_ti)
                headerTitleView?.visibility = if (mode == 22 || showTitle) View.VISIBLE else View.GONE

                val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
                val timeRow = timeView?.parent as? View
                if (timeRow != null) {
                    timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
                } else {
                    timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
                    root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility =
                        if (showShootTime) View.VISIBLE else View.GONE
                    root.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                        if (showShootTime) View.VISIBLE else View.GONE
                }

                val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
                weatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE

                val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
                locationView?.visibility = if (showLocation) View.VISIBLE else View.GONE

                // 经纬度/海拔/备注：需要同时控制 ll_other 容器，否则仅切换子项显隐不会生效
                val otherContainer = root.findViewById<View?>(R.id.ll_other)
                val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
                val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
                val showLatToggle = MMKVUtils.getBoolean("${prefix}show_latlng", false)
                val showAltitudeToggle = MMKVUtils.getBoolean("${prefix}show_altitude", false)
                latLngContainer?.visibility = if (showLatToggle) View.VISIBLE else View.GONE
                altitudeContainer?.visibility = if (showAltitudeToggle) View.VISIBLE else View.GONE

                val remarkContainer = root.findViewById<View?>(R.id.ll_bz)
                val remarkView =
                    root.findViewById<TextView>(R.id.tv_bz) ?: root.findViewById<TextView>(R.id.tvPreviewRemark)
                if (mode == 22 && remarkView != null) {
                    // mode=22：部分模板备注为“左侧标题 + 右侧值”的两列布局，值区不能再拼接“备注：”前缀，否则会出现两个备注标题
                    val placeholder = "请输入备注"
                    val raw = remarkView.text?.toString().orEmpty().ifBlank { placeholder }
                    val valueText = stripRemarkPrefixForValue(raw).ifBlank { placeholder }
                    val hasSeparateLabel = (remarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
                    remarkView.text = if (hasSeparateLabel) {
                        wrapTextByCharCount(valueText, maxCharsPerLine = 14, tag = "popup_remark_22_no_entry_value")
                    } else {
                        wrapTextByCharCount("备注：$valueText", maxCharsPerLine = 14, tag = "popup_remark_22_no_entry_line")
                    }
                    LogUtil.d(
                        TAG,
                        "applySimpleMarkEntryToPreview inspect(no entry) mode=22 remark hasSeparateLabel=$hasSeparateLabel raw=$raw value=$valueText viewId=${remarkView.id}"
                    )
                }
                if (remarkContainer != null) {
                    remarkContainer.visibility = if (showRemarkToggle) View.VISIBLE else View.GONE
                } else if (remarkView != null) {
                    remarkView.visibility = if (showRemarkToggle) View.VISIBLE else View.GONE
                }

                val anyExtraVisible = showLatToggle || showAltitudeToggle || showRemarkToggle
                otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

                LogUtil.d(
                    TAG,
                    "applySimpleMarkEntryToPreview property(no entry) mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation latlng=$showLatToggle altitude=$showAltitudeToggle remark=$showRemarkToggle"
                )
            }
            if (mode in 1..14) {
                applyCommonVisibilityConfigToPreview(mode, root)
            }
            return
        }

        val useCustomTime = MMKVUtils.getBoolean("watermark_${mode}_use_custom_time", false)
        if (useCustomTime) {
            val time = entry.time.takeIf { it.isNotBlank() }
            val date = entry.data.takeIf { it.isNotBlank() }
            if (time != null && date != null) {
                applyDateTimeToPreviewRoot(
                    root = root,
                    timeText = time,
                    dateText = date,
                    weekText = entry.week
                )
                LogUtil.d(
                    TAG,
                    "applySimpleMarkEntryToPreview use custom time mode=$mode time=$time date=$date week=${entry.week}"
                )
            }
        }

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        // 兼容两套布局：
        // - 旧版/部分模板：ll_jwd/ll_hb/ll_bz + tv_jw/tv_hb/tv_bz（值区）
        // - 部分物业模板：tvPreviewLatLng/tvPreviewAltitude/tvPreviewRemark（整行）
        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)

        val latLineView = root.findViewById<TextView?>(R.id.tvPreviewLatLng)
        val altitudeLineView = root.findViewById<TextView?>(R.id.tvPreviewAltitude)
        val remarkLineView = root.findViewById<TextView?>(R.id.tvPreviewRemark)

        val modePrefix = "watermark_${mode}_"
        val showLat = MMKVUtils.getBoolean("${modePrefix}show_latlng", entry.isLatShow)
        val showAltitude = MMKVUtils.getBoolean("${modePrefix}show_altitude", entry.isShowElevation)
        val showRemark = MMKVUtils.getBoolean("${modePrefix}show_remark", entry.isShowRemark)

        val latText = entry.lat.trim()
        val altitudeText = entry.elevation.trim()
        val remarkText = entry.remark.trim()

        // 开关打开但没数据时：优先保留布局默认 value 文案（避免被空字符串覆盖）
        if (latText.isNotBlank()) {
            latValueView?.text = latText
        } else if (showLat && latValueView != null && latValueView.text.isNullOrBlank()) {
            latValueView.text = "暂无"
        }
        if (altitudeText.isNotBlank()) {
            altitudeValueView?.text = altitudeText
        } else if (showAltitude && altitudeValueView != null && altitudeValueView.text.isNullOrBlank()) {
            altitudeValueView.text = "0m"
        }
        if (remarkText.isNotBlank()) {
            remarkValueView?.text = wrapTextByCharCount(remarkText, maxCharsPerLine = 14, tag = "popup_remark")
        } else if (showRemark && remarkValueView != null && remarkValueView.text.isNullOrBlank()) {
            remarkValueView.text = "点击添加"
        }

        if (latLineView != null) {
            if (latText.isNotBlank()) {
                latLineView.text = "经纬度：$latText"
            } else if (latLineView.text.isNullOrBlank()) {
                latLineView.text = "经纬度："
            }
        }
        if (altitudeLineView != null) {
            if (altitudeText.isNotBlank()) {
                altitudeLineView.text = "海拔：$altitudeText"
            } else if (altitudeLineView.text.isNullOrBlank()) {
                altitudeLineView.text = "海拔："
            }
        }
        if (remarkLineView != null) {
            if (remarkText.isNotBlank()) {
                val normalized = when {
                    remarkText.startsWith("备注：") -> remarkText
                    remarkText.startsWith("备注:") -> remarkText.replaceFirst("备注:", "备注：")
                    else -> "备注：$remarkText"
                }
                remarkLineView.text =
                    wrapTextByCharCount(normalized, maxCharsPerLine = 14, tag = "popup_remark_line")
            } else if (remarkLineView.text.isNullOrBlank()) {
                remarkLineView.text = "备注："
            }
        }

        latLngContainer?.visibility = if (showLat) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        latLineView?.visibility = if (showLat) View.VISIBLE else View.GONE
        altitudeLineView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkLineView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLat || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        // 对于工程记录类水印，从 GCMarkEntry 中恢复工程字段到预览
        val category = getCategoryForItem(mode)
        if (category == CATEGORY_PROJECT) {
            val prefix = "watermark_${mode}_"
            val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
            val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
            val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", true)
            val showLocation = MMKVUtils.getBoolean("${prefix}show_location", true)

            val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle)
            val savedTitle = MMKVUtils.getString("${prefix}title")?.takeIf { it.isNotBlank() }
            if (headerTitleView != null) {
                if (savedTitle != null) {
                    headerTitleView.text = wrapTextByCharCount(savedTitle, maxCharsPerLine = 12, tag = "popup_project_title")
                }
                headerTitleView.visibility = if (showTitle) View.VISIBLE else View.GONE
            }

            val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
            val timeRow = timeView?.parent as? View
            if (timeRow != null) {
                timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
            } else {
                timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
                root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility =
                    if (showShootTime) View.VISIBLE else View.GONE
                root.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                    if (showShootTime) View.VISIBLE else View.GONE
            }

            val weatherView =
                root.findViewById<TextView>(R.id.tvPreviewWeather) ?: root.findViewById<TextView>(R.id.tvPreviewExtra)
            val weatherRow = weatherView?.parent as? View
            if (weatherRow != null) {
                weatherRow.visibility = if (showWeather) View.VISIBLE else View.GONE
            } else {
                weatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE
            }

            val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
            val locationRow = locationView?.parent as? View
            if (locationRow != null) {
                locationRow.visibility = if (showLocation) View.VISIBLE else View.GONE
            } else {
                locationView?.visibility = if (showLocation) View.VISIBLE else View.GONE
            }

            applyGCMarkEntryToPreview(mode, root)
        }

        // 对于 21 号物业巡检水印，问题描述字段（tvPreviewProblem）展示 entry.remark
        if (mode == 21) {
            val tvExtra = root.findViewById<TextView?>(R.id.tvPreviewProblem)
            if (tvExtra != null) {
                val remark = entry.remark.trim()
                if (remark.isNotBlank()) {
                    tvExtra.text = formatLabeledValueForPreview(
                        label = "问题描述：",
                        value = remark,
                        maxCharsPerLine = 14,
                        tag = "popup_problem"
                    )
                    LogUtil.d(TAG, "applySimpleMarkEntryToPreview mode=21 override tvPreviewExtra with remark=$remark")
                }
            }
        }

        // 21/22 号物业巡检水印：支持“开关”控制显隐，并从 watermark_xx_ 前缀恢复巡检字段
        if (mode == 21 || mode == 22) {
            val prefix = "watermark_${mode}_"
            val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
            val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
            // mode=21：初始条目不默认展示天气（仅在用户打开开关后展示）
            val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", false)
            val showLocation = MMKVUtils.getBoolean("${prefix}show_location", mode == 22)
            val showRemarkToggle = MMKVUtils.getBoolean("${prefix}show_remark", mode == 22)

            val enableContent = MMKVUtils.getBoolean("${prefix}enable_project_content", mode == 21)
            val enableArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode == 21)
            val enableLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

            val savedContent = MMKVUtils.getString("${prefix}project_content").orEmpty()
            val savedArea = MMKVUtils.getString("${prefix}project_area").orEmpty()
            val savedLeader = MMKVUtils.getString("${prefix}leader").orEmpty()

            val headerTitleView =
                root.findViewById<TextView>(R.id.tvHeaderTitle) ?: root.findViewById<TextView>(R.id.tv_ti)
            headerTitleView?.visibility = if (mode == 22 || showTitle) View.VISIBLE else View.GONE

            val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
            val timeRow = timeView?.parent as? View
            if (timeRow != null) {
                timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
            } else {
                timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
                root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility =
                    if (showShootTime) View.VISIBLE else View.GONE
                root.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                    if (showShootTime) View.VISIBLE else View.GONE
            }

            val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
            weatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE

            val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
            locationView?.visibility = if (showLocation) View.VISIBLE else View.GONE

            root.findViewById<TextView?>(R.id.tvPreviewContent)?.apply {
                if (savedContent.isNotBlank()) {
                    text = formatLabeledValueForPreview(
                        label = "巡检类型：",
                        value = savedContent,
                        maxCharsPerLine = 14,
                        tag = "popup_inspect_content"
                    )
                }
                visibility = if (enableContent) View.VISIBLE else View.GONE
            }
            root.findViewById<TextView?>(R.id.tvPreviewProblem)?.apply {
                if (savedArea.isNotBlank()) {
                    text = formatLabeledValueForPreview(
                        label = "问题描述：",
                        value = savedArea,
                        maxCharsPerLine = 14,
                        tag = "popup_inspect_problem"
                    )
                }
                visibility = if (enableArea) View.VISIBLE else View.GONE
            }
            (root.findViewById<TextView>(R.id.tvPreviewLeader) ?: root.findViewById<TextView>(R.id.tv_name))?.apply {
                if (savedLeader.isNotBlank()) {
                    text = if (mode == 22) {
                        wrapTextByCharCount(savedLeader.trim(), maxCharsPerLine = 14, tag = "popup_leader_22")
                    } else {
                        formatLabeledValueForPreview(
                            label = "巡检人：",
                            value = savedLeader,
                            maxCharsPerLine = 14,
                            tag = "popup_leader"
                        )
                    }
                }
                visibility = if (enableLeader) View.VISIBLE else View.GONE
            }

            val remarkContainer = root.findViewById<View?>(R.id.ll_bz)
            val remarkView =
                root.findViewById<TextView>(R.id.tv_bz) ?: root.findViewById<TextView>(R.id.tvPreviewRemark)
            if (mode == 22 && remarkView != null) {
                // mode=22：同确认页逻辑，避免两列布局出现重复“备注”前缀
                val placeholder = "请输入备注"
                val raw = entry.remark.ifBlank { placeholder }
                val valueText = stripRemarkPrefixForValue(raw).ifBlank { placeholder }
                val hasSeparateLabel = (remarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
                remarkView.text = if (hasSeparateLabel) {
                    wrapTextByCharCount(valueText, maxCharsPerLine = 14, tag = "popup_remark_22_value")
                } else {
                    wrapTextByCharCount("备注：$valueText", maxCharsPerLine = 14, tag = "popup_remark_22_line")
                }
                LogUtil.d(
                    TAG,
                    "applySimpleMarkEntryToPreview inspect mode=22 remark hasSeparateLabel=$hasSeparateLabel raw=$raw value=$valueText viewId=${remarkView.id}"
                )
            }
            if (remarkContainer != null) {
                remarkContainer.visibility = if (showRemarkToggle) View.VISIBLE else View.GONE
            } else if (remarkView != null) {
                remarkView.visibility = if (showRemarkToggle) View.VISIBLE else View.GONE
            }

            LogUtil.d(
                TAG,
                "applySimpleMarkEntryToPreview property mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation remark=$showRemarkToggle"
            )
        }

        applyStyleToPreviewRoot(root, entry)
        if (mode in 1..14) {
            applyCommonVisibilityConfigToPreview(mode, root)
        }

        LogUtil.d(
            TAG,
            "applySimpleMarkEntryToPreview mode=$mode showLat=$showLat showAltitude=$showAltitude showRemark=$showRemark weight=${entry.weight} colorS=${entry.colorS}"
        )

        if (mode == 23) {
            applyPropertyMode23ConfigToPreview(root)
        }
    }

    private fun applyCommonVisibilityConfigToPreview(mode: Int, root: View) {
        if (mode !in 1..14) {
            return
        }
        val prefix = "watermark_${mode}_"
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val defaultShowWeather = mode != 12 && mode != 13
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", true)

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val dateView = root.findViewById<TextView?>(R.id.tvPreviewDate)
        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)
        val timeRow = timeView?.parent as? View
        val timeRowGroup = timeRow as? ViewGroup

        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
        val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)
        val weatherCarrier = weatherView ?: extraView

        if (showShootTime) {
            timeRow?.visibility = View.VISIBLE
            timeView?.visibility = View.VISIBLE
            dateView?.visibility = View.VISIBLE
            weekView?.visibility = View.VISIBLE
            // 兼容：如果之前为了隐藏时间把分隔线隐藏了，这里尝试恢复
            if (timeRowGroup != null && timeView != null) {
                val index = timeRowGroup.indexOfChild(timeView)
                if (index >= 0 && index + 1 < timeRowGroup.childCount) {
                    val maybeDivider = timeRowGroup.getChildAt(index + 1)
                    if (maybeDivider !is TextView && maybeDivider !is ViewGroup) {
                        maybeDivider.visibility = View.VISIBLE
                    }
                }
            }
        } else {
            timeView?.visibility = View.GONE
            dateView?.visibility = View.GONE
            weekView?.visibility = View.GONE
            // 尝试隐藏时间右侧的分隔线（多数模板 time 后会有一个无 id 的 View）
            if (timeRowGroup != null && timeView != null) {
                val index = timeRowGroup.indexOfChild(timeView)
                if (index >= 0 && index + 1 < timeRowGroup.childCount) {
                    val maybeDivider = timeRowGroup.getChildAt(index + 1)
                    if (maybeDivider !is TextView && maybeDivider !is ViewGroup) {
                        maybeDivider.visibility = View.GONE
                    }
                }
            }

            if (timeRow != null && timeRow != root) {
                val weatherInsideTimeRow =
                    weatherCarrier != null && timeRowGroup != null && isDescendant(weatherCarrier, timeRowGroup)
                if (!weatherInsideTimeRow || !showWeather) {
                    timeRow.visibility = View.GONE
                } else {
                    timeRow.visibility = View.VISIBLE
                }
            }
        }

        if (showWeather) {
            weatherCarrier?.visibility = View.VISIBLE
        } else {
            weatherView?.visibility = View.GONE
            extraView?.visibility = View.GONE
        }

        val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
        val locationIconView = root.findViewById<View?>(R.id.ivPreviewLocationIcon)
        val locationRow = locationView?.parent as? View ?: locationIconView?.parent as? View
        if (showLocation) {
            locationRow?.visibility = View.VISIBLE
            locationIconView?.visibility = View.VISIBLE
            locationView?.visibility = View.VISIBLE
        } else {
            locationView?.visibility = View.GONE
            locationIconView?.visibility = View.GONE
            locationRow?.visibility = View.GONE
        }

        LogUtil.d(
            TAG,
            "applyCommonVisibilityConfigToPreview mode=$mode time=$showShootTime weather=$showWeather location=$showLocation"
        )
    }

    private fun isDescendant(child: View, ancestor: ViewGroup): Boolean {
        var parent = child.parent
        while (parent is View) {
            if (parent == ancestor) {
                return true
            }
            parent = parent.parent
        }
        return false
    }

    private fun applyPropertyMode23ConfigToPreview(root: View) {
        val mode = 23
        val prefix = "watermark_${mode}_"

        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", false)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", false)
        val showLatLng = MMKVUtils.getBoolean("${prefix}show_latlng", false)
        val showAltitude = MMKVUtils.getBoolean("${prefix}show_altitude", false)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", false)

        val titleValue = MMKVUtils.getString("${prefix}title_value").orEmpty()
        val repairPersonValue = MMKVUtils.getString("${prefix}repair_person").orEmpty()
        val repairProjectValue = MMKVUtils.getString("${prefix}repair_project").orEmpty()
        val propertyUnitValue = MMKVUtils.getString("${prefix}property_unit").orEmpty()

        val repairContentValue = MMKVUtils.getString("${prefix}repair_content").orEmpty()
        val repairLocationValue = MMKVUtils.getString("${prefix}repair_location").orEmpty()
        val communityNameValue = MMKVUtils.getString("${prefix}community_name").orEmpty()
        val buildingInfoValue = MMKVUtils.getString("${prefix}building_info").orEmpty()

        val enableRepairPerson = MMKVUtils.getBoolean("${prefix}enable_repair_person", true)
        val enableRepairProject = MMKVUtils.getBoolean("${prefix}enable_repair_project", true)
        val enablePropertyUnit = MMKVUtils.getBoolean("${prefix}enable_property_unit", true)
        val enableRepairContent = MMKVUtils.getBoolean("${prefix}enable_repair_content", false)
        val enableRepairLocation = MMKVUtils.getBoolean("${prefix}enable_repair_location", false)
        val enableCommunityName = MMKVUtils.getBoolean("${prefix}enable_community_name", false)
        val enableBuildingInfo = MMKVUtils.getBoolean("${prefix}enable_building_info", false)

        root.findViewById<TextView?>(R.id.tvHeaderTitle)?.apply {
            if (titleValue.isNotBlank()) {
                text = wrapTextByCharCount(titleValue, maxCharsPerLine = 12, tag = "popup_title_23")
            }
            visibility = if (showTitle) View.VISIBLE else View.GONE
        }

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val dateView = root.findViewById<TextView?>(R.id.tvPreviewDate)
        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)
        val timeRow = timeView?.parent as? View
        val timeRowGroup = timeRow as? ViewGroup
        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
        val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)
        val weatherCarrier = weatherView ?: extraView

        if (showShootTime) {
            timeRow?.visibility = View.VISIBLE
            timeView?.visibility = View.VISIBLE
            dateView?.visibility = View.VISIBLE
            weekView?.visibility = View.VISIBLE
            if (timeRowGroup != null && timeView != null) {
                val index = timeRowGroup.indexOfChild(timeView)
                if (index >= 0 && index + 1 < timeRowGroup.childCount) {
                    val maybeDivider = timeRowGroup.getChildAt(index + 1)
                    if (maybeDivider !is TextView && maybeDivider !is ViewGroup) {
                        maybeDivider.visibility = View.VISIBLE
                    }
                }
            }
        } else {
            timeView?.visibility = View.GONE
            dateView?.visibility = View.GONE
            weekView?.visibility = View.GONE
            if (timeRowGroup != null && timeView != null) {
                val index = timeRowGroup.indexOfChild(timeView)
                if (index >= 0 && index + 1 < timeRowGroup.childCount) {
                    val maybeDivider = timeRowGroup.getChildAt(index + 1)
                    if (maybeDivider !is TextView && maybeDivider !is ViewGroup) {
                        maybeDivider.visibility = View.GONE
                    }
                }
            }
            if (timeRow != null) {
                val weatherInsideTimeRow =
                    weatherCarrier != null && timeRowGroup != null && isDescendant(weatherCarrier, timeRowGroup)
                if (!weatherInsideTimeRow || !showWeather) {
                    timeRow.visibility = View.GONE
                } else {
                    timeRow.visibility = View.VISIBLE
                }
            }
        }

        root.findViewById<TextView?>(R.id.tvPreviewContent)?.apply {
            if (repairPersonValue.isNotBlank()) {
                text = "维修人：${repairPersonValue.trim()}"
            }
            visibility = if (enableRepairPerson) View.VISIBLE else View.GONE
        }

        (root.findViewById<TextView?>(R.id.tvPreviewXm)
            ?: root.findViewById(R.id.tvPreviewExtra)
            ?: root.findViewById(R.id.tvPreviewProblem))?.apply {
            if (repairProjectValue.isNotBlank()) {
                text = formatLabeledValueForPreview(
                    label = "维修内容：",
                    value = repairProjectValue,
                    maxCharsPerLine = 14,
                    tag = "popup_repair_project_23"
                )
            }
            visibility = if (enableRepairProject) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvFootTitle)?.apply {
            if (propertyUnitValue.isNotBlank()) {
                text = formatLabeledValueForPreview(
                    label = "物业单位：",
                    value = propertyUnitValue,
                    maxCharsPerLine = 14,
                    tag = "popup_property_unit_23"
                )
            }
            visibility = if (enablePropertyUnit) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewRepairContent)?.apply {
            if (repairContentValue.isNotBlank()) {
                text = formatLabeledValueForPreview(
                    label = "报修人：",
                    value = repairContentValue,
                    maxCharsPerLine = 14,
                    tag = "popup_repair_content_23"
                )
            }
            visibility = if (enableRepairContent) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewRepairLocation)?.apply {
            if (repairLocationValue.isNotBlank()) {
                text = formatLabeledValueForPreview(
                    label = "维修位置：",
                    value = repairLocationValue,
                    maxCharsPerLine = 14,
                    tag = "popup_repair_location_23"
                )
            }
            visibility = if (enableRepairLocation) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewCommunityName)?.apply {
            if (communityNameValue.isNotBlank()) {
                text = formatLabeledValueForPreview(
                    label = "小区名称：",
                    value = communityNameValue,
                    maxCharsPerLine = 14,
                    tag = "popup_community_23"
                )
            }
            visibility = if (enableCommunityName) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewBuildingInfo)?.apply {
            if (buildingInfoValue.isNotBlank()) {
                text = formatLabeledValueForPreview(
                    label = "楼宇门牌：",
                    value = buildingInfoValue,
                    maxCharsPerLine = 14,
                    tag = "popup_building_23"
                )
            }
            visibility = if (enableBuildingInfo) View.VISIBLE else View.GONE
        }

        val weatherValue = MMKVUtils.getString("${prefix}weather_value").orEmpty()
        root.findViewById<TextView?>(R.id.tvPreviewWeather)?.apply {
            if (weatherValue.isNotBlank()) {
                val normalized = when {
                    weatherValue.startsWith("天气：") -> weatherValue
                    weatherValue.startsWith("天气:") -> weatherValue.replaceFirst("天气:", "天气：")
                    else -> "天气：$weatherValue"
                }
                text = wrapTextByCharCount(normalized, maxCharsPerLine = 14, tag = "popup_weather_23")
            }
            visibility = if (showWeather) View.VISIBLE else View.GONE
        }

        val locationValue = MMKVUtils.getString("${prefix}location_value").orEmpty()
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.apply {
            if (locationValue.isNotBlank()) {
                val normalized = when {
                    locationValue.startsWith("地点：") -> locationValue
                    locationValue.startsWith("地点:") -> locationValue.replaceFirst("地点:", "地点：")
                    else -> "地点：$locationValue"
                }
                text = wrapTextByCharCount(normalized, maxCharsPerLine = 14, tag = "popup_location_23")
            }
            visibility = if (showLocation) View.VISIBLE else View.GONE
        }

        val latLngValue = MMKVUtils.getString("${prefix}latlng_value").orEmpty()
        val altitudeValue = MMKVUtils.getString("${prefix}altitude_value").orEmpty()
        val remarkValue = MMKVUtils.getString("${prefix}remark_value").orEmpty()

        val latValue = latLngValue
            .removePrefix("经纬度：")
            .removePrefix("经纬度:")
            .trim()
            .takeIf { it.isNotBlank() }
        val altitudeDisplayValue = altitudeValue
            .removePrefix("海拔：")
            .removePrefix("海拔:")
            .trim()
            .takeIf { it.isNotBlank() }
        val remarkDisplayValue = remarkValue
            .removePrefix("备注：")
            .removePrefix("备注:")
            .trim()
            .takeIf { it.isNotBlank() && it != "点击添加" && it != "请输入备注" && it != "请输入内容" }

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)
        val hasContainerLayout =
            otherContainer != null || latLngContainer != null || altitudeContainer != null || remarkContainer != null

        val latLineView = root.findViewById<TextView?>(R.id.tvPreviewLatLng)
        val altitudeLineView = root.findViewById<TextView?>(R.id.tvPreviewAltitude)
        val remarkLineView = root.findViewById<TextView?>(R.id.tvPreviewRemark)

        if (hasContainerLayout) {
            if (latValue != null) {
                root.findViewById<TextView?>(R.id.tv_jw)?.text =
                    wrapTextByCharCount(latValue, maxCharsPerLine = 14, tag = "popup_latlng_23_value")
            }
            if (altitudeDisplayValue != null) {
                root.findViewById<TextView?>(R.id.tv_hb)?.text =
                    wrapTextByCharCount(altitudeDisplayValue, maxCharsPerLine = 14, tag = "popup_altitude_23_value")
            }
            if (remarkDisplayValue != null) {
                root.findViewById<TextView?>(R.id.tv_bz)?.text =
                    wrapTextByCharCount(remarkDisplayValue, maxCharsPerLine = 14, tag = "popup_remark_23_value")
            }

            latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
            altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
            remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

            val anyExtraVisible = showLatLng || showAltitude || showRemark
            otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

            latLineView?.visibility = View.GONE
            altitudeLineView?.visibility = View.GONE
            remarkLineView?.visibility = View.GONE
        } else {
            latLineView?.apply {
                if (latValue != null) {
                    text = wrapTextByCharCount("经纬度：$latValue", maxCharsPerLine = 14, tag = "popup_latlng_23")
                }
                visibility = if (showLatLng) View.VISIBLE else View.GONE
            }
            altitudeLineView?.apply {
                if (altitudeDisplayValue != null) {
                    text = wrapTextByCharCount("海拔：$altitudeDisplayValue", maxCharsPerLine = 14, tag = "popup_altitude_23")
                }
                visibility = if (showAltitude) View.VISIBLE else View.GONE
            }
            remarkLineView?.apply {
                if (remarkDisplayValue != null) {
                    text = wrapTextByCharCount("备注：$remarkDisplayValue", maxCharsPerLine = 14, tag = "popup_remark_23")
                }
                visibility = if (showRemark) View.VISIBLE else View.GONE
            }
        }

        LogUtil.d(
            TAG,
            "applyPropertyMode23ConfigToPreview title=$showTitle time=$showShootTime repairPerson=$enableRepairPerson repairProject=$enableRepairProject propertyUnit=$enablePropertyUnit " +
                    "weather=$showWeather location=$showLocation latLng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "repairContent=$enableRepairContent repairLocation=$enableRepairLocation communityName=$enableCommunityName buildingInfo=$enableBuildingInfo"
        )
    }

    private fun applyWeatherToPreview(mode: Int, root: View, entry: SimpleMarkRntry?) {
        val cachedWeather = getCachedWeatherText()
        val prefix = "watermark_${mode}_"
        val savedWeather = entry?.weather?.trim()?.takeIf { it.isNotBlank() }
        val configWeatherCustom = MMKVUtils.getBoolean("${prefix}weather_custom", false)
        val configWeatherValue = MMKVUtils.getString("${prefix}weather_value").orEmpty().trim()
        val configWeather =
            if (configWeatherCustom && configWeatherValue.isNotBlank()) configWeatherValue else null

        val rawWeatherText = when {
            !savedWeather.isNullOrBlank() -> savedWeather
            !configWeather.isNullOrBlank() -> configWeather
            else -> cachedWeather
        }
        val weatherSource = when {
            !savedWeather.isNullOrBlank() -> "entry"
            !configWeather.isNullOrBlank() -> "config_custom"
            else -> "cached"
        }
        val weatherText = rawWeatherText
            .removePrefix("天气：")
            .removePrefix("天气:")
            .trim()
            .ifBlank { cachedWeather }

        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
        if (weatherView != null) {
            weatherView.text = wrapTextByCharCount("天气： $weatherText", maxCharsPerLine = 14, tag = "popup_weather")
            weatherView.visibility = View.VISIBLE
            LogUtil.d(TAG, "applyWeatherToPreview mode=$mode use tvPreviewWeather source=$weatherSource weather=$weatherText")
            return
        }

        val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)
        val category = getCategoryForItem(mode)
        val shouldApplyToExtra = when {
            mode == 21 -> false
            category == CATEGORY_PROPERTY -> false
            extraView == null -> false
            extraView.text?.toString()?.startsWith("施工区域") == true -> false
            else -> true
        }

        if (shouldApplyToExtra) {
            extraView?.text = wrapTextByCharCount(weatherText, maxCharsPerLine = 14, tag = "popup_weather_extra")
            extraView?.visibility = View.VISIBLE
            LogUtil.d(TAG, "applyWeatherToPreview mode=$mode use tvPreviewExtra source=$weatherSource weather=$weatherText category=$category")
        } else {
            LogUtil.d(TAG, "applyWeatherToPreview mode=$mode skip apply weather category=$category hasExtra=${extraView != null}")
        }
    }

    private fun getCachedWeatherText(): String {
        val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
        if (weatherJson.isNullOrBlank()) {
            return "暂无"
        }
        return try {
            val info = GsonTools.fromJson(weatherJson, WeatherInfo::class.java)
            val builder = StringBuilder()
            if (info != null) {
                if (!info.weather.isNullOrBlank()) {
                    builder.append(info.weather)
                }
                if (!info.temperature.isNullOrBlank()) {
                    if (builder.isNotEmpty()) builder.append(" ")
                    builder.append(info.temperature)
                }
            }
            val text = builder.toString()
            if (text.isBlank()) "暂无" else text
        } catch (e: Exception) {
            LogUtil.e(TAG, "getCachedWeatherText parse WEATHER_INFO exception=${e.message}")
            "暂无"
        }
    }

    private fun registerConfigChangedReceiver() {
        if (configChangedReceiver != null) {
            return
        }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context?, intent: Intent?) {
                if (intent == null) return
                if (intent.action != UpdateWatermarkActivity.ACTION_WATERMARK_CONFIG_CHANGED) return

                val mode = intent.getIntExtra(UpdateWatermarkActivity.EXTRA_CHANGED_WATERMARK_MODE, -1)
                LogUtil.d(TAG, "onReceive config changed mode=$mode curMode=$mCurMarkMode isRecent=$isRecentMode")
                if (mode <= 0) {
                    return
                }
                mCurMarkMode = mode
                selectedItemId = mode
                watermarkAdapter.setSelectedId(mode)
                if (isRecentMode) {
                    updateWatermarkList()
                } else {
                    val targetCategory = getCategoryForItem(mode)
                    if (currentCategory != targetCategory) {
                        switchCategory(targetCategory)
                    } else {
                        // 同一分类内编辑配置后，强制刷新预览（switchCategory 会被直接 return）
                        updateWatermarkList()
                    }
                }
            }
        }
        configChangedReceiver = receiver
        try {
            ContextCompat.registerReceiver(
                context,
                receiver,
                IntentFilter(UpdateWatermarkActivity.ACTION_WATERMARK_CONFIG_CHANGED),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            LogUtil.d(TAG, "registerConfigChangedReceiver success")
        } catch (e: Exception) {
            LogUtil.e(TAG, "registerConfigChangedReceiver exception=${e.message}")
        }
    }

    private fun unregisterConfigChangedReceiver() {
        val receiver = configChangedReceiver ?: return
        try {
            context.unregisterReceiver(receiver)
            LogUtil.d(TAG, "unregisterConfigChangedReceiver success")
        } catch (e: Exception) {
            LogUtil.e(TAG, "unregisterConfigChangedReceiver exception=${e.message}")
        } finally {
            configChangedReceiver = null
        }
    }

    private fun getGCMarkKeyForMode(mode: Int): String {
        return "gc_mark_entry_$mode"
    }

    private fun applyGCMarkEntryToPreview(mode: Int, root: View) {
        val key = getGCMarkKeyForMode(mode)
        val json = MMKVUtils.getString(key)
        val prefix = "watermark_${mode}_"
        val enableContent = MMKVUtils.getBoolean("${prefix}enable_project_content", true)
        val enableArea = MMKVUtils.getBoolean("${prefix}enable_project_area", false)
        val enableLeader = MMKVUtils.getBoolean("${prefix}enable_leader", false)
        val enableSupervisor = MMKVUtils.getBoolean("${prefix}enable_supervisor", false)
        val enableBuildUnit = MMKVUtils.getBoolean("${prefix}enable_build_unit", false)
        val enableMonitorUnit = MMKVUtils.getBoolean("${prefix}enable_monitor_unit", false)
        val enableDesignUnit = MMKVUtils.getBoolean("${prefix}enable_design_unit", false)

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

        val entry: GCMarkEntry? = try {
            if (json.isNullOrBlank()) {
                LogUtil.d(TAG, "applyGCMarkEntryToPreview empty key=$key")
                null
            } else {
                val parsed = GsonTools.fromJson(json, GCMarkEntry::class.java)
                if (parsed == null) {
                    LogUtil.d(TAG, "applyGCMarkEntryToPreview parse null key=$key")
                }
                parsed
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "applyGCMarkEntryToPreview parse exception=${e.message}")
            null
        }

        val contentValue =
            entry?.sgConten?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}project_content")
                .orEmpty()
        if (contentValue.isNotBlank()) {
            contentView?.text = formatLabeledValueForPreview(
                label = "施工内容：",
                value = contentValue,
                maxCharsPerLine = 14,
                tag = "popup_gc_content"
            )
        }
        contentView?.visibility = if (enableContent) View.VISIBLE else View.GONE

        val areaValue =
            entry?.sgArea?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}project_area").orEmpty()
        if (areaValue.isNotBlank()) {
            areaView?.text = formatLabeledValueForPreview(
                label = "施工区域：",
                value = areaValue,
                maxCharsPerLine = 14,
                tag = "popup_gc_area"
            )
        }
        areaView?.visibility = if (enableArea) View.VISIBLE else View.GONE

        val leaderValue =
            entry?.leader?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}leader").orEmpty()
        if (leaderValue.isNotBlank()) {
            leaderView?.text = formatLabeledValueForPreview(
                label = "施工负责人：",
                value = leaderValue,
                maxCharsPerLine = 14,
                tag = "popup_gc_leader"
            )
        }
        leaderView?.visibility = if (enableLeader) View.VISIBLE else View.GONE

        val supervisorValue =
            entry?.supervisor?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}supervisor").orEmpty()
        if (supervisorValue.isNotBlank()) {
            supervisorView?.text = formatLabeledValueForPreview(
                label = "监理负责人：",
                value = supervisorValue,
                maxCharsPerLine = 14,
                tag = "popup_gc_supervisor"
            )
        }
        supervisorView?.visibility = if (enableSupervisor) View.VISIBLE else View.GONE

        val buildUnitValue =
            entry?.buildUnit?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}build_unit").orEmpty()
        if (buildUnitValue.isNotBlank()) {
            buildUnitView?.text = formatLabeledValueForPreview(
                label = "建设单位：",
                value = buildUnitValue,
                maxCharsPerLine = 14,
                tag = "popup_gc_build_unit"
            )
        }
        buildUnitView?.visibility = if (enableBuildUnit) View.VISIBLE else View.GONE

        val monitorUnitValue =
            entry?.monitorUnit?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}monitor_unit").orEmpty()
        if (monitorUnitValue.isNotBlank()) {
            monitorUnitView?.text = formatLabeledValueForPreview(
                label = "监理单位：",
                value = monitorUnitValue,
                maxCharsPerLine = 14,
                tag = "popup_gc_monitor_unit"
            )
        }
        monitorUnitView?.visibility = if (enableMonitorUnit) View.VISIBLE else View.GONE

        val designUnitValue =
            entry?.designUnit?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}design_unit").orEmpty()
        if (designUnitValue.isNotBlank()) {
            designUnitView?.text = formatLabeledValueForPreview(
                label = "设计单位：",
                value = designUnitValue,
                maxCharsPerLine = 14,
                tag = "popup_gc_design_unit"
            )
        }
        designUnitView?.visibility = if (enableDesignUnit) View.VISIBLE else View.GONE

        LogUtil.d(TAG, "applyGCMarkEntryToPreview mode=$mode enableContent=$enableContent enableArea=$enableArea enableLeader=$enableLeader")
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
                    // 预览弹窗本身可横向滚动，避免因内容变化触发限宽导致预览缩放抖动
                    limitToScreenWidth = false,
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

    private fun formatLabeledValueForPreview(
        label: String,
        value: String,
        maxCharsPerLine: Int,
        tag: String
    ): String {
        val trimmed = value.trim()
        if (trimmed.isBlank()) {
            return label
        }
        val full = "$label$trimmed"
        return wrapTextByCharCount(full, maxCharsPerLine = maxCharsPerLine, tag = tag, maxLines = 2)
    }

    private fun stripRemarkPrefixForValue(raw: String): String {
        return raw.trimStart()
            .removePrefix("备注：")
            .removePrefix("备注:")
            .removePrefix("备   注：")
            .removePrefix("备   注:")
            .removePrefix("备 注：")
            .removePrefix("备 注:")
            .trimStart()
    }

    private fun wrapTextByCharCount(
        text: String,
        maxCharsPerLine: Int,
        tag: String,
        maxLines: Int = 2
    ): String {
        if (text.isBlank()) return text
        if (maxCharsPerLine <= 0) return text.trim()
        if (maxLines <= 0) return ""

        val src = text.trim()
        val out = StringBuilder(src.length + 8)
        var currentLineCharCount = 0
        var currentLine = 1
        var insertedNewLineCount = 0
        var truncated = false

        var index = 0
        while (index < src.length) {
            val ch = src[index]
            if (ch == '\n') {
                if (currentLine >= maxLines) {
                    truncated = hasRemainingNonWhitespace(src, startIndex = index + 1)
                    break
                }
                out.append('\n')
                currentLine++
                currentLineCharCount = 0
                index++
                continue
            }

            if (currentLineCharCount == maxCharsPerLine) {
                if (currentLine >= maxLines) {
                    truncated = hasRemainingNonWhitespace(src, startIndex = index)
                    break
                }
                out.append('\n')
                insertedNewLineCount++
                currentLine++
                currentLineCharCount = 0
            }

            out.append(ch)
            currentLineCharCount++
            index++
        }

        var result = out.toString().trimEnd()
        if (truncated) {
            result = appendEllipsis(result, maxCharsPerLine)
        }

        if (insertedNewLineCount > 0 || truncated) {
            LogUtil.d(
                TAG,
                "wrapTextByCharCount tag=$tag inserted=$insertedNewLineCount truncated=$truncated max=$maxCharsPerLine maxLines=$maxLines srcLen=${src.length}"
            )
        }
        return result
    }

    private fun hasRemainingNonWhitespace(src: String, startIndex: Int): Boolean {
        if (startIndex >= src.length) {
            return false
        }
        for (i in startIndex until src.length) {
            if (!src[i].isWhitespace()) {
                return true
            }
        }
        return false
    }

    private fun appendEllipsis(text: String, maxCharsPerLine: Int): String {
        val trimmed = text.trimEnd()
        if (trimmed.isBlank()) return trimmed
        if (trimmed.endsWith('…')) return trimmed

        val lastNewlineIndex = trimmed.lastIndexOf('\n')
        val lastLineLength =
            if (lastNewlineIndex >= 0) trimmed.length - lastNewlineIndex - 1 else trimmed.length
        val normalizedMax = maxCharsPerLine.coerceAtLeast(1)

        return if (lastLineLength >= normalizedMax) {
            trimmed.dropLast(1) + '…'
        } else {
            trimmed + '…'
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
        val selectedColor = ContextCompat.getColor(context, R.color.color_333333)
        val normalColor = ContextCompat.getColor(context, R.color.color_999999)
        tvTabAll.setTextColor(if (selectedAll) selectedColor else normalColor)
        tvTabRecent.setTextColor(if (selectedAll) normalColor else selectedColor)
        tvTabAll.typeface = if (selectedAll) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
        tvTabRecent.typeface = if (selectedAll) Typeface.DEFAULT else Typeface.DEFAULT_BOLD

        // 切换全部分类 tab 的可见性
        val llCategoryTabs = findViewById<View>(R.id.llCategoryTabs)
        llCategoryTabs.visibility = if (selectedAll) View.VISIBLE else View.GONE

        LogUtil.d(TAG, "updateTopTab selectedAll=$selectedAll isRecentMode=$isRecentMode")
        updateWatermarkList()
    }

    private fun applyCategoryTabStyle(
        view: TextView,
        isSelected: Boolean,
        selectedColor: Int,
        normalColor: Int
    ) {
        view.setTextColor(if (isSelected) selectedColor else normalColor)
        view.setBackgroundResource(
            if (isSelected) R.drawable.bg_watermark_category_selected
            else R.drawable.bg_watermark_category_unselected
        )
        view.typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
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
