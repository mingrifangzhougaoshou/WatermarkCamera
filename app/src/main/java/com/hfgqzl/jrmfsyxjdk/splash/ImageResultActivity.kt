package com.hfgqzl.jrmfsyxjdk.splash

import android.net.Uri
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
import com.hfgqzl.jrmfsyxjdk.R
import com.hfgqzl.jrmfsyxjdk.databinding.ActivityImageResultBinding
import com.hfgqzl.jrmfsyxjdk.entry.WeatherInfo
import com.hfgqzl.jrmfsyxjdk.entry.waterEntry.SimpleMarkRntry
import com.hfgqzl.jrmfsyxjdk.utils.LocationHelper
import com.hfgqzl.jrmfsyxjdk.utils.SpContent
import com.hfgqzl.jrmfsyxjdk.utils.ToolUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 批量水印结果展示页面
 */
class ImageResultActivity : BaseActivity<ActivityImageResultBinding>() {

    companion object {
        private const val TAG = "ImageResultActivity"
        const val EXTRA_IMAGE_PATHS = "extra_image_paths"
    }

    private val imagePaths = mutableListOf<String>()

    // 水印显示数据
    private var previewTime: String = ""
    private var previewDate: String = ""
    private var previewLocation: String = ""
    private var previewExtra: String = ""
    private var previewLat: String = ""
    private var previewAltitude: String = ""

    override fun initView() {
        LogUtil.d(TAG, "initView")
        binding.ivBack.setOnClickListener { finish() }
        
        // 设置网格布局，一行两个
        binding.rvImages.layoutManager = GridLayoutManager(this, 2)
        binding.rvImages.adapter = ImageResultAdapter()
    }

    override fun initData() {
        AdManager.showHalfScreenAd("ad_album_result_half",this)

        LogUtil.d(TAG, "initData")
        loadFromIntent()
        
        binding.tvTitle.text = "完成批量加水印${imagePaths.size}张"
    }

    private fun loadFromIntent() {
        val paths = intent.getStringArrayListExtra(EXTRA_IMAGE_PATHS)

        if (paths.isNullOrEmpty()) {
            LogUtil.e(TAG, "loadFromIntent: imagePaths is empty")
            finish()
            return
        }

        imagePaths.clear()
        imagePaths.addAll(paths)

        binding.rvImages.adapter?.notifyDataSetChanged()
    }

    override fun observeData() {}

    override fun setListeners() {
        binding.btnSaveAll.setOnClickListener {
            saveAllImagesToGallery()
        }
    }

    override fun showLoading() {

    }

    /**
     * 将所有缓存中的图片同步至相册
     */
    private fun saveAllImagesToGallery() {
        lifecycleScope.launch {
            showLoading()
            val successCount = withContext(Dispatchers.IO) {
                var count = 0
                imagePaths.forEach { path ->
                    val result = ToolUtils.saveImageToGallery(this@ImageResultActivity, path)
                    if (result != null) {
                        count++
                    }
                }
                count
            }
            hideLoading()
            
            if (successCount > 0) {
                Toast.makeText(this@ImageResultActivity, "成功保存 ${successCount} 张图片到相册", Toast.LENGTH_SHORT).show()
                LogUtil.d(TAG, "Successfully saved $successCount images to gallery")
                finish()
            } else {
                Toast.makeText(this@ImageResultActivity, "保存失败", Toast.LENGTH_SHORT).show()
                LogUtil.e(TAG, "Failed to save images to gallery")
            }
        }
    }

    /**
     * 适配器：展示带水印的图片网格
     */
    private inner class ImageResultAdapter : RecyclerView.Adapter<ImageResultAdapter.ViewHolder>() {

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = layoutInflater.inflate(R.layout.item_image_result, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val path = imagePaths[position]
            
            // 直接加载缓存中已经渲染好水印的图片
            Glide.with(this@ImageResultActivity)
                .load(File(path))
                .into(holder.ivImage)
            
            // 缓存图片已经带了水印，不需要再动态添加
            holder.flWatermark.removeAllViews()
        }

        override fun getItemCount(): Int = imagePaths.size

        inner class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val ivImage: ImageView = view.findViewById(R.id.ivImage)
            val flWatermark: FrameLayout = view.findViewById(R.id.flWatermarkContainer)
        }
    }
}
