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
import com.hzyyg.syxjzddk.databinding.ActivityFormatConversionBinding
import java.io.File
import java.io.FileOutputStream

class FormatConversionActivity : BaseActivity<ActivityFormatConversionBinding>() {

    private var hasImage = false
    private var currentFormat = "PNG"
    private var originalImageUri: Uri? = null
    private var convertedImageUri: Uri? = null

    private val selectImageLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val uriString = result.data?.getStringExtra(EXTRA_IMAGE_URI)
                if (!uriString.isNullOrEmpty()) {
                    val uri = Uri.parse(uriString)
                    originalImageUri = uri
                    convertedImageUri = null
                    binding.tvSave.visibility = android.view.View.GONE
                    binding.tvConvert.visibility = android.view.View.VISIBLE
                    showImage(uri)
                }
            }
        }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("interstitial_ad_on_format_convert", this)
        val uriString = intent.getStringExtra(EXTRA_IMAGE_URI)
        if (!uriString.isNullOrEmpty()) {
            val uri = Uri.parse(uriString)
            originalImageUri = uri
            showImage(uri)
        }
    }

    override fun initData() {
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
                putExtra(SelectImageActivity.EXTRA_TYPE_SELECT, "格式转换")
            }
            selectImageLauncher.launch(intent)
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
        binding.tvConvert.setDebounceClickListener {
            convertImage()
        }
        binding.tvSave.setDebounceClickListener {
            saveToAlbum()
        }
    }

    override fun showLoading() {
    }

    private fun showImage(uri: Uri) {
        hasImage = true
        binding.llPlaceholder.visibility = android.view.View.GONE
        Glide.with(this)
            .load(uri)
            .centerCrop()
            .into(binding.ivPreview)
        updateButtonsState()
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
            view.setTextColor(if (selected) selectedColor else normalColor)
            view.setBackgroundResource(if (selected) selectedBackground else normalBackground)
        }
    }

    private fun updateButtonsState() {
        val enabled = hasImage
        binding.tvConvert.isEnabled = enabled
        if (enabled) {
            binding.tvConvert.alpha = 1f
            binding.tvConvert.setBackgroundResource(R.drawable.shape_pink_10)
            binding.tvConvert.setTextColor(Color.WHITE)
        } else {
            binding.tvConvert.alpha = 0.4f
            binding.tvConvert.setBackgroundResource(R.drawable.shape_yellow_line_10)
            binding.tvConvert.setTextColor(Color.parseColor("#FFC13B"))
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

    private fun convertImage() {
        val uri = originalImageUri ?: return
        val inputStream = contentResolver.openInputStream(uri) ?: return
        val bitmap = BitmapFactory.decodeStream(inputStream)
        inputStream.close()
        val (format, ext, _) = getFormatInfo()
        val file = File(cacheDir, "converted_${System.currentTimeMillis()}.$ext")
        val output = FileOutputStream(file)
        bitmap.compress(format, 90, output)
        output.flush()
        output.close()
        convertedImageUri = Uri.fromFile(file)
        Glide.with(this)
            .load(file)
            .centerCrop()
            .into(binding.ivPreview)
        binding.tvConvert.visibility = android.view.View.GONE
        binding.tvSave.visibility = android.view.View.VISIBLE
        binding.tvFormatLabel.visibility = View.GONE
        binding.llFormatContainer.visibility = View.GONE
    }

    private fun saveToAlbum() {
        val uri = convertedImageUri ?: return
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
