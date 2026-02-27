package com.hfgqzl.jrmfsyxjdk.splash

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityCreameResultBinding
import com.hfgqzl.jrmfsyxjdk.entry.WeatherInfo
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.GCMarkEntry
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.SimpleMarkRntry
import com.hfgqzl.jrmfsyxjdk.pop.WarmTipPopup
import com.hfgqzl.jrmfsyxjdk.pop.WatermarkListPopup
import com.hfgqzl.jrmfsyxjdk.utils.DataUtils
import com.hfgqzl.jrmfsyxjdk.utils.SpContent
import com.hfgqzl.jrmfsyxjdk.utils.ToolUtils
import com.lxj.xpopup.XPopup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class CreameResultActivity : BaseActivity<ActivityCreameResultBinding>() {

    companion object {
        private const val TAG = "CreameResultActivity"

        const val EXTRA_IMAGE_PATH = "extra_image_path"
        const val EXTRA_WATERMARK_MODE = "extra_watermark_mode"
        const val EXTRA_WATERMARK_VISIBLE = "extra_watermark_visible"
        const val EXTRA_PREVIEW_TIME = "extra_preview_time"
        const val EXTRA_PREVIEW_DATE = "extra_preview_date"
        const val EXTRA_PREVIEW_LOCATION = "extra_preview_location"
        const val EXTRA_PREVIEW_EXTRA = "extra_preview_extra"
        const val EXTRA_CAPTURE_ROTATION = "extra_capture_rotation"
    }

    private var originalImagePath: String = ""
    private var currentWatermarkMode: Int = 1
    private var isWatermarkVisible: Boolean = true
    private var captureRotation: Int = 0

    private var previewTime: String = ""
    private var previewDate: String = ""
    private var previewLocation: String = ""
    private var previewExtra: String = ""

    private var currentWatermarkScaleForExport: Float = 1.0f
    private var watermarkRootView: View? = null
    private var saving: Boolean = false

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initData() {
        val loaded = loadFromIntent()
        if (!loaded) {
            return
        }
        loadPreviewImage()
        applyWatermarkToPreview(currentWatermarkMode)
        binding.flWatermarkContainer.visibility = if (isWatermarkVisible) View.VISIBLE else View.GONE
    }

    override fun initView() {
        binding.ivBack.setOnClickListener { showExitConfirm() }
    }

    override fun observeData() {
    }

    override fun setListeners() {
        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    showExitConfirm()
                }
            }
        )

        binding.llActionWatermark.setOnClickListener {
            if (saving) {
                return@setOnClickListener
            }
            showWatermarkPopup()
        }

        binding.flWatermarkContainer.setOnClickListener {
            if (saving) {
                return@setOnClickListener
            }
            showWatermarkPopup()
        }

        binding.flActionDownload.setOnClickListener {
            saveCurrentImage()
        }

        binding.llActionRetake.setOnClickListener {
            finishWithoutSaving()
        }
    }

    override fun showLoading() {
    }

    private fun loadFromIntent(): Boolean {
        originalImagePath = intent.getStringExtra(EXTRA_IMAGE_PATH).orEmpty()
        currentWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, 1)
        isWatermarkVisible = intent.getBooleanExtra(EXTRA_WATERMARK_VISIBLE, true)
        previewTime = intent.getStringExtra(EXTRA_PREVIEW_TIME).orEmpty()
        previewDate = intent.getStringExtra(EXTRA_PREVIEW_DATE).orEmpty()
        previewLocation = intent.getStringExtra(EXTRA_PREVIEW_LOCATION).orEmpty()
        previewExtra = intent.getStringExtra(EXTRA_PREVIEW_EXTRA).orEmpty()
        captureRotation = intent.getIntExtra(EXTRA_CAPTURE_ROTATION, 0)

        LogUtil.d(
            TAG,
            "loadFromIntent path=$originalImagePath mode=$currentWatermarkMode visible=$isWatermarkVisible rotation=$captureRotation time=$previewTime date=$previewDate location=$previewLocation extra=$previewExtra"
        )

        if (originalImagePath.isBlank()) {
            Toast.makeText(this, "图片路径为空", Toast.LENGTH_SHORT).show()
            finish()
            return false
        }
        val file = File(originalImagePath)
        if (!file.exists()) {
            Toast.makeText(this, "图片文件不存在", Toast.LENGTH_SHORT).show()
            finish()
            return false
        }
        return true
    }

    private fun loadPreviewImage() {
        Glide.with(this)
            .load(File(originalImagePath))
            .into(binding.ivPreview)
    }

    private fun showExitConfirm() {
        if (saving) {
            return
        }
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "退出后将不会保存当前照片",
                    cancelText = "取消",
                    confirmText = "退出",
                    onCancel = {
                    },
                    onConfirm = {
                        finishWithoutSaving()
                    }
                )
            )
            .show()
    }

    private fun finishWithoutSaving() {
        if (saving) {
            return
        }
        deleteTempFileSafely(originalImagePath)
        setResult(Activity.RESULT_CANCELED)
        finish()
    }

    private fun deleteTempFileSafely(path: String) {
        if (path.isBlank()) return
        try {
            val file = File(path)
            if (file.exists()) {
                val deleted = file.delete()
                LogUtil.d(TAG, "deleteTempFileSafely path=$path deleted=$deleted")
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "deleteTempFileSafely exception=${e.message}")
        }
    }

    private fun showWatermarkPopup() {
        val popup = WatermarkListPopup(
            this,
            currentWatermarkMode,
            isWatermarkVisible,
            previewTime,
            previewDate,
            previewLocation,
            previewExtra,
            useBenchmark = false
        )
        popup.setOnItemClickListener { mode ->
            LogUtil.d(TAG, "WatermarkListPopup onItemClick mode=$mode")
            currentWatermarkMode = mode
            applyWatermarkToPreview(mode)
        }
        popup.setOnWatermarkStatusChangeListener { isShow ->
            LogUtil.d(TAG, "WatermarkListPopup onWatermarkStatusChange isShow=$isShow")
            isWatermarkVisible = isShow
            binding.flWatermarkContainer.visibility = if (isShow) View.VISIBLE else View.GONE
        }
        XPopup.Builder(this)
            .isDestroyOnDismiss(true)
            .asCustom(popup)
            .show()
    }

    private fun applyWatermarkToPreview(mode: Int) {
        val layoutResId = getLayoutResIdForMode(mode)
        LogUtil.d(TAG, "applyWatermarkToPreview mode=$mode layoutResId=$layoutResId")

        binding.flWatermarkContainer.removeAllViews()
        val root = View.inflate(this, layoutResId, null)
        val lp = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
        }
        binding.flWatermarkContainer.addView(root, lp)
        watermarkRootView = root

        root.setOnClickListener {
            if (saving) {
                return@setOnClickListener
            }
            showWatermarkPopup()
        }

        root.findViewById<TextView?>(R.id.tvPreviewTime)?.text = previewTime
        root.findViewById<TextView?>(R.id.tvPreviewDate)?.text = previewDate
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.text = previewLocation
        root.findViewById<TextView?>(R.id.tvPreviewExtra)?.text = previewExtra

        applySimpleMarkEntryToPreview(mode, root)
    }

    private fun getLayoutResIdForMode(mode: Int): Int {
        return when (mode) {
            1 -> R.layout.layout_watermark_1
            2 -> R.layout.layout_watermark_2
            3 -> R.layout.layout_watermark_3
            4 -> R.layout.layout_watermark_4
            5 -> R.layout.layout_watermark_5
            6 -> R.layout.layout_watermark_6
            7 -> R.layout.layout_watermark_7
            8 -> R.layout.layout_watermark_8
            9 -> R.layout.layout_watermark_1_1
            10 -> R.layout.layout_watermark_1_2
            11 -> R.layout.layout_watermark_1_3
            12 -> R.layout.layout_watermark_1_4
            13 -> R.layout.layout_watermark_1_5
            14 -> R.layout.layout_watermark_1_6
            15 -> R.layout.layout_watermark_2_1
            16 -> R.layout.layout_watermark_2_2
            17 -> R.layout.layout_watermark_2_3
            18 -> R.layout.layout_watermark_2_4
            19 -> R.layout.layout_watermark_2_5
            20 -> R.layout.layout_watermark_2_6
            21 -> R.layout.layout_watermark_3_1
            22 -> R.layout.layout_watermark_3_2
            23 -> R.layout.layout_watermark_3_3
            24 -> R.layout.layout_watermark_3_4
            25 -> R.layout.layout_watermark_3_5
            26 -> R.layout.layout_watermark_3_6
            else -> R.layout.layout_watermark_1
        }
    }

    private fun getCategoryForItem(mode: Int): Int {
        return when (mode) {
            in 1..8 -> 0
            in 9..14 -> 1
            in 15..20 -> 2
            in 21..26 -> 3
            else -> 0
        }
    }

    private fun getTemplateIndexForItem(mode: Int): Int? {
        return when {
            mode in 1..8 -> mode
            mode in 9..14 -> mode - 8
            mode in 15..20 -> mode - 14
            mode in 21..26 -> mode - 20
            else -> null
        }
    }

    private fun getSimpleMarkKeyForMode(mode: Int): String {
        return "simple_mark_entry_$mode"
    }

    private fun getGCMarkKeyForMode(mode: Int): String {
        return "gc_mark_entry_$mode"
    }

    private fun getLegacySimpleMarkKeysForMode(mode: Int): List<String> {
        val keys = mutableListOf<String>()
        keys.add("simple_mark_style_mode_$mode")

        val category = getCategoryForItem(mode)
        if (category == 2) {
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
                val entry = GsonTools.fromJson(json, SimpleMarkRntry::class.java) ?: continue

                val templateIndex = getTemplateIndexForItem(mode)
                val isLegacyProjectEntry = getCategoryForItem(mode) == 2 &&
                        templateIndex != null &&
                        entry.id == templateIndex &&
                        entry.week.isBlank()

                val originId = entry.id
                if (isLegacyProjectEntry && entry.id != mode) {
                    entry.id = mode
                }

                val accept = entry.id == mode
                if (!accept) {
                    continue
                }

                val normalizedJson = if (originId != entry.id) {
                    GsonTools.toJson(entry)
                } else {
                    json
                }

                if (key != primaryKey || originId != entry.id) {
                    MMKVUtils.put(primaryKey, normalizedJson)
                }
                return entry
            } catch (e: Exception) {
                LogUtil.e(TAG, "loadSimpleMarkEntryForMode exception key=$key mode=$mode msg=${e.message}")
            }
        }
        return null
    }

    private fun applySimpleMarkEntryToPreview(mode: Int, root: View) {
        val entry = loadSimpleMarkEntryForMode(mode)
        applyWeatherToPreview(root, entry)

        if (entry == null) {
            LogUtil.d(TAG, "applySimpleMarkEntryToPreview no entry mode=$mode")
            currentWatermarkScaleForExport = 1.0f
            return
        }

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

        // 工程记录类水印：从 GCMarkEntry 中恢复工程字段到预览
        if (getCategoryForItem(mode) == 2) {
            applyGCMarkEntryToPreview(mode, root)
        }

        // 21 号物业巡检水印：问题描述字段使用 remark
        if (mode == 21) {
            val tvExtra = root.findViewById<TextView?>(R.id.tvPreviewProblem)
            if (tvExtra != null) {
                val remark = if (entry.remark.isNotBlank()) entry.remark else "输入问题备注"
                tvExtra.text = "问题描述：$remark"
            }
        }

        applyStyleToPreviewRoot(root, entry)
    }

    private fun applyWeatherToPreview(root: View, entry: SimpleMarkRntry?) {
        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: return
        val weatherText = entry?.weather?.takeIf { it.isNotBlank() } ?: getCachedWeatherText()
        val display = if (weatherText.isBlank()) "暂无" else weatherText
        weatherView.text = if (display.startsWith("天气：")) display else "天气：$display"
        weatherView.visibility = View.VISIBLE
    }

    private fun getCachedWeatherText(): String {
        val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
        if (weatherJson.isNullOrBlank()) {
            return ""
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
            builder.toString()
        } catch (e: Exception) {
            ""
        }
    }

    private fun applyGCMarkEntryToPreview(mode: Int, root: View) {
        val key = getGCMarkKeyForMode(mode)
        val json = MMKVUtils.getString(key)
        if (json.isNullOrBlank()) {
            return
        }
        try {
            val entry = GsonTools.fromJson(json, GCMarkEntry::class.java) ?: return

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
        } catch (e: Exception) {
            LogUtil.e(TAG, "applyGCMarkEntryToPreview exception=${e.message}")
        }
    }

    private fun applyStyleToPreviewRoot(root: View, entry: SimpleMarkRntry) {
        val weightValue = entry.weight
        val colorValue = entry.colorS

        if (!weightValue.isNullOrBlank()) {
            try {
                val progress = weightValue.toInt()
                ToolUtils.applyWatermarkScale(
                    view = root,
                    progress = progress,
                    useBottomLeftPivot = true,
                    useBenchmark = false,
                    logTag = TAG
                )

                val fraction = progress / 100f
                val minScale = 0.8f
                val maxScale = 1.3f
                currentWatermarkScaleForExport = minScale + (maxScale - minScale) * fraction
            } catch (e: Exception) {
                currentWatermarkScaleForExport = 1.0f
            }
        } else {
            currentWatermarkScaleForExport = 1.0f
        }

        if (!colorValue.isNullOrBlank()) {
            try {
                val color = colorValue.toInt()
                setTextColorForAllTextViews(root, color)
            } catch (_: Exception) {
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

    private fun isWatermarkFixedDirection(): Boolean {
        val orientation = MMKVUtils.getString(DataUtils.WATERMARK_DIRECTION).orEmpty()
        return orientation.contains("固定")
    }

    private fun normalizeWatermarkDegrees(degrees: Int): Int {
        return when (degrees) {
            0, 90, 180, 270 -> degrees
            else -> 0
        }
    }

    private fun getWatermarkOffsetKeyX(degrees: Int): String {
        return when (degrees) {
            90 -> DataUtils.WATERMARK_OFFSET_X_90
            180 -> DataUtils.WATERMARK_OFFSET_X_180
            270 -> DataUtils.WATERMARK_OFFSET_X_270
            else -> DataUtils.WATERMARK_OFFSET_X_0
        }
    }

    private fun getWatermarkOffsetKeyY(degrees: Int): String {
        return when (degrees) {
            90 -> DataUtils.WATERMARK_OFFSET_Y_90
            180 -> DataUtils.WATERMARK_OFFSET_Y_180
            270 -> DataUtils.WATERMARK_OFFSET_Y_270
            else -> DataUtils.WATERMARK_OFFSET_Y_0
        }
    }

    private fun getWatermarkOffsetDp(degrees: Int): Pair<Int, Int> {
        val normalized = normalizeWatermarkDegrees(degrees)
        val x = MMKVUtils.getInt(getWatermarkOffsetKeyX(normalized), 0)
        val y = MMKVUtils.getInt(getWatermarkOffsetKeyY(normalized), 0)
        return x to y
    }

    private fun saveCurrentImage() {
        if (saving) {
            return
        }
        if (originalImagePath.isBlank()) {
            Toast.makeText(this, "图片路径为空", Toast.LENGTH_SHORT).show()
            return
        }
        val watermarkView = watermarkRootView
        val containerWidth = binding.flPreviewWatermark.width.takeIf { it > 0 }
            ?: resources.displayMetrics.widthPixels

        val saveOriginalAlso = MMKVUtils.getBoolean(DataUtils.PRESERVE_BASE_IMAGE, false)
        val currentModeSnapshot = currentWatermarkMode
        val watermarkVisibleSnapshot = isWatermarkVisible
        val scaleSnapshot = currentWatermarkScaleForExport
        val rotationSnapshot = captureRotation

        saving = true
        lifecycleScope.launch {
            showLoading()
            val result = withContext(Dispatchers.IO) {
                try {
                    // 先保存原图（可选）
                    if (saveOriginalAlso && watermarkVisibleSnapshot) {
                        ToolUtils.saveImageToGallery(this@CreameResultActivity, originalImagePath)
                    }

                    // 保存最终图：关闭水印时直接保存原图；否则渲染水印后保存
                    val finalSaved = if (!watermarkVisibleSnapshot || watermarkView == null) {
                        ToolUtils.saveImageToGallery(this@CreameResultActivity, originalImagePath)
                    } else {
                        val originalBitmap =
                            BitmapFactory.decodeFile(originalImagePath) ?: return@withContext null

                        val finalBitmap = renderFinalBitmap(
                            originalBitmap = originalBitmap,
                            watermarkView = watermarkView,
                            containerWidth = containerWidth,
                            scaleFactor = scaleSnapshot,
                            captureRotation = rotationSnapshot
                        )

                        val cachePath = ToolUtils.saveBitmapToCache(
                            this@CreameResultActivity,
                            finalBitmap,
                            "Watermark_${System.currentTimeMillis()}.jpg"
                        )
                        try {
                            if (finalBitmap != originalBitmap) {
                                finalBitmap.recycle()
                            }
                        } catch (_: Exception) {
                        }
                        try {
                            originalBitmap.recycle()
                        } catch (_: Exception) {
                        }

                        if (cachePath.isNullOrBlank()) {
                            null
                        } else {
                            val saved = ToolUtils.saveImageToGallery(this@CreameResultActivity, cachePath)
                            deleteTempFileSafely(cachePath)
                            saved
                        }
                    }

                    if (!finalSaved.isNullOrBlank()) {
                        recordRecentWatermark(currentModeSnapshot)
                    }
                    finalSaved
                } catch (e: Exception) {
                    LogUtil.e(TAG, "saveCurrentImage error: ${e.message}")
                    null
                }
            }
            hideLoading()
            saving = false

            if (!result.isNullOrBlank()) {
                Toast.makeText(this@CreameResultActivity, "已保存到相册", Toast.LENGTH_SHORT).show()
                deleteTempFileSafely(originalImagePath)
                setResult(Activity.RESULT_OK)
                finish()
            } else {
                Toast.makeText(this@CreameResultActivity, "保存失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun renderFinalBitmap(
        originalBitmap: Bitmap,
        watermarkView: View,
        containerWidth: Int,
        scaleFactor: Float,
        captureRotation: Int
    ): Bitmap {
        var resultBitmap = originalBitmap

        val followRotation = !isWatermarkFixedDirection()
        val alignRightMain: Boolean
        val alignBottomMain: Boolean
        when (captureRotation) {
            0 -> {
                alignRightMain = false
                alignBottomMain = true
            }

            90 -> {
                alignRightMain = true
                alignBottomMain = true
            }

            180 -> {
                alignRightMain = true
                alignBottomMain = false
            }

            270 -> {
                alignRightMain = false
                alignBottomMain = false
            }

            else -> {
                alignRightMain = false
                alignBottomMain = true
            }
        }
        val finalAlignRightMain = if (followRotation) alignRightMain else false
        val finalAlignBottomMain = if (followRotation) alignBottomMain else true

        val normalizedDegrees =
            normalizeWatermarkDegrees(if (followRotation) captureRotation else 0)
        val (mainOffsetXdp, mainOffsetYdp) = getWatermarkOffsetDp(normalizedDegrees)
        val exportOffsetYdp = if (finalAlignBottomMain) -mainOffsetYdp else mainOffsetYdp
        val watermarkRotation = when (captureRotation) {
            90 -> -90f
            270 -> 90f
            else -> captureRotation.toFloat()
        }

        resultBitmap = ToolUtils.addWatermarkToBitmap(
            originalBitmap = resultBitmap,
            watermarkView = watermarkView,
            containerWidth = containerWidth,
            scaleFactor = scaleFactor,
            rotation = if (followRotation) watermarkRotation else 0f,
            alignRight = finalAlignRightMain,
            alignBottom = finalAlignBottomMain,
            offsetX = mainOffsetXdp.toFloat(),
            offsetY = exportOffsetYdp.toFloat()
        )

        return resultBitmap
    }

    private fun recordRecentWatermark(mode: Int) {
        if (mode <= 0) return

        val recentJson = MMKVUtils.getString(SpContent.RECENT_WATERMARKS)
        val recentList = if (recentJson.isNullOrBlank()) {
            mutableListOf<Int>()
        } else {
            try {
                GsonTools.fromJson(recentJson, Array<Int>::class.java).toMutableList()
            } catch (_: Exception) {
                mutableListOf()
            }
        }

        recentList.remove(mode)
        recentList.add(0, mode)

        if (recentList.size > 10) {
            recentList.removeAt(recentList.size - 1)
        }

        MMKVUtils.put(SpContent.RECENT_WATERMARKS, GsonTools.toJson(recentList))
    }
}
