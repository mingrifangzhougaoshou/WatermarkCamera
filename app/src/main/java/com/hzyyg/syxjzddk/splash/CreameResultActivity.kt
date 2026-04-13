package com.hzyyg.syxjzddk.splash

import android.app.Activity
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.content.Intent
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import android.text.TextUtils
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityCreameResultBinding
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.entry.waterEntry.GCMarkEntry
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
import com.hzyyg.syxjzddk.pop.WarmTipPopup
import com.hzyyg.syxjzddk.pop.WatermarkListPopup
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark1Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark2Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark3Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark4Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark42Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark5Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermarkActivity
import com.hzyyg.syxjzddk.utils.DataUtils
import com.hzyyg.syxjzddk.utils.EnumUtils
import com.hzyyg.syxjzddk.utils.MiniAntiFakeCodeHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.lxj.xpopup.XPopup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import android.graphics.PointF
import android.graphics.RectF
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class CreameResultActivity : BaseActivity<ActivityCreameResultBinding>() {

    companion object {
        private const val TAG = "CreameResultActivity"
        private const val MINI_ANTIFAKE_OFFSET_MAX_DP = 300
        const val EXTRA_IMAGE_PATH = "extra_image_path"
        const val EXTRA_WATERMARK_MODE = "extra_watermark_mode"
        const val EXTRA_WATERMARK_VISIBLE = "extra_watermark_visible"
        const val EXTRA_PREVIEW_TIME = "extra_preview_time"
        const val EXTRA_PREVIEW_DATE = "extra_preview_date"
        const val EXTRA_PREVIEW_LOCATION = "extra_preview_location"
        const val EXTRA_PREVIEW_EXTRA = "extra_preview_extra"
        const val EXTRA_CAPTURE_ROTATION = "extra_capture_rotation"
        const val EXTRA_PREVIEW_RATIO = "extra_preview_ratio"
    }

    private var originalImagePath: String = ""
    private var currentWatermarkMode: Int = 1
    private var isWatermarkVisible: Boolean = true
    private var captureRotation: Int = 0
    private var capturePreviewRatio: EnumUtils.PreviewRatio = EnumUtils.PreviewRatio.RATIO_3_4

    private var previewTime: String = ""
    private var previewDate: String = ""
    private var previewWeek: String = ""
    private var previewLocation: String = ""
    private var previewExtra: String = ""

    private var currentWatermarkScaleForExport: Float = 1.0f
    private var watermarkRootView: View? = null
    private var miniWatermarkContainer: FrameLayout? = null
    private var saving: Boolean = false
    private var hasSaved: Boolean = false

    // 主水印拖拽：与 MainActivity 一致，offsetDp 相对 base translation 保存
    private val watermarkMarginDp = 15f
    private val watermarkAdjustDp = mapOf(
        0 to PointF(0f, 0f),
        90 to PointF(0f, 0f),
        180 to PointF(0f, 0f),
        270 to PointF(0f, 0f)
    )
    private var watermarkTouchSlop: Int = 0
    private var watermarkDragStartRawX: Float = 0f
    private var watermarkDragStartRawY: Float = 0f
    private var watermarkDragStartTransX: Float = 0f
    private var watermarkDragStartTransY: Float = 0f
    private var watermarkDragMoved: Boolean = false
    private var watermarkDragDegrees: Int = 0
    private var watermarkDragBaseTransX: Float = 0f
    private var watermarkDragBaseTransY: Float = 0f
    private var watermarkDragMinTransX: Float = 0f
    private var watermarkDragMaxTransX: Float = 0f
    private var watermarkDragMinTransY: Float = 0f
    private var watermarkDragMaxTransY: Float = 0f

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initData() {
        val loaded = loadFromIntent()
        if (!loaded) {
            return
        }
        applyPreviewRatioToResultContainer()
        loadPreviewImage()
        applyWatermarkToPreview(currentWatermarkMode)
        binding.flWatermarkContainer.visibility = if (isWatermarkVisible) View.VISIBLE else View.GONE
        initMiniWatermarkPreviewFromSettings()
    }

    override fun initView() {
        watermarkTouchSlop = ViewConfiguration.get(this).scaledTouchSlop
        setupSystemBarPlaceholder()
        binding.ivBack.setOnClickListener { showExitConfirm() }

        // 3:4 比例时确认页预览容器高度和拍摄页不同，会导致“保存的 offsetDp”无法复现拖拽到顶的效果。
        // 监听容器尺寸变化，自动按当前容器尺寸重算水印 translation，避免出现“顶不到左上角”。
        binding.flPreviewWatermark.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            val newW = right - left
            val newH = bottom - top
            val oldW = oldRight - oldLeft
            val oldH = oldBottom - oldTop
            if (newW != oldW || newH != oldH) {
                updatePreviewMainWatermarkPosition(captureRotation)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        applyCustomTimeIfNeeded(currentWatermarkMode)
        applyWatermarkToPreview(currentWatermarkMode)
        LogUtil.d(TAG, "onResume refresh watermark preview mode=$currentWatermarkMode")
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

        binding.flActionDownload.setOnClickListener {
            saveCurrentImage()
        }

        binding.llActionRetake.setOnClickListener {
            finishWithoutSaving()
        }
    }

    override fun showLoading() {
    }

    override fun onBackPressed() {
        showExitConfirm()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            showExitConfirm()
            return true
        }
        return super.onKeyDown(keyCode, event)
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
        val ratioName = intent.getStringExtra(EXTRA_PREVIEW_RATIO)

        LogUtil.d(
            TAG,
            "loadFromIntent path=$originalImagePath mode=$currentWatermarkMode visible=$isWatermarkVisible rotation=$captureRotation ratio=$ratioName time=$previewTime date=$previewDate location=$previewLocation extra=$previewExtra"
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

        capturePreviewRatio =
            ratioName?.let { runCatching { EnumUtils.PreviewRatio.valueOf(it) }.getOrNull() }
                ?: guessPreviewRatioFromImage(originalImagePath)
                ?: EnumUtils.PreviewRatio.RATIO_3_4
        return true
    }

    private fun applyPreviewRatioToResultContainer() {
        val (ratioStr, verticalBias) = when (capturePreviewRatio) {
            EnumUtils.PreviewRatio.RATIO_1_1 -> "H,1:1" to 0.5f
            EnumUtils.PreviewRatio.RATIO_3_4 -> "H,3:4" to 1f
            EnumUtils.PreviewRatio.RATIO_9_16 -> "H,9:16" to 0f
        }

        val params =
            binding.flPreviewWatermark.layoutParams as? androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
                ?: return

        val needUpdate = params.dimensionRatio != ratioStr || params.verticalBias != verticalBias
        if (!needUpdate) {
            return
        }

        params.dimensionRatio = ratioStr
        params.verticalBias = verticalBias
        params.bottomToTop = if (capturePreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16) {
            binding.navigationBarPlaceholder.id
        } else {
            binding.bottomPanel.id
        }
        binding.flPreviewWatermark.layoutParams = params

        if (capturePreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16) {
            binding.bottomPanel.setBackgroundColor(Color.TRANSPARENT)
            binding.bottomTopDivider.visibility = View.GONE
        } else {
            binding.bottomPanel.setBackgroundColor(Color.WHITE)
            binding.bottomTopDivider.visibility = View.VISIBLE
        }

        binding.flPreviewWatermark.requestLayout()
        binding.flPreviewWatermark.post {
            updatePreviewMainWatermarkPosition(captureRotation)
        }
    }

    private fun guessPreviewRatioFromImage(path: String): EnumUtils.PreviewRatio? {
        return try {
            val options = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            BitmapFactory.decodeFile(path, options)
            val w = options.outWidth
            val h = options.outHeight
            if (w <= 0 || h <= 0) {
                null
            } else {
                val aspect = w.toFloat() / h.toFloat()
                val normalized = if (aspect > 1f) 1f / aspect else aspect

                val candidates = listOf(
                    EnumUtils.PreviewRatio.RATIO_1_1 to 1f,
                    EnumUtils.PreviewRatio.RATIO_3_4 to (3f / 4f),
                    EnumUtils.PreviewRatio.RATIO_9_16 to (9f / 16f),
                )
                candidates.minByOrNull { (_, target) -> kotlin.math.abs(normalized - target) }?.first
            }
        } catch (_: Exception) {
            null
        }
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
        if (hasSaved) {
            finish()
            return
        }
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "您当前的照片未保存，返回后该照片将不会保存，请确认是否返回？",
                    cancelText = "确定",
                    confirmText = "取消",
                    cancelTextColor = Color.parseColor("#333333"),
                    confirmTextColor = Color.parseColor("#FFC13B"),
                    onCancel = {
                        finishWithoutSaving()
                    },
                    onConfirm = {
                    }
                )
            )
            .show()
    }

    private fun setupSystemBarPlaceholder() {
        val statusBarHeight = getStatusBarHeight()
        binding.statusBarPlaceholder.layoutParams.height = statusBarHeight
        binding.statusBarPlaceholder.requestLayout()

        val navigationBarHeight = getNavigationBarHeight()
        binding.navigationBarPlaceholder.layoutParams.height = navigationBarHeight
        binding.navigationBarPlaceholder.requestLayout()

        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val statusInsets = insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            val navigationInsets = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom

            if (binding.statusBarPlaceholder.layoutParams.height != statusInsets) {
                binding.statusBarPlaceholder.layoutParams.height = statusInsets
                binding.statusBarPlaceholder.requestLayout()
            }

            if (binding.navigationBarPlaceholder.layoutParams.height != navigationInsets) {
                binding.navigationBarPlaceholder.layoutParams.height = navigationInsets
                binding.navigationBarPlaceholder.requestLayout()
            }

            insets
        }
        ViewCompat.requestApplyInsets(binding.root)
    }

    private fun getStatusBarHeight(): Int {
        val insets = ViewCompat.getRootWindowInsets(window.decorView)
        insets?.let {
            return it.getInsets(WindowInsetsCompat.Type.statusBars()).top
        }
        val resourceId = resources.getIdentifier("status_bar_height", "dimen", "android")
        return if (resourceId > 0) {
            resources.getDimensionPixelSize(resourceId)
        } else {
            (24 * resources.displayMetrics.density).roundToInt()
        }
    }

    private fun getNavigationBarHeight(): Int {
        val insets = ViewCompat.getRootWindowInsets(window.decorView)
        insets?.let {
            return it.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
        }
        val resourceId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resourceId > 0) {
            resources.getDimensionPixelSize(resourceId)
        } else {
            (40 * resources.displayMetrics.density).roundToInt()
        }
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

    private fun openAddWatermarkPage() {
        val file = File(originalImagePath)
        if (!file.exists()) {
            Toast.makeText(this, "图片文件不存在", Toast.LENGTH_SHORT).show()
            return
        }
        val uriStrings = arrayListOf(android.net.Uri.fromFile(file).toString())
        val intent = Intent(this, AddWatermarkActivity::class.java).apply {
            putStringArrayListExtra(ImageIngActivity.EXTRA_IMAGE_URIS, uriStrings)
            putExtra(ImageIngActivity.EXTRA_START_INDEX, 0)
            putExtra(ImageIngActivity.EXTRA_INITIAL_WATERMARK_MODE, currentWatermarkMode)
            putExtra(ImageIngActivity.EXTRA_EDIT_MODE, true)
        }
        startActivity(intent)
    }

    private fun applyWatermarkToPreview(mode: Int) {
        val layoutResId = getLayoutResIdForMode(mode)
        LogUtil.d(TAG, "applyWatermarkToPreview mode=$mode layoutResId=$layoutResId")

        ensureMainWatermarkOverlayContainer()
        binding.flWatermarkContainer.removeAllViews()
        // 需要保留水印布局 xml 里定义的最大宽度（例如 230dp/250dp），避免因内容长短导致整体宽度变化
        val root = layoutInflater.inflate(layoutResId, binding.flWatermarkContainer, false)
        val xmlLp = root.layoutParams as? FrameLayout.LayoutParams
        val lp = xmlLp ?: FrameLayout.LayoutParams(
            root.layoutParams?.width ?: ViewGroup.LayoutParams.WRAP_CONTENT,
            root.layoutParams?.height ?: ViewGroup.LayoutParams.WRAP_CONTENT
        )
        lp.gravity = Gravity.TOP or Gravity.START
        binding.flWatermarkContainer.addView(root, lp)
        watermarkRootView = root
        ToolUtils.applyMainWatermarkOtherInfoAlignment(root, mode)
        applyWatermarkTextMaxLines(root, mode)
        LogUtil.d(TAG, "applyWatermarkToPreview attach lpWidth=${lp.width} lpHeight=${lp.height} mode=$mode")

        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)
        val weekPrefix = WatermarkDateTimeUtils.detectWeekPrefix(weekView?.text)
        val normalized = WatermarkDateTimeUtils.normalizeDateAndWeekForMode(
            mode = mode,
            dateText = previewDate,
            weekText = previewWeek
        )
        root.findViewById<TextView?>(R.id.tvPreviewTime)?.text = previewTime
        if (weekView != null) {
            root.findViewById<TextView?>(R.id.tvPreviewDate)?.text = normalized.date
            val week = normalized.week.trim()
            weekView.text = if (week.isBlank()) "" else "${weekPrefix}${week}"
        } else {
            root.findViewById<TextView?>(R.id.tvPreviewDate)?.text =
                WatermarkDateTimeUtils.formatDateWithWeek(normalized.date, normalized.week)
        }
        val normalizedLocation = when {
            previewLocation.isBlank() -> previewLocation
            previewLocation.startsWith("地点：") -> previewLocation
            previewLocation.startsWith("地点:") -> previewLocation.replaceFirst("地点:", "地点：")
            else -> "地点：$previewLocation"
        }
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.text = if (mode in 15..20) {
            normalizedLocation.trim()
                .removePrefix("地点：")
                .removePrefix("地点:")
                .trimStart()
        } else {
            normalizedLocation
        }
        root.findViewById<TextView?>(R.id.tvPreviewExtra)?.text = previewExtra

        applySimpleMarkEntryToPreview(mode, root)
        applyModeConfigToPreview(mode, root)
        updatePreviewMainWatermarkPosition(captureRotation)
        setupMainWatermarkDrag(root)
    }

    private fun applyWatermarkTextMaxLines(root: View, mode: Int) {
        // 限制确认页水印中“内容类文案”最多两行，超出部分省略号；配合固定宽度实现自动换行
        val ids = intArrayOf(
            R.id.tvHeaderTitle,
            R.id.tv_ti,
            R.id.tvPreviewLocation,
            R.id.tvPreviewWeather,
            R.id.tvPreviewExtra,
            R.id.tvPreviewRemark,
            R.id.tvPreviewProblem,
            R.id.tvPreviewContent,
            R.id.tvPreviewArea,
            R.id.tvPreviewWq,
            R.id.tvPreviewLeader,
            R.id.tvPreviewSupervisor,
            R.id.tvPreviewBuildUnit,
            R.id.tvPreviewMonitorUnit,
            R.id.tvPreviewDesignUnit,
            R.id.tv_jw,
            R.id.tv_hb,
            R.id.tv_bz
        )
        for (id in ids) {
            val tv = root.findViewById<TextView?>(id) ?: continue
            tv.isSingleLine = false
            tv.maxLines = 2
            tv.ellipsize = TextUtils.TruncateAt.END
            tv.setHorizontallyScrolling(false)
        }
        LogUtil.d(TAG, "applyWatermarkTextMaxLines done mode=$mode")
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

    private fun applyCustomTimeIfNeeded(mode: Int) {
        if (mode <= 0) {
            return
        }
        val useCustomTime = MMKVUtils.getBoolean("watermark_${mode}_use_custom_time", false)
        if (!useCustomTime) {
            return
        }
        val entry = loadSimpleMarkEntryForMode(mode)
        val time = entry?.time?.takeIf { it.isNotBlank() }
        val date = entry?.data?.takeIf { it.isNotBlank() }
        if (time != null && date != null) {
            val normalized = WatermarkDateTimeUtils.normalizeDateAndWeekForMode(
                mode = mode,
                dateText = date,
                weekText = entry?.week.orEmpty()
            )
            previewTime = time
            previewDate = normalized.date
            previewWeek = normalized.week
            LogUtil.d(
                TAG,
                "applyCustomTimeIfNeeded apply mode=$mode time=$time date=${normalized.date} week=${normalized.week}"
            )
        } else {
            LogUtil.d(TAG, "applyCustomTimeIfNeeded skip because entry empty mode=$mode entry=$entry")
        }
    }

    private fun applyVisibilityConfigToPreview(mode: Int, root: View) {
        if (mode in 15..26) {
            return
        }
        val prefix = "watermark_${mode}_"
        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val defaultShowWeather = mode != 12 && mode != 13
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", true)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", mode == 22)

        val headerTitleView =
            root.findViewById<TextView>(R.id.tvHeaderTitle) ?: root.findViewById<TextView>(R.id.tv_ti)
        val savedTitle = MMKVUtils.getString("${prefix}title")?.takeIf { it.isNotBlank() }
        if (headerTitleView != null) {
            if (savedTitle != null && mode != 22) {
                headerTitleView.text = savedTitle
            }
            headerTitleView.visibility = if (mode == 22 || showTitle) View.VISIBLE else View.GONE
        } else {
            LogUtil.d(TAG, "applyVisibilityConfigToPreview headerTitleView missing mode=$mode")
        }

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val dateView = root.findViewById<TextView?>(R.id.tvPreviewDate)
        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)
        val timeRow = timeView?.parent as? View

        // 天气可能由 tvPreviewWeather 或 tvPreviewExtra 承载（通用/考勤多为 extra）
        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
        val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)
        val weatherCarrier = weatherView ?: extraView

        if (showShootTime) {
            timeRow?.visibility = View.VISIBLE
            timeView?.visibility = View.VISIBLE
            dateView?.visibility = View.VISIBLE
            weekView?.visibility = View.VISIBLE
        } else {
            timeView?.visibility = View.GONE
            dateView?.visibility = View.GONE
            weekView?.visibility = View.GONE

            // 避免 timeRow 直接是根布局时误隐藏整块水印
            if (timeRow != null && timeRow != root) {
                val weatherInsideTimeRow = weatherCarrier?.let { isDescendant(it, timeRow) } ?: false
                timeRow.visibility =
                    if (!weatherInsideTimeRow || !showWeather) View.GONE else View.VISIBLE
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
            if (locationRow != null && locationRow != root) {
                locationRow.visibility = View.GONE
            }
        }

        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)
        val remarkView =
            root.findViewById<TextView>(R.id.tv_bz) ?: root.findViewById<TextView>(R.id.tvPreviewRemark)
        if (mode == 22 && remarkView != null) {
            val raw = remarkView.text?.toString().orEmpty()
            remarkView.text = if (raw.startsWith("备注：")) raw else "备注：$raw"
        }
        if (remarkContainer != null) {
            remarkContainer.visibility = if (showRemark) View.VISIBLE else View.GONE
        } else if (remarkView != null) {
            remarkView.visibility = if (showRemark) View.VISIBLE else View.GONE
        }

        LogUtil.d(
            TAG,
            "applyVisibilityConfigToPreview mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation remark=$showRemark"
        )
    }

    private fun isDescendant(child: View, ancestor: View): Boolean {
        var parent = child.parent
        while (parent is View) {
            if (parent == ancestor) {
                return true
            }
            parent = parent.parent
        }
        return false
    }

    private fun applyModeConfigToPreview(mode: Int, root: View) {
        when {
            mode in 15..20 -> {
                applyGCModeVisibilityConfigToPreview(mode, root)
                applyGCMarkEntryToPreview(mode, root)
            }

            mode == 21 || mode == 22 -> {
                applyInspectModeConfigToPreview(mode, root)
            }

            mode == 23 -> {
                applyPropertyMode23ConfigToPreview(root)
            }

            mode == 24 || mode == 25 -> {
                applyCheckModeConfigToPreview(mode, root)
            }

            mode == 26 -> {
                applyMaintainVisibilityConfigToPreview(mode, root)
            }

            else -> {
                applyVisibilityConfigToPreview(mode, root)
                applyInspectFieldsToPreview(mode, root)
            }
        }
    }

    private fun applyInspectFieldsToPreview(mode: Int, root: View) {
        if (mode != 21 && mode != 22) {
            return
        }
        val prefix = "watermark_${mode}_"
        val enableContent = MMKVUtils.getBoolean("${prefix}enable_project_content", mode == 21)
        val enableArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode == 21)
        val enableLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

        val contentText = MMKVUtils.getString("${prefix}project_content").orEmpty()
        val areaText = MMKVUtils.getString("${prefix}project_area").orEmpty()
        val leaderText = MMKVUtils.getString("${prefix}leader").orEmpty()

        val contentView = root.findViewById<TextView?>(R.id.tvPreviewContent)
        if (contentView != null) {
            val display = contentText.ifBlank { "请输入内容" }
            contentView.text = "巡检类型： $display"
            contentView.visibility = if (enableContent) View.VISIBLE else View.GONE
        }

        val problemView = root.findViewById<TextView?>(R.id.tvPreviewProblem)
        if (problemView != null) {
            val display = areaText.ifBlank { "输入问题备注" }
            problemView.text = "问题描述： $display"
            problemView.visibility = if (enableArea) View.VISIBLE else View.GONE
        }

        val leaderView =
            root.findViewById<TextView>(R.id.tvPreviewLeader) ?: root.findViewById<TextView>(R.id.tv_name)
        if (leaderView != null) {
            leaderView.text = if (mode == 22) {
                leaderText.ifBlank { "输入巡检人" }
            } else {
                val display = leaderText.ifBlank { "请输入巡检人" }
                "巡检人： $display"
            }
            leaderView.visibility = if (enableLeader) View.VISIBLE else View.GONE
        }

        LogUtil.d(
            TAG,
            "applyInspectFieldsToPreview mode=$mode content=$enableContent area=$enableArea leader=$enableLeader"
        )
    }

    private fun ensureMainWatermarkOverlayContainer() {
        val params = binding.flWatermarkContainer.layoutParams as? FrameLayout.LayoutParams
            ?: FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        val needUpdate =
            params.width != ViewGroup.LayoutParams.MATCH_PARENT ||
                    params.height != ViewGroup.LayoutParams.MATCH_PARENT ||
                    params.leftMargin != 0 ||
                    params.topMargin != 0 ||
                    params.rightMargin != 0 ||
                    params.bottomMargin != 0 ||
                    params.gravity != (Gravity.TOP or Gravity.START)
        if (needUpdate) {
            params.width = ViewGroup.LayoutParams.MATCH_PARENT
            params.height = ViewGroup.LayoutParams.MATCH_PARENT
            params.gravity = Gravity.TOP or Gravity.START
            params.setMargins(0, 0, 0, 0)
            binding.flWatermarkContainer.layoutParams = params
            binding.flWatermarkContainer.requestLayout()
            LogUtil.d(TAG, "ensureMainWatermarkOverlayContainer updated to match_parent overlay")
        }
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
            applyCheckModeConfigToPreview(mode, root)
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

        applyCheckModeConfigToPreview(mode, root)
        applyStyleToPreviewRoot(root, entry)
    }

    private fun applyCheckModeConfigToPreview(mode: Int, root: View) {
        if (mode != 24 && mode != 25) {
            return
        }

        val prefix = "watermark_${mode}_"
        val placeholder = "请输入内容"

        val defaultShowTitle = true
        val defaultShowShootTime = mode == 25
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
            headerTitleView?.text = projectContentText.ifBlank { placeholder }
        } else {
            headerTitleView?.text = titleText.ifBlank { "消防检查" }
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
        projectContentView?.text = "检查项目： ${projectContentText.ifBlank { placeholder }}"
        projectContentView?.visibility =
            if (mode == 24) View.GONE else if (showProjectContent) View.VISIBLE else View.GONE

        val projectAreaView = root.findViewById<TextView?>(R.id.tvPreviewArea)
        projectAreaView?.text = "检查区域： ${projectAreaText.ifBlank { placeholder }}"
        projectAreaView?.visibility = if (showProjectArea) View.VISIBLE else View.GONE

        val leaderView = root.findViewById<TextView?>(R.id.tvPreviewContent)
        leaderView?.text = "检查人： ${leaderText.ifBlank { placeholder }}"
        leaderView?.visibility = if (showLeader) View.VISIBLE else View.GONE

        val latLngValue = MMKVUtils.getString("${prefix}latlng_value").orEmpty()
        val altitudeValue = MMKVUtils.getString("${prefix}altitude_value").orEmpty()
        val remarkValue = MMKVUtils.getString("${prefix}remark_value").orEmpty()

        val latDisplay = latLngValue.ifBlank { placeholder }
        val altitudeDisplay = altitudeValue.ifBlank { placeholder }
        val remarkDisplay = remarkValue.ifBlank { placeholder }

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)

        val latPrefixCn = "\u7ecf\u7eac\u5ea6\uff1a"
        val latPrefixEn = "\u7ecf\u7eac\u5ea6:"
        val altitudePrefixCn = "\u6d77\u62d4\uff1a"
        val altitudePrefixEn = "\u6d77\u62d4:"
        val remarkPrefixCn = "\u5907\u6ce8\uff1a"
        val remarkPrefixEn = "\u5907\u6ce8:"

        val latTrimmed = latDisplay.trimStart()
        val altitudeTrimmed = altitudeDisplay.trimStart()
        val remarkTrimmed = remarkDisplay.trimStart()

        val latValueText = if (mode == 24) {
            if (latTrimmed.startsWith(latPrefixCn) || latTrimmed.startsWith(latPrefixEn)) latTrimmed else latPrefixCn + latTrimmed
        } else {
            latTrimmed.removePrefix(latPrefixCn).removePrefix(latPrefixEn).trimStart()
        }
        val altitudeValueText = if (mode == 24) {
            if (altitudeTrimmed.startsWith(altitudePrefixCn) || altitudeTrimmed.startsWith(altitudePrefixEn)) altitudeTrimmed else altitudePrefixCn + altitudeTrimmed
        } else {
            altitudeTrimmed.removePrefix(altitudePrefixCn).removePrefix(altitudePrefixEn).trimStart()
        }
        val remarkValueText = if (mode == 24) {
            if (remarkTrimmed.startsWith(remarkPrefixCn) || remarkTrimmed.startsWith(remarkPrefixEn)) remarkTrimmed else remarkPrefixCn + remarkTrimmed
        } else {
            remarkTrimmed.removePrefix(remarkPrefixCn).removePrefix(remarkPrefixEn).trimStart()
        }

        latValueView?.text = latValueText
        altitudeValueView?.text = altitudeValueText
        remarkValueView?.text = remarkValueText

        latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE
        val anyExtraVisible = showLatLng || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyCheckModeConfigToPreview mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation content=$showProjectContent area=$showProjectArea leader=$showLeader latlng=$showLatLng altitude=$showAltitude remark=$showRemark"
        )
    }

    /**
     * mode=26（养护记录）确认页水印的显隐/文案规则与相机预览页保持一致：
     * - 使用 watermark_${mode}_ 前缀的 MMKV 配置（show_* / enable_* / *_value）
     * - 经纬度/海拔/备注在「两列模板」中去掉重复前缀，避免出现两个标题
     */
    private fun applyMaintainVisibilityConfigToPreview(mode: Int, root: View) {
        if (mode != 26) {
            return
        }

        val prefix = "watermark_${mode}_"
        val placeholder = "请输入内容"

        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", true)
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

        val weatherCustom = MMKVUtils.getBoolean("${prefix}weather_custom", false)
        val weatherValue =
            if (weatherCustom) MMKVUtils.getString("${prefix}weather_value").orEmpty().trim() else ""
        val latLngValue = MMKVUtils.getString("${prefix}latlng_value").orEmpty()
        val altitudeValue = MMKVUtils.getString("${prefix}altitude_value").orEmpty()
        val remarkValue = MMKVUtils.getString("${prefix}remark_value").orEmpty()

        val headerTitleView =
            root.findViewById<TextView?>(R.id.tv_name) ?: root.findViewById(R.id.tvHeaderTitle)
        headerTitleView?.text = projectContentText.ifBlank { placeholder }
        headerTitleView?.visibility = if (showProjectContent) View.VISIBLE else View.GONE

        val areaView = root.findViewById<TextView?>(R.id.tvPreviewExtra) ?: root.findViewById(R.id.tvPreviewArea)
        areaView?.text = "养护区域： ${projectAreaText.ifBlank { placeholder }}"
        areaView?.visibility = if (showProjectArea) View.VISIBLE else View.GONE

        val leaderView =
            root.findViewById<TextView?>(R.id.tvPreviewLeader) ?: root.findViewById(R.id.tvPreviewContent)
        leaderView?.text = "养护人： ${leaderText.ifBlank { placeholder }}"
        leaderView?.visibility = if (showLeader) View.VISIBLE else View.GONE

        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: root.findViewById(R.id.tvPreviewExtra)
        if (weatherView != null) {
            if (weatherValue.isNotBlank()) {
                val normalizedWeather = if (weatherValue.startsWith("天气：")) weatherValue else "天气： $weatherValue"
                weatherView.text = normalizedWeather
            }
            weatherView.visibility = if (showWeather) View.VISIBLE else View.GONE
        }

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)

        val normalizedRemark = remarkValue
            .trim()
            .takeIf { it.isNotBlank() && it != "点击添加" && it != "请输入备注" }
            .orEmpty()

        val latDisplay = latLngValue.ifBlank { placeholder }
        val altitudeDisplay = altitudeValue.ifBlank { placeholder }
        val remarkDisplay = normalizedRemark.ifBlank { placeholder }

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

        latValueView?.let {
            val raw = latDisplay.trimStart()
            it.text = if (latHasSeparateLabel) {
                raw.removePrefix(latPrefixCn).removePrefix(latPrefixEn).trimStart()
            } else {
                if (raw.startsWith(latPrefixCn) || raw.startsWith(latPrefixEn)) raw else "$latPrefixCn $raw"
            }
        }
        altitudeValueView?.let {
            val raw = altitudeDisplay.trimStart()
            val stripped = raw
                .removePrefix(altitudePrefixCn)
                .removePrefix(altitudePrefixEn)
                .removePrefix(altitudePrefixSpacedCn)
                .removePrefix(altitudePrefixSpacedEn)
                .trimStart()
            it.text = if (altitudeHasSeparateLabel) {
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
        }
        remarkValueView?.let {
            val raw = remarkDisplay.trimStart()
            val stripped = raw
                .removePrefix(remarkPrefixCn)
                .removePrefix(remarkPrefixEn)
                .removePrefix(remarkPrefixSpacedCn)
                .removePrefix(remarkPrefixSpacedEn)
                .trimStart()
            it.text = if (remarkHasSeparateLabel) {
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
        }

        latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyMaintainVisibilityConfigToPreview mode=$mode time=$showShootTime location=$showLocation weather=$showWeather latlng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "content=$showProjectContent area=$showProjectArea leader=$showLeader anyExtraVisible=$anyExtraVisible"
        )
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
        val prefix = "watermark_${mode}_"
        val enableContent = MMKVUtils.getBoolean("${prefix}enable_project_content", true)
        val enableArea = MMKVUtils.getBoolean("${prefix}enable_project_area", false)
        val enableLeader = MMKVUtils.getBoolean("${prefix}enable_leader", false)
        val enableSupervisor = MMKVUtils.getBoolean("${prefix}enable_supervisor", false)
        val enableBuildUnit = MMKVUtils.getBoolean("${prefix}enable_build_unit", false)
        val enableMonitorUnit = MMKVUtils.getBoolean("${prefix}enable_monitor_unit", false)
        val enableDesignUnit = MMKVUtils.getBoolean("${prefix}enable_design_unit", false)

        val placeholderContent = "请输入内容"
        val placeholderClickAdd = "点击添加"
        try {
            val entry: GCMarkEntry? = try {
                if (json.isNullOrBlank()) {
                    null
                } else {
                    GsonTools.fromJson(json, GCMarkEntry::class.java)
                }
            } catch (_: Exception) {
                null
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

            val contentValue =
                entry?.sgConten?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}project_content")
                    .orEmpty()
            contentView?.text = "施工内容： ${contentValue.ifBlank { placeholderContent }}"
            contentView?.visibility = if (enableContent) View.VISIBLE else View.GONE

            val areaValue =
                entry?.sgArea?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}project_area").orEmpty()
            areaView?.text = "施工区域： ${areaValue.ifBlank { placeholderClickAdd }}"
            areaView?.visibility = if (enableArea) View.VISIBLE else View.GONE

            val leaderValue =
                entry?.leader?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}leader").orEmpty()
            leaderView?.text = "施工负责人： ${leaderValue.ifBlank { placeholderClickAdd }}"
            leaderView?.visibility = if (enableLeader) View.VISIBLE else View.GONE

            val supervisorValue =
                entry?.supervisor?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}supervisor").orEmpty()
            supervisorView?.text = "监理负责人： ${supervisorValue.ifBlank { placeholderClickAdd }}"
            supervisorView?.visibility = if (enableSupervisor) View.VISIBLE else View.GONE

            val buildUnitValue =
                entry?.buildUnit?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}build_unit").orEmpty()
            buildUnitView?.text = "建设单位： ${buildUnitValue.ifBlank { placeholderClickAdd }}"
            buildUnitView?.visibility = if (enableBuildUnit) View.VISIBLE else View.GONE

            val monitorUnitValue =
                entry?.monitorUnit?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}monitor_unit").orEmpty()
            monitorUnitView?.text = "监理单位： ${monitorUnitValue.ifBlank { placeholderClickAdd }}"
            monitorUnitView?.visibility = if (enableMonitorUnit) View.VISIBLE else View.GONE

            val designUnitValue =
                entry?.designUnit?.takeIf { it.isNotBlank() } ?: MMKVUtils.getString("${prefix}design_unit").orEmpty()
            designUnitView?.text = "设计单位： ${designUnitValue.ifBlank { placeholderClickAdd }}"
            designUnitView?.visibility = if (enableDesignUnit) View.VISIBLE else View.GONE

            LogUtil.d(
                TAG,
                "applyGCMarkEntryToPreview mode=$mode enableContent=$enableContent enableArea=$enableArea enableLeader=$enableLeader enableSupervisor=$enableSupervisor " +
                        "enableBuildUnit=$enableBuildUnit enableMonitorUnit=$enableMonitorUnit enableDesignUnit=$enableDesignUnit"
            )
        } catch (e: Exception) {
            LogUtil.e(TAG, "applyGCMarkEntryToPreview exception=${e.message}")
        }
    }

    private fun applyGCModeVisibilityConfigToPreview(mode: Int, root: View) {
        if (mode !in 15..20) {
            return
        }
        val prefix = "watermark_${mode}_"
        val defaultShowLocation = mode !in 17..20
        val defaultShowShootTime = mode != 20
        val defaultShowWeather = mode != 20

        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", defaultShowShootTime)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", defaultShowLocation)

        val showProjectContent = MMKVUtils.getBoolean("${prefix}enable_project_content", true)
        val showProjectArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode in 17..20)
        val showLeader = MMKVUtils.getBoolean("${prefix}enable_leader", mode == 20)
        val showSupervisor = MMKVUtils.getBoolean("${prefix}enable_supervisor", false)
        val showBuildUnit = MMKVUtils.getBoolean("${prefix}enable_build_unit", false)
        val showMonitorUnit = MMKVUtils.getBoolean("${prefix}enable_monitor_unit", false)
        val showDesignUnit = MMKVUtils.getBoolean("${prefix}enable_design_unit", false)

        val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle)
        val savedTitle = MMKVUtils.getString("${prefix}title")?.takeIf { it.isNotBlank() }
        if (headerTitleView != null) {
            if (savedTitle != null) {
                headerTitleView.text = savedTitle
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
        }

        val weatherView =
            root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: root.findViewById<TextView?>(R.id.tvPreviewExtra)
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

        root.findViewById<TextView?>(R.id.tvPreviewContent)?.visibility =
            if (showProjectContent) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewWq)?.visibility =
            if (showProjectArea) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewLeader)?.visibility =
            if (showLeader) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewSupervisor)?.visibility =
            if (showSupervisor) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewBuildUnit)?.visibility =
            if (showBuildUnit) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewMonitorUnit)?.visibility =
            if (showMonitorUnit) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewDesignUnit)?.visibility =
            if (showDesignUnit) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyGCModeVisibilityConfigToPreview mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation " +
                    "content=$showProjectContent area=$showProjectArea leader=$showLeader supervisor=$showSupervisor buildUnit=$showBuildUnit monitorUnit=$showMonitorUnit designUnit=$showDesignUnit"
        )
    }

    private fun applyInspectModeConfigToPreview(mode: Int, root: View) {
        if (mode != 21 && mode != 22) {
            return
        }
        val prefix = "watermark_${mode}_"
        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", mode == 21)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", mode == 22)
        val showRemarkToggle = MMKVUtils.getBoolean("${prefix}show_remark", mode == 22)

        val enableContent = MMKVUtils.getBoolean("${prefix}enable_project_content", mode == 21)
        val enableArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode == 21)
        val enableLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

        val savedContent = MMKVUtils.getString("${prefix}project_content").orEmpty()
        val savedArea = MMKVUtils.getString("${prefix}project_area").orEmpty()
        val savedLeader = MMKVUtils.getString("${prefix}leader").orEmpty()

        val headerTitleView =
            root.findViewById<TextView?>(R.id.tvHeaderTitle) ?: root.findViewById<TextView?>(R.id.tv_ti)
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

        root.findViewById<TextView?>(R.id.tvPreviewWeather)?.visibility =
            if (showWeather) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.visibility =
            if (showLocation) View.VISIBLE else View.GONE

        root.findViewById<TextView?>(R.id.tvPreviewContent)?.apply {
            val display = savedContent.ifBlank { "请输入内容" }
            text = "巡检类型： $display"
            visibility = if (enableContent) View.VISIBLE else View.GONE
        }

        val entry = loadSimpleMarkEntryForMode(mode)
        root.findViewById<TextView?>(R.id.tvPreviewProblem)?.apply {
            val display = if (mode == 21) {
                entry?.remark?.takeIf { it.isNotBlank() } ?: "输入问题备注"
            } else {
                savedArea.ifBlank { "输入问题备注" }
            }
            text = "问题描述： $display"
            visibility = if (enableArea) View.VISIBLE else View.GONE
        }

        (root.findViewById<TextView?>(R.id.tvPreviewLeader) ?: root.findViewById<TextView?>(R.id.tv_name))?.apply {
            text = if (mode == 22) {
                savedLeader.ifBlank { "输入巡检人" }
            } else {
                val display = savedLeader.ifBlank { "请输入巡检人" }
                "巡检人： $display"
            }
            visibility = if (enableLeader) View.VISIBLE else View.GONE
        }

        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)
        val remarkView =
            root.findViewById<TextView?>(R.id.tv_bz) ?: root.findViewById<TextView?>(R.id.tvPreviewRemark)
        if (mode == 22 && remarkView != null) {
            // mode=22 的备注区在部分模板中存在“左侧标题 + 右侧值”的两列布局，值区不能再拼接“备注：”前缀，否则会出现两个备注标题
            val placeholder = "请输入备注"
            val raw = entry?.remark?.ifBlank { placeholder } ?: placeholder
            val valueText = stripRemarkPrefixForValue(raw).ifBlank { placeholder }
            val hasSeparateLabel = (remarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
            remarkView.text = if (hasSeparateLabel) valueText else "备注：$valueText"
            LogUtil.d(
                TAG,
                "applyInspectModeConfigToPreview mode=22 remark hasSeparateLabel=$hasSeparateLabel raw=$raw value=$valueText viewId=${remarkView.id}"
            )
        }
        if (remarkContainer != null) {
            remarkContainer.visibility = if (showRemarkToggle) View.VISIBLE else View.GONE
        } else if (remarkView != null) {
            remarkView.visibility = if (showRemarkToggle) View.VISIBLE else View.GONE
        }

        LogUtil.d(
            TAG,
            "applyInspectModeConfigToPreview mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation remark=$showRemarkToggle " +
                    "content=$enableContent area=$enableArea leader=$enableLeader"
        )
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
                text = titleValue
            }
            visibility = if (showTitle) View.VISIBLE else View.GONE
        }

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val dateView = root.findViewById<TextView?>(R.id.tvPreviewDate)
        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)
        val timeRow = timeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        } else {
            timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            dateView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            weekView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewContent)?.apply {
            val display = repairPersonValue.ifBlank { "请输入维修人" }
            text = "维修人：$display"
            visibility = if (enableRepairPerson) View.VISIBLE else View.GONE
        }

        (root.findViewById<TextView?>(R.id.tvPreviewXm)
            ?: root.findViewById<TextView?>(R.id.tvPreviewExtra)
            ?: root.findViewById<TextView?>(R.id.tvPreviewProblem))?.apply {
            val display = repairProjectValue.ifBlank { "请输入维修内容" }
            text = "维修内容：$display"
            visibility = if (enableRepairProject) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvFootTitle)?.apply {
            val display = propertyUnitValue.ifBlank { "请输入物业单位" }
            text = "物业单位：$display"
            visibility = if (enablePropertyUnit) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewRepairContent)?.apply {
            val display = repairContentValue.ifBlank { "请输入报修人" }
            text = "报修人：$display"
            visibility = if (enableRepairContent) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewRepairLocation)?.apply {
            val display = repairLocationValue.ifBlank { "请输入维修位置" }
            text = "维修位置：$display"
            visibility = if (enableRepairLocation) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewCommunityName)?.apply {
            val display = communityNameValue.ifBlank { "请输入小区名称" }
            text = "小区名称：$display"
            visibility = if (enableCommunityName) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewBuildingInfo)?.apply {
            val display = buildingInfoValue.ifBlank { "请输入楼宇门牌" }
            text = "楼宇门牌：$display"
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
                text = normalized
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
                text = normalized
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
            .ifBlank { "暂无" }
        val altitudeDisplayValue = altitudeValue
            .removePrefix("海拔：")
            .removePrefix("海拔:")
            .removePrefix("海   拔：")
            .removePrefix("海   拔:")
            .trim()
            .ifBlank { "暂无" }
        val remarkDisplayValue = remarkValue
            .removePrefix("备注：")
            .removePrefix("备注:")
            .removePrefix("备   注：")
            .removePrefix("备   注:")
            .trim()
            .ifBlank { "点击添加" }

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        root.findViewById<TextView?>(R.id.tv_jw)?.text = latValue
        root.findViewById<TextView?>(R.id.tv_hb)?.text = altitudeDisplayValue
        root.findViewById<TextView?>(R.id.tv_bz)?.text = remarkDisplayValue

        latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyPropertyMode23ConfigToPreview title=$showTitle time=$showShootTime repairPerson=$enableRepairPerson repairProject=$enableRepairProject propertyUnit=$enablePropertyUnit " +
                    "weather=$showWeather location=$showLocation latLng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "repairContent=$enableRepairContent repairLocation=$enableRepairLocation communityName=$enableCommunityName buildingInfo=$enableBuildingInfo"
        )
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

    private fun saveWatermarkOffsetDp(degrees: Int, offsetXdp: Int, offsetYdp: Int) {
        val normalized = normalizeWatermarkDegrees(degrees)
        MMKVUtils.put(getWatermarkOffsetKeyX(normalized), offsetXdp)
        MMKVUtils.put(getWatermarkOffsetKeyY(normalized), offsetYdp)
    }

    private fun updatePreviewMainWatermarkPosition(orientationDegrees: Int) {
        val watermarkView = watermarkRootView ?: return
        val lp = watermarkView.layoutParams as? FrameLayout.LayoutParams
        if (lp != null && lp.gravity != (Gravity.TOP or Gravity.START)) {
            // 使用固定的 TOP|START，配合 Translation 手动定位，避免 Gravity 与 Rotation 叠加产生偏移
            lp.gravity = Gravity.TOP or Gravity.START
            lp.setMargins(0, 0, 0, 0)
            watermarkView.layoutParams = lp
        }

        val followRotation = !isWatermarkFixedDirection()
        val degreesForLayout = if (followRotation) orientationDegrees else 0
        val normalizedDegrees = normalizeWatermarkDegrees(degreesForLayout)
        val rotation = if (followRotation) {
            when (normalizedDegrees) {
                90 -> -90f
                180 -> 180f
                270 -> 90f
                else -> 0f
            }
        } else {
            0f
        }
        val alignLeft = normalizedDegrees == 0 || normalizedDegrees == 270
        val alignTop = normalizedDegrees == 180 || normalizedDegrees == 270

        watermarkView.post {
            val parent = binding.flWatermarkContainer
            val parentWidth = parent.width.toFloat()
            val parentHeight = parent.height.toFloat()
            val viewWidth = watermarkView.width.toFloat()
            val viewHeight = watermarkView.height.toFloat()
            if (parentWidth <= 0f || parentHeight <= 0f || viewWidth <= 0f || viewHeight <= 0f) {
                LogUtil.d(TAG, "updatePreviewMainWatermarkPosition skip: invalid size")
                return@post
            }

            val density = resources.displayMetrics.density
            val margin = watermarkMarginDp * density
            val adjustDp =
                watermarkAdjustDp[normalizedDegrees] ?: watermarkAdjustDp[0] ?: PointF(0f, 0f)
            val adjustX = adjustDp.x * density
            val adjustY = adjustDp.y * density

            val scaleX = watermarkView.scaleX
            val scaleY = watermarkView.scaleY
            val pivotX = watermarkView.pivotX
            val pivotY = watermarkView.pivotY

            val bounds = calculateTransformedBounds(
                width = viewWidth,
                height = viewHeight,
                scaleX = scaleX,
                scaleY = scaleY,
                rotationDegrees = rotation,
                pivotX = pivotX,
                pivotY = pivotY
            )

            // 当水印尺寸接近/超过父容器时，固定 margin 可能导致可移动范围为空
            val boundsWidth = bounds.right - bounds.left
            val boundsHeight = bounds.bottom - bounds.top
            val effectiveMarginX =
                margin.coerceAtMost(((parentWidth - boundsWidth) / 2f).coerceAtLeast(0f))
            val effectiveMarginY =
                margin.coerceAtMost(((parentHeight - boundsHeight) / 2f).coerceAtLeast(0f))

            val desiredLeft = effectiveMarginX
            val desiredRight = parentWidth - effectiveMarginX
            val desiredTop = effectiveMarginY
            val desiredBottom = parentHeight - effectiveMarginY

            val minTransX = desiredLeft - bounds.left + adjustX
            val maxTransX = desiredRight - bounds.right + adjustX
            val minTransY = desiredTop - bounds.top + adjustY
            val maxTransY = desiredBottom - bounds.bottom + adjustY

            val baseTransX = if (alignLeft) minTransX else maxTransX
            val baseTransY = if (alignTop) minTransY else maxTransY
            val (offsetXdp, offsetYdp) = getWatermarkOffsetDp(normalizedDegrees)
            val offsetXpx = offsetXdp * density
            val offsetYpx = offsetYdp * density

            val rawTransX = baseTransX + offsetXpx
            val rawTransY = baseTransY + offsetYpx

            val finalTransX = if (minTransX <= maxTransX) {
                rawTransX.coerceIn(minTransX, maxTransX)
            } else {
                LogUtil.e(TAG, "updatePreviewMainWatermarkPosition empty rangeX=($minTransX,$maxTransX)")
                baseTransX
            }
            val finalTransY = if (minTransY <= maxTransY) {
                rawTransY.coerceIn(minTransY, maxTransY)
            } else {
                LogUtil.e(TAG, "updatePreviewMainWatermarkPosition empty rangeY=($minTransY,$maxTransY)")
                baseTransY
            }

            watermarkView.rotation = rotation
            watermarkView.translationX = finalTransX
            watermarkView.translationY = finalTransY

            LogUtil.d(
                TAG,
                "updatePreviewMainWatermarkPosition degrees=$normalizedDegrees rotation=$rotation " +
                        "base=($baseTransX,$baseTransY) offsetDp=($offsetXdp,$offsetYdp) trans=($finalTransX,$finalTransY) " +
                        "rangeX=($minTransX,$maxTransX) rangeY=($minTransY,$maxTransY) parent=(${parentWidth.toInt()}x${parentHeight.toInt()})"
            )
        }
    }

    private fun setupMainWatermarkDrag(watermarkView: View) {
        watermarkView.setOnTouchListener { _, event ->
            if (saving) return@setOnTouchListener true
            if (!isWatermarkVisible) return@setOnTouchListener false

            val followRotation = !isWatermarkFixedDirection()
            val degreesForLayout = if (followRotation) captureRotation else 0
            val normalizedDegrees = normalizeWatermarkDegrees(degreesForLayout)
            val rotation = if (followRotation) {
                when (normalizedDegrees) {
                    90 -> -90f
                    180 -> 180f
                    270 -> 90f
                    else -> 0f
                }
            } else {
                0f
            }

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    watermarkDragMoved = false
                    watermarkDragStartRawX = event.rawX
                    watermarkDragStartRawY = event.rawY
                    watermarkDragStartTransX = watermarkView.translationX
                    watermarkDragStartTransY = watermarkView.translationY
                    watermarkDragDegrees = normalizedDegrees

                    val parent = binding.flWatermarkContainer
                    val parentWidth = parent.width.toFloat()
                    val parentHeight = parent.height.toFloat()
                    val viewWidth = watermarkView.width.toFloat()
                    val viewHeight = watermarkView.height.toFloat()
                    if (parentWidth <= 0f || parentHeight <= 0f || viewWidth <= 0f || viewHeight <= 0f) {
                        LogUtil.d(TAG, "main watermark drag down skip: invalid size")
                        return@setOnTouchListener true
                    }

                    val alignLeft = normalizedDegrees == 0 || normalizedDegrees == 270
                    val alignTop = normalizedDegrees == 180 || normalizedDegrees == 270

                    val density = resources.displayMetrics.density
                    val margin = watermarkMarginDp * density
                    val adjustDp =
                        watermarkAdjustDp[normalizedDegrees] ?: watermarkAdjustDp[0] ?: PointF(0f, 0f)
                    val adjustX = adjustDp.x * density
                    val adjustY = adjustDp.y * density

                    val bounds = calculateTransformedBounds(
                        width = viewWidth,
                        height = viewHeight,
                        scaleX = watermarkView.scaleX,
                        scaleY = watermarkView.scaleY,
                        rotationDegrees = rotation,
                        pivotX = watermarkView.pivotX,
                        pivotY = watermarkView.pivotY
                    )

                    val boundsWidth = bounds.right - bounds.left
                    val boundsHeight = bounds.bottom - bounds.top
                    val effectiveMarginX =
                        margin.coerceAtMost(((parentWidth - boundsWidth) / 2f).coerceAtLeast(0f))
                    val effectiveMarginY =
                        margin.coerceAtMost(((parentHeight - boundsHeight) / 2f).coerceAtLeast(0f))

                    val desiredLeft = effectiveMarginX
                    val desiredRight = parentWidth - effectiveMarginX
                    val desiredTop = effectiveMarginY
                    val desiredBottom = parentHeight - effectiveMarginY

                    watermarkDragMinTransX = desiredLeft - bounds.left + adjustX
                    watermarkDragMaxTransX = desiredRight - bounds.right + adjustX
                    watermarkDragMinTransY = desiredTop - bounds.top + adjustY
                    watermarkDragMaxTransY = desiredBottom - bounds.bottom + adjustY

                    watermarkDragBaseTransX =
                        if (alignLeft) watermarkDragMinTransX else watermarkDragMaxTransX
                    watermarkDragBaseTransY =
                        if (alignTop) watermarkDragMinTransY else watermarkDragMaxTransY

                    LogUtil.d(
                        TAG,
                        "main watermark drag down degrees=$normalizedDegrees rotation=$rotation alignLeft=$alignLeft alignTop=$alignTop " +
                                "base=(${watermarkDragBaseTransX},${watermarkDragBaseTransY}) " +
                                "rangeX=(${watermarkDragMinTransX},${watermarkDragMaxTransX}) " +
                                "rangeY=(${watermarkDragMinTransY},${watermarkDragMaxTransY})"
                    )
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - watermarkDragStartRawX
                    val dy = event.rawY - watermarkDragStartRawY
                    if (!watermarkDragMoved) {
                        val distance = sqrt(dx * dx + dy * dy)
                        if (distance > watermarkTouchSlop) {
                            watermarkDragMoved = true
                            LogUtil.d(
                                TAG,
                                "main watermark drag start degrees=$watermarkDragDegrees slop=$watermarkTouchSlop distance=$distance"
                            )
                        }
                    }
                    val targetX = (watermarkDragStartTransX + dx)
                        .coerceIn(watermarkDragMinTransX, watermarkDragMaxTransX)
                    val targetY = (watermarkDragStartTransY + dy)
                        .coerceIn(watermarkDragMinTransY, watermarkDragMaxTransY)
                    watermarkView.translationX = targetX
                    watermarkView.translationY = targetY
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (watermarkDragMoved) {
                        val density = resources.displayMetrics.density
                        val offsetXdp =
                            ((watermarkView.translationX - watermarkDragBaseTransX) / density).roundToInt()
                        val offsetYdp =
                            ((watermarkView.translationY - watermarkDragBaseTransY) / density).roundToInt()
                        saveWatermarkOffsetDp(watermarkDragDegrees, offsetXdp, offsetYdp)
                        LogUtil.d(
                            TAG,
                            "main watermark drag save degrees=$watermarkDragDegrees offsetDp=($offsetXdp,$offsetYdp) " +
                                    "trans=(${watermarkView.translationX},${watermarkView.translationY})"
                        )
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        LogUtil.d(TAG, "main watermark tap open edit mode=$currentWatermarkMode")
                        openWatermarkEditForMode(currentWatermarkMode)
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun openWatermarkEditForMode(mode: Int) {
        if (mode <= 0) {
            LogUtil.d(TAG, "openWatermarkEditForMode skip invalid mode=$mode")
            return
        }

        val intent = when {
            mode in 1..14 -> {
                Intent(this, UpdateWatermarkActivity::class.java).apply {
                    putExtra(UpdateWatermarkActivity.EXTRA_WATERMARK_MODE, mode)
                }
            }
            mode in 15..20 -> {
                Intent(this, UpdateWatermark1Activity::class.java).apply {
                    putExtra(UpdateWatermark1Activity.EXTRA_WATERMARK_MODE, mode)
                }
            }
            mode in 21..26 -> {
                val templateIndex = mode - 20
                when (templateIndex) {
                    1, 2 -> Intent(this, UpdateWatermark2Activity::class.java).apply {
                        putExtra(UpdateWatermark2Activity.EXTRA_WATERMARK_MODE, mode)
                    }
                    3 -> Intent(this, UpdateWatermark3Activity::class.java).apply {
                        putExtra(UpdateWatermark3Activity.EXTRA_WATERMARK_MODE, mode)
                    }
                    4 -> Intent(this, UpdateWatermark4Activity::class.java).apply {
                        putExtra(UpdateWatermark4Activity.EXTRA_WATERMARK_MODE, mode)
                    }
                    5 -> Intent(this, UpdateWatermark42Activity::class.java).apply {
                        putExtra(UpdateWatermark42Activity.EXTRA_WATERMARK_MODE, mode)
                    }
                    6 -> Intent(this, UpdateWatermark5Activity::class.java).apply {
                        putExtra(UpdateWatermark5Activity.EXTRA_WATERMARK_MODE, mode)
                    }
                    else -> Intent(this, UpdateWatermark2Activity::class.java).apply {
                        putExtra(UpdateWatermark2Activity.EXTRA_WATERMARK_MODE, mode)
                    }
                }
            }
            else -> Intent(this, UpdateWatermarkActivity::class.java).apply {
                putExtra(UpdateWatermarkActivity.EXTRA_WATERMARK_MODE, mode)
            }
        }

        LogUtil.d(TAG, "openWatermarkEditForMode start activity=${intent.component} mode=$mode")
        startActivity(intent)
    }

    private fun calculateTransformedBounds(
        width: Float,
        height: Float,
        scaleX: Float,
        scaleY: Float,
        rotationDegrees: Float,
        pivotX: Float,
        pivotY: Float
    ): RectF {
        val rad = Math.toRadians(rotationDegrees.toDouble())
        val cosValue = cos(rad).toFloat()
        val sinValue = sin(rad).toFloat()

        val points = floatArrayOf(
            0f, 0f,
            width, 0f,
            width, height,
            0f, height
        )

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        var i = 0
        while (i < points.size) {
            var x = (points[i] - pivotX) * scaleX
            var y = (points[i + 1] - pivotY) * scaleY

            val rotatedX = x * cosValue - y * sinValue
            val rotatedY = x * sinValue + y * cosValue

            x = rotatedX + pivotX
            y = rotatedY + pivotY

            minX = min(minX, x)
            maxX = max(maxX, x)
            minY = min(minY, y)
            maxY = max(maxY, y)
            i += 2
        }

        return RectF(minX, minY, maxX, maxY)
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
        val miniContainerWidthSnapshot = binding.root.width.takeIf { it > 0 } ?: containerWidth
        val currentModeSnapshot = currentWatermarkMode
        val watermarkVisibleSnapshot = isWatermarkVisible
        val scaleSnapshot = currentWatermarkScaleForExport
        val rotationSnapshot = captureRotation
        val logoEnabledSnapshot = MMKVUtils.getBoolean(DataUtils.RIGHT_LOGO, false)
        val shouldUsePreviewCompositeForSave =
            watermarkVisibleSnapshot && capturePreviewRatio != EnumUtils.PreviewRatio.RATIO_9_16
        val previewCompositeSnapshot =
            if (shouldUsePreviewCompositeForSave) capturePreviewCompositeBitmap() else null
        LogUtil.d(
            TAG,
            "saveCurrentImage start visible=$watermarkVisibleSnapshot hasMain=${watermarkView != null} logoEnabled=$logoEnabledSnapshot " +
                    "containerWidth=$containerWidth rotation=$rotationSnapshot scale=$scaleSnapshot " +
                    "usePreviewComposite=$shouldUsePreviewCompositeForSave previewComposite=${previewCompositeSnapshot != null}"
        )

        saving = true
        lifecycleScope.launch {
            showLoading()
            val result = withContext(Dispatchers.IO) {
                try {
                    val shouldSaveOriginal =
                        MMKVUtils.getBoolean(DataUtils.PRESERVE_BASE_IMAGE, false)
                    val originalSavedPath = if (shouldSaveOriginal) {
                        ToolUtils.saveImageToGallery(this@CreameResultActivity, originalImagePath)
                    } else {
                        null
                    }

                    val shouldRenderMain =
                        watermarkVisibleSnapshot && watermarkView != null && previewCompositeSnapshot == null
                    val shouldRenderMini = logoEnabledSnapshot && previewCompositeSnapshot == null
                    val shouldRenderFinal = previewCompositeSnapshot != null || shouldRenderMain || shouldRenderMini
                    LogUtil.d(
                        TAG,
                        "saveCurrentImage shouldRenderMain=$shouldRenderMain shouldRenderMini=$shouldRenderMini " +
                                "hasPreviewComposite=${previewCompositeSnapshot != null} shouldSaveOriginal=$shouldSaveOriginal"
                    )

                    // 最终图始终代表“当前预览下要保存的结果图”
                    val finalSaved = if (!shouldRenderFinal) {
                        if (shouldSaveOriginal) {
                            originalSavedPath
                        } else {
                            ToolUtils.saveImageToGallery(this@CreameResultActivity, originalImagePath)
                        }
                    } else {
                        val originalBitmap = previewCompositeSnapshot
                            ?: BitmapFactory.decodeFile(originalImagePath)
                            ?: return@withContext null

                        val finalBitmap = renderFinalBitmap(
                            originalBitmap = originalBitmap,
                            watermarkView = watermarkView,
                            containerWidth = containerWidth,
                            scaleFactor = scaleSnapshot,
                            captureRotation = rotationSnapshot,
                            shouldRenderMain = shouldRenderMain,
                            shouldRenderMini = shouldRenderMini,
                            miniContainerWidth = miniContainerWidthSnapshot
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
                            if (!originalBitmap.isRecycled) {
                                originalBitmap.recycle()
                            }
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
                } finally {
                    try {
                        previewCompositeSnapshot?.takeIf { !it.isRecycled }?.recycle()
                    } catch (_: Exception) {
                    }
                }
            }
            hideLoading()
            saving = false

            if (!result.isNullOrBlank()) {
                hasSaved = true
                Toast.makeText(this@CreameResultActivity, "已保存到相册", Toast.LENGTH_SHORT).show()
                deleteTempFileSafely(originalImagePath)
                setResult(Activity.RESULT_OK)
                finish()
            } else {
                Toast.makeText(this@CreameResultActivity, "保存失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun capturePreviewCompositeBitmap(): Bitmap? {
        val targetView = binding.flPreviewWatermark
        val width = targetView.width
        val height = targetView.height
        if (width <= 0 || height <= 0) {
            LogUtil.d(TAG, "capturePreviewCompositeBitmap skip invalid size=${width}x${height}")
            return null
        }
        return try {
            Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).also { bitmap ->
                val canvas = android.graphics.Canvas(bitmap)
                targetView.draw(canvas)
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "capturePreviewCompositeBitmap exception=${e.message}")
            null
        }
    }

    private fun renderFinalBitmap(
        originalBitmap: Bitmap,
        watermarkView: View?,
        containerWidth: Int,
        scaleFactor: Float,
        captureRotation: Int,
        shouldRenderMain: Boolean,
        shouldRenderMini: Boolean,
        miniContainerWidth: Int
    ): Bitmap {
        var resultBitmap = originalBitmap

        if (shouldRenderMain && watermarkView != null) {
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
            val density = resources.displayMetrics.density
            val exportOffsetXpx = mainOffsetXdp * density
            val exportOffsetYpx = exportOffsetYdp * density
            val watermarkRotation = when (captureRotation) {
                90 -> -90f
                270 -> 90f
                else -> captureRotation.toFloat()
            }

            LogUtil.d(
                TAG,
                "renderFinalBitmap main enabled alignRight=$finalAlignRightMain alignBottom=$finalAlignBottomMain " +
                        "rotation=$captureRotation watermarkRotation=$watermarkRotation offsetDp=($mainOffsetXdp,$mainOffsetYdp) " +
                        "exportOffsetPx=($exportOffsetXpx,$exportOffsetYpx) containerWidth=$containerWidth"
            )

            resultBitmap = ToolUtils.addWatermarkToBitmap(
                originalBitmap = resultBitmap,
                watermarkView = watermarkView,
                containerWidth = containerWidth,
                scaleFactor = scaleFactor,
                rotation = if (followRotation) watermarkRotation else 0f,
                alignRight = finalAlignRightMain,
                alignBottom = finalAlignBottomMain,
                offsetX = exportOffsetXpx,
                offsetY = exportOffsetYpx
            )
        } else {
            LogUtil.d(TAG, "renderFinalBitmap main disabled shouldRenderMain=$shouldRenderMain hasView=${watermarkView != null}")
        }

        if (shouldRenderMini) {
            val sizeProgress = MMKVUtils.getInt(DataUtils.MINI_SIZE_PROGRESS, 50)
            val alphaProgress = MMKVUtils.getInt(DataUtils.MINI_ALPHA_PROGRESS, 100)
            val offsetXdp = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
            val offsetYdp = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
            val density = resources.displayMetrics.density
            val offsetXpx = (offsetXdp - 12) * density
            val offsetYpx = offsetYdp * density
            val fraction = sizeProgress / 100f
            val miniScaleFactor = (0.8f + (1.3f - 0.8f) * fraction)
            val miniAlpha = (alphaProgress.coerceIn(0, 100)) / 100f

            val miniView = buildMiniWatermarkForExport(miniAlpha)
            if (miniView == null) {
                LogUtil.d(TAG, "renderFinalBitmap mini enabled but buildMiniWatermarkForExport returns null")
            } else {
                LogUtil.d(
                    TAG,
                    "renderFinalBitmap mini enabled sizeProgress=$sizeProgress scaleFactor=$miniScaleFactor alpha=$miniAlpha " +
                            "offsetDp=($offsetXdp,$offsetYdp) offsetPx=($offsetXpx,$offsetYpx) miniContainerWidth=$miniContainerWidth"
                )
                resultBitmap = ToolUtils.addWatermarkToBitmap(
                    originalBitmap = resultBitmap,
                    watermarkView = miniView,
                    containerWidth = miniContainerWidth,
                    scaleFactor = miniScaleFactor,
                    alignRight = true,
                    alignBottom = true,
                    offsetX = offsetXpx,
                    offsetY = offsetYpx,
                    marginFraction = 0f
                )
            }
        } else {
            LogUtil.d(TAG, "renderFinalBitmap mini disabled")
        }

        return resultBitmap
    }

    /**
     * 初始化确认页的右下角 mini 水印预览（与主页右下角 logo 水印一致）
     */
    private data class MiniWatermarkSignature(
        val iconRes: Int
    )

    private fun initMiniWatermarkPreviewFromSettings() {
        val isLogoEnabled = MMKVUtils.getBoolean(DataUtils.RIGHT_LOGO, false)
        LogUtil.d(TAG, "initMiniWatermarkPreviewFromSettings isLogoEnabled=$isLogoEnabled")

        val parent = binding.flPreviewWatermark
        val container = miniWatermarkContainer ?: FrameLayout(this).also {
            val lp = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.END or Gravity.BOTTOM
                marginEnd = ToolUtils.dpToPx(12)
            }
            it.layoutParams = lp
            it.clipChildren = false
            it.clipToPadding = false
            parent.addView(it)
            miniWatermarkContainer = it
        }

        if (!isLogoEnabled) {
            container.visibility = View.GONE
            container.removeAllViews()
            container.tag = null
            return
        }

        val styleIndex = MMKVUtils.getInt(DataUtils.MINI_STYLE_INDEX, 1)
        val iconRes = when (styleIndex) {
            2 -> R.drawable.icon_mini_ssps
            3 -> R.drawable.icon_mini_jrsy
            4 -> R.drawable.icon_mini_100zs
            else -> R.drawable.icon_mini_zsxj
        }
        val signature = MiniWatermarkSignature(iconRes)
        val existingSignature = container.tag as? MiniWatermarkSignature
        val existingRoot = if (container.childCount > 0) container.getChildAt(0) else null
        val existingValid =
            existingRoot != null &&
                    existingRoot.findViewById<View?>(R.id.ll_fw) != null &&
                    existingRoot.findViewById<View?>(R.id.tv_fw_title) != null &&
                    existingRoot.findViewById<View?>(R.id.tv_fw_code) != null

        val needRebuild = existingSignature != signature || !existingValid
        val rootView = if (needRebuild) {
            container.removeAllViews()
            val root = buildMiniWatermarkRoot(iconRes)
            container.addView(root)
            container.tag = signature
            root
        } else {
            existingRoot!!
        }

        applyMiniAntiFakeConfig(rootView)
        applyMiniAntiFakeOffset(rootView)
        applyMiniSizeAndAlpha(container)
        applyMiniPositionOffset(container)
        container.visibility = View.VISIBLE
        LogUtil.d(TAG, "initMiniWatermarkPreviewFromSettings done styleIndex=$styleIndex iconRes=$iconRes")
    }

    private fun buildMiniWatermarkRoot(iconRes: Int): View {
        val root = LinearLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.END
            clipChildren = false
            clipToPadding = false
            background = null
        }

        val logoView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ToolUtils.dpToPx(50),
                ToolUtils.dpToPx(40)
            ).apply {
                gravity = Gravity.END
            }
            // 保持 logo 原始比例：不拉伸控件尺寸，只让图片在固定区域内自适应
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageResource(iconRes)
            background = null
        }
        root.addView(logoView)

        val antiRow = LinearLayout(this).apply {
            id = R.id.ll_fw
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = ToolUtils.dpToPx(2)
            }
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            clipChildren = false
            clipToPadding = false
            background = null
        }

        val titleView = TextView(this).apply {
            id = R.id.tv_fw_title
            includeFontPadding = false
            textSize = 10f
            setTextColor(ContextCompat.getColor(this@CreameResultActivity, R.color.white))
            setShadowLayer(2f, 0f, 0f, Color.BLACK)
            background = null
        }

        val codeView = TextView(this).apply {
            id = R.id.tv_fw_code
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                marginStart = ToolUtils.dpToPx(4)
            }
            includeFontPadding = false
            textSize = 9f
            setTextColor(ContextCompat.getColor(this@CreameResultActivity, R.color.white))
            setShadowLayer(2f, 0f, 0f, Color.BLACK)
            background = null
        }

        antiRow.addView(titleView)
        antiRow.addView(codeView)
        root.addView(antiRow)
        return root
    }

    private fun applyMiniAntiFakeConfig(view: View) {
        val antiEnabled = MMKVUtils.getBoolean(DataUtils.MINI_ANTIFAKE_ENABLED, true)
        val rawTitle = MMKVUtils.getString(DataUtils.MINI_ANTIFAKE_TITLE)
        val rawCode = MMKVUtils.getString(DataUtils.MINI_ANTIFAKE_CODE)
        val title = if (rawTitle.isNullOrBlank()) "防伪" else rawTitle
        val code = if (rawCode.isNullOrBlank()) {
            val newCode = generateRandomMiniAntiFakeCode()
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, newCode)
            newCode
        } else {
            MiniAntiFakeCodeHelper.normalize(rawCode).ifBlank {
                generateRandomMiniAntiFakeCode()
            }.also {
                MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, it)
            }
        }
        val llFw = view.findViewById<LinearLayout?>(R.id.ll_fw)
        val tvTitle = view.findViewById<TextView?>(R.id.tv_fw_title)
        val tvCode = view.findViewById<TextView?>(R.id.tv_fw_code)
        LogUtil.d(
            TAG,
            "applyMiniAntiFakeConfig enabled=$antiEnabled title=$title hasLlFw=${llFw != null}"
        )
        if (llFw == null) return
        if (!antiEnabled) {
            llFw.visibility = View.GONE
            return
        }
        llFw.visibility = View.VISIBLE
        tvTitle?.text = title
        tvCode?.text = code
    }

    private fun applyMiniAntiFakeOffset(view: View) {
        val llFw = view.findViewById<LinearLayout?>(R.id.ll_fw) ?: return
        val rawOffsetX = MMKVUtils.getInt(DataUtils.MINI_ANTIFAKE_OFFSET_X, 0)
        val rawOffsetY = MMKVUtils.getInt(DataUtils.MINI_ANTIFAKE_OFFSET_Y, 0)
        val normalizedOffsetX = rawOffsetX.coerceIn(-MINI_ANTIFAKE_OFFSET_MAX_DP, MINI_ANTIFAKE_OFFSET_MAX_DP)
        val normalizedOffsetY = rawOffsetY.coerceIn(-MINI_ANTIFAKE_OFFSET_MAX_DP, MINI_ANTIFAKE_OFFSET_MAX_DP)
        if (normalizedOffsetX != rawOffsetX || normalizedOffsetY != rawOffsetY) {
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_OFFSET_X, normalizedOffsetX)
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_OFFSET_Y, normalizedOffsetY)
        }
        val density = resources.displayMetrics.density
        val translationX = normalizedOffsetX * density
        val translationY = -normalizedOffsetY * density
        llFw.translationX = translationX
        llFw.translationY = translationY
        LogUtil.d(
            TAG,
            "applyMiniAntiFakeOffset offsetDp=($normalizedOffsetX,$normalizedOffsetY) " +
                "translation=($translationX,$translationY)"
        )
    }

    private fun generateRandomMiniAntiFakeCode(): String {
        val result = MiniAntiFakeCodeHelper.generate()
        LogUtil.d(TAG, "generateRandomMiniAntiFakeCode result=$result")
        return result
    }

    private fun applyMiniSizeAndAlpha(view: View) {
        val sizeProgress = MMKVUtils.getInt(DataUtils.MINI_SIZE_PROGRESS, 50)
        val alphaProgress = MMKVUtils.getInt(DataUtils.MINI_ALPHA_PROGRESS, 100)
        LogUtil.d(TAG, "applyMiniSizeAndAlpha sizeProgress=$sizeProgress alphaProgress=$alphaProgress")
        ToolUtils.applyWatermarkScale(
            view = view,
            progress = sizeProgress,
            useBottomLeftPivot = false,
            useBenchmark = false,
            logTag = "${TAG}_MiniScale"
        )
        val alpha = (alphaProgress.coerceIn(0, 100)) / 100f
        applyMiniRenderAlpha(view, alpha)
    }

    private fun applyMiniRenderAlpha(view: View, alpha: Float) {
        val targetAlpha = alpha.coerceIn(0f, 1f)
        val imageAlpha = (255f * targetAlpha).toInt().coerceIn(0, 255)
        view.alpha = 1f

        val logoView = findFirstImageView(view)
        logoView?.imageAlpha = imageAlpha

        val titleView = view.findViewById<TextView?>(R.id.tv_fw_title)
        val codeView = view.findViewById<TextView?>(R.id.tv_fw_code)
        val textAlphaColor = android.graphics.Color.argb(imageAlpha, 255, 255, 255)
        val shadowAlphaColor = android.graphics.Color.argb(imageAlpha, 0, 0, 0)
        titleView?.alpha = 1f
        codeView?.alpha = 1f
        titleView?.setTextColor(textAlphaColor)
        codeView?.setTextColor(textAlphaColor)
        titleView?.setShadowLayer(2f, 0f, 0f, shadowAlphaColor)
        codeView?.setShadowLayer(2f, 0f, 0f, shadowAlphaColor)
    }

    private fun findFirstImageView(view: View?): ImageView? {
        when (view) {
            null -> return null
            is ImageView -> return view
            is ViewGroup -> {
                for (index in 0 until view.childCount) {
                    val found = findFirstImageView(view.getChildAt(index))
                    if (found != null) {
                        return found
                    }
                }
            }
        }
        return null
    }

    private fun applyMiniPositionOffset(container: View) {
        val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
        val offsetX = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
        val density = resources.displayMetrics.density
        val translationX = offsetX * density
        val translationY = offsetY * density
        container.translationX = translationX
        container.translationY = -translationY
        LogUtil.d(
            TAG,
            "applyMiniPositionOffset offsetDp=($offsetX,$offsetY) translation=($translationX,${-translationY})"
        )
    }

    private fun buildMiniWatermarkForExport(alpha: Float): View? {
        val styleIndex = MMKVUtils.getInt(DataUtils.MINI_STYLE_INDEX, 1)
        val iconRes = when (styleIndex) {
            2 -> R.drawable.icon_mini_ssps
            3 -> R.drawable.icon_mini_jrsy
            4 -> R.drawable.icon_mini_100zs
            else -> R.drawable.icon_mini_zsxj
        }
        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            background = null
            clipChildren = false
            clipToPadding = false
            this.alpha = alpha
        }
        val content = buildMiniWatermarkRoot(iconRes)
        root.addView(content)
        applyMiniAntiFakeConfig(content)
        applyMiniAntiFakeOffset(content)

        // 离屏生成时需要手动测量/布局，避免 ToolUtils 对 wrap_content 的容器做 EXACTLY 测量导致尺寸异常
        val maxWidth = resources.displayMetrics.widthPixels
        root.measure(
            View.MeasureSpec.makeMeasureSpec(maxWidth, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        )
        root.layout(0, 0, root.measuredWidth, root.measuredHeight)
        LogUtil.d(
            TAG,
            "buildMiniWatermarkForExport styleIndex=$styleIndex iconRes=$iconRes measured=${root.measuredWidth}x${root.measuredHeight} alpha=$alpha"
        )
        return root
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

