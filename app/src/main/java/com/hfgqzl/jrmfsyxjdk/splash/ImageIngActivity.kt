package com.hfgqzl.jrmfsyxjdk.splash

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.Toast
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.PagerSnapHelper
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.request.RequestOptions
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.LogUtil
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityImageIngBinding

class ImageIngActivity : BaseActivity<ActivityImageIngBinding>() {

    companion object {
        private const val TAG = "ImageIngActivity"
        const val EXTRA_IMAGE_URIS = "extra_image_uris"
        const val EXTRA_START_INDEX = "extra_start_index"
    }

    private val imageUris = mutableListOf<Uri>()

    private val glideOptions: RequestOptions by lazy {
        RequestOptions()
            .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
            .centerCrop()
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    private val previewAdapter by lazy {
        PreviewImageAdapter(imageUris, glideOptions)
    }

    override fun initView() {
        LogUtil.d(TAG, "initView")
        setupRecyclerView()
    }

    override fun initData() {
        LogUtil.d(TAG, "initData")
        loadFromIntent()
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

        binding.btnAddWatermark.setOnClickListener {
            LogUtil.d(TAG, "click btnAddWatermark currentIndex=${getCurrentIndex()}")
            Toast.makeText(this, "添加水印功能待接入", Toast.LENGTH_SHORT).show()
        }

        binding.btnShare.setOnClickListener {
            LogUtil.d(TAG, "click btnShare currentIndex=${getCurrentIndex()}")
            Toast.makeText(this, "分享功能待接入", Toast.LENGTH_SHORT).show()
        }

        binding.btnDelete.setOnClickListener {
            val index = getCurrentIndex()
            LogUtil.d(TAG, "click btnDelete currentIndex=$index size=${imageUris.size}")
            if (index in imageUris.indices) {
                imageUris.removeAt(index)
                previewAdapter.notifyItemRemoved(index)
                previewAdapter.notifyItemRangeChanged(index, imageUris.size - index)
                if (imageUris.isEmpty()) {
                    Toast.makeText(this, "没有更多图片", Toast.LENGTH_SHORT).show()
                    finish()
                }
            }
        }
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

        val snapHelper = PagerSnapHelper()
        snapHelper.attachToRecyclerView(binding.rvPreviewPager)

        LogUtil.d(TAG, "setupRecyclerView complete")
    }

    private fun loadFromIntent() {
        val uriStrings = intent.getStringArrayListExtra(EXTRA_IMAGE_URIS)
        val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0)
        LogUtil.d(
            TAG,
            "loadFromIntent uriSize=${uriStrings?.size ?: 0} startIndex=$startIndex"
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

        previewAdapter.notifyDataSetChanged()

        if (startIndex in imageUris.indices) {
            binding.rvPreviewPager.scrollToPosition(startIndex)
        }

        LogUtil.d(TAG, "loadFromIntent finish size=${imageUris.size}")
    }

    private fun getCurrentIndex(): Int {
        val manager = binding.rvPreviewPager.layoutManager as? LinearLayoutManager
        val position = manager?.findFirstVisibleItemPosition() ?: 0
        return position.coerceIn(0, imageUris.size.coerceAtLeast(1) - 1)
    }

    private class PreviewImageAdapter(
        private val items: List<Uri>,
        private val glideOptions: RequestOptions,
    ) : RecyclerView.Adapter<PreviewImageAdapter.ImageViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ImageViewHolder {
            val imageView = ImageView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                adjustViewBounds = true
            }
            return ImageViewHolder(imageView)
        }

        override fun onBindViewHolder(holder: ImageViewHolder, position: Int) {
            val uri = items.getOrNull(position) ?: return
            Glide.with(holder.imageView.context)
                .load(uri)
                .apply(glideOptions)
                .into(holder.imageView)
        }

        override fun getItemCount(): Int {
            return items.size
        }

        class ImageViewHolder(val imageView: ImageView) :
            RecyclerView.ViewHolder(imageView)
    }
}
