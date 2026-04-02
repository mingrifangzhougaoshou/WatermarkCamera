package com.hzyyg.syxjzddk.splash

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.MediaController
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.arthenica.mobileffmpeg.Config
import com.arthenica.mobileffmpeg.FFmpeg
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityMediaPreviewBinding
import com.hzyyg.syxjzddk.databinding.ItemMediaPreviewBinding
import com.hzyyg.syxjzddk.pop.WarmTipPopup
import com.lxj.xpopup.XPopup
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

class MediaPreviewActivity : BaseActivity<ActivityMediaPreviewBinding>() {

    companion object {
        private const val TAG = "MediaPreviewActivity"
        const val EXTRA_MEDIA_URIS = "extra_media_uris"
        const val EXTRA_MEDIA_TYPES = "extra_media_types"
        const val EXTRA_START_INDEX = "extra_start_index"
        const val TYPE_IMAGE = 0
        const val TYPE_VIDEO = 1
    }

    private val mediaList = mutableListOf<MediaItem>()
    private val snapHelper = PagerSnapHelper()
    private lateinit var previewAdapter: MediaPreviewAdapter
    private var currentIndex = 0
    private var hasDeletedAlbumMedia = false

    override fun outNavigationBars(): View? = binding.root

    override fun initView() {
        binding.ivBack.setOnClickListener { finish() }
        binding.btnAddWatermark.setOnClickListener { onAddWatermarkClick() }
        binding.btnDelete.setOnClickListener { requestDeleteCurrentMedia() }
        setupRecyclerView()
        loadFromIntent()
    }

    override fun initData() {}
    override fun observeData() {}
    override fun setListeners() {}
    override fun showLoading() {}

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
        val item = mediaList.getOrNull(currentIndex)
        binding.tvTitle.text = if (item?.isVideo == true) "视频详情" else "照片详情"
    }

    private fun onAddWatermarkClick() {
        val item = mediaList.getOrNull(currentIndex) ?: return
        if (item.isVideo) {
            addWatermarkToVideo(item.uri)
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

    private fun addWatermarkToVideo(sourceUri: Uri) {
        Toast.makeText(this, "正在为视频添加水印，请稍候", Toast.LENGTH_SHORT).show()
        lifecycleScope.launch(Dispatchers.IO) {
            val inputFile = copyUriToCache(sourceUri)
            if (inputFile == null || !inputFile.exists()) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MediaPreviewActivity, "视频读取失败", Toast.LENGTH_SHORT).show()
                }
                return@launch
            }
            val watermarkFile = createWatermarkImageFile()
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

            val cmd = arrayOf(
                "-y",
                "-i", inputFile.absolutePath,
                "-i", watermarkFile.absolutePath,
                "-filter_complex", "[1:v]scale=iw*1.0:ih*1.0[wm];[0:v][wm]overlay=main_w*0.05:main_h*0.95-overlay_h[v]",
                "-map", "[v]",
                "-map", "0:a?",
                "-c:a", "copy",
                "-pix_fmt", "yuv420p",
                outputFile.absolutePath
            )
            val rc = FFmpeg.execute(cmd)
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

    private fun createWatermarkImageFile(): File? {
        return try {
            val bmp = BitmapFactory.decodeResource(resources, R.drawable.tab2_icon_mini) ?: return null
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
            Intent().apply { putExtra(ImageIngActivity.EXTRA_NEED_REFRESH_ALBUM, true) }
        )
    }

    override fun onPause() {
        super.onPause()
        previewAdapter.stopAllVideos()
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
