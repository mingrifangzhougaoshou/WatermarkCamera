package com.hfgqzl.jrmfsyxjdk.splash

import android.app.Activity
import android.content.ContentUris
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.dream.common.adn.AdManager
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.adapter.SelectImageAdapter
import com.hfgqzl.jrmfsyxjdk.databinding.ActivitySelectImageBinding
import com.hfgqzl.jrmfsyxjdk.utils.GridSpacingItemDecoration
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
    }

    private val imageList = mutableListOf<AlbumImage>()
    private lateinit var imageAdapter: SelectImageAdapter
    private var isMultiMode: Boolean = false
    private var lastSingleSelectedIndex: Int = -1

    private var currentOffset: Int = 0
    private var hasMoreData: Boolean = true
    private var isLoadingPage: Boolean = false
    private var loadJob: Job? = null

    private val previewLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val needRefresh =
                result.resultCode == Activity.RESULT_OK &&
                        result.data?.getBooleanExtra(ImageIngActivity.EXTRA_NEED_REFRESH_ALBUM, false) == true
            LogUtil.d(
                TAG,
                "previewLauncher resultCode=${result.resultCode} needRefresh=$needRefresh"
            )
            if (needRefresh) {
                refreshAlbumAfterDelete()
            }
        }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("ad_album_half",this)

        LogUtil.d(TAG, "initView")
        setupRecyclerView()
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
            val newMode = !isMultiMode
            isMultiMode = newMode
            if (!newMode) {
                clearAllSelections()
            }
            updateModeUi()
        }

        binding.btnBatchWatermark.setOnClickListener {
            val selected = imageList.filter { it.isSelected }
            if (selected.isEmpty()) {
                Toast.makeText(this, "请先选择图片", Toast.LENGTH_SHORT).show()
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
        if (isMultiMode) {
            item.isSelected = !item.isSelected
            imageAdapter.notifyItemChanged(position)
            updateSelectionUi()
        } else {
            // 单选模式下，清除之前的选择
            if (lastSingleSelectedIndex != -1 && lastSingleSelectedIndex < imageList.size) {
                val oldItem = imageList[lastSingleSelectedIndex]
                if (oldItem.isSelected) {
                    oldItem.isSelected = false
                    imageAdapter.notifyItemChanged(lastSingleSelectedIndex)
                }
            }

            item.isSelected = true
            lastSingleSelectedIndex = position
            imageAdapter.notifyItemChanged(position)
            updateSelectionUi()
            // 单张点击后直接进入预览页
            val uriStrings = arrayListOf(item.uri.toString())
            LogUtil.d(
                TAG,
                "onImageItemClicked single start ImageIngActivity uri=${item.uri}"
            )
            val intent = Intent(this, ImageIngActivity::class.java).apply {
                putStringArrayListExtra(ImageIngActivity.EXTRA_IMAGE_URIS, uriStrings)
                putExtra(ImageIngActivity.EXTRA_START_INDEX, 0)
            }
            previewLauncher.launch(intent)
        }
    }

    private fun refreshAlbumAfterDelete() {
        LogUtil.d(
            TAG,
            "refreshAlbumAfterDelete start offset=$currentOffset size=${imageList.size} isMultiMode=$isMultiMode"
        )
        loadJob?.cancel()
        isLoadingPage = false
        currentOffset = 0
        hasMoreData = true
        lastSingleSelectedIndex = -1
        clearAllSelections()
        imageList.clear()
        imageAdapter.notifyDataSetChanged()
        loadImagesFromAlbum()
    }

    private fun loadImagesFromAlbum() {
        LogUtil.d(TAG, "loadImagesFromAlbum start")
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

        // 显示加载指示器（如果重置）
        if (reset) {
            binding.recyclerView.visibility = View.GONE
        }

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
                        binding.recyclerView.visibility = View.VISIBLE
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
                    updateSelectionUi()
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "loadNextPage error: ${e.message}", e)
                withContext(Dispatchers.Main) {
                    isLoadingPage = false

                }
            }
        }
    }

    private fun queryDeviceImages(offset: Int, limit: Int): List<AlbumImage> {
        val result = mutableListOf<AlbumImage>()
        try {
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DATE_ADDED
            )
            val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI

            val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "${MediaStore.Images.Media.IS_PENDING} = 0" // 排除待处理图片
            } else {
                null
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val args = Bundle().apply {
                    putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, limit)
                    putInt(android.content.ContentResolver.QUERY_ARG_OFFSET, offset)
                    putStringArray(
                        android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS,
                        arrayOf(MediaStore.Images.Media.DATE_ADDED)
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
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        val uri = ContentUris.withAppendedId(collection, id)
                        result.add(AlbumImage(uri))
                    }
                }
            } else {
                val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC LIMIT $limit OFFSET $offset"
                contentResolver.query(
                    collection,
                    projection,
                    selection,
                    null,
                    sortOrder
                )?.use { cursor ->
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                    while (cursor.moveToNext()) {
                        val id = cursor.getLong(idColumn)
                        val uri = ContentUris.withAppendedId(collection, id)
                        result.add(AlbumImage(uri))
                    }
                }
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "queryDeviceImages exception=${e.message}")
            e.printStackTrace()
        }
        return result
    }

    private fun updateModeUi() {
        imageAdapter.isMultiMode = isMultiMode
        if (isMultiMode) {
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
        if (isMultiMode) {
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

    data class AlbumImage(
        val uri: Uri,
        var isSelected: Boolean = false,
    )
}
