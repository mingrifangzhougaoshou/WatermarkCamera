package com.hzyyg.syxjzddk.splash

import android.app.Activity
import android.app.RecoverableSecurityException
import android.content.Intent
import android.net.Uri
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.DataSource
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.GlideException
import com.bumptech.glide.request.RequestListener
import com.bumptech.glide.request.RequestOptions
import com.bumptech.glide.request.target.Target
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityImageIngBinding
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
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.lxj.xpopup.XPopup
import java.text.SimpleDateFormat
import java.util.Date
import kotlin.math.roundToInt
import java.util.Locale

open class ImageIngActivity : BaseActivity<ActivityImageIngBinding>() {

    companion object {
        private const val TAG = "ImageIngActivity"
        private const val EXPORT_REFERENCE_WIDTH = 1080f
        const val EXTRA_IMAGE_URIS = "extra_image_uris"
        const val EXTRA_START_INDEX = "extra_start_index"
        const val EXTRA_NEED_REFRESH_ALBUM = "extra_need_refresh_album"
        const val EXTRA_SAVED_MEDIA_URI = "extra_saved_media_uri"
        const val EXTRA_SAVED_MEDIA_IS_VIDEO = "extra_saved_media_is_video"
        const val EXTRA_INITIAL_WATERMARK_MODE = "extra_initial_watermark_mode"
        const val EXTRA_EDIT_MODE = "extra_edit_mode"
        const val EXTRA_FORCE_DETAIL_UI = "extra_force_detail_ui"
    }

    private val imageUris = mutableListOf<Uri>()
    private var isMultiMode = false
    private var isEditMode = false
    private var forceDetailUi = false
    private var hasAutoOpenedEditorPanel = false
    private var currentMarkMode = -1 // 详情页默认不叠加额外水印，避免出现多余可拖动层

    // 用于存储每张图片对应的独立水印配置
    private val imageWatermarkConfigs = mutableMapOf<Int, Int>()
    // 用于存储每张图片 + 水印模式对应的拖拽偏移（单位：dp；X 向右为正，Y 向上为正）
    private val imageWatermarkOffsetXdp = mutableMapOf<String, Int>()
    private val imageWatermarkOffsetYdp = mutableMapOf<String, Int>()
    // 拖拽阈值，避免轻触误触发拖动
    private var watermarkTouchSlop: Int = 0
    private var watermarkDragMoved: Boolean = false
    private var watermarkDragStartRawX: Float = 0f
    private var watermarkDragStartRawY: Float = 0f
    private var watermarkDragStartTransX: Float = 0f
    private var watermarkDragStartTransY: Float = 0f
    private var watermarkDragMinTransX: Float = 0f
    private var watermarkDragMaxTransX: Float = 0f
    private var watermarkDragMinTransY: Float = 0f
    private var watermarkDragMaxTransY: Float = 0f
    private var isRenderingMultiImages: Boolean = false
    private var initialPreviewIndex: Int = 0

    private var previewTime: String = ""
    private var previewDate: String = ""
    private var previewWeek: String = ""
    private var previewLocation: String = ""
    private var previewExtra: String = ""
    private var previewLat: String = ""
    private var previewAltitude: String = ""

    private var watermarkPreviewRootView: View? = null
    private var llPreviewWatermark: LinearLayout? = null
    private var tvPreviewTime: TextView? = null
    private var tvPreviewDate: TextView? = null
    private var tvPreviewWeek: TextView? = null
    private var tvPreviewLocation: TextView? = null
    private var tvPreviewExtra: TextView? = null
    private var previewWeekPrefix: String = ""

    private var pendingDeleteIndex: Int = -1
    private var pendingDeleteUri: Uri? = null
    private var hasDeletedAlbumImage: Boolean = false
    private var latestSavedMediaUri: String? = null
    private var latestSavedMediaIsVideo: Boolean = false

    private fun markAlbumNeedRefresh(savedMediaUri: String? = null, isVideo: Boolean = false) {
        if (hasDeletedAlbumImage) {
            return
        }
        latestSavedMediaUri = savedMediaUri
        latestSavedMediaIsVideo = isVideo
        hasDeletedAlbumImage = true
        setResult(
            Activity.RESULT_OK,
            Intent().apply {
                putExtra(EXTRA_NEED_REFRESH_ALBUM, true)
                if (!savedMediaUri.isNullOrBlank()) {
                    putExtra(EXTRA_SAVED_MEDIA_URI, savedMediaUri)
                    putExtra(EXTRA_SAVED_MEDIA_IS_VIDEO, isVideo)
                }
            }
        )
        LogUtil.d(
            TAG,
            "markAlbumNeedRefresh setResult ok savedMediaUri=$savedMediaUri isVideo=$isVideo"
        )
    }

