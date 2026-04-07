package com.hzyyg.syxjzddk.splash

import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.adapter.SelectImageAdapter
import com.hzyyg.syxjzddk.databinding.ActivitySelectImageBinding
import com.hzyyg.syxjzddk.utils.GridSpacingItemDecoration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class SelectImageActivity : BaseActivity<ActivitySelectImageBinding>() {

    companion object {
        private const val TAG = "SelectImageActivity"
        private const val PAGE_SIZE = 30 // 减少每页加载数量
        private const val LOAD_THRESHOLD = 15 // 增加加载阈值
        const val EXTRA_MIN_SELECT = "extra_min_select"
        const val EXTRA_MAX_SELECT = "extra_max_select"
        const val EXTRA_TYPE_SELECT = "extra_type_select"
    }

    private val imageList = mutableListOf<AlbumImage>()
    private lateinit var imageAdapter: SelectImageAdapter
    private var isMultiMode: Boolean = false
    private var lastSingleSelectedIndex: Int = -1
    private var minSelect: Int = 1
    private var maxSelect: Int = 9
    private var typeSelect: String = ""
    private var isFeatureMode: Boolean = false

    private var currentOffset: Int = 0
    private var hasMoreData: Boolean = true
    private var isLoadingPage: Boolean = false
    private var loadJob: Job? = null

    private val previewLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val savedMediaUri = result.data?.getStringExtra(ImageIngActivity.EXTRA_SAVED_MEDIA_URI)
            val savedMediaIsVideo =
                result.data?.getBooleanExtra(ImageIngActivity.EXTRA_SAVED_MEDIA_IS_VIDEO, false) == true
            val needRefresh =
                result.resultCode == Activity.RESULT_OK &&
                        result.data?.getBooleanExtra(ImageIngActivity.EXTRA_NEED_REFRESH_ALBUM, false) == true
            LogUtil.d(
                TAG,
                "previewLauncher resultCode=${result.resultCode} needRefresh=$needRefresh savedMediaUri=$savedMediaUri isVideo=$savedMediaIsVideo"
            )
            if (!savedMediaUri.isNullOrBlank()) {
                prependSavedMedia(savedMediaUri, savedMediaIsVideo)
            }
            if (needRefresh) {
                refreshAlbumAfterDelete()
                lifecycleScope.launch {
                    delay(350)
                    refreshAlbumAfterDelete()
                }
            }
        }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("ad_album_half",this)

        LogUtil.d(TAG, "initView")
        minSelect = intent.getIntExtra(EXTRA_MIN_SELECT, 1).coerceAtLeast(1)
        maxSelect = intent.getIntExtra(EXTRA_MAX_SELECT, 9).coerceAtLeast(minSelect)
        typeSelect = intent.getStringExtra(EXTRA_TYPE_SELECT).orEmpty()
        isFeatureMode = typeSelect.isNotBlank()
        setupRecyclerView()
        if (isFeatureMode) {
            isMultiMode = true
            binding.tvRightAction.visibility = View.GONE
            binding.bottomBar.visibility = View.VISIBLE
        }
        updateModeUi()
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
        loadImagesFromAlbum()
    }

    override fun observeData() {
        LogUtil.d(TAG, "observeData")
    }

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        binding.ivBack.setOnClickListener {
            finish()
        }

        binding.tvRightAction.setOnClickListener {
            if (isFeatureMode) return@setOnClickListener
            val newMode = !isMultiMode
            isMultiMode = newMode
            // 切换模式时都清空选中，避免出现“未手动选择但已有选中”的残留状态
            clearAllSelections()
            updateModeUi()
        }

        binding.btnBatchWatermark.setOnClickListener {
            val selected = imageList.filter { it.isSelected }
            if (selected.isEmpty()) {
                Toast.makeText(this, "请先选择图片", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (isFeatureMode) {
                if (selected.size !in minSelect..maxSelect) {
                    "请选择${minSelect}-${maxSelect}张图片".toast()
                    return@setOnClickListener
                }
                handleFeatureAction(selected.map { it.uri })
                return@setOnClickListener
            }
            // 多选模式下，跳转到预览页查看所选图片
            val uriStrings = ArrayList<String>(selected.size)
            selected.forEach { uriStrings.add(it.uri.toString()) }
            LogUtil.d(
                TAG,
                "click btnBatchWatermark start ImageIngActivity size=${uriStrings.size}"
            )
            val intent = Intent(this, ImageIngActivity::class.java).apply {
                putStringArrayListExtra(ImageIngActivity.EXTRA_IMAGE_URIS, uriStrings)
                putExtra(ImageIngActivity.EXTRA_START_INDEX, 0)
            }
            previewLauncher.launch(intent)
        }
    }

    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    override fun onDestroy() {
        super.onDestroy()
        // 取消正在进行的加载任务
        loadJob?.cancel()
        // 清理 Glide 缓存
        lifecycleScope.launch(Dispatchers.Main) {
            Glide.get(this@SelectImageActivity).clearMemory()
        }
    }

    private fun pruneDeletedMediaItems() {
        if (imageList.isEmpty()) return
        lifecycleScope.launch(Dispatchers.IO) {
            val deletedUris = mutableSetOf<Uri>()
            imageList.forEach { item ->
                if (!isMediaUriExists(item.uri)) {
                    deletedUris.add(item.uri)
                }
            }
            if (deletedUris.isEmpty()) return@launch
            withContext(Dispatchers.Main) {
                val beforeSize = imageList.size
                imageList.removeAll { deletedUris.contains(it.uri) }
                val removedCount = beforeSize - imageList.size
                if (removedCount > 0) {
                    LogUtil.d(TAG, "pruneDeletedMediaItems removed=$removedCount")
                    imageAdapter.notifyDataSetChanged()
                    updateSelectionUi()
                }
            }
        }
    }

    private fun isMediaUriExists(uri: Uri): Boolean {
        return try {
            contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns._ID),
                null,
                null,
                null
            )?.use { cursor ->
                cursor.moveToFirst()
            } ?: false
        } catch (e: Exception) {
            false
        }
    }

    private fun setupRecyclerView() {
        imageAdapter = SelectImageAdapter(imageList) { position ->
            onImageItemClicked(position)
        }

        val layoutManager = GridLayoutManager(this, 3)
        binding.recyclerView.layoutManager = layoutManager
        val spacing = resources.getDimensionPixelSize(R.dimen.dp_5)
        binding.recyclerView.addItemDecoration(GridSpacingItemDecoration(spacing))
        binding.recyclerView.adapter = imageAdapter
        binding.recyclerView.setHasFixedSize(true) // 优化性能

        // 优化滚动监听
        binding.recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            private var lastLoadPosition = -1

            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                super.onScrolled(recyclerView, dx, dy)

                // 只在下滑时加载更多
                if (dy <= 0) return

                val manager = recyclerView.layoutManager as? GridLayoutManager ?: return
                val totalItemCount = manager.itemCount
                val lastVisibleItem = manager.findLastVisibleItemPosition()

                // 检查是否应该加载更多
                if (!isLoadingPage && hasMoreData && lastVisibleItem >= totalItemCount - LOAD_THRESHOLD) {
                    // 避免重复触发
                    if (lastLoadPosition != lastVisibleItem) {
                        lastLoadPosition = lastVisibleItem
                        loadNextPage(false)
                    }
                }
            }

            override fun onScrollStateChanged(recyclerView: RecyclerView, newState: Int) {
                super.onScrollStateChanged(recyclerView, newState)
                // 停止滑动时再加载图片，优化流畅度
                when (newState) {
                    RecyclerView.SCROLL_STATE_IDLE -> {
                        // 恢复Glide的正常加载
                        Glide.with(this@SelectImageActivity).resumeRequests()
                    }
                    RecyclerView.SCROLL_STATE_DRAGGING, RecyclerView.SCROLL_STATE_SETTLING -> {
                        // 滑动时暂停图片加载，提高流畅度
                        Glide.with(this@SelectImageActivity).pauseRequests()
                    }
                }
            }
        })
    }

    private fun onImageItemClicked(position: Int) {
        if (position < 0 || position >= imageList.size) return

        val item = imageList[position]
        if (item.isVideo && (isFeatureMode || isMultiMode)) {
            "视频暂不支持该操作".toast()
            return
        }
        if (isFeatureMode) {
            if (!item.isSelected) {
                val selectedCount = imageList.count { it.isSelected }
                if (selectedCount >= maxSelect) {
                    "最多选择${maxSelect}张图片".toast()
                    return
                }
            }
            item.isSelected = !item.isSelected
            imageAdapter.notifyItemChanged(position)
            updateSelectionUi()
            return
        }
        if (isMultiMode) {
            item.isSelected = !item.isSelected
            imageAdapter.notifyItemChanged(position)
            updateSelectionUi()
        } else {
            if (item.isVideo) {
                val uriStrings = arrayListOf(item.uri.toString())
                val types = arrayListOf(MediaPreviewActivity.TYPE_VIDEO)
                LogUtil.d(TAG, "onImageItemClicked single start MediaPreviewActivity(video only) position=$position")
                val intent = Intent(this, MediaPreviewActivity::class.java).apply {
                    putStringArrayListExtra(MediaPreviewActivity.EXTRA_MEDIA_URIS, uriStrings)
                    putIntegerArrayListExtra(MediaPreviewActivity.EXTRA_MEDIA_TYPES, types)
                    putExtra(MediaPreviewActivity.EXTRA_START_INDEX, 0)
                }
                previewLauncher.launch(intent)
            } else {
                LogUtil.d(TAG, "onImageItemClicked single start ImageIngActivity position=$position")
                val imageOnlyList = imageList.filter { !it.isVideo }
                val uriStrings = ArrayList<String>(imageOnlyList.size)
                imageOnlyList.forEach { media ->
                    uriStrings.add(media.uri.toString())
                }
                // 按点击位置计算图片索引，避免出现重复 Uri 或分页数据抖动时跳到错误项
                val startImageIndex = imageList
                    .subList(0, position + 1)
                    .count { !it.isVideo }
                    .minus(1)
                    .coerceAtLeast(0)
                    .coerceAtMost((uriStrings.size - 1).coerceAtLeast(0))
                val intent = Intent(this, ImageIngActivity::class.java).apply {
                    putStringArrayListExtra(ImageIngActivity.EXTRA_IMAGE_URIS, uriStrings)
                    putExtra(ImageIngActivity.EXTRA_START_INDEX, startImageIndex)
                    putExtra(ImageIngActivity.EXTRA_FORCE_DETAIL_UI, true)
                }
                previewLauncher.launch(intent)
            }
        }
    }

    private fun refreshAlbumAfterDelete() {
        LogUtil.d(
            TAG,
            "refreshAlbumAfterDelete start offset=$currentOffset size=${imageList.size} isMultiMode=$isMultiMode"
        )
        loadJob?.cancel()
        isLoadingPage = false
        forceReloadFirstPage()
    }

    private fun forceReloadFirstPage() {
        if (!ensureMediaReadPermission()) {
            return
        }
        val keepVisible = binding.recyclerView.visibility == View.VISIBLE
        if (keepVisible) {
            binding.recyclerView.visibility = View.VISIBLE
        }
        loadJob = lifecycleScope.launch(Dispatchers.IO) {
            try {
                val firstPage = queryDeviceImages(0, PAGE_SIZE)
                withContext(Dispatchers.Main) {
                    lastSingleSelectedIndex = -1
                    imageList.clear()
                    imageList.addAll(firstPage)
                    imageAdapter.notifyDataSetChanged()
                    currentOffset = firstPage.size
                    hasMoreData = firstPage.size >= PAGE_SIZE
                    isLoadingPage = false
                    binding.recyclerView.visibility = View.VISIBLE
                    updateSelectionUi()
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "forceReloadFirstPage error=${e.message}", e)
                withContext(Dispatchers.Main) {
                    isLoadingPage = false
                    binding.recyclerView.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun prependSavedMedia(uriValue: String, isVideo: Boolean) {
        val uri = try {
            Uri.parse(uriValue)
        } catch (e: Exception) {
            LogUtil.e(TAG, "prependSavedMedia parse uri error value=$uriValue msg=${e.message}")
            return
        }
        if (imageList.any { it.uri == uri }) {
            return
        }
        val newItem = AlbumImage(uri = uri, isSelected = false, isVideo = isVideo, durationMs = 0L)
        imageList.add(0, newItem)
        imageAdapter.notifyItemInserted(0)
        (binding.recyclerView.layoutManager as? GridLayoutManager)?.scrollToPositionWithOffset(0, 0)
        updateSelectionUi()
    }

    private fun loadImagesFromAlbum() {
        LogUtil.d(TAG, "loadImagesFromAlbum start")
        if (!ensureMediaReadPermission()) {
            return
        }
        loadNextPage(true)
    }

    private fun loadNextPage(reset: Boolean) {
        if (isLoadingPage) return
        if (!hasMoreData && !reset) return

        if (reset) {
            currentOffset = 0
            hasMoreData = true
        }

        isLoadingPage = true
        val loadOffset = currentOffset

        // 取消之前的加载任务
        loadJob?.cancel()

        loadJob = lifecycleScope.launch(Dispatchers.IO) {
            try {
                // 添加轻微延迟，避免连续快速触发
                delay(100)

                val images = queryDeviceImages(loadOffset, PAGE_SIZE)
                LogUtil.d(TAG, "loadNextPage query result size=${images.size}")

                withContext(Dispatchers.Main) {
                    if (reset) {
                        imageList.clear()
                    }

                    val startIndex = imageList.size
                    imageList.addAll(images)

                    // 优化更新策略
                    if (reset) {
                        imageAdapter.notifyDataSetChanged()
                    } else if (images.isNotEmpty()) {
                        // 分批更新，避免一次性更新太多
                        val batchSize = 10
                        for (i in images.indices step batchSize) {
                            val end = minOf(i + batchSize, images.size)
                            imageAdapter.notifyItemRangeInserted(startIndex + i, end - i)
                        }
                    }

                    currentOffset += images.size
                    hasMoreData = images.size >= PAGE_SIZE
                    isLoadingPage = false
                    binding.recyclerView.visibility = View.VISIBLE
                    updateSelectionUi()
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "loadNextPage error: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    isLoadingPage = false
                    binding.recyclerView.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun queryDeviceImages(offset: Int, limit: Int): List<AlbumImage> {
        val result = mutableListOf<AlbumImage>()
        try {
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.MEDIA_TYPE,
                MediaStore.Video.Media.DURATION,
                MediaStore.Files.FileColumns.DATE_ADDED
            )
            val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            val imageType = MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE
            val videoType = MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO
            val mediaTypeSelection =
                "${MediaStore.Files.FileColumns.MEDIA_TYPE}=$imageType OR " +
                        "${MediaStore.Files.FileColumns.MEDIA_TYPE}=$videoType"

            val selection = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                    "($mediaTypeSelection) AND ${MediaStore.MediaColumns.IS_PENDING} = 0 AND ${MediaStore.MediaColumns.IS_TRASHED} = 0"
                }
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                    "($mediaTypeSelection) AND ${MediaStore.MediaColumns.IS_PENDING} = 0"
                }
                else -> {
                    mediaTypeSelection
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val args = Bundle().apply {
                    putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, limit)
                    putInt(android.content.ContentResolver.QUERY_ARG_OFFSET, offset)
                    putStringArray(
                        android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.Files.FileColumns.DATE_ADDED)
                    )
                    putInt(
                        android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION,
                        android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING
                    )
                    if (selection != null) {
                        putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                    }
                }
                contentResolver.query(collection, projection, args, null)?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val typeColumn =
                        cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    val durationColumn = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        val mediaType = cursor.getInt(typeColumn)
                        val durationMs = if (durationColumn >= 0) cursor.getLong(durationColumn) else 0L
                        val (uri, isVideo) = if (mediaType == videoType) {
                            ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id) to true
                        } else {
                            ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id) to false
                        }
                        result.add(
                            AlbumImage(
                                uri = uri,
                                isVideo = isVideo,
                                durationMs = if (isVideo) durationMs else 0L
                            )
                        )
                    }
                }
            } else {
                val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC LIMIT $limit OFFSET $offset"
                contentResolver.query(
                    collection,
                    projection,
                    selection,
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val typeColumn =
                        cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    val durationColumn = cursor.getColumnIndex(MediaStore.Video.Media.DURATION)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        val mediaType = cursor.getInt(typeColumn)
                        val durationMs = if (durationColumn >= 0) cursor.getLong(durationColumn) else 0L
                        val (uri, isVideo) = if (mediaType == videoType) {
                            ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id) to true
                        } else {
                            ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id) to false
                        }
                        result.add(
                            AlbumImage(
                                uri = uri,
                                isVideo = isVideo,
                                durationMs = if (isVideo) durationMs else 0L
                            )
                        )
                    }
                }
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "queryDeviceImages exception=${e.message}")
            e.printStackTrace()
        }
        return result
    }

    private fun ensureMediaReadPermission(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            return true
        }
        val hasImage = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.READ_MEDIA_IMAGES
        ) == PackageManager.PERMISSION_GRANTED
        val hasVideo = ContextCompat.checkSelfPermission(
            this,
            android.Manifest.permission.READ_MEDIA_VIDEO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasImage && hasVideo) {
            return true
        }
        ActivityCompat.requestPermissions(
            this,
            arrayOf(
                android.Manifest.permission.READ_MEDIA_IMAGES,
                android.Manifest.permission.READ_MEDIA_VIDEO
            ),
            1003
        )
        return false
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == 1003) {
            loadNextPage(true)
        }
    }

    private fun updateModeUi() {
        imageAdapter.isMultiMode = isMultiMode
        // 立即刷新可见项，确保切到批量模式时右上角选择圈立刻出现
        imageAdapter.notifyDataSetChanged()
        if (isFeatureMode) {
            binding.bottomBar.visibility = View.VISIBLE
        } else if (isMultiMode) {
            binding.bottomBar.visibility = View.VISIBLE
            binding.tvRightAction.text = "取消"
        } else {
            binding.bottomBar.visibility = View.GONE
            binding.tvRightAction.text = "批量加水印"
        }
        updateSelectionUi()
    }

    private fun updateSelectionUi() {
        val selectedCount = imageList.count { it.isSelected }
        if (isFeatureMode) {
            binding.tvTitle.text = if (selectedCount > 0) {
                "${typeSelect}(${selectedCount}/${maxSelect})"
            } else {
                typeSelect
            }
            val actionText = if (
                typeSelect == "横向拼图" ||
                typeSelect == "长图拼接" ||
                typeSelect == "自由拼接"
            ) {
                "开始拼图"
            } else {
                "开始处理"
            }
            binding.btnBatchWatermark.text = "${actionText}(${selectedCount}张)"
            val enable = selectedCount in minSelect..maxSelect
            binding.btnBatchWatermark.isEnabled = enable
            binding.btnBatchWatermark.alpha = if (enable) 1f else 0.5f
        } else if (isMultiMode) {
            binding.tvTitle.text = "已选择${selectedCount}张"
            binding.btnBatchWatermark.text = "批量加水印(${selectedCount}张)"
        } else {
            binding.tvTitle.text = "相册"
        }
    }

    private fun clearAllSelections() {
        if (imageList.isEmpty()) return
        imageList.forEach { it.isSelected = false }
        imageAdapter.notifyDataSetChanged()
        updateSelectionUi()
    }

    private fun handleFeatureAction(selectedUris: List<Uri>) {
        when (typeSelect) {
            "横向拼图" -> {
                val uriStrings = ArrayList<String>(selectedUris.size)
                selectedUris.forEach { uriStrings.add(it.toString()) }
                startActivity(Intent(this, HorizontalImageStitchingActivity::class.java).apply {
                    putStringArrayListExtra(HorizontalImageStitchingActivity.EXTRA_IMAGE_URIS, uriStrings)
                })
            }
            "长图拼接" -> {
                val uriStrings = ArrayList<String>(selectedUris.size)
                selectedUris.forEach { uriStrings.add(it.toString()) }
                startActivity(Intent(this, VerticalImageStitchingActivity::class.java).apply {
                    putStringArrayListExtra(VerticalImageStitchingActivity.EXTRA_IMAGE_URIS, uriStrings)
                })
            }
            "自由拼接" -> {
                val uriStrings = ArrayList<String>(selectedUris.size)
                selectedUris.forEach { uriStrings.add(it.toString()) }
                startActivity(Intent(this, FreeStitchingActivity::class.java).apply {
                    putStringArrayListExtra(FreeStitchingActivity.EXTRA_IMAGE_URIS, uriStrings)
                })
            }
            "九宫格" -> {
                val uri = selectedUris.firstOrNull() ?: return
                startActivity(Intent(this, NineGridPictureActivity::class.java).apply {
                    putExtra(NineGridPictureActivity.EXTRA_IMAGE_URI, uri.toString())
                })
            }
            "格式转换" -> {
                val uri = selectedUris.firstOrNull() ?: return
                setResult(Activity.RESULT_OK, Intent().apply {
                    putExtra(FormatConversionActivity.EXTRA_IMAGE_URI, uri.toString())
                })
                finish()
            }
            "图片压缩" -> {
                val uri = selectedUris.firstOrNull() ?: return
                setResult(Activity.RESULT_OK, Intent().apply {
                    putExtra(PhotoCompressionActivity.EXTRA_IMAGE_URI, uri.toString())
                })
                finish()
            }
            else -> {
                val uriStrings = ArrayList<String>(selectedUris.size)
                selectedUris.forEach { uriStrings.add(it.toString()) }
                val intent = Intent(this, ImageIngActivity::class.java).apply {
                    putStringArrayListExtra(ImageIngActivity.EXTRA_IMAGE_URIS, uriStrings)
                    putExtra(ImageIngActivity.EXTRA_START_INDEX, 0)
                }
                previewLauncher.launch(intent)
            }
        }
    }

    data class AlbumImage(
        val uri: Uri,
        var isSelected: Boolean = false,
        val isVideo: Boolean = false,
        val durationMs: Long = 0L,
    )
}
