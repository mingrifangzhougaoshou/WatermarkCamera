package com.hzyyg.syxjzddk.splash

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.View
import androidx.activity.result.contract.ActivityResultContracts
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.toast
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityPhotoCompressionBinding
import java.io.File
import java.io.FileOutputStream

class PhotoCompressionActivity : BaseActivity<ActivityPhotoCompressionBinding>() {

    private var hasImage = false
    private var originalImageUri: Uri? = null
    private var compressedImageUri: Uri? = null
    private var currentQuality = "NONE"
    private var currentFormat = "PNG"

    private val selectImageLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val uriString = result.data?.getStringExtra(EXTRA_IMAGE_URI)
                if (!uriString.isNullOrEmpty()) {
                    val uri = Uri.parse(uriString)
                    originalImageUri = uri
                    compressedImageUri = null
                    binding.tvSave.visibility = View.GONE
                    showImage(uri)
                }
            }
        }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("interstitial_ad_on_photo_compress", this)
    }

    override fun initData() {
        updateQualityButtons()
        updateFormatButtons()
        updateButtonsState()
    }

    override fun observeData() {
    }

    override fun setListeners() {
        binding.ivBack.setDebounceClickListener {
            finish()
        }
        binding.flImageContainer.setDebounceClickListener {
            val intent = Intent(this, SelectImageActivity::class.java).apply {
                putExtra(SelectImageActivity.EXTRA_MIN_SELECT, 1)
                putExtra(SelectImageActivity.EXTRA_MAX_SELECT, 1)
                putExtra(SelectImageActivity.EXTRA_TYPE_SELECT, "图片压缩")
            }
            selectImageLauncher.launch(intent)
        }
        binding.tvQualityNone.setDebounceClickListener {
            currentQuality = "NONE"
            updateQualityButtons()
        }
        binding.tvQualityHigh.setDebounceClickListener {
            currentQuality = "HIGH"
            updateQualityButtons()
        }
        binding.tvQualityMedium.setDebounceClickListener {
            currentQuality = "MEDIUM"
            updateQualityButtons()
        }
        binding.tvQualityLow.setDebounceClickListener {
            currentQuality = "LOW"
            updateQualityButtons()
        }
        binding.tvFormatPng.setDebounceClickListener {
            currentFormat = "PNG"
            updateFormatButtons()
        }
        binding.tvFormatJpg.setDebounceClickListener {
            currentFormat = "JPG"
            updateFormatButtons()
        }
        binding.tvFormatJpeg.setDebounceClickListener {
            currentFormat = "JPEG"
            updateFormatButtons()
        }
        binding.tvFormatWebp.setDebounceClickListener {
            currentFormat = "WEBP"
            updateFormatButtons()
        }
        binding.tvCompress.setDebounceClickListener {
            compressImage()
        }
        binding.tvSave.setDebounceClickListener {
            saveToAlbum()
        }
    }

    override fun showLoading() {
    }

    private fun showImage(uri: Uri) {
        hasImage = true
        binding.llPlaceholder.visibility = View.GONE
        Glide.with(this)
            .load(uri)
            .centerCrop()
            .into(binding.ivPreview)
        updateButtonsState()
        updateImageInfo(uri)
    }

    private fun updateImageInfo(uri: Uri) {
        val projection = arrayOf(
            MediaStore.Images.Media.SIZE,
            MediaStore.Images.Media.WIDTH,
            MediaStore.Images.Media.HEIGHT
        )
        var text: String? = null
        contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
            val sizeIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
            val widthIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
            val heightIndex = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
            if (cursor.moveToFirst()) {
                val size = cursor.getLong(sizeIndex)
                val width = cursor.getInt(widthIndex)
                val height = cursor.getInt(heightIndex)
                val sizeMb = size / 1024f / 1024f
                text = String.format(
                    "原文件大小：%.1fMB    分辨率：%d×%d",
                    sizeMb,
                    width,
                    height
                )
            }
        }
        if (text.isNullOrEmpty()) {
            binding.tvInfo.visibility = View.GONE
        } else {
            binding.tvInfo.visibility = View.VISIBLE
            binding.tvInfo.text = text
        }
    }

    private fun updateQualityButtons() {
        val selectedBackground = R.drawable.shape_yellow_line_10
        val normalBackground = R.drawable.shape_1111_10
        val selectedColor = Color.parseColor("#FFFFC13B")
        val normalColor = Color.WHITE
        val views = listOf(
            binding.tvQualityNone to "NONE",
            binding.tvQualityHigh to "HIGH",
            binding.tvQualityMedium to "MEDIUM",
            binding.tvQualityLow to "LOW"
        )
        views.forEach { pair ->
            val view = pair.first
            val value = pair.second
            val selected = value == currentQuality
            view.setBackgroundResource(if (selected) selectedBackground else normalBackground)
            view.setTextColor(if (selected) selectedColor else normalColor)
        }
    }

    private fun updateFormatButtons() {
        val selectedBackground = R.drawable.shape_yellow_line_10
        val normalBackground = R.drawable.shape_1111_10
        val selectedColor = Color.parseColor("#FFFFC13B")
        val normalColor = Color.WHITE
        val views = listOf(
            binding.tvFormatPng to "PNG",
            binding.tvFormatJpg to "JPG",
            binding.tvFormatJpeg to "JPEG",
            binding.tvFormatWebp to "WEBP"
        )
        views.forEach { pair ->
            val view = pair.first
            val value = pair.second
            val selected = value == currentFormat
            view.setBackgroundResource(if (selected) selectedBackground else normalBackground)
            view.setTextColor(if (selected) selectedColor else normalColor)
        }
    }

    private fun updateButtonsState() {
        val enabled = hasImage
        binding.tvCompress.isEnabled = enabled
        if (enabled) {
            binding.tvCompress.alpha = 1f
            binding.tvCompress.setBackgroundResource(R.drawable.shape_pink_10)
            binding.tvCompress.setTextColor(Color.WHITE)
        } else {
            binding.tvCompress.alpha = 0.4f
            binding.tvCompress.setBackgroundResource(R.drawable.shape_yellow_line_10)
            binding.tvCompress.setTextColor(Color.parseColor("#FFC13B"))
        }
    }

    private fun getFormatInfo(): Triple<Bitmap.CompressFormat, String, String> {
        return when (currentFormat) {
            "PNG" -> Triple(Bitmap.CompressFormat.PNG, "png", "image/png")
            "JPG", "JPEG" -> Triple(Bitmap.CompressFormat.JPEG, "jpg", "image/jpeg")
            "WEBP" -> {
                val format =
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP
                Triple(format, "webp", "image/webp")
            }
            else -> Triple(Bitmap.CompressFormat.PNG, "png", "image/png")
        }
    }

    private fun getQualityValue(): Int {
        return when (currentQuality) {
            "NONE" -> 100
            "HIGH" -> 90
            "MEDIUM" -> 75
            "LOW" -> 60
            else -> 90
        }
    }

    private fun compressImage() {
        val uri = originalImageUri ?: return
        val inputStream = contentResolver.openInputStream(uri) ?: return
        val bitmap = BitmapFactory.decodeStream(inputStream)
        inputStream.close()
        val (format, ext, _) = getFormatInfo()
        val quality = if (format == Bitmap.CompressFormat.PNG) 100 else getQualityValue()
        val file = File(cacheDir, "compressed_${System.currentTimeMillis()}.$ext")
        val output = FileOutputStream(file)
        bitmap.compress(format, quality, output)
        output.flush()
        output.close()
        compressedImageUri = Uri.fromFile(file)
        Glide.with(this)
            .load(file)
            .centerCrop()
            .into(binding.ivPreview)
        binding.tvInfo.visibility = View.GONE
        binding.tvQualityLabel.visibility = View.GONE
        binding.llQualityContainer.visibility = View.GONE
        binding.tvFormatLabel.visibility = View.GONE
        binding.llFormatContainer.visibility = View.GONE
        binding.tvCompress.visibility = View.GONE
        binding.tvSave.visibility = View.VISIBLE
    }

    private fun saveToAlbum() {
        val uri = compressedImageUri ?: return
        val path = uri.path ?: return
        val file = File(path)
        if (!file.exists()) return
        val (_, ext, mimeType) = getFormatInfo()
        val fileName = "beautycamera_${System.currentTimeMillis()}.$ext"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, mimeType)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/BeautyCamera")
            }
        }
        val resolver = contentResolver
        val uriDest =
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        val outputStream = resolver.openOutputStream(uriDest) ?: return
        val inputStream = file.inputStream()
        inputStream.use { input ->
            outputStream.use { out ->
                input.copyTo(out)
            }
        }
        "图片保存成功".toast()
    }

    companion object {
        const val EXTRA_IMAGE_URI = "extra_image_uri"
    }
}
