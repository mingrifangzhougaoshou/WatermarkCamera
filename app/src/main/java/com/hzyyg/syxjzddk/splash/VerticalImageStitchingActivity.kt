package com.hzyyg.syxjzddk.splash

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.View
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.toast
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.databinding.ActivityVerticalImageStitchingBinding
import java.io.File
import java.io.FileOutputStream

class VerticalImageStitchingActivity : BaseActivity<ActivityVerticalImageStitchingBinding>() {

    private var stitchedImageUri: Uri? = null

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("interstitial_ad_on_long_stitch", this)
        binding.tvTitle.text = "长图拼接"
        val uriStrings =
            intent.getStringArrayListExtra(EXTRA_IMAGE_URIS) ?: return
        if (uriStrings.size < 2) return
        val uris = uriStrings.map { Uri.parse(it) }
        stitchImages(uris)
    }

    override fun initData() {
    }

    override fun observeData() {
    }

    override fun setListeners() {
        binding.ivBack.setOnClickListener {
            finish()
        }
        binding.ivSave.setOnClickListener {
            saveToAlbum()
        }
    }

    override fun showLoading() {
    }

    private fun stitchImages(uris: List<Uri>) {
        val bitmaps = mutableListOf<Bitmap>()
        uris.forEach { uri ->
            val input = contentResolver.openInputStream(uri)
            if (input != null) {
                val bitmap = BitmapFactory.decodeStream(input)
                input.close()
                if (bitmap != null) {
                    bitmaps.add(bitmap)
                }
            }
        }
        if (bitmaps.size < 2) return
        val targetWidth = bitmaps.minOf { it.width }
        val scaledBitmaps = bitmaps.map { bitmap ->
            if (bitmap.width == targetWidth) {
                bitmap
            } else {
                val newHeight = bitmap.height * targetWidth / bitmap.width
                Bitmap.createScaledBitmap(bitmap, targetWidth, newHeight, true)
            }
        }
        val totalHeight = scaledBitmaps.sumOf { it.height }
        val resultBitmap =
            Bitmap.createBitmap(targetWidth, totalHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(resultBitmap)
        var offsetY = 0
        scaledBitmaps.forEach { bitmap ->
            canvas.drawBitmap(bitmap, 0f, offsetY.toFloat(), null)
            offsetY += bitmap.height
        }
        val file = File(cacheDir, "stitch_vertical_${System.currentTimeMillis()}.jpg")
        val output = FileOutputStream(file)
        resultBitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
        output.flush()
        output.close()
        stitchedImageUri = Uri.fromFile(file)
        Glide.with(this)
            .load(file)
            .into(binding.ivRes)
    }

    private fun saveToAlbum() {
        val uri = stitchedImageUri ?: return
        val path = uri.path ?: return
        val file = File(path)
        if (!file.exists()) return
        val fileName = "beautycamera_long_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/BeautyCamera")
            }
        }
        val resolver = contentResolver
        val destUri =
            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
        val outputStream = resolver.openOutputStream(destUri) ?: return
        val inputStream = file.inputStream()
        inputStream.use { input ->
            outputStream.use { out ->
                input.copyTo(out)
            }
        }
        "图片保存成功".toast()
    }

    companion object {
        const val EXTRA_IMAGE_URIS = "extra_image_uris"
    }
}