    private val deleteImageLauncher =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
            val uri = pendingDeleteUri
            val index = pendingDeleteIndex
            LogUtil.d(TAG, "deleteImageLauncher resultCode=${result.resultCode} index=$index uri=$uri")
            if (uri == null || index < 0) {
                LogUtil.d(TAG, "deleteImageLauncher ignore because pending is invalid")
                pendingDeleteIndex = -1
                pendingDeleteUri = null
                return@registerForActivityResult
            }
            if (result.resultCode == Activity.RESULT_OK) {
                finalizeDeleteAfterApproval(uri, index)
            } else {
                Toast.makeText(this, "已取消删除", Toast.LENGTH_SHORT).show()
                pendingDeleteIndex = -1
                pendingDeleteUri = null
            }
        }

    private val glideOptions: RequestOptions by lazy {
        RequestOptions()
            .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
            .fitCenter()
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    private val previewAdapter by lazy {
        PreviewImageAdapter(imageUris, glideOptions)
    }
    private val previewSnapHelper by lazy { PagerSnapHelper() }

    override fun initView() {
        AdManager.showHalfScreenAd("ad_album_ing_half",this)
        LogUtil.d(TAG, "initView")
        watermarkTouchSlop = ViewConfiguration.get(this).scaledTouchSlop
        setupRecyclerView()
    }

    private fun updateUIMode() {
        isMultiMode = imageUris.size > 1 && !forceDetailUi
        LogUtil.d(TAG, "updateUIMode isMultiMode=$isMultiMode size=${imageUris.size}")
        applyPageStyleByMode()
        binding.tvTitle.text = if (isEditMode) "添加水印" else ""
        val targetIndex = initialPreviewIndex.coerceIn(0, (imageUris.size - 1).coerceAtLeast(0))
        if (isMultiMode) {
            binding.btnSave.visibility = View.GONE
            binding.bottomBar.visibility = if (isEditMode) View.VISIBLE else View.GONE
            binding.llMultiBottomBar.visibility = if (isEditMode) View.GONE else View.VISIBLE
            updateMultiBottomActionText()
            binding.rvPreviewPager.scrollToPosition(targetIndex)
            binding.rvPreviewPager.post {
                binding.rvPreviewPager.scrollToPosition(targetIndex)
                updateWatermarkPreviewForCurrentIndex()
            }
        } else {
            // 单图详情模式不显示顶部保存；编辑模式显示顶部保存
            binding.btnSave.visibility = if (isEditMode) View.VISIBLE else View.GONE
            binding.btnSave.text = "保存"
            binding.bottomBar.visibility = View.VISIBLE
            binding.llMultiBottomBar.visibility = View.GONE
            binding.rvPreviewPager.scrollToPosition(targetIndex)
            binding.rvPreviewPager.post {
                binding.rvPreviewPager.scrollToPosition(targetIndex)
                updateWatermarkPreviewForCurrentIndex()
            }
            if (isEditMode && !hasAutoOpenedEditorPanel) {
                hasAutoOpenedEditorPanel = true
                binding.root.post { showWatermarkPopup() }
            }
        }
    }

    private fun applyPageStyleByMode() {
        if (isEditMode) {
            binding.main.setBackgroundColor(Color.BLACK)
            binding.headerBar.setBackgroundColor(Color.BLACK)
            binding.tvTitle.visibility = View.VISIBLE
            binding.tvTitle.setTextColor(Color.WHITE)
            binding.ivBack.setImageResource(R.drawable.ic_back_white)
            binding.btnSave.visibility = View.VISIBLE
            binding.btnSave.setBackgroundResource(R.drawable.bg_add_watermark_save)
            binding.btnSave.setTextColor(Color.WHITE)
            binding.btnSave.text = "保存"

            // 编辑态底部保留黑色留白，不显示详情态操作入口
            binding.bottomBar.setBackgroundColor(Color.BLACK)
            binding.btnAddWatermark.visibility = View.GONE
            binding.btnDelete.visibility = View.GONE

            val headerLp = binding.headerBar.layoutParams
            if (headerLp.height != dp(96)) {
                headerLp.height = dp(96)
                binding.headerBar.layoutParams = headerLp
            }
            val bottomLp = binding.bottomBar.layoutParams
            if (bottomLp.height != dp(128)) {
                bottomLp.height = dp(128)
                binding.bottomBar.layoutParams = bottomLp
            }
        } else {
            binding.main.setBackgroundColor(ContextCompat.getColor(this, R.color.white))
            binding.headerBar.setBackgroundColor(Color.WHITE)
            binding.tvTitle.visibility = View.VISIBLE
            binding.tvTitle.setTextColor(ContextCompat.getColor(this, R.color.color_333333))
            binding.ivBack.setImageResource(R.drawable.icon_black_return)
            binding.btnSave.visibility = View.GONE

            binding.bottomBar.setBackgroundColor(Color.WHITE)
            binding.btnAddWatermark.visibility = View.VISIBLE
            binding.btnDelete.visibility = View.VISIBLE

            val headerLp = binding.headerBar.layoutParams
            if (headerLp.height != dp(48)) {
                headerLp.height = dp(48)
                binding.headerBar.layoutParams = headerLp
            }
            val bottomLp = binding.bottomBar.layoutParams
            if (bottomLp.height != dp(72)) {
                bottomLp.height = dp(72)
                binding.bottomBar.layoutParams = bottomLp
            }
        }
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
        syncWatermarkData()
        loadFromIntent()
        updateUIMode()
    }

    override fun onResume() {
        super.onResume()
        syncWatermarkData()
        val mode = getSelectedModeForCurrentIndex()
        applyCustomTimeIfNeeded(mode)
        updateWatermarkPreviewForCurrentIndex()
        LogUtil.d(TAG, "onResume refresh watermark preview index=${getCurrentIndex()} mode=$mode")
    }

    /**
     * 同步首页水印数据，包括地区、时间、天气、海拔、经纬度等
     */
    private fun syncWatermarkData() {
        LogUtil.d(TAG, "syncWatermarkData start")
        val currentTimeMillis = System.currentTimeMillis()
        // 1. 同步时间，使用与首页一致的格式
        previewTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(currentTimeMillis))
        previewDate =
            WatermarkDateTimeUtils.formatDateForMode(currentMarkMode, Date(currentTimeMillis), Locale.getDefault())
        previewWeek = SimpleDateFormat("EEEE", Locale.getDefault()).format(Date(currentTimeMillis))

        // 2. 从持久化存储中获取最新的定位数据（由首页定位模块保存）
        val locationInfo = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (locationInfo != null) {
            // 使用统一的地址格式化工具生成详细地址文案
            previewLocation = LocationHelper.formatLocationAddress(locationInfo)
            
            // 构造经纬度显示文案
            previewLat = "纬度:${locationInfo.latitude}, 经度:${locationInfo.longitude}"
        } else {
            // 无定位信息时的默认兜底显示
            previewLocation = "未开启定位"
            previewExtra = ""
            previewLat = ""
            previewAltitude = ""
            LogUtil.d(TAG, "syncWatermarkData location sync failed: no location info")
        }

        // 3. 如果海拔等额外信息为空，则尝试同步天气数据（由首页天气模块保存）
        if (previewExtra.isEmpty()) {
            val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
            if (!weatherJson.isNullOrBlank()) {
                try {
                    val weatherInfo = GsonTools.fromJson(weatherJson, WeatherInfo::class.java)
                    if (weatherInfo != null) {
                        // 组装天气和温度文案
                        previewExtra = "${weatherInfo.weather} ${weatherInfo.temperature}"
                        LogUtil.d(TAG, "syncWatermarkData weather sync success: $previewExtra")
                    }
                } catch (e: Exception) {
                    LogUtil.e(TAG, "syncWatermarkData parse weather error: ${e.message}")
                }
            }
        }

        LogUtil.d(TAG, "syncWatermarkData finish: time=$previewTime, date=$previewDate, location=$previewLocation, extra=$previewExtra, lat=$previewLat")
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        binding.ivBack.setOnClickListener {
            LogUtil.d(TAG, "click ivBack finish ImageIngActivity")
            finish()
        }

        binding.btnSave.setOnClickListener {
            val index = getCurrentIndex()
            LogUtil.d(TAG, "click btnSave currentIndex=$index isMultiMode=$isMultiMode")
            if (isMultiMode) {
                // 多图模式：渲染所有图片并保存到缓存，然后跳转
                renderAndSaveMultiImages()
            } else {
                // 单图模式：直接保存当前预览的水印图
                saveSingleImage()
            }
        }

        binding.btnAddWatermark.setOnClickListener {
            LogUtil.d(TAG, "click btnAddWatermark currentIndex=${getCurrentIndex()}")
            if (isEditMode) {
                showWatermarkPopup()
            } else {
                openAddWatermarkEditorPage()
            }
        }

        binding.btnWatermarkPopup.setOnClickListener {
            LogUtil.d(TAG, "click btnWatermarkPopup currentIndex=${getCurrentIndex()}")
            showWatermarkPopup()
        }

        binding.btnApplyToAll.setOnClickListener {
            LogUtil.d(TAG, "click btnApplyToAll currentMarkMode=$currentMarkMode")
            if (currentMarkMode == -1) {
                Toast.makeText(this, "请先选择水印", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            for (i in imageUris.indices) {
                imageWatermarkConfigs[i] = currentMarkMode
            }
            updateWatermarkPreviewForCurrentIndex()
            renderAndSaveMultiImages()
        }

        binding.btnDelete.setOnClickListener {
            val index = getCurrentIndex()
            LogUtil.d(TAG, "click btnDelete currentIndex=$index size=${imageUris.size} isMultiMode=$isMultiMode")
            requestDeleteCurrentImage(index)
        }

        binding.rvPreviewPager.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    val index = getCurrentIndex()
                    LogUtil.d(TAG, "onScrollStateChanged idle index=$index")
                    updateWatermarkPreviewForCurrentIndex()
                }
            }
        })
    }

    private fun requestDeleteCurrentImage(index: Int) {
        if (index !in imageUris.indices) {
            LogUtil.d(TAG, "requestDeleteCurrentImage invalid index=$index size=${imageUris.size}")
            return
        }
        val uri = imageUris[index]
        LogUtil.d(TAG, "requestDeleteCurrentImage show confirm index=$index uri=$uri")
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "确认将此照片从本机永久删除？",
                    cancelText = "删除",
                    confirmText = "取消",
                    cancelTextColor = ContextCompat.getColor(this, R.color.color_333333),
                    confirmTextColor = ContextCompat.getColor(this, R.color.color_FFC13B),
                    onCancel = {
                        pendingDeleteIndex = index
                        pendingDeleteUri = uri
                        LogUtil.d(TAG, "requestDeleteCurrentImage confirmed delete index=$index uri=$uri")
                        performDeleteImage(uri, index, fromUserApproval = false)
                    },
                    onConfirm = {
                        LogUtil.d(TAG, "requestDeleteCurrentImage cancel delete")
                    }
                )
            )
            .show()
    }

    private fun performDeleteImage(uri: Uri, index: Int, fromUserApproval: Boolean) {
        try {
            val rows = contentResolver.delete(uri, null, null)
            LogUtil.d(
                TAG,
                "performDeleteImage direct rows=$rows index=$index uri=$uri fromUserApproval=$fromUserApproval"
            )
            if (rows > 0 || fromUserApproval) {
                onImageDeleted(index, uri, deleteFromStorage = true)
            } else {
                LogUtil.d(TAG, "performDeleteImage rows=0, fallback remove from current list")
                onImageDeleted(index, uri, deleteFromStorage = false)
            }
        } catch (e: SecurityException) {
            LogUtil.e(TAG, "performDeleteImage SecurityException index=$index uri=$uri msg=${e.message}")
            // 产品要求：点击自定义删除弹窗后直接删除，不再触发系统二次确认弹窗。
            // 这里仅进行一次直接删除尝试，失败则提示，不再走 createDeleteRequest / RecoverableSecurityException。
            onImageDeleted(index, uri, deleteFromStorage = false)
        } catch (e: Exception) {
            LogUtil.e(TAG, "performDeleteImage exception index=$index uri=$uri msg=${e.message}")
            onImageDeleted(index, uri, deleteFromStorage = false)
        }
    }

    private fun onImageDeleted(index: Int, uri: Uri, deleteFromStorage: Boolean = true) {
        LogUtil.d(
            TAG,
            "onImageDeleted index=$index uri=$uri deleteFromStorage=$deleteFromStorage isMultiMode=$isMultiMode size=${imageUris.size}"
        )
        val actualIndex = imageUris.indexOf(uri)
        if (actualIndex !in imageUris.indices) {
            LogUtil.d(TAG, "onImageDeleted ignore because uri not in list actualIndex=$actualIndex size=${imageUris.size}")
            pendingDeleteIndex = -1
            pendingDeleteUri = null
            return
        }
        if (deleteFromStorage) {
            markAlbumNeedRefresh()
        }

        if (isMultiMode) {
            imageUris.removeAt(actualIndex)
            imageWatermarkConfigs.remove(actualIndex)
            removeOffsetsForIndex(actualIndex)

            val newConfigs = mutableMapOf<Int, Int>()
            imageWatermarkConfigs.forEach { (key, value) ->
                if (key > actualIndex) newConfigs[key - 1] = value
                else if (key < actualIndex) newConfigs[key] = value
            }
            imageWatermarkConfigs.clear()
            imageWatermarkConfigs.putAll(newConfigs)
            shiftOffsetsAfterDelete(actualIndex)

            previewAdapter.notifyItemRemoved(actualIndex)
            previewAdapter.notifyItemRangeChanged(actualIndex, imageUris.size - actualIndex)

            if (imageUris.isEmpty()) {
                Toast.makeText(this, "没有更多图片", Toast.LENGTH_SHORT).show()
                pendingDeleteIndex = -1
                pendingDeleteUri = null
                finish()
                return
            }

            isMultiMode = imageUris.size > 1
            // UI要求：详情页右上角“保存”入口移除，始终不显示
            binding.btnSave.visibility = View.GONE
            binding.bottomBar.visibility = if (isMultiMode) View.GONE else View.VISIBLE
            binding.llMultiBottomBar.visibility = if (isMultiMode) View.VISIBLE else View.GONE

            val targetIndex = if (actualIndex >= imageUris.size) imageUris.size - 1 else actualIndex
            binding.rvPreviewPager.scrollToPosition(targetIndex)
            binding.rvPreviewPager.post { updateWatermarkPreviewForCurrentIndex() }
        } else {
            // 详情UI模式下允许左右滑图，因此删除后若仍有图片则继续停留在详情页
            if (forceDetailUi && imageUris.size > 1) {
                imageUris.removeAt(actualIndex)
                imageWatermarkConfigs.remove(actualIndex)
                removeOffsetsForIndex(actualIndex)

                val newConfigs = mutableMapOf<Int, Int>()
                imageWatermarkConfigs.forEach { (key, value) ->
                    if (key > actualIndex) newConfigs[key - 1] = value
                    else if (key < actualIndex) newConfigs[key] = value
                }
                imageWatermarkConfigs.clear()
                imageWatermarkConfigs.putAll(newConfigs)
                shiftOffsetsAfterDelete(actualIndex)

                previewAdapter.notifyItemRemoved(actualIndex)
                previewAdapter.notifyItemRangeChanged(actualIndex, imageUris.size - actualIndex)

                if (imageUris.isEmpty()) {
                    Toast.makeText(this, "没有更多图片", Toast.LENGTH_SHORT).show()
                    pendingDeleteIndex = -1
                    pendingDeleteUri = null
                    finish()
                    return
                }
                val targetIndex = if (actualIndex >= imageUris.size) imageUris.size - 1 else actualIndex
                binding.rvPreviewPager.scrollToPosition(targetIndex)
                binding.rvPreviewPager.post { updateWatermarkPreviewForCurrentIndex() }
            } else {
                Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
                pendingDeleteIndex = -1
                pendingDeleteUri = null
                finish()
                return
            }
        }

        pendingDeleteIndex = -1
        pendingDeleteUri = null
        LogUtil.d(TAG, "onImageDeleted done newSize=${imageUris.size} isMultiMode=$isMultiMode")
    }

    private fun finalizeDeleteAfterApproval(uri: Uri, index: Int) {
        val exists = isMediaItemExists(uri)
        LogUtil.d(TAG, "finalizeDeleteAfterApproval index=$index uri=$uri exists=$exists")
        if (!exists) {
            onImageDeleted(index, uri, deleteFromStorage = true)
            return
        }
        performDeleteImage(uri, index, fromUserApproval = true)
    }

    private fun isMediaItemExists(uri: Uri): Boolean {
        return try {
            contentResolver.query(uri, arrayOf(MediaStore.MediaColumns._ID), null, null, null)
                ?.use { cursor -> cursor.moveToFirst() } ?: false
        } catch (e: Exception) {
            LogUtil.e(TAG, "isMediaItemExists exception uri=$uri msg=${e.message}")
            false
        }
    }

    private fun showWatermarkPopup() {
        val targetIndex = getCurrentIndex()
        XPopup.Builder(this)
            .asCustom(
                WatermarkListPopup(
                    this,
                    currentMarkMode,
                    true,
                    previewTime,
                    previewDate,
                    previewLocation,
                    previewExtra,
                    useBenchmark = true
                ).apply {
                    setOnItemClickListener { mode ->
                        LogUtil.d(TAG, "onItemClick mode=$mode targetIndex=$targetIndex")
                        currentMarkMode = mode
                        imageWatermarkConfigs[targetIndex] = mode
                        // 选中水印后保持当前图片索引，避免分页索引抖动导致“选中后看不到”
                        binding.rvPreviewPager.scrollToPosition(targetIndex)
                        binding.rvPreviewPager.post { updateWatermarkPreviewForCurrentIndex() }
                    }
                    setOnPopupDismissListener {
                        // 关闭弹窗后再次刷新当前页，确保所选水印持续显示
                        binding.rvPreviewPager.post { updateWatermarkPreviewForCurrentIndex() }
                    }
                }
            ).show()
    }

    private fun updateWatermarkPreviewForCurrentIndex() {
        val index = getCurrentIndex()
        val mode = imageWatermarkConfigs[index] ?: currentMarkMode
        LogUtil.d(TAG, "updateWatermarkPreviewForCurrentIndex index=$index mode=$mode")
        if (mode != -1) {
            currentMarkMode = mode
            applyNowPreviewDateTimeForMode(mode)
            applyCustomTimeIfNeeded(mode)
            applyWatermarkToPreview(mode)
            binding.flPreviewWatermark.post {
                updateWatermarkContainerBoundsForCurrentIndex(reason = "updatePreview")
            }
        } else {
            binding.flWatermarkContainer.removeAllViews()
        }
    }

    private fun getSelectedModeForCurrentIndex(): Int {
        val index = getCurrentIndex()
        return imageWatermarkConfigs[index] ?: currentMarkMode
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

    private fun applyNowPreviewDateTimeForMode(mode: Int) {
        if (mode <= 0) {
            return
        }
        val now = Date(System.currentTimeMillis())
        previewTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        previewDate = WatermarkDateTimeUtils.formatDateForMode(mode, now, Locale.getDefault())
        previewWeek = SimpleDateFormat("EEEE", Locale.getDefault()).format(now)
    }

    private fun applyWatermarkToPreview(mode: Int) {
        currentMarkMode = mode
        val layoutResId = getLayoutResIdForMode(mode)
        LogUtil.d(TAG, "applyWatermarkToPreview mode=$mode layoutResId=$layoutResId")
        val root = inflatePreviewLayout(layoutResId, mode)
        llPreviewWatermark?.let { ToolUtils.applyMainWatermarkOtherInfoAlignment(it, mode) }
        applySimpleMarkEntryToPreview(mode)
        applyGCMarkEntryToPreview(mode, root)
        applyVisibilityConfigToPreview(mode, root)
        applySavedOffsetToPreview(getCurrentIndex(), mode)
    }

    private fun getLayoutResIdForMode(mode: Int): Int {
        // 这里简化逻辑，默认使用 common 分类，以后可以根据需求扩展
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

    private fun applyDateTimeToWatermarkRoot(
        root: View,
        timeText: String,
        dateText: String,
        weekText: String,
        weekPrefix: String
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
            val prefix = weekPrefix.ifBlank { WatermarkDateTimeUtils.detectWeekPrefix(weekView.text) }
            dateView?.text = normalized.date
            val week = normalized.week.trim()
            weekView.text = if (week.isBlank()) "" else "${prefix}${week}"
        } else {
            dateView?.text = WatermarkDateTimeUtils.formatDateWithWeek(normalized.date, normalized.week)
        }
    }

    private fun inflatePreviewLayout(layoutResId: Int, mode: Int): View {
        binding.flWatermarkContainer.removeAllViews()
        val view = View.inflate(this, layoutResId, null)
        val layoutParams = FrameLayout.LayoutParams(
            ViewGroup.LayoutParams.WRAP_CONTENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            gravity = Gravity.BOTTOM
        }
        binding.flWatermarkContainer.addView(view, layoutParams)

        watermarkPreviewRootView = view
        llPreviewWatermark = view.findViewById(R.id.llPreviewWatermark)
        tvPreviewTime = view.findViewById(R.id.tvPreviewTime)
        tvPreviewDate = view.findViewById(R.id.tvPreviewDate)
        tvPreviewWeek = view.findViewById(R.id.tvPreviewWeek)
        tvPreviewLocation = view.findViewById(R.id.tvPreviewLocation)
        tvPreviewExtra = view.findViewById<TextView>(R.id.tvPreviewExtra)

        previewWeekPrefix = WatermarkDateTimeUtils.detectWeekPrefix(tvPreviewWeek?.text)
        applyDateTimeToWatermarkRoot(
            root = view,
            timeText = previewTime,
            dateText = previewDate,
            weekText = previewWeek,
            weekPrefix = previewWeekPrefix
        )
        tvPreviewLocation?.text = previewLocation
        tvPreviewExtra?.text = previewExtra
        applyBasicFieldTextsToWatermark(mode, view, loadSimpleMarkEntryForMode(mode))

        llPreviewWatermark?.setOnTouchListener { v, event ->
            val watermarkView = v ?: return@setOnTouchListener false
            val parent = binding.flWatermarkContainer
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    val density = resources.displayMetrics.density
                    val viewWidth = watermarkView.width.toFloat()
                    val viewHeight = watermarkView.height.toFloat()
                    val parentWidth = parent.width.toFloat()
                    val parentHeight = parent.height.toFloat()
                    if (viewWidth <= 0f || viewHeight <= 0f || parentWidth <= 0f || parentHeight <= 0f) {
                        return@setOnTouchListener false
                    }

                    watermarkDragMoved = false
                    watermarkDragStartRawX = event.rawX
                    watermarkDragStartRawY = event.rawY
                    watermarkDragStartTransX = watermarkView.translationX
                    watermarkDragStartTransY = watermarkView.translationY

                    val bounds = calculateScaledBounds(
                        width = viewWidth,
                        height = viewHeight,
                        scaleX = watermarkView.scaleX,
                        scaleY = watermarkView.scaleY,
                        pivotX = watermarkView.pivotX,
                        pivotY = watermarkView.pivotY
                    )
                    val margin = 0f * density
                    val desiredLeft = margin
                    val desiredTop = margin
                    val desiredRight = parentWidth - margin
                    val desiredBottom = parentHeight - margin

                    watermarkDragMinTransX = desiredLeft - watermarkView.left - bounds.left
                    watermarkDragMaxTransX = desiredRight - watermarkView.left - bounds.right
                    watermarkDragMinTransY = desiredTop - watermarkView.top - bounds.top
                    watermarkDragMaxTransY = desiredBottom - watermarkView.top - bounds.bottom
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - watermarkDragStartRawX
                    val dy = event.rawY - watermarkDragStartRawY
                    if (!watermarkDragMoved) {
                        val distance = kotlin.math.sqrt(dx * dx + dy * dy)
                        if (distance > watermarkTouchSlop) {
                            watermarkDragMoved = true
                        }
                    }
                    val targetX = safeCoerceIn(
                        watermarkDragStartTransX + dx,
                        watermarkDragMinTransX,
                        watermarkDragMaxTransX
                    )
                    val targetY = safeCoerceIn(
                        watermarkDragStartTransY + dy,
                        watermarkDragMinTransY,
                        watermarkDragMaxTransY
                    )
                    watermarkView.translationX = targetX
                    watermarkView.translationY = targetY
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (watermarkDragMoved) {
                        val density = resources.displayMetrics.density
                        val offsetXdp = (watermarkView.translationX / density).toInt()
                        val offsetYdp = (-watermarkView.translationY / density).toInt()
                        saveOffsetForIndexAndMode(getCurrentIndex(), currentMarkMode, offsetXdp, offsetYdp)
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        openWatermarkEditForMode(getSelectedModeForCurrentIndex())
                    }
                    true
                }
                else -> false
            }
        }
        return view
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

    private fun getOffsetKey(index: Int, mode: Int): String {
        return "${index}_$mode"
    }

    private fun saveOffsetForIndexAndMode(index: Int, mode: Int, offsetXdp: Int, offsetYdp: Int) {
        val key = getOffsetKey(index, mode)
        imageWatermarkOffsetXdp[key] = offsetXdp
        imageWatermarkOffsetYdp[key] = offsetYdp
    }

    private fun getOffsetForIndexAndMode(index: Int, mode: Int): Pair<Int, Int> {
        val key = getOffsetKey(index, mode)
        val x = imageWatermarkOffsetXdp[key] ?: 0
        val y = imageWatermarkOffsetYdp[key] ?: 0
        return x to y
    }

    private fun hasSavedOffsetForIndexAndMode(index: Int, mode: Int): Boolean {
        val key = getOffsetKey(index, mode)
        return imageWatermarkOffsetXdp.containsKey(key) || imageWatermarkOffsetYdp.containsKey(key)
    }

    private fun applySavedOffsetToPreview(index: Int, mode: Int) {
        val root = llPreviewWatermark ?: return
        val density = resources.displayMetrics.density
        val hasSavedOffset = hasSavedOffsetForIndexAndMode(index, mode)
        val (offsetXdp, offsetYdp) = getOffsetForIndexAndMode(index, mode)
        root.post {
            // 还原到对应图片 + 水印模式的偏移
            if (hasSavedOffset) {
                root.translationX = offsetXdp * density
                root.translationY = -offsetYdp * density
            } else {
                root.translationX = 0f
                root.translationY = 0f
            }

            val parent = binding.flWatermarkContainer
            val viewWidth = root.width.toFloat()
            val viewHeight = root.height.toFloat()
            val parentWidth = parent.width.toFloat()
            val parentHeight = parent.height.toFloat()
            if (viewWidth > 0f && viewHeight > 0f && parentWidth > 0f && parentHeight > 0f) {
                val bounds = calculateScaledBounds(
                    width = viewWidth,
                    height = viewHeight,
                    scaleX = root.scaleX,
                    scaleY = root.scaleY,
                    pivotX = root.pivotX,
                    pivotY = root.pivotY
                )
                val desiredLeft = 0f
                val desiredTop = 0f
                val desiredRight = parentWidth
                val desiredBottom = parentHeight

                val minTransX = desiredLeft - root.left - bounds.left
                val maxTransX = desiredRight - root.left - bounds.right
                val minTransY = desiredTop - root.top - bounds.top
                val maxTransY = desiredBottom - root.top - bounds.bottom

                if (!hasSavedOffset) {
                    // 新选择的水印未拖动过时，默认放到可视区域中心
                    val centerX = parentWidth / 2f
                    val centerY = parentHeight / 2f
                    val watermarkCenterX = root.left + bounds.left + bounds.width() / 2f
                    val watermarkCenterY = root.top + bounds.top + bounds.height() / 2f
                    root.translationX = centerX - watermarkCenterX
                    root.translationY = centerY - watermarkCenterY
                }

                val clampedX = safeCoerceIn(root.translationX, minTransX, maxTransX)
                val clampedY = safeCoerceIn(root.translationY, minTransY, maxTransY)
                if (clampedX != root.translationX || clampedY != root.translationY) {
                    LogUtil.d(
                        TAG,
                        "applySavedOffsetToPreview clamp index=$index mode=$mode raw=(${root.translationX},${root.translationY}) " +
                                "clamped=($clampedX,$clampedY) rangeX=($minTransX,$maxTransX) rangeY=($minTransY,$maxTransY)"
                    )
                    root.translationX = clampedX
                    root.translationY = clampedY
                }
            }

            LogUtil.d(
                TAG,
                "applySavedOffsetToPreview index=$index mode=$mode hasSavedOffset=$hasSavedOffset offsetDp=($offsetXdp,$offsetYdp)"
            )
        }
    }

    private fun updateWatermarkContainerBoundsForCurrentIndex(reason: String) {
        val index = getCurrentIndex()
        val holder = binding.rvPreviewPager.findViewHolderForAdapterPosition(index) as? PreviewImageHolder
        val imageView = holder?.imageView
        if (imageView == null) {
            LogUtil.d(TAG, "updateWatermarkContainerBounds skip: holder null index=$index reason=$reason")
            return
        }
        val drawable = imageView.drawable
        if (drawable == null) {
            LogUtil.d(TAG, "updateWatermarkContainerBounds skip: drawable null index=$index reason=$reason")
            return
        }
        val fl = binding.flPreviewWatermark
        if (fl.width <= 0 || fl.height <= 0) {
            LogUtil.d(TAG, "updateWatermarkContainerBounds skip: parent not laid out reason=$reason")
            return
        }

        val displayRect = calculateImageDisplayRectOnParent(
            parent = fl,
            imageView = imageView,
            drawable = drawable
        ) ?: return

        val left = displayRect.left.roundToInt().coerceIn(0, fl.width)
        val top = displayRect.top.roundToInt().coerceIn(0, fl.height)
        val width = displayRect.width().roundToInt().coerceAtLeast(0)
        val height = displayRect.height().roundToInt().coerceAtLeast(0)
        if (width <= 0 || height <= 0) {
            LogUtil.d(TAG, "updateWatermarkContainerBounds skip: invalid rect=$displayRect reason=$reason")
            return
        }

        val lp = (binding.flWatermarkContainer.layoutParams as? FrameLayout.LayoutParams)
            ?: FrameLayout.LayoutParams(width, height)
        lp.width = width
        lp.height = height
        lp.leftMargin = left
        lp.topMargin = top
        lp.gravity = Gravity.NO_GRAVITY
        binding.flWatermarkContainer.layoutParams = lp

        LogUtil.d(
            TAG,
            "updateWatermarkContainerBounds done index=$index reason=$reason rect=$displayRect lp=($left,$top,$width,$height)"
        )

        val mode = imageWatermarkConfigs[index] ?: currentMarkMode
        if (mode != -1) {
            applySavedOffsetToPreview(index, mode)
        }
    }

    private fun calculateImageDisplayRectOnParent(
        parent: View,
        imageView: ImageView,
        drawable: Drawable
    ): RectF? {
        val dw = drawable.intrinsicWidth
        val dh = drawable.intrinsicHeight
        if (dw <= 0 || dh <= 0) {
            LogUtil.d(TAG, "calculateImageDisplayRectOnParent invalid intrinsic=$dw x $dh")
            return null
        }
        val rect = RectF(0f, 0f, dw.toFloat(), dh.toFloat())
        imageView.imageMatrix.mapRect(rect)

        val locImage = IntArray(2)
        val locParent = IntArray(2)
        imageView.getLocationOnScreen(locImage)
        parent.getLocationOnScreen(locParent)
        val dx = (locImage[0] - locParent[0]).toFloat()
        val dy = (locImage[1] - locParent[1]).toFloat()
        rect.offset(dx, dy)

        val clamped = RectF(
            rect.left.coerceIn(0f, parent.width.toFloat()),
            rect.top.coerceIn(0f, parent.height.toFloat()),
            rect.right.coerceIn(0f, parent.width.toFloat()),
            rect.bottom.coerceIn(0f, parent.height.toFloat())
        )
        return clamped
    }

    private fun removeOffsetsForIndex(index: Int) {
        val prefix = "${index}_"
        imageWatermarkOffsetXdp.keys.filter { it.startsWith(prefix) }.forEach { imageWatermarkOffsetXdp.remove(it) }
        imageWatermarkOffsetYdp.keys.filter { it.startsWith(prefix) }.forEach { imageWatermarkOffsetYdp.remove(it) }
    }

    private fun shiftOffsetsAfterDelete(deletedIndex: Int) {
        val newX = mutableMapOf<String, Int>()
        val newY = mutableMapOf<String, Int>()
        imageWatermarkOffsetXdp.forEach { (key, value) ->
            val parts = key.split("_")
            val idx = parts.getOrNull(0)?.toIntOrNull()
            val mode = parts.getOrNull(1)?.toIntOrNull()
            if (idx == null || mode == null) return@forEach
            if (idx < deletedIndex) {
                newX[key] = value
            } else if (idx > deletedIndex) {
                newX["${idx - 1}_$mode"] = value
            }
        }
        imageWatermarkOffsetYdp.forEach { (key, value) ->
            val parts = key.split("_")
            val idx = parts.getOrNull(0)?.toIntOrNull()
            val mode = parts.getOrNull(1)?.toIntOrNull()
            if (idx == null || mode == null) return@forEach
            if (idx < deletedIndex) {
                newY[key] = value
            } else if (idx > deletedIndex) {
                newY["${idx - 1}_$mode"] = value
            }
        }
        imageWatermarkOffsetXdp.clear()
        imageWatermarkOffsetXdp.putAll(newX)
        imageWatermarkOffsetYdp.clear()
        imageWatermarkOffsetYdp.putAll(newY)
        LogUtil.d(TAG, "shiftOffsetsAfterDelete deletedIndex=$deletedIndex newSize=${imageWatermarkOffsetXdp.size}")
    }

    private fun calculateScaledBounds(
        width: Float,
        height: Float,
        scaleX: Float,
        scaleY: Float,
        pivotX: Float,
        pivotY: Float
    ): RectF {
        // 仅考虑缩放（ImageIngActivity 预览不做旋转），用于计算实际可见边界
        val left = pivotX - pivotX * scaleX
        val top = pivotY - pivotY * scaleY
        val right = pivotX + (width - pivotX) * scaleX
        val bottom = pivotY + (height - pivotY) * scaleY
        return RectF(left, top, right, bottom)
    }

    /**
     * 安全夹取：当区间异常（min > max）时退化为中点，避免 coerceIn 抛异常崩溃。
     */
    private fun safeCoerceIn(value: Float, min: Float, max: Float): Float {
        return if (min <= max) {
            value.coerceIn(min, max)
        } else {
            (min + max) / 2f
        }
    }

    private fun updateMultiBottomActionText() {
        val count = imageUris.size
        binding.btnApplyToAll.text = "确认添加(${count}张)"
    }

    /**
     * 应用水印配置到预览视图
     */
    private fun applySimpleMarkEntryToPreview(mode: Int) {
        // 加载该水印模式对应的配置（包含显隐状态、样式等）
        val entry = loadSimpleMarkEntryForMode(mode) ?: return
        val root = llPreviewWatermark ?: return

        // 获取布局中的各个功能性容器
        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        // 获取显示文案的 TextView
        val latView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkView = root.findViewById<TextView?>(R.id.tv_bz)

        // 优先使用最新定位数据；但若用户在编辑页手动输入过经纬度/海拔，则需要保留手动值
        val prefix = "watermark_${mode}_"
        val altitudeManual = MMKVUtils.getBoolean("${prefix}altitude_manual", false)
        val displayLat = resolveLatLngText(entry)
        val displayAltitude = when {
            altitudeManual -> entry.elevation
            previewAltitude.isNotBlank() -> previewAltitude
            else -> entry.elevation
        }

        // 判断各模块是否需要显示：配置开启且文案不为空
        val showLat = entry.isLatShow && displayLat.isNotBlank()
        val showAltitude = entry.isShowElevation && displayAltitude.isNotBlank()
        val showRemark = entry.isShowRemark && entry.remark.isNotBlank()

        // 更新文案显示
        latView?.text = displayLat
        altitudeView?.text = displayAltitude
        remarkView?.text = entry.remark

        // 更新各容器的可见性
        latLngContainer?.visibility = if (showLat) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 如果经纬度、海拔或备注有任意一个显示，则显示外层容器
        val anyExtraVisible = showLat || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        // 针对特定模式（如问题描述模式）的特殊处理
        if (mode == 21) {
            val tvExtra = root.findViewById<TextView?>(R.id.tvPreviewProblem)
            if (tvExtra != null) {
                val remark = if (entry.remark.isNotBlank()) entry.remark else "输入问题备注"
                tvExtra.text = "问题描述： $remark"
            }
        }

        // 应用缩放比例样式
        val weightValue = entry.weight
        if (!weightValue.isNullOrBlank()) {
            try {
                val progress = weightValue.toInt()
                ToolUtils.applyWatermarkScale(
                    view = root,
                    progress = progress,
                    useBottomLeftPivot = true,
                    useBenchmark = true,
                    logTag = TAG
                )
            } catch (e: Exception) {
                LogUtil.e(TAG, "applyStyleToPreviewRoot parse weight exception=${e.message}")
            }
        }

        val colorValue = entry.colorS
        if (!colorValue.isNullOrBlank()) {
            try {
                setTextColorForAllTextViews(root, colorValue.toInt())
            } catch (_: Exception) {
            }
        }
    }

    private fun resolveLatLngText(entry: SimpleMarkRntry): String {
        val saved = entry.lat.orEmpty()
        // 若用户手动编辑过经纬度，则优先使用保存值；否则使用最新定位数据
        return if (isLatLngManuallyEditedValue(saved)) {
            saved
        } else {
            previewLat.ifBlank { saved }
        }
    }

    private fun isLatLngManuallyEditedValue(value: String): Boolean {
        val raw = value.trim()
        if (raw.isBlank()) {
            return false
        }
        // 手动格式通常带有：方向(N/E)、度数符号、英文/中文逗号等；默认自动填充一般不会包含这些特征
        val normalized = raw.replace(" ", "")
        return normalized.contains("北纬") ||
                normalized.contains("南纬") ||
                normalized.contains("东经") ||
                normalized.contains("西经") ||
                normalized.contains('\u00B0') ||
                normalized.contains('掳') ||
                normalized.contains(',') ||
                normalized.contains('，') ||
                normalized.endsWith("N", ignoreCase = true) ||
                normalized.endsWith("S", ignoreCase = true) ||
                normalized.endsWith("E", ignoreCase = true) ||
                normalized.endsWith("W", ignoreCase = true)
    }

    private fun applyBasicFieldTextsToWatermark(mode: Int, root: View, entry: SimpleMarkRntry?) {
        val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
        if (locationView != null) {
            val raw = previewLocation.trim()
            val display = if (mode in 15..20) {
                raw.removePrefix("地点：").removePrefix("地点:").trimStart()
            } else {
                raw
            }
            locationView.text = display
        }

        val weatherText = entry?.weather?.takeIf { it.isNotBlank() } ?: previewExtra
        val weatherView =
            root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: root.findViewById<TextView?>(R.id.tvPreviewExtra)
        if (weatherView != null) {
            if (weatherView.id == R.id.tvPreviewWeather) {
                val display = if (weatherText.isBlank()) "暂无" else weatherText
                weatherView.text = if (display.startsWith("天气：")) display else "天气：$display"
            } else {
                weatherView.text = weatherText
            }
        }
    }

    private fun applyGCMarkEntryToPreview(mode: Int, root: View) {
        if (mode !in 15..20) {
            return
        }
        val json = MMKVUtils.getString(getGCMarkKeyForMode(mode))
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
                contentView?.text = "施工内容：${entry.sgConten}"
            }
            if (entry.sgArea.isNotBlank()) {
                areaView?.text = "施工区域：${entry.sgArea}"
            }
            if (entry.leader.isNotBlank()) {
                leaderView?.text = "施工负责人：${entry.leader}"
            }
            if (entry.supervisor.isNotBlank()) {
                supervisorView?.text = "监理负责人：${entry.supervisor}"
            }
            if (entry.buildUnit.isNotBlank()) {
                buildUnitView?.text = "建设单位：${entry.buildUnit}"
            }
            if (entry.monitorUnit.isNotBlank()) {
                monitorUnitView?.text = "监理单位：${entry.monitorUnit}"
            }
            if (entry.designUnit.isNotBlank()) {
                designUnitView?.text = "设计单位：${entry.designUnit}"
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "applyGCMarkEntryToPreview exception=${e.message}")
        }
    }

    private fun getGCMarkKeyForMode(mode: Int): String {
        return "gc_mark_entry_$mode"
    }

    private fun applyVisibilityConfigToPreview(mode: Int, root: View) {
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
            "applyVisibilityConfigToPreview mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation " +
                    "content=$showProjectContent area=$showProjectArea leader=$showLeader"
        )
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

    /**
     * 从 MMKV 加载指定模式的水印配置信息
     */
    private fun loadSimpleMarkEntryForMode(mode: Int): SimpleMarkRntry? {
        val key = "simple_mark_entry_$mode"
        val json = MMKVUtils.getString(key)
        if (json.isNullOrBlank()) {
            LogUtil.d(TAG, "loadSimpleMarkEntryForMode empty for mode=$mode")
            return null
        }
        return try {
            val entry = GsonTools.fromJson(json, SimpleMarkRntry::class.java)
            LogUtil.d(TAG, "loadSimpleMarkEntryForMode success: mode=$mode")
            entry
        } catch (e: Exception) {
            LogUtil.e(TAG, "loadSimpleMarkEntryForMode error: ${e.message}")
            null
        }
    }

    private fun recordRecentWatermark(mode: Int) {
        if (mode <= 0) return

        val recentJson = MMKVUtils.getString(SpContent.RECENT_WATERMARKS)
        val recentList = if (recentJson.isNullOrBlank()) {
            mutableListOf<Int>()
        } else {
            try {
                GsonTools.fromJson(recentJson, Array<Int>::class.java).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }
        }

        // 如果已存在，先移除再加到最前面
        recentList.remove(mode)
        recentList.add(0, mode)

        // 最多保留 10 个
        if (recentList.size > 10) {
            recentList.removeAt(recentList.size - 1)
        }

        val newJson = GsonTools.toJson(recentList)
        MMKVUtils.put(SpContent.RECENT_WATERMARKS, newJson)
        LogUtil.d(TAG, "recordRecentWatermark mode=$mode recentList=$newJson")
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    private fun setupRecyclerView() {
        val layoutManager =
            LinearLayoutManager(this, RecyclerView.HORIZONTAL, false)
        binding.rvPreviewPager.layoutManager = layoutManager
        binding.rvPreviewPager.adapter = previewAdapter
        binding.rvPreviewPager.itemAnimator = null
        binding.rvPreviewPager.setHasFixedSize(true)

        previewSnapHelper.attachToRecyclerView(binding.rvPreviewPager)

        LogUtil.d(TAG, "setupRecyclerView complete")
    }

    /**
     * 获取当前正在预览的图片索引
     */
    private fun getCurrentIndex(): Int {
        if (imageUris.isEmpty()) return 0
        val layoutManager = binding.rvPreviewPager.layoutManager as? LinearLayoutManager
        val snapView = layoutManager?.let { previewSnapHelper.findSnapView(it) }
        val index = if (snapView != null) {
            layoutManager.getPosition(snapView)
        } else {
            layoutManager?.findFirstVisibleItemPosition() ?: 0
        }
        val safeIndex = if (index in imageUris.indices) index else initialPreviewIndex
        initialPreviewIndex = safeIndex.coerceIn(0, imageUris.lastIndex)
        return initialPreviewIndex
    }

    private fun loadFromIntent() {
        val uriStrings = intent.getStringArrayListExtra(EXTRA_IMAGE_URIS)
        val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0)
        val initialMode = intent.getIntExtra(EXTRA_INITIAL_WATERMARK_MODE, Int.MIN_VALUE)
        isEditMode = intent.getBooleanExtra(EXTRA_EDIT_MODE, false)
        forceDetailUi = intent.getBooleanExtra(EXTRA_FORCE_DETAIL_UI, false)
        if (initialMode > 0) {
            currentMarkMode = initialMode
        }
        LogUtil.d(
            TAG,
            "loadFromIntent uriSize=${uriStrings?.size ?: 0} startIndex=$startIndex initialMode=$initialMode currentMode=$currentMarkMode isEditMode=$isEditMode"
        )

        if (uriStrings.isNullOrEmpty()) {
            Toast.makeText(this, "没有可预览的图片", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        imageUris.clear()
        uriStrings.forEach { value ->
            try {
                val uri = Uri.parse(value)
                imageUris.add(uri)
            } catch (e: Exception) {
                LogUtil.e(TAG, "parse uri error value=$value message=${e.message}")
            }
        }

        // 批量模式下必须为每张图建立独立水印配置，避免只修改某张时影响其它图片。
        imageWatermarkConfigs.clear()
        imageUris.indices.forEach { index ->
            imageWatermarkConfigs[index] = currentMarkMode
        }
        LogUtil.d(
            TAG,
            "loadFromIntent init watermark configs size=${imageWatermarkConfigs.size} defaultMode=$currentMarkMode"
        )

        previewAdapter.notifyDataSetChanged()

        initialPreviewIndex = startIndex.coerceIn(0, (imageUris.size - 1).coerceAtLeast(0))
        binding.rvPreviewPager.scrollToPosition(initialPreviewIndex)
        binding.rvPreviewPager.post {
            binding.rvPreviewPager.scrollToPosition(initialPreviewIndex)
        }

        LogUtil.d(TAG, "loadFromIntent finish size=${imageUris.size}")
    }

    private fun openAddWatermarkEditorPage() {
        val index = getCurrentIndex()
        if (index !in imageUris.indices) {
            Toast.makeText(this, "当前图片不存在", Toast.LENGTH_SHORT).show()
            return
        }
        val uri = imageUris[index]
        val mode = imageWatermarkConfigs[index] ?: currentMarkMode
        val intent = Intent(this, AddWatermarkActivity::class.java).apply {
            putStringArrayListExtra(EXTRA_IMAGE_URIS, arrayListOf(uri.toString()))
            putExtra(EXTRA_START_INDEX, 0)
            putExtra(EXTRA_INITIAL_WATERMARK_MODE, mode)
            putExtra(EXTRA_EDIT_MODE, true)
        }
        startActivity(intent)
    }

    /**
     * 多图模式：批量渲染并保存到缓存
     */
    private fun renderAndSaveMultiImages() {
        if (isRenderingMultiImages) {
            LogUtil.d(TAG, "renderAndSaveMultiImages ignore because already running")
            return
        }
        isRenderingMultiImages = true
        // 记录所有使用的水印
        val usedModes = mutableSetOf<Int>()
        imageUris.indices.forEach { i ->
            usedModes.add(imageWatermarkConfigs[i] ?: currentMarkMode)
        }
        usedModes.forEach { mode ->
            if (mode != -1) recordRecentWatermark(mode)
        }

        lifecycleScope.launch {
            showLoading()
            val cachedPaths = withContext(Dispatchers.IO) {
                val paths = ArrayList<String>()
                imageUris.forEachIndexed { index, uri ->
                    try {
                        // 1. 加载原图
                        val inputStream = contentResolver.openInputStream(uri)
                        val originalBitmap = BitmapFactory.decodeStream(inputStream)
                        inputStream?.close()

                        if (originalBitmap != null) {
                            // 2. 获取水印模式并渲染
                            val mode = imageWatermarkConfigs[index] ?: currentMarkMode
                            val resultBitmap = renderWatermarkOnBitmap(originalBitmap, mode, index)
                            
                            // 3. 保存到缓存
                            val cachedPath = ToolUtils.saveBitmapToCache(
                                this@ImageIngActivity,
                                resultBitmap,
                                "multi_wm_${System.currentTimeMillis()}_$index.jpg"
                            )
                            cachedPath?.let { paths.add(it) }
                            
                            originalBitmap.recycle()
                            resultBitmap.recycle()
                        }
                    } catch (e: Exception) {
                        LogUtil.e(TAG, "renderAndSaveMultiImages error at index $index: ${e.message}")
                    }
                }
                paths
            }
            hideLoading()
            isRenderingMultiImages = false
            
            if (cachedPaths.isNotEmpty()) {
                val intent = Intent(this@ImageIngActivity, ImageResultActivity::class.java)
                intent.putStringArrayListExtra(ImageResultActivity.EXTRA_IMAGE_PATHS, cachedPaths)
                startActivity(intent)
            } else {
                Toast.makeText(this@ImageIngActivity, "图片处理失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * 单图模式：直接保存当前预览的水印图
     */
    private fun saveSingleImage() {
        val index = getCurrentIndex()
        val mode = imageWatermarkConfigs[index] ?: currentMarkMode
        LogUtil.d(TAG, "saveSingleImage index=$index mode=$mode")
        if (mode == -1) {
            Toast.makeText(this, "未选择水印", Toast.LENGTH_SHORT).show()
            return
        }

        recordRecentWatermark(mode)

        lifecycleScope.launch {
            showLoading()
            val savedUriOrPath = withContext(Dispatchers.IO) {
                try {
                    val uri = imageUris[index]
                    val inputStream = contentResolver.openInputStream(uri)
                    val originalBitmap = BitmapFactory.decodeStream(inputStream)
                    inputStream?.close()

                    if (originalBitmap != null) {
                        val resultBitmap = renderWatermarkOnBitmap(originalBitmap, mode, index)
                        
                        // 保存到缓存临时文件
                        val tempPath = ToolUtils.saveBitmapToCache(
                            this@ImageIngActivity,
                            resultBitmap,
                            "single_wm_${System.currentTimeMillis()}.jpg"
                        )
                        
                        // 同步到相册
                        val savedGalleryPathOrUri = if (tempPath != null) {
                            ToolUtils.saveImageToGallery(this@ImageIngActivity, tempPath)
                        } else {
                            null
                        }
                        
                        originalBitmap.recycle()
                        resultBitmap.recycle()
                        savedGalleryPathOrUri
                    } else null
                } catch (e: Exception) {
                    LogUtil.e(TAG, "saveSingleImage error: ${e.message}")
                    null
                }
            }
            hideLoading()
            if (!savedUriOrPath.isNullOrBlank()) {
                markAlbumNeedRefresh(savedMediaUri = savedUriOrPath, isVideo = false)
                Toast.makeText(this@ImageIngActivity, "已保存到相册", Toast.LENGTH_SHORT).show()
                finish()
            } else {
                Toast.makeText(this@ImageIngActivity, "保存失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    /**
     * 将水印渲染到位图上
     */
    private suspend fun renderWatermarkOnBitmap(originalBitmap: Bitmap, mode: Int, index: Int): Bitmap {
        return withContext(Dispatchers.Main) {
            // 临时创建一个用于渲染的水印布局
            val layoutResId = getLayoutResIdForMode(mode)
            val watermarkView = View.inflate(this@ImageIngActivity, layoutResId, null)
            
            // 填充数据
            val exportWeekPrefix = WatermarkDateTimeUtils.detectWeekPrefix(
                watermarkView.findViewById<TextView?>(R.id.tvPreviewWeek)?.text
            )
            applyDateTimeToWatermarkRoot(
                root = watermarkView,
                timeText = previewTime,
                dateText = previewDate,
                weekText = previewWeek,
                weekPrefix = exportWeekPrefix
            )

            val entry = loadSimpleMarkEntryForMode(mode)
            applyBasicFieldTextsToWatermark(mode, watermarkView, entry)

            // 应用高级配置（经纬度、海拔、备注等）
            if (entry != null) {
                val prefix = "watermark_${mode}_"
                val altitudeManual = MMKVUtils.getBoolean("${prefix}altitude_manual", false)
                val displayLat = resolveLatLngText(entry)
                val displayAltitude = when {
                    altitudeManual -> entry.elevation
                    previewAltitude.isNotBlank() -> previewAltitude
                    else -> entry.elevation
                }
                
                watermarkView.findViewById<TextView>(R.id.tv_jw)?.text = displayLat
                watermarkView.findViewById<TextView>(R.id.tv_hb)?.text = displayAltitude
                watermarkView.findViewById<TextView>(R.id.tv_bz)?.text = entry.remark

                watermarkView.findViewById<View>(R.id.ll_jwd)?.visibility = if (entry.isLatShow && displayLat.isNotBlank()) View.VISIBLE else View.GONE
                watermarkView.findViewById<View>(R.id.ll_hb)?.visibility = if (entry.isShowElevation && displayAltitude.isNotBlank()) View.VISIBLE else View.GONE
                watermarkView.findViewById<View>(R.id.ll_bz)?.visibility = if (entry.isShowRemark && entry.remark.isNotBlank()) View.VISIBLE else View.GONE
                
                val anyExtra = (entry.isLatShow && displayLat.isNotBlank()) || 
                               (entry.isShowElevation && displayAltitude.isNotBlank()) || 
                               (entry.isShowRemark && entry.remark.isNotBlank())
                watermarkView.findViewById<View>(R.id.ll_other)?.visibility = if (anyExtra) View.VISIBLE else View.GONE
            }

            applyGCMarkEntryToPreview(mode, watermarkView)
            applyVisibilityConfigToPreview(mode, watermarkView)
            val colorValue = entry?.colorS
            if (!colorValue.isNullOrBlank()) {
                try {
                    setTextColorForAllTextViews(watermarkView, colorValue.toInt())
                } catch (_: Exception) {
                }
            }

            // 获取预览时的缩放进度
            val weightProgress = try { entry?.weight?.toInt() ?: 100 } catch (e: Exception) { 100 }
            val baseScaleFactor = (0.8f + (1.3f - 0.8f) * (weightProgress / 100f))
            val (offsetXdp, offsetYdp) = getOffsetForIndexAndMode(index, mode)
            val density = resources.displayMetrics.density
            val offsetXpx = offsetXdp * density
            val offsetYpx = offsetYdp * density
            val containerWidth = binding.flWatermarkContainer.width
                .takeIf { it > 0 }
                ?: binding.flPreviewWatermark.width.takeIf { it > 0 }
                ?: binding.rvPreviewPager.width.takeIf { it > 0 }
                ?: resources.displayMetrics.widthPixels
            val containerHeight = binding.flWatermarkContainer.height
                .takeIf { it > 0 }
                ?: binding.flPreviewWatermark.height.takeIf { it > 0 }
                ?: binding.rvPreviewPager.height.takeIf { it > 0 }
                ?: resources.displayMetrics.heightPixels

            val fitScale = kotlin.math.min(
                containerWidth.toFloat() / originalBitmap.width.toFloat(),
                containerHeight.toFloat() / originalBitmap.height.toFloat()
            ).takeIf { it > 0f } ?: 1f
            val displayWidth = originalBitmap.width * fitScale
            val displayHeight = originalBitmap.height * fitScale
            val exportOffsetXpx = if (displayWidth > 0f) offsetXpx * (containerWidth / displayWidth) else offsetXpx
            val exportOffsetYpx = if (displayHeight > 0f) offsetYpx * (containerHeight / displayHeight) else offsetYpx
            val previewRoot = llPreviewWatermark
            val isCurrent = index == getCurrentIndex()
            val scaleFactor = if (isCurrent && previewRoot != null && previewRoot.width > 0 && previewRoot.height > 0) {
                previewRoot.scaleX.coerceAtLeast(0.1f)
            } else {
                // 非当前页（批量导出）回退到与预览同规则的 benchmark 缩放
                val screenBenchmarkScale =
                    (resources.displayMetrics.widthPixels.toFloat() / EXPORT_REFERENCE_WIDTH).coerceAtLeast(0.1f)
                (baseScaleFactor * screenBenchmarkScale).coerceAtLeast(0.1f)
            }

            LogUtil.d(
                TAG,
                "renderWatermarkOnBitmap index=$index mode=$mode baseScale=$baseScaleFactor previewScale=${previewRoot?.scaleX} " +
                        "scaleFactor=$scaleFactor container=$containerWidth x $containerHeight " +
                        "offsetDp=($offsetXdp,$offsetYdp) offsetPx=($offsetXpx,$offsetYpx) " +
                        "display=$displayWidth x $displayHeight exportOffsetPx=($exportOffsetXpx,$exportOffsetYpx)"
            )

            ToolUtils.addWatermarkToBitmap(
                originalBitmap,
                watermarkView,
                containerWidth,
                scaleFactor,
                offsetX = exportOffsetXpx,
                offsetY = exportOffsetYpx,
                containerHeight = containerHeight,
                marginFraction = 0f
            )
        }
    }

    private inner class PreviewImageAdapter(
        private val items: List<Uri>,
        private val glideOptions: RequestOptions,
    ) : RecyclerView.Adapter<PreviewImageHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PreviewImageHolder {
            val imageView = ImageView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                // 预览页需要展示完整照片（不裁剪），避免加水印时看起来“放大被切割”
                scaleType = ImageView.ScaleType.FIT_CENTER
                adjustViewBounds = false
            }
            return PreviewImageHolder(imageView)
        }

        override fun onBindViewHolder(holder: PreviewImageHolder, position: Int) {
            val uri = items.getOrNull(position) ?: return
            Glide.with(holder.imageView.context)
                .load(uri)
                .apply(glideOptions)
                .listener(object : RequestListener<Drawable> {
                    override fun onLoadFailed(
                        e: GlideException?,
                        model: Any?,
                        target: Target<Drawable>,
                        isFirstResource: Boolean
                    ): Boolean {
                        LogUtil.e(
                            TAG,
                            "preview image load failed pos=${holder.bindingAdapterPosition} msg=${e?.message}"
                        )
                        return false
                    }

                    override fun onResourceReady(
                        resource: Drawable,
                        model: Any,
                        target: Target<Drawable>,
                        dataSource: DataSource,
                        isFirstResource: Boolean
                    ): Boolean {
                        holder.imageView.post {
                            val adapterPos = holder.bindingAdapterPosition
                            if (adapterPos == RecyclerView.NO_POSITION) {
                                return@post
                            }
                            if (adapterPos == getCurrentIndex()) {
                                updateWatermarkContainerBoundsForCurrentIndex(reason = "imageReady")
                            }
                        }
                        return false
                    }
                })
                .into(holder.imageView)
        }

        override fun getItemCount(): Int {
            return items.size
        }
    }

    private class PreviewImageHolder(val imageView: ImageView) : RecyclerView.ViewHolder(imageView)
}
