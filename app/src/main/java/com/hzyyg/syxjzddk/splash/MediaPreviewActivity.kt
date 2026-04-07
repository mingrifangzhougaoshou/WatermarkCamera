package com.hzyyg.syxjzddk.splash

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.RectF
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.TextUtils
import android.view.Gravity
import android.view.KeyEvent
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.arthenica.mobileffmpeg.Config
import com.arthenica.mobileffmpeg.FFmpeg
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityMediaPreviewBinding
import com.hzyyg.syxjzddk.databinding.ItemMediaPreviewBinding
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.entry.waterEntry.GCMarkEntry
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
import com.hzyyg.syxjzddk.pop.WatermarkListPopup
import com.hzyyg.syxjzddk.pop.WarmTipPopup
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark1Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark2Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark3Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark4Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark42Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark5Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermarkActivity
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.lxj.xpopup.XPopup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaPreviewActivity : BaseActivity<ActivityMediaPreviewBinding>() {

    companion object {
        private const val TAG = "MediaPreviewActivity"
        private const val CATEGORY_COMMON = 0
        private const val CATEGORY_CHECKIN = 1
        private const val CATEGORY_PROJECT = 2
        private const val CATEGORY_PROPERTY = 3
        const val EXTRA_MEDIA_URIS = "extra_media_uris"
        const val EXTRA_MEDIA_TYPES = "extra_media_types"
        const val EXTRA_START_INDEX = "extra_start_index"
        const val TYPE_IMAGE = 0
        const val TYPE_VIDEO = 1
        private const val VIDEO_WATERMARK_BITMAP_SCALE = 12f
        private const val VIDEO_WATERMARK_MPEG4_Q_VALUE = "1"
        private const val VIDEO_WATERMARK_H264_CRF_VALUE = "8"
        private const val VIDEO_WATERMARK_H264_PRESET = "veryslow"
    }

    private val mediaList = mutableListOf<MediaItem>()
    private val snapHelper = PagerSnapHelper()
    private lateinit var previewAdapter: MediaPreviewAdapter
    private var currentIndex = 0
    private var hasDeletedAlbumMedia = false
    private var latestSavedMediaUri: String? = null
    private var latestSavedMediaIsVideo: Boolean = false
    private var selectedVideoWatermarkMode: Int = 1
    private var isVideoWatermarkEditing = false
    private var pendingVideoSourceUri: Uri? = null
    private var pendingVideoWatermarkMode: Int = 1
    private var pendingOverlayScale: Float = 1f
    private var pendingOverlayNormX: Float = 0.05f
    private var pendingOverlayNormY: Float = 0.80f
    private var pendingOverlayWidthRatio: Float = 0f
    private var pendingOverlayHeightRatio: Float = 0f
    private var editingWatermarkView: View? = null
    private var editingVideoHolder: MediaPreviewAdapter.MediaHolder? = null
    private var overlayTouchSlop: Int = 0
    private var preserveVideoWatermarkEditOnPause: Boolean = false

    override fun outNavigationBars(): View? = binding.root

    override fun initView() {
        overlayTouchSlop = ViewConfiguration.get(this).scaledTouchSlop
        binding.ivBack.setOnClickListener {
            handleBackAction()
        }
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleBackAction()
            }
        })
        binding.tvSave.setOnClickListener { savePendingVideoWatermark() }
        binding.btnAddWatermark.setOnClickListener { onAddWatermarkClick() }
        binding.btnDelete.setOnClickListener { requestDeleteCurrentMedia() }
        setupRecyclerView()
        loadFromIntent()
    }

    override fun initData() {}
    override fun observeData() {}
    override fun setListeners() {}
    override fun showLoading() {}

    override fun onBackPressed() {
        handleBackAction()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            handleBackAction()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleBackAction() {
        if (isVideoWatermarkEditing) {
            showUnsavedVideoExitConfirm()
            return
        }
        finish()
    }

    private fun showUnsavedVideoExitConfirm() {
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "温馨提示\n您当前的视频未保存，返回后该视频将不会保存，请确认是否返回？",
                    cancelText = "确定",
                    confirmText = "取消",
                    cancelTextColor = ContextCompat.getColor(this, R.color.color_333333),
                    confirmTextColor = ContextCompat.getColor(this, R.color.color_FFC13B),
                    onCancel = {
                        clearVideoWatermarkEditState(keepSelection = true)
                        finish()
                    },
                    onConfirm = {}
                )
            )
            .show()
    }

    private fun setupRecyclerView() {
        previewAdapter = MediaPreviewAdapter(mediaList) { playingIndex ->
            currentIndex = playingIndex
            updateHeader()
        }
        val layoutManager = LinearLayoutManager(this, RecyclerView.HORIZONTAL, false)
        binding.rvMediaPager.layoutManager = layoutManager
        binding.rvMediaPager.adapter = previewAdapter
        snapHelper.attachToRecyclerView(binding.rvMediaPager)
        binding.rvMediaPager.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                if (newState == RecyclerView.SCROLL_STATE_IDLE) {
                    val snap = snapHelper.findSnapView(layoutManager) ?: return
                    val idx = layoutManager.getPosition(snap)
                    if (idx in mediaList.indices && idx != currentIndex) {
                        if (isVideoWatermarkEditing) {
                            clearVideoWatermarkEditState(keepSelection = true)
                        }
                        currentIndex = idx
                        previewAdapter.currentIndex = currentIndex
                        previewAdapter.notifyDataSetChanged()
                        updateHeader()
                    }
                }
            }
        })
    }

    private fun loadFromIntent() {
        val uris = intent.getStringArrayListExtra(EXTRA_MEDIA_URIS).orEmpty()
        val types = intent.getIntegerArrayListExtra(EXTRA_MEDIA_TYPES).orEmpty()
        val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0)
        if (uris.isEmpty()) {
            finish()
            return
        }
        mediaList.clear()
        uris.forEachIndexed { index, value ->
            val type = types.getOrNull(index) ?: TYPE_IMAGE
            mediaList.add(MediaItem(Uri.parse(value), type == TYPE_VIDEO))
        }
        previewAdapter.currentIndex = startIndex.coerceIn(0, mediaList.lastIndex)
        currentIndex = previewAdapter.currentIndex
        previewAdapter.notifyDataSetChanged()
        binding.rvMediaPager.scrollToPosition(currentIndex)
        updateHeader()
    }

    private fun updateHeader() {
        val total = mediaList.size
        binding.tvIndex.text = if (total == 0) "0/0" else "${currentIndex + 1}/$total"
        updateActionButtons()
    }

    private fun onAddWatermarkClick() {
        val item = mediaList.getOrNull(currentIndex) ?: return
        if (item.isVideo) {
            return
        }
        val intent = Intent(this, AddWatermarkActivity::class.java).apply {
            putStringArrayListExtra(
                ImageIngActivity.EXTRA_IMAGE_URIS,
                arrayListOf(item.uri.toString())
            )
            putExtra(ImageIngActivity.EXTRA_START_INDEX, 0)
            putExtra(ImageIngActivity.EXTRA_EDIT_MODE, true)
            putExtra(ImageIngActivity.EXTRA_FORCE_DETAIL_UI, false)
        }
        startActivity(intent)
    }

    private fun updateActionButtons() {
        val item = mediaList.getOrNull(currentIndex)
        val isVideoItem = item?.isVideo == true
        if (isVideoItem && isVideoWatermarkEditing) {
            clearVideoWatermarkEditState(keepSelection = true)
        }
        binding.btnAddWatermark.visibility = if (isVideoItem) View.GONE else View.VISIBLE
        binding.viewActionSpacer.visibility = if (isVideoItem) View.GONE else View.VISIBLE
        if (isVideoItem) {
            binding.tvSave.visibility = View.GONE
        }
    }

    private fun showVideoWatermarkPopup(sourceUri: Uri) {
        val now = Date(System.currentTimeMillis())
        val previewTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val previewDate = WatermarkDateTimeUtils.formatDateForMode(
            selectedVideoWatermarkMode,
            now,
            Locale.getDefault()
        )
        val previewLocation = "地点：暂无"
        val previewExtra =
            loadSimpleMarkEntryForMode(selectedVideoWatermarkMode)?.weather?.takeIf { it.isNotBlank() }
                ?: "天气：暂无"
        XPopup.Builder(this)
            .asCustom(
                WatermarkListPopup(
                    this,
                    selectedVideoWatermarkMode,
                    true,
                    previewTime,
                    previewDate,
                    previewLocation,
                    previewExtra,
                    useBenchmark = true
                ).apply {
                    setOnItemClickListener { mode ->
                        selectedVideoWatermarkMode = mode
                        enterVideoWatermarkEdit(sourceUri, mode)
                    }
                }
            )
            .show()
    }

    private fun enterVideoWatermarkEdit(sourceUri: Uri, mode: Int) {
        val holder = getCurrentVideoHolder()
        if (holder == null) {
            Toast.makeText(this, "当前视频未准备好", Toast.LENGTH_SHORT).show()
            return
        }
        clearVideoWatermarkEditState(keepSelection = true)
        val wmView = createWatermarkRenderView(mode, holder.binding.flVideoContainer)
        val entry = loadSimpleMarkEntryForMode(mode)
        pendingOverlayScale = resolveOverlayScale(entry)
        pendingVideoSourceUri = sourceUri
        pendingVideoWatermarkMode = mode
        pendingOverlayNormX = 0.05f
        pendingOverlayNormY = 0.80f
        val overlayLayoutParams = (wmView.layoutParams as? FrameLayout.LayoutParams)
            ?: FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        overlayLayoutParams.gravity = Gravity.TOP or Gravity.START
        holder.binding.flVideoContainer.addView(wmView, overlayLayoutParams)
        holder.binding.videoView.setMediaController(null)
        holder.binding.videoView.setOnTouchListener { _, _ -> isVideoWatermarkEditing }
        holder.binding.flVideoContainer.setOnTouchListener { _, _ -> isVideoWatermarkEditing }
        editingVideoHolder = holder
        editingWatermarkView = wmView
        isVideoWatermarkEditing = true
        binding.tvSave.visibility = View.VISIBLE
        wmView.post {
            val rect = getVideoContentRect(holder)
            applyOverlayScaleAndPosition(wmView, rect)
            attachOverlayDrag(wmView, rect)
        }
    }

    private fun getCurrentVideoHolder(): MediaPreviewAdapter.MediaHolder? {
        val item = mediaList.getOrNull(currentIndex) ?: return null
        if (!item.isVideo) return null
        return binding.rvMediaPager.findViewHolderForAdapterPosition(currentIndex) as? MediaPreviewAdapter.MediaHolder
    }

    private fun getVideoContentRect(holder: MediaPreviewAdapter.MediaHolder): RectF {
        val videoView = holder.binding.videoView
        val container = holder.binding.flVideoContainer
        if (videoView.width > 0 && videoView.height > 0) {
            return RectF(
                videoView.x,
                videoView.y,
                videoView.x + videoView.width,
                videoView.y + videoView.height
            )
        }
        return RectF(0f, 0f, container.width.toFloat(), container.height.toFloat())
    }

    private fun applyOverlayScaleAndPosition(wmView: View, videoRect: RectF) {
        val scale = pendingOverlayScale.coerceIn(0.5f, 2.0f)
        wmView.pivotX = 0f
        wmView.pivotY = 0f
        wmView.scaleX = scale
        wmView.scaleY = scale
        val scaledW = wmView.width * scale
        val scaledH = wmView.height * scale
        val margin = 24f
        val left = (videoRect.left + margin).coerceAtMost(videoRect.right - scaledW)
        val top = (videoRect.bottom - scaledH - margin).coerceAtLeast(videoRect.top)
        wmView.x = left
        wmView.y = top
        updateOverlayNormPosition(wmView, videoRect)
        updateOverlaySizeRatio(wmView, videoRect)
    }

    private fun attachOverlayDrag(wmView: View, videoRect: RectF) {
        var startRawX = 0f
        var startRawY = 0f
        var startX = 0f
        var startY = 0f
        var moved = false
        var pinchStartDistance = 0f
        var pinchStartScale = 1f
        var isPinching = false
        wmView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    binding.rvMediaPager.requestDisallowInterceptTouchEvent(true)
                    wmView.parent?.requestDisallowInterceptTouchEvent(true)
                    startRawX = event.rawX
                    startRawY = event.rawY
                    startX = wmView.x
                    startY = wmView.y
                    moved = false
                    isPinching = false
                    true
                }

                MotionEvent.ACTION_POINTER_DOWN -> {
                    binding.rvMediaPager.requestDisallowInterceptTouchEvent(true)
                    wmView.parent?.requestDisallowInterceptTouchEvent(true)
                    if (event.pointerCount >= 2) {
                        pinchStartDistance = distance(event)
                        pinchStartScale = wmView.scaleX
                        isPinching = pinchStartDistance > 0f
                    }
                    true
                }

                MotionEvent.ACTION_MOVE -> {
                    if (isPinching && event.pointerCount >= 2) {
                        val currentDistance = distance(event)
                        if (pinchStartDistance > 0f && currentDistance > 0f) {
                            val targetScale = (pinchStartScale * (currentDistance / pinchStartDistance))
                                .coerceIn(0.5f, 2.0f)
                            wmView.scaleX = targetScale
                            wmView.scaleY = targetScale
                            pendingOverlayScale = targetScale
                            clampOverlayInsideVideo(wmView, videoRect)
                            updateOverlayNormPosition(wmView, videoRect)
                            updateOverlaySizeRatio(wmView, videoRect)
                        }
                        return@setOnTouchListener true
                    }
                    val dx = event.rawX - startRawX
                    val dy = event.rawY - startRawY
                    if (!moved && kotlin.math.sqrt(dx * dx + dy * dy) > overlayTouchSlop) {
                        moved = true
                    }
                    wmView.x = startX + dx
                    wmView.y = startY + dy
                    clampOverlayInsideVideo(wmView, videoRect)
                    updateOverlayNormPosition(wmView, videoRect)
                    updateOverlaySizeRatio(wmView, videoRect)
                    true
                }

                MotionEvent.ACTION_POINTER_UP -> {
                    isPinching = false
                    true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    binding.rvMediaPager.requestDisallowInterceptTouchEvent(false)
                    wmView.parent?.requestDisallowInterceptTouchEvent(false)
                    val shouldOpenEditor = event.actionMasked == MotionEvent.ACTION_UP && !moved && !isPinching
                    isPinching = false
                    if (shouldOpenEditor) {
                        openWatermarkEditForMode(pendingVideoWatermarkMode)
                    }
                    true
                }

                else -> false
            }
        }
    }

    private fun clampOverlayInsideVideo(wmView: View, videoRect: RectF) {
        val scaledW = wmView.width * wmView.scaleX
        val scaledH = wmView.height * wmView.scaleY
        val minX = videoRect.left
        val maxX = (videoRect.right - scaledW).coerceAtLeast(minX)
        val minY = videoRect.top
        val maxY = (videoRect.bottom - scaledH).coerceAtLeast(minY)
        wmView.x = wmView.x.coerceIn(minX, maxX)
        wmView.y = wmView.y.coerceIn(minY, maxY)
    }

    private fun distance(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return kotlin.math.sqrt(dx * dx + dy * dy)
    }

    private fun updateOverlayNormPosition(wmView: View, videoRect: RectF) {
        if (videoRect.width() <= 0f || videoRect.height() <= 0f) return
        pendingOverlayNormX = ((wmView.x - videoRect.left) / videoRect.width()).coerceIn(0f, 1f)
        pendingOverlayNormY = ((wmView.y - videoRect.top) / videoRect.height()).coerceIn(0f, 1f)
    }

    private fun updateOverlaySizeRatio(wmView: View, videoRect: RectF) {
        if (videoRect.width() <= 0f || videoRect.height() <= 0f) return
        pendingOverlayWidthRatio =
            ((wmView.width * wmView.scaleX) / videoRect.width()).coerceIn(0.01f, 0.95f)
        pendingOverlayHeightRatio =
            ((wmView.height * wmView.scaleY) / videoRect.height()).coerceIn(0.01f, 0.95f)
    }

    private fun clearVideoWatermarkEditState(keepSelection: Boolean) {
        editingWatermarkView?.let { view ->
            (view.parent as? ViewGroup)?.removeView(view)
        }
        editingVideoHolder?.let { holder ->
            holder.binding.videoView.setOnTouchListener(null)
            holder.binding.flVideoContainer.setOnTouchListener(null)
            holder.binding.videoView.setMediaController(
                MediaController(this).apply {
                    setAnchorView(holder.binding.videoView)
                }
            )
        }
        editingVideoHolder = null
        editingWatermarkView = null
        isVideoWatermarkEditing = false
        pendingVideoSourceUri = null
        binding.tvSave.visibility = View.GONE
        if (!keepSelection) {
            selectedVideoWatermarkMode = 1
        }
    }

    private fun savePendingVideoWatermark() {
        if (!isVideoWatermarkEditing) return
        val uri = pendingVideoSourceUri
        if (uri == null) {
            Toast.makeText(this, "未找到待处理视频", Toast.LENGTH_SHORT).show()
            clearVideoWatermarkEditState(keepSelection = true)
            return
        }
        val mode = pendingVideoWatermarkMode
        val scale = pendingOverlayScale
        val normX = pendingOverlayNormX
        val normY = pendingOverlayNormY
        val holder = editingVideoHolder ?: getCurrentVideoHolder()
        val editingView = editingWatermarkView
        if (holder != null && editingView != null) {
            val rect = getVideoContentRect(holder)
            updateOverlayNormPosition(editingView, rect)
            updateOverlaySizeRatio(editingView, rect)
        }
        val widthRatio = pendingOverlayWidthRatio
        val heightRatio = pendingOverlayHeightRatio
        clearVideoWatermarkEditState(keepSelection = true)
        addWatermarkToVideo(
            sourceUri = uri,
            mode = mode,
            overlayScale = scale,
            overlayNormX = normX,
            overlayNormY = normY,
            overlayWidthRatio = widthRatio,
            overlayHeightRatio = heightRatio
        )
    }

    private fun requestDeleteCurrentMedia() {
        val item = mediaList.getOrNull(currentIndex) ?: return
        val message = if (item.isVideo) {
            "确认将此视频从本机永久删除？"
        } else {
            "确认将此照片从本机永久删除？"
        }
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = message,
                    cancelText = "删除",
                    confirmText = "取消",
                    cancelTextColor = ContextCompat.getColor(this, R.color.color_333333),
                    confirmTextColor = ContextCompat.getColor(this, R.color.color_FFC13B),
                    onCancel = { performDeleteCurrentMedia(item.uri) },
                    onConfirm = {}
                )
            )
            .show()
    }

    private fun performDeleteCurrentMedia(uri: Uri) {
        var deletedFromStorage = false
        try {
            val rows = contentResolver.delete(uri, null, null)
            deletedFromStorage = rows > 0
            LogUtil.d(TAG, "performDeleteCurrentMedia rows=$rows uri=$uri")
        } catch (e: Exception) {
            LogUtil.e(TAG, "performDeleteCurrentMedia exception=${e.message}")
        }

        val removeIndex = mediaList.indexOfFirst { it.uri == uri }
        if (removeIndex !in mediaList.indices) return
        removeItemAt(removeIndex)

        if (deletedFromStorage) {
            markAlbumNeedRefresh()
            Toast.makeText(this, "已删除", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "删除失败，已从当前列表移除", Toast.LENGTH_SHORT).show()
        }
    }

    private fun removeItemAt(index: Int) {
        mediaList.removeAt(index)
        previewAdapter.notifyItemRemoved(index)
        if (mediaList.isEmpty()) {
            finish()
            return
        }
        val target = index.coerceAtMost(mediaList.lastIndex)
        currentIndex = target
        previewAdapter.currentIndex = currentIndex
        previewAdapter.notifyItemRangeChanged(index, mediaList.size - index)
        binding.rvMediaPager.scrollToPosition(currentIndex)
        updateHeader()
    }

    private fun addWatermarkToVideo(
        sourceUri: Uri,
        mode: Int,
        overlayScale: Float,
        overlayNormX: Float,
        overlayNormY: Float,
        overlayWidthRatio: Float,
        overlayHeightRatio: Float
    ) {
        Toast.makeText(this, "正在为视频添加水印，请稍候", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch(Dispatchers.IO) {
            val inputFile = copyUriToCache(sourceUri)
            if (inputFile == null || !inputFile.exists()) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MediaPreviewActivity, "视频读取失败", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            val watermarkFile = createWatermarkImageFile(mode)
            if (watermarkFile == null || !watermarkFile.exists()) {
                inputFile.delete()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MediaPreviewActivity, "生成水印失败", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            val outputFile = createWatermarkedVideoOutputFile()
            if (outputFile == null) {
                inputFile.delete()
                watermarkFile.delete()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MediaPreviewActivity, "创建输出视频失败", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }

            val safeNormX = overlayNormX.coerceIn(0f, 1f)
            val safeNormY = overlayNormY.coerceIn(0f, 1f)
            val safeWidthRatio = overlayWidthRatio.coerceIn(0.01f, 0.95f)
            val xText = String.format(Locale.US, "%.5f", safeNormX)
            val yText = String.format(Locale.US, "%.5f", safeNormY)
            val widthRatioText = String.format(Locale.US, "%.5f", safeWidthRatio)
            LogUtil.d(
                TAG,
                "addWatermarkToVideo export norm=($safeNormX,$safeNormY) sizeRatio=($overlayWidthRatio,$overlayHeightRatio)"
            )
            val overlayFilter =
                "[1:v][0:v]scale2ref=" +
                    "w='trunc(W*$widthRatioText/2)*2':" +
                    "h=-2:" +
                    "flags=lanczos" +
                    "[wm][base];" +
                    "[base][wm]overlay=" +
                    "'trunc(W*$xText/2)*2':" +
                    "'trunc(H*$yText/2)*2':" +
                    "format=auto[v]"
            val commandCandidates = listOf(
                "h264_no_audio" to arrayOf(
                    "-y",
                    "-i", inputFile.absolutePath,
                    "-i", watermarkFile.absolutePath,
                    "-filter_complex", overlayFilter,
                    "-map", "[v]",
                    "-c:v", "libx264",
                    "-crf", VIDEO_WATERMARK_H264_CRF_VALUE,
                    "-preset", VIDEO_WATERMARK_H264_PRESET,
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    outputFile.absolutePath
                ),
                "h264_aac_audio" to arrayOf(
                    "-y",
                    "-i", inputFile.absolutePath,
                    "-i", watermarkFile.absolutePath,
                    "-filter_complex", overlayFilter,
                    "-map", "[v]",
                    "-map", "0:a?",
                    "-c:v", "libx264",
                    "-crf", VIDEO_WATERMARK_H264_CRF_VALUE,
                    "-preset", VIDEO_WATERMARK_H264_PRESET,
                    "-c:a", "aac",
                    "-b:a", "192k",
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    outputFile.absolutePath
                ),
                "h264_copy_audio" to arrayOf(
                    "-y",
                    "-i", inputFile.absolutePath,
                    "-i", watermarkFile.absolutePath,
                    "-filter_complex", overlayFilter,
                    "-map", "[v]",
                    "-map", "0:a?",
                    "-c:v", "libx264",
                    "-crf", VIDEO_WATERMARK_H264_CRF_VALUE,
                    "-preset", VIDEO_WATERMARK_H264_PRESET,
                    "-c:a", "copy",
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    outputFile.absolutePath
                ),
                "mpeg4_no_audio" to arrayOf(
                    "-y",
                    "-i", inputFile.absolutePath,
                    "-i", watermarkFile.absolutePath,
                    "-filter_complex", overlayFilter,
                    "-map", "[v]",
                    "-c:v", "mpeg4",
                    "-q:v", VIDEO_WATERMARK_MPEG4_Q_VALUE,
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    outputFile.absolutePath
                ),
                "mpeg4_aac_audio" to arrayOf(
                    "-y",
                    "-i", inputFile.absolutePath,
                    "-i", watermarkFile.absolutePath,
                    "-filter_complex", overlayFilter,
                    "-map", "[v]",
                    "-map", "0:a?",
                    "-c:v", "mpeg4",
                    "-q:v", VIDEO_WATERMARK_MPEG4_Q_VALUE,
                    "-c:a", "aac",
                    "-b:a", "192k",
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    outputFile.absolutePath
                ),
                "mpeg4_copy_audio" to arrayOf(
                    "-y",
                    "-i", inputFile.absolutePath,
                    "-i", watermarkFile.absolutePath,
                    "-filter_complex", overlayFilter,
                    "-map", "[v]",
                    "-map", "0:a?",
                    "-c:v", "mpeg4",
                    "-q:v", VIDEO_WATERMARK_MPEG4_Q_VALUE,
                    "-c:a", "copy",
                    "-pix_fmt", "yuv420p",
                    "-movflags", "+faststart",
                    outputFile.absolutePath
                )
            )
            var rc = Config.RETURN_CODE_CANCEL
            for ((stage, command) in commandCandidates) {
                LogUtil.d(TAG, "addWatermarkToVideo ffmpeg stage=$stage ${command.joinToString(" ")}")
                rc = FFmpeg.execute(command)
                if (rc == Config.RETURN_CODE_SUCCESS) {
                    break
                }
                val output = try {
                    Config.getLastCommandOutput()
                } catch (e: Exception) {
                    "getLastCommandOutput exception=${e.message}"
                }
                LogUtil.e(TAG, "addWatermarkToVideo ffmpeg failed stage=$stage rc=$rc output=$output")
                try {
                    if (outputFile.exists()) outputFile.delete()
                } catch (_: Exception) {
                }
            }
            watermarkFile.delete()
            inputFile.delete()

            if (rc != Config.RETURN_CODE_SUCCESS || !outputFile.exists() || outputFile.length() <= 0L) {
                outputFile.delete()
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MediaPreviewActivity, "视频加水印失败", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }

            val savedPathOrUri = saveVideoToGallery(outputFile.absolutePath)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                outputFile.delete()
            }
            withContext(Dispatchers.Main) {
                if (savedPathOrUri.isNullOrBlank()) {
                    Toast.makeText(this@MediaPreviewActivity, "保存失败", Toast.LENGTH_SHORT).show()
                } else {
                    latestSavedMediaUri = savedPathOrUri
                    latestSavedMediaIsVideo = true
                    val newUri = parseSavedPathToUri(savedPathOrUri)
                    mediaList.add(currentIndex + 1, MediaItem(newUri, true))
                    previewAdapter.notifyItemInserted(currentIndex + 1)
                    currentIndex += 1
                    previewAdapter.currentIndex = currentIndex
                    binding.rvMediaPager.scrollToPosition(currentIndex)
                    updateHeader()
                    markAlbumNeedRefresh()
                    Toast.makeText(this@MediaPreviewActivity, "已生成带水印视频", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun parseSavedPathToUri(pathOrUri: String): Uri {
        return if (pathOrUri.startsWith("content://")) Uri.parse(pathOrUri) else Uri.fromFile(File(pathOrUri))
    }

    private fun copyUriToCache(uri: Uri): File? {
        return try {
            val outDir = File(cacheDir, "video_preview")
            if (!outDir.exists()) outDir.mkdirs()
            val outFile = File(outDir, "input_${System.currentTimeMillis()}.mp4")
            contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            } ?: return null
            outFile
        } catch (e: Exception) {
            LogUtil.e(TAG, "copyUriToCache exception=${e.message}")
            null
        }
    }

    private fun createWatermarkImageFile(mode: Int): File? {
        return try {
            val view = createWatermarkRenderView(mode)
            val bmp = renderViewToBitmap(view, scaleFactor = VIDEO_WATERMARK_BITMAP_SCALE) ?: return null
            val outDir = File(cacheDir, "video_watermark_preview")
            if (!outDir.exists()) outDir.mkdirs()
            val file = File(outDir, "wm_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { out ->
                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
            }
            bmp.recycle()
            file
        } catch (e: Exception) {
            LogUtil.e(TAG, "createWatermarkImageFile exception=${e.message}")
            null
        }
    }

    private fun createWatermarkRenderView(mode: Int, parent: ViewGroup? = null): View {
        val layoutResId = getLayoutResIdForMode(mode)
        val root = layoutInflater.inflate(layoutResId, null, false)
        ToolUtils.applyMainWatermarkOtherInfoAlignment(root, mode)
        val now = Date(System.currentTimeMillis())
        val defaultTime = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
        val defaultDate = WatermarkDateTimeUtils.formatDateForMode(mode, now, Locale.getDefault())
        val defaultWeek = SimpleDateFormat("EEEE", Locale.getDefault()).format(now)

        val entry = loadSimpleMarkEntryForMode(mode)
        val useCustomTime = MMKVUtils.getBoolean("watermark_${mode}_use_custom_time", false)
        val timeText = if (useCustomTime) entry?.time?.takeIf { it.isNotBlank() } ?: defaultTime else defaultTime
        val dateText = if (useCustomTime) entry?.data?.takeIf { it.isNotBlank() } ?: defaultDate else defaultDate
        val weekText = if (useCustomTime) entry?.week?.takeIf { it.isNotBlank() } ?: defaultWeek else defaultWeek
        applyDateTimeToWatermarkRoot(root, timeText, dateText, weekText)
        applyBasicFieldTextsToWatermark(mode, root, entry)
        return root
    }

    private fun resolveOverlayScale(entry: SimpleMarkRntry?): Float {
        val progress = try {
            entry?.weight?.toInt() ?: 100
        } catch (_: Exception) {
            100
        }.coerceIn(0, 100)
        val baseScale = 0.8f + (1.3f - 0.8f) * (progress / 100f)
        val benchmarkScale = (resources.displayMetrics.widthPixels / 1080f).coerceAtLeast(0.1f)
        return (baseScale * benchmarkScale).coerceIn(0.5f, 2.0f)
    }

    private fun openWatermarkEditForMode(mode: Int) {
        if (mode <= 0) return
        preserveVideoWatermarkEditOnPause = isVideoWatermarkEditing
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
                when (mode) {
                    21, 22 -> Intent(this, UpdateWatermark2Activity::class.java).apply {
                        putExtra(UpdateWatermark2Activity.EXTRA_WATERMARK_MODE, mode)
                    }

                    23 -> Intent(this, UpdateWatermark3Activity::class.java).apply {
                        putExtra(UpdateWatermark3Activity.EXTRA_WATERMARK_MODE, mode)
                    }

                    24, 25 -> Intent(this, UpdateWatermark42Activity::class.java).apply {
                        putExtra(UpdateWatermark42Activity.EXTRA_WATERMARK_MODE, mode)
                    }

                    26 -> Intent(this, UpdateWatermark5Activity::class.java).apply {
                        putExtra(UpdateWatermark5Activity.EXTRA_WATERMARK_MODE, mode)
                    }

                    else -> Intent(this, UpdateWatermark4Activity::class.java).apply {
                        putExtra(UpdateWatermark4Activity.EXTRA_WATERMARK_MODE, mode)
                    }
                }
            }

            else -> null
        }
        if (intent != null) {
            startActivity(intent)
        }
    }

    private fun refreshEditingWatermarkIfNeeded() {
        if (!isVideoWatermarkEditing) return
        val holder = editingVideoHolder ?: getCurrentVideoHolder() ?: return
        val oldView = editingWatermarkView ?: return
        val parent = oldView.parent as? ViewGroup ?: return
        val mode = pendingVideoWatermarkMode
        val newView = createWatermarkRenderView(mode, parent)
        val overlayLayoutParams = (newView.layoutParams as? FrameLayout.LayoutParams)
            ?: FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        overlayLayoutParams.gravity = Gravity.TOP or Gravity.START
        parent.removeView(oldView)
        parent.addView(newView, overlayLayoutParams)
        editingWatermarkView = newView
        newView.post {
            val rect = getVideoContentRect(holder)
            newView.pivotX = 0f
            newView.pivotY = 0f
            newView.scaleX = pendingOverlayScale
            newView.scaleY = pendingOverlayScale
            val targetX = rect.left + pendingOverlayNormX * rect.width()
            val targetY = rect.top + pendingOverlayNormY * rect.height()
            newView.x = targetX
            newView.y = targetY
            clampOverlayInsideVideo(newView, rect)
            updateOverlayNormPosition(newView, rect)
            attachOverlayDrag(newView, rect)
        }
    }

    private fun renderViewToBitmap(view: View, scaleFactor: Float = 1f): Bitmap? {
        val widthSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
        view.measure(widthSpec, heightSpec)
        if (view.measuredWidth <= 0 || view.measuredHeight <= 0) {
            return null
        }
        view.layout(0, 0, view.measuredWidth, view.measuredHeight)
        val safeScale = scaleFactor.coerceAtLeast(1f)
        val outWidth = (view.measuredWidth * safeScale).toInt().coerceAtLeast(1)
        val outHeight = (view.measuredHeight * safeScale).toInt().coerceAtLeast(1)
        val bmp = Bitmap.createBitmap(outWidth, outHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        if (safeScale != 1f) {
            canvas.scale(safeScale, safeScale)
        }
        view.draw(canvas)
        return bmp
    }

    private fun applyDateTimeToWatermarkRoot(
        root: View,
        timeText: String,
        dateText: String,
        weekText: String
    ) {
        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val dateView = root.findViewById<TextView?>(R.id.tvPreviewDate)
        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)
        val normalized = WatermarkDateTimeUtils.normalizeDateAndWeek(dateText = dateText, weekText = weekText)
        timeView?.text = timeText
        if (weekView != null) {
            val prefix = WatermarkDateTimeUtils.detectWeekPrefix(weekView.text)
            dateView?.text = normalized.date
            val week = normalized.week.trim()
            weekView.text = if (week.isBlank()) "" else "${prefix}${week}"
        } else {
            dateView?.text = WatermarkDateTimeUtils.formatDateWithWeek(normalized.date, normalized.week)
        }
    }

    private fun applyBasicFieldTextsToWatermark(mode: Int, root: View, entry: SimpleMarkRntry?) {
        val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
        if (locationView != null) {
            val savedLocation = MMKVUtils.getString("watermark_${mode}_location_value").orEmpty().trim()
            val raw = savedLocation.ifBlank { "地点：暂无" }
            val display = if (mode in 15..20) {
                raw.removePrefix("地点：").removePrefix("地点:").trimStart()
            } else {
                raw
            }
            locationView.text = display
        }

        val weatherText = entry?.weather?.takeIf { it.isNotBlank() } ?: "天气：暂无"
        val weatherView =
            root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: root.findViewById<TextView?>(R.id.tvPreviewExtra)
        if (weatherView != null) {
            if (weatherView.id == R.id.tvPreviewWeather) {
                weatherView.text = if (weatherText.startsWith("天气：")) weatherText else "天气：$weatherText"
            } else {
                weatherView.text = weatherText
            }
        }
    }

    private fun applyStyleToWatermarkRoot(root: View, entry: SimpleMarkRntry?) {
        if (entry == null) {
            return
        }
        val weightValue = entry.weight
        if (!weightValue.isNullOrBlank()) {
            try {
                ToolUtils.applyWatermarkScale(
                    view = root,
                    progress = weightValue.toInt(),
                    useBottomLeftPivot = true,
                    useBenchmark = true,
                    logTag = TAG
                )
            } catch (e: Exception) {
                LogUtil.e(TAG, "applyStyleToWatermarkRoot parse weight exception=${e.message}")
            }
        }
        val colorValue = entry.colorS
        if (!colorValue.isNullOrBlank()) {
            try {
                applyTextColorRecursively(root, colorValue.toInt())
            } catch (e: Exception) {
                LogUtil.e(TAG, "applyStyleToWatermarkRoot parse color exception=${e.message}")
            }
        }
    }

    private fun applyWatermarkTextMaxLines(root: View, mode: Int) {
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
    }

    private fun applySimpleMarkEntryToPreview(
        mode: Int,
        root: View,
        entry: SimpleMarkRntry?
    ) {
        applyWeatherToPreview(mode, root, entry)
        if (entry == null) {
            if (mode == 23) {
                applyPropertyMode23ConfigToPreview(root)
            }
            if (mode in 1..14) {
                applyCommonVisibilityConfigToPreview(mode, root)
            }
            return
        }
        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        val latView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkView = root.findViewById<TextView?>(R.id.tv_bz)
        val latLineView = root.findViewById<TextView?>(R.id.tvPreviewLatLng)
        val altitudeLineView = root.findViewById<TextView?>(R.id.tvPreviewAltitude)
        val remarkLineView = root.findViewById<TextView?>(R.id.tvPreviewRemark)

        val prefix = "watermark_${mode}_"
        val showLat = MMKVUtils.getBoolean("${prefix}show_latlng", entry.isLatShow)
        val showAltitude = MMKVUtils.getBoolean("${prefix}show_altitude", entry.isShowElevation)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", entry.isShowRemark)

        val latText = entry.lat.trim()
        val altitudeText = entry.elevation.trim()
        val remarkText = entry.remark.trim()

        if (latText.isNotBlank()) {
            latView?.text = latText
            latLineView?.text = wrapTextByCharCount("经纬度：$latText", 14, "video_latlng_line")
        } else {
            if (showLat && latView != null && latView.text.isNullOrBlank()) {
                latView.text = "暂无"
            }
            if (latLineView != null && latLineView.text.isNullOrBlank()) {
                latLineView.text = "经纬度："
            }
        }
        if (altitudeText.isNotBlank()) {
            altitudeView?.text = altitudeText
            altitudeLineView?.text = wrapTextByCharCount("海拔：$altitudeText", 14, "video_altitude_line")
        } else {
            if (showAltitude && altitudeView != null && altitudeView.text.isNullOrBlank()) {
                altitudeView.text = "0m"
            }
            if (altitudeLineView != null && altitudeLineView.text.isNullOrBlank()) {
                altitudeLineView.text = "海拔："
            }
        }
        if (remarkText.isNotBlank()) {
            remarkView?.text = wrapTextByCharCount(remarkText, 14, "video_remark_value")
            val normalizedRemark = when {
                remarkText.startsWith("备注：") -> remarkText
                remarkText.startsWith("备注:") -> remarkText.replaceFirst("备注:", "备注：")
                else -> "备注：$remarkText"
            }
            remarkLineView?.text = wrapTextByCharCount(normalizedRemark, 14, "video_remark_line")
        } else {
            if (showRemark && remarkView != null && remarkView.text.isNullOrBlank()) {
                remarkView.text = "点击添加"
            }
            if (remarkLineView != null && remarkLineView.text.isNullOrBlank()) {
                remarkLineView.text = "备注："
            }
        }

        latLngContainer?.visibility = if (showLat) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE
        latLineView?.visibility = if (showLat) View.VISIBLE else View.GONE
        altitudeLineView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkLineView?.visibility = if (showRemark) View.VISIBLE else View.GONE
        otherContainer?.visibility = if (showLat || showAltitude || showRemark) View.VISIBLE else View.GONE

        if (getCategoryForItem(mode) == CATEGORY_PROJECT) {
            applyGCMarkEntryToPreview(mode, root)
        }

        if (mode == 21) {
            root.findViewById<TextView?>(R.id.tvPreviewProblem)?.text =
                formatLabeledValueForPreview("问题描述：", entry.remark.ifBlank { "输入问题备注" }, 14, "video_problem")
        }

        if (mode in 1..14) {
            applyCommonVisibilityConfigToPreview(mode, root)
        }
        if (mode == 23) {
            applyPropertyMode23ConfigToPreview(root)
        }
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
            }
        }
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
                text = when {
                    weatherValue.startsWith("天气：") -> weatherValue
                    weatherValue.startsWith("天气:") -> weatherValue.replaceFirst("天气:", "天气：")
                    else -> "天气：$weatherValue"
                }
            }
            visibility = if (showWeather) View.VISIBLE else View.GONE
        }

        val locationValue = MMKVUtils.getString("${prefix}location_value").orEmpty()
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.apply {
            if (locationValue.isNotBlank()) {
                text = when {
                    locationValue.startsWith("地点：") -> locationValue
                    locationValue.startsWith("地点:") -> locationValue.replaceFirst("地点:", "地点：")
                    else -> "地点：$locationValue"
                }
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
        otherContainer?.visibility = if (showLatLng || showAltitude || showRemark) View.VISIBLE else View.GONE
    }

    private fun applyVisibilityConfigToPreview(mode: Int, root: View) {
        if (mode in 15..26) return
        val prefix = "watermark_${mode}_"
        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val defaultShowWeather = mode != 12 && mode != 13
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", true)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", mode == 22)

        val headerTitleView =
            root.findViewById<TextView?>(R.id.tvHeaderTitle) ?: root.findViewById<TextView?>(R.id.tv_ti)
        MMKVUtils.getString("${prefix}title")?.takeIf { it.isNotBlank() }?.let { savedTitle ->
            if (mode != 22) {
                headerTitleView?.text = savedTitle
            }
        }
        headerTitleView?.visibility = if (mode == 22 || showTitle) View.VISIBLE else View.GONE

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
            if (timeRow != null && timeRow != root) {
                val weatherInsideTimeRow =
                    weatherCarrier != null && timeRowGroup != null && isDescendant(weatherCarrier, timeRowGroup)
                timeRow.visibility = if (!weatherInsideTimeRow || !showWeather) View.GONE else View.VISIBLE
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
            root.findViewById<TextView?>(R.id.tv_bz) ?: root.findViewById<TextView?>(R.id.tvPreviewRemark)
        if (remarkContainer != null) {
            remarkContainer.visibility = if (showRemark) View.VISIBLE else View.GONE
        } else {
            remarkView?.visibility = if (showRemark) View.VISIBLE else View.GONE
        }
    }

    private fun applyCommonVisibilityConfigToPreview(mode: Int, root: View) {
        applyVisibilityConfigToPreview(mode, root)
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

    private fun applyInspectModeConfigToPreview(mode: Int, root: View) {
        val prefix = "watermark_${mode}_"
        val enableContent = MMKVUtils.getBoolean("${prefix}enable_project_content", mode == 21)
        val enableArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode == 21)
        val enableLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)
        val contentText = MMKVUtils.getString("${prefix}project_content").orEmpty()
        val areaText = MMKVUtils.getString("${prefix}project_area").orEmpty()
        val leaderText = MMKVUtils.getString("${prefix}leader").orEmpty()

        root.findViewById<TextView?>(R.id.tvPreviewContent)?.let {
            it.text = "巡检类型： ${contentText.ifBlank { "请输入内容" }}"
            it.visibility = if (enableContent) View.VISIBLE else View.GONE
        }
        root.findViewById<TextView?>(R.id.tvPreviewProblem)?.let {
            it.text = "问题描述： ${areaText.ifBlank { "输入问题备注" }}"
            it.visibility = if (enableArea) View.VISIBLE else View.GONE
        }
        val leaderView =
            root.findViewById<TextView?>(R.id.tvPreviewLeader) ?: root.findViewById<TextView?>(R.id.tv_name)
        leaderView?.let {
            it.text = if (mode == 22) {
                leaderText.ifBlank { "输入巡检人" }
            } else {
                "巡检人： ${leaderText.ifBlank { "请输入巡检人" }}"
            }
            it.visibility = if (enableLeader) View.VISIBLE else View.GONE
        }
        applyVisibilityConfigToPreview(mode, root)
    }

    private fun applyGCModeVisibilityConfigToPreview(mode: Int, root: View) {
        val prefix = "watermark_${mode}_"
        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val defaultShowShootTime = mode != 20
        val defaultShowWeather = mode != 20
        val defaultShowLocation = mode !in 17..20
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

        root.findViewById<TextView?>(R.id.tvHeaderTitle)?.visibility = if (showTitle) View.VISIBLE else View.GONE
        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val timeRow = timeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        } else {
            timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        }
        (root.findViewById<TextView?>(R.id.tvPreviewWeather)
            ?: root.findViewById<TextView?>(R.id.tvPreviewExtra))?.visibility =
            if (showWeather) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.visibility =
            if (showLocation) View.VISIBLE else View.GONE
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
    }

    private fun applyGCMarkEntryToPreview(mode: Int, root: View) {
        val prefix = "watermark_${mode}_"
        val json = MMKVUtils.getString(getGCMarkKeyForMode(mode))
        val entry = try {
            if (json.isNullOrBlank()) null else GsonTools.fromJson(json, GCMarkEntry::class.java)
        } catch (_: Exception) {
            null
        }
        root.findViewById<TextView?>(R.id.tvPreviewContent)?.text =
            "施工内容： ${(entry?.sgConten ?: MMKVUtils.getString("${prefix}project_content").orEmpty()).ifBlank { "请输入内容" }}"
        val areaView = root.findViewById<TextView?>(R.id.tvPreviewWq)
            ?: root.findViewById<TextView?>(R.id.tvPreviewExtra)
        areaView?.text =
            "施工区域： ${(entry?.sgArea ?: MMKVUtils.getString("${prefix}project_area").orEmpty()).ifBlank { "点击添加" }}"
        root.findViewById<TextView?>(R.id.tvPreviewLeader)?.text =
            "施工负责人： ${(entry?.leader ?: MMKVUtils.getString("${prefix}leader").orEmpty()).ifBlank { "点击添加" }}"
        root.findViewById<TextView?>(R.id.tvPreviewSupervisor)?.text =
            "监理负责人： ${(entry?.supervisor ?: MMKVUtils.getString("${prefix}supervisor").orEmpty()).ifBlank { "点击添加" }}"
        root.findViewById<TextView?>(R.id.tvPreviewBuildUnit)?.text =
            "建设单位： ${(entry?.buildUnit ?: MMKVUtils.getString("${prefix}build_unit").orEmpty()).ifBlank { "点击添加" }}"
        root.findViewById<TextView?>(R.id.tvPreviewMonitorUnit)?.text =
            "监理单位： ${(entry?.monitorUnit ?: MMKVUtils.getString("${prefix}monitor_unit").orEmpty()).ifBlank { "点击添加" }}"
        root.findViewById<TextView?>(R.id.tvPreviewDesignUnit)?.text =
            "设计单位： ${(entry?.designUnit ?: MMKVUtils.getString("${prefix}design_unit").orEmpty()).ifBlank { "点击添加" }}"
    }

    private fun applyCheckModeConfigToPreview(mode: Int, root: View) {
        val prefix = "watermark_${mode}_"
        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", mode == 25)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", false)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", mode == 24)
        val showLatLng = MMKVUtils.getBoolean("${prefix}show_latlng", false)
        val showAltitude = MMKVUtils.getBoolean("${prefix}show_altitude", false)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", false)
        val showProjectContent = MMKVUtils.getBoolean("${prefix}enable_project_content", false)
        val showProjectArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode == 25)
        val showLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

        val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle) ?: root.findViewById<TextView?>(R.id.tv_name)
        headerTitleView?.visibility = if (showTitle) View.VISIBLE else View.GONE
        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val timeRow = timeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        }
        root.findViewById<TextView?>(R.id.tvPreviewWeather)?.visibility = if (showWeather) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.visibility = if (showLocation) View.VISIBLE else View.GONE

        root.findViewById<TextView?>(R.id.tvPreviewNo)?.visibility =
            if (mode == 24) View.GONE else if (showProjectContent) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewArea)?.visibility =
            if (showProjectArea) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewContent)?.visibility =
            if (showLeader) View.VISIBLE else View.GONE

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        root.findViewById<View?>(R.id.ll_jwd)?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        root.findViewById<View?>(R.id.ll_hb)?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        root.findViewById<View?>(R.id.ll_bz)?.visibility = if (showRemark) View.VISIBLE else View.GONE
        otherContainer?.visibility = if (showLatLng || showAltitude || showRemark) View.VISIBLE else View.GONE
    }

    private fun applyMaintainVisibilityConfigToPreview(mode: Int, root: View) {
        val prefix = "watermark_${mode}_"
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
        }
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.visibility =
            if (showLocation) View.VISIBLE else View.GONE
        (root.findViewById<TextView?>(R.id.tvPreviewWeather)
            ?: root.findViewById<TextView?>(R.id.tvPreviewExtra))?.visibility =
            if (showWeather) View.VISIBLE else View.GONE
        (root.findViewById<TextView?>(R.id.tv_name) ?: root.findViewById<TextView?>(R.id.tvHeaderTitle))?.visibility =
            if (showProjectContent) View.VISIBLE else View.GONE
        (root.findViewById<TextView?>(R.id.tvPreviewExtra) ?: root.findViewById<TextView?>(R.id.tvPreviewArea))?.visibility =
            if (showProjectArea) View.VISIBLE else View.GONE
        (root.findViewById<TextView?>(R.id.tvPreviewLeader) ?: root.findViewById<TextView?>(R.id.tvPreviewContent))?.visibility =
            if (showLeader) View.VISIBLE else View.GONE
        root.findViewById<View?>(R.id.ll_jwd)?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        root.findViewById<View?>(R.id.ll_hb)?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        root.findViewById<View?>(R.id.ll_bz)?.visibility = if (showRemark) View.VISIBLE else View.GONE
        root.findViewById<View?>(R.id.ll_other)?.visibility =
            if (showLatLng || showAltitude || showRemark) View.VISIBLE else View.GONE
    }

    private fun applyWeatherToPreview(mode: Int, root: View, entry: SimpleMarkRntry?) {
        val cachedWeather = getCachedWeatherText().ifBlank { "暂无" }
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
        val weatherText = rawWeatherText
            .removePrefix("天气：")
            .removePrefix("天气:")
            .trim()
            .ifBlank { cachedWeather }

        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
        if (weatherView != null) {
            weatherView.text = wrapTextByCharCount("天气： $weatherText", 14, "video_weather")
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
            extraView.text = wrapTextByCharCount(weatherText, 14, "video_weather_extra")
        }
    }

    private fun getCachedWeatherText(): String {
        val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
        if (weatherJson.isNullOrBlank()) {
            return ""
        }
        return try {
            val info: WeatherInfo? = GsonTools.fromJson(weatherJson, WeatherInfo::class.java)
            buildString {
                if (info != null) {
                    if (!info.weather.isNullOrBlank()) {
                        append(info.weather)
                    }
                    if (!info.temperature.isNullOrBlank()) {
                        if (isNotEmpty()) append(" ")
                        append(info.temperature)
                    }
                }
            }
        } catch (_: Exception) {
            ""
        }
    }

    private fun getTemplateIndexForItem(itemId: Int): Int? {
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

    private fun getSimpleMarkKeyForMode(mode: Int): String {
        return "simple_mark_entry_$mode"
    }

    private fun getLegacySimpleMarkKeysForMode(mode: Int): List<String> {
        val keys = mutableListOf<String>()
        keys.add("simple_mark_style_mode_$mode")
        if (getCategoryForItem(mode) == CATEGORY_PROJECT) {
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
        return wrapTextByCharCount("$label$trimmed", maxCharsPerLine, tag, maxLines = 2)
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
        var index = 0
        var truncated = false

        while (index < src.length) {
            val ch = src[index]
            if (ch == '\n') {
                if (currentLine >= maxLines) {
                    truncated = hasRemainingNonWhitespace(src, index + 1)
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
                    truncated = hasRemainingNonWhitespace(src, index)
                    break
                }
                out.append('\n')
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
        return result
    }

    private fun hasRemainingNonWhitespace(text: String, startIndex: Int): Boolean {
        for (index in startIndex until text.length) {
            if (!text[index].isWhitespace()) {
                return true
            }
        }
        return false
    }

    private fun appendEllipsis(text: String, maxCharsPerLine: Int): String {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) {
            return "..."
        }
        val lineStart = trimmed.lastIndexOf('\n').let { if (it >= 0) it + 1 else 0 }
        val lastLineLength = trimmed.length - lineStart
        return if (lastLineLength >= maxCharsPerLine && trimmed.length >= 1) {
            trimmed.dropLast(1) + "..."
        } else {
            "$trimmed..."
        }
    }

    private fun getGCMarkKeyForMode(mode: Int): String {
        return "gc_mark_entry_$mode"
    }

    private fun applyTextColorRecursively(view: View, color: Int) {
        when (view) {
            is TextView -> view.setTextColor(color)
            is ViewGroup -> {
                for (index in 0 until view.childCount) {
                    applyTextColorRecursively(view.getChildAt(index), color)
                }
            }
        }
    }

    private fun loadSimpleMarkEntryForMode(mode: Int): SimpleMarkRntry? {
        val key = "simple_mark_entry_$mode"
        val json = MMKVUtils.getString(key)
        if (json.isNullOrBlank()) {
            return null
        }
        return try {
            GsonTools.fromJson(json, SimpleMarkRntry::class.java)
        } catch (e: Exception) {
            LogUtil.e(TAG, "loadSimpleMarkEntryForMode exception=${e.message}")
            null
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

    private fun createWatermarkedVideoOutputFile(): File? {
        val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: return null
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "Watermark_${System.currentTimeMillis()}_wm.mp4")
    }

    private fun saveVideoToGallery(path: String): String? {
        val savedPathOrUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val uri = saveVideoToMediaStore(path)
            if (!uri.isNullOrBlank()) uri else saveVideoToPublicDcim(path)
        } else {
            saveVideoToPublicDcim(path)
        }
        return savedPathOrUri
    }

    private fun saveVideoToMediaStore(path: String): String? {
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) return null
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "Watermark_${System.currentTimeMillis()}.mp4")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DCIM + "/Camera")
            put(MediaStore.MediaColumns.DATE_ADDED, System.currentTimeMillis() / 1000)
            put(MediaStore.MediaColumns.DATE_MODIFIED, System.currentTimeMillis() / 1000)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = contentResolver
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }
        val uri = resolver.insert(collection, values) ?: return null
        return try {
            var copiedBytes = 0L
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(file).use { input ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val len = input.read(buffer)
                        if (len <= 0) break
                        out.write(buffer, 0, len)
                        copiedBytes += len
                    }
                }
            } ?: return null
            if (copiedBytes <= 0L) return null
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            uri.toString()
        } catch (e: Exception) {
            try {
                resolver.delete(uri, null, null)
            } catch (_: Exception) {
            }
            null
        }
    }

    private fun saveVideoToPublicDcim(path: String): String? {
        val input = File(path)
        if (!input.exists() || input.length() <= 0L) return null
        return try {
            val dcimDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DCIM)
            val cameraDir = File(dcimDir, "Camera")
            if (!cameraDir.exists()) cameraDir.mkdirs()
            val outFile = File(cameraDir, "Watermark_${System.currentTimeMillis()}.mp4")
            FileInputStream(input).use { fis ->
                FileOutputStream(outFile).use { fos ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val len = fis.read(buffer)
                        if (len <= 0) break
                        fos.write(buffer, 0, len)
                    }
                    fos.flush()
                }
            }
            MediaScannerConnection.scanFile(
                this,
                arrayOf(outFile.absolutePath),
                arrayOf("video/mp4"),
                null
            )
            outFile.absolutePath
        } catch (e: Exception) {
            null
        }
    }

    private fun markAlbumNeedRefresh() {
        if (hasDeletedAlbumMedia) return
        hasDeletedAlbumMedia = true
        setResult(
            Activity.RESULT_OK,
            Intent().apply {
                putExtra(ImageIngActivity.EXTRA_NEED_REFRESH_ALBUM, true)
                if (!latestSavedMediaUri.isNullOrBlank()) {
                    putExtra(ImageIngActivity.EXTRA_SAVED_MEDIA_URI, latestSavedMediaUri)
                    putExtra(ImageIngActivity.EXTRA_SAVED_MEDIA_IS_VIDEO, latestSavedMediaIsVideo)
                }
            }
        )
    }

    override fun onPause() {
        super.onPause()
        if (!preserveVideoWatermarkEditOnPause) {
            clearVideoWatermarkEditState(keepSelection = true)
        }
        previewAdapter.stopAllVideos()
    }

    override fun onResume() {
        super.onResume()
        preserveVideoWatermarkEditOnPause = false
        refreshEditingWatermarkIfNeeded()
    }

    data class MediaItem(
        val uri: Uri,
        val isVideo: Boolean,
    )

    private class MediaPreviewAdapter(
        private val items: List<MediaItem>,
        private val onVideoPlaying: (Int) -> Unit,
    ) : RecyclerView.Adapter<MediaPreviewAdapter.MediaHolder>() {

        var currentIndex: Int = 0
        private val activeVideoHolders = mutableSetOf<MediaHolder>()

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MediaHolder {
            val binding =
                ItemMediaPreviewBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return MediaHolder(binding)
        }

        override fun onBindViewHolder(holder: MediaHolder, position: Int) {
            val item = items[position]
            if (item.isVideo) {
                holder.binding.ivImage.visibility = View.GONE
                holder.binding.videoView.visibility = View.VISIBLE
                holder.binding.videoView.stopPlayback()
                holder.binding.videoView.setVideoURI(item.uri)
                holder.binding.videoView.setMediaController(
                    MediaController(holder.itemView.context).apply {
                        setAnchorView(holder.binding.videoView)
                    }
                )
                holder.binding.videoView.setOnPreparedListener { mp ->
                    mp.isLooping = false
                    adjustVideoViewSize(holder, mp.videoWidth, mp.videoHeight)
                    if (position == currentIndex) {
                        holder.binding.videoView.start()
                        onVideoPlaying(position)
                    }
                }
                if (position != currentIndex) {
                    holder.binding.videoView.pause()
                }
                activeVideoHolders.add(holder)
            } else {
                holder.binding.videoView.visibility = View.GONE
                holder.binding.videoView.stopPlayback()
                holder.binding.ivImage.visibility = View.VISIBLE
                Glide.with(holder.binding.ivImage.context)
                    .load(item.uri)
                    .fitCenter()
                    .into(holder.binding.ivImage)
            }
        }

        override fun getItemCount(): Int = items.size

        override fun onViewRecycled(holder: MediaHolder) {
            super.onViewRecycled(holder)
            holder.binding.videoView.stopPlayback()
            activeVideoHolders.remove(holder)
        }

        fun stopAllVideos() {
            activeVideoHolders.forEach { it.binding.videoView.stopPlayback() }
            activeVideoHolders.clear()
        }

        private fun adjustVideoViewSize(holder: MediaHolder, videoWidth: Int, videoHeight: Int) {
            val container = holder.binding.flVideoContainer
            if (videoWidth <= 0 || videoHeight <= 0) return
            container.post {
                val containerWidth = container.width
                val containerHeight = container.height
                if (containerWidth <= 0 || containerHeight <= 0) return@post
                val videoRatio = videoWidth.toFloat() / videoHeight.toFloat()
                val containerRatio = containerWidth.toFloat() / containerHeight.toFloat()

                val targetWidth: Int
                val targetHeight: Int
                if (videoRatio > containerRatio) {
                    targetWidth = containerWidth
                    targetHeight = (containerWidth / videoRatio).toInt()
                } else {
                    targetHeight = containerHeight
                    targetWidth = (containerHeight * videoRatio).toInt()
                }
                val lp = holder.binding.videoView.layoutParams as FrameLayout.LayoutParams
                lp.width = targetWidth.coerceAtLeast(1)
                lp.height = targetHeight.coerceAtLeast(1)
                lp.gravity = Gravity.CENTER
                holder.binding.videoView.layoutParams = lp
                holder.binding.videoView.requestLayout()
            }
        }

        class MediaHolder(val binding: ItemMediaPreviewBinding) :
            RecyclerView.ViewHolder(binding.root)
    }
}
