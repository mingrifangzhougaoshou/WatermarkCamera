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
        const val EXTRA_MEDIA_URIS = "extra_media_uris"
        const val EXTRA_MEDIA_TYPES = "extra_media_types"
        const val EXTRA_START_INDEX = "extra_start_index"
        const val TYPE_IMAGE = 0
        const val TYPE_VIDEO = 1
        private const val VIDEO_WATERMARK_BITMAP_SCALE = 2f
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
    }

    private fun onAddWatermarkClick() {
        val item = mediaList.getOrNull(currentIndex) ?: return
        if (item.isVideo) {
            showVideoWatermarkPopup(item.uri)
        } else {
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
        val wmView = createWatermarkRenderView(mode)
        val entry = loadSimpleMarkEntryForMode(mode)
        pendingOverlayScale = resolveOverlayScale(entry)
        pendingVideoSourceUri = sourceUri
        pendingVideoWatermarkMode = mode
        pendingOverlayNormX = 0.05f
        pendingOverlayNormY = 0.80f
        holder.binding.flVideoContainer.addView(
            wmView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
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
                    "h=-2" +
                    "[wm][base];" +
                    "[base][wm]overlay=" +
                    "'trunc(W*$xText/2)*2':" +
                    "'trunc(H*$yText/2)*2':" +
                    "format=auto[v]"
            val cmdPreferred = arrayOf(
                "-y",
                "-i", inputFile.absolutePath,
                "-i", watermarkFile.absolutePath,
                "-filter_complex", overlayFilter,
                "-map", "[v]",
                "-map", "0:a?",
                "-c:v", "libx264",
                "-preset", "medium",
                "-crf", "18",
                "-c:a", "copy",
                "-pix_fmt", "yuv420p",
                "-movflags", "+faststart",
                outputFile.absolutePath
            )
            val cmdFallback = arrayOf(
                "-y",
                "-i", inputFile.absolutePath,
                "-i", watermarkFile.absolutePath,
                "-filter_complex", overlayFilter,
                "-map", "[v]",
                "-map", "0:a?",
                "-c:v", "mpeg4",
                "-q:v", "2",
                "-c:a", "copy",
                "-pix_fmt", "yuv420p",
                "-movflags", "+faststart",
                outputFile.absolutePath
            )
            var rc = FFmpeg.execute(cmdPreferred)
            if (rc != Config.RETURN_CODE_SUCCESS) {
                try {
                    if (outputFile.exists()) outputFile.delete()
                } catch (_: Exception) {
                }
                rc = FFmpeg.execute(cmdFallback)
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

    private fun createWatermarkRenderView(mode: Int): View {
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
        val newView = createWatermarkRenderView(mode)
        parent.removeView(oldView)
        parent.addView(
            newView,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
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
        clearVideoWatermarkEditState(keepSelection = true)
        previewAdapter.stopAllVideos()
    }

    override fun onResume() {
        super.onResume()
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
