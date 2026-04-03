package com.hzyyg.syxjzddk.splash

import android.content.ContentValues
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.View
import androidx.core.content.ContextCompat
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.toast
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityNineGridPictureBinding
import java.io.File
import java.io.FileOutputStream

class NineGridPictureActivity : BaseActivity<ActivityNineGridPictureBinding>() {

    private var imageUri: Uri? = null
    private var currentGridType: GridType = GridType.NINE
    private val pieceFiles = mutableListOf<File>()
    private var previewImageFile: File? = null

    override fun outNavigationBars(): View? {
        return null
    }

    override fun initView() {
        AdManager.showHalfScreenAd("interstitial_ad_on_nine_grid", this)
        binding.tvTitle.text = "九宫格"
        val uriString = intent.getStringExtra(EXTRA_IMAGE_URI) ?: return
        imageUri = Uri.parse(uriString)
        updateGrid(GridType.NINE)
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
        binding.llNine.setOnClickListener {
            updateGrid(GridType.NINE)
        }
        binding.llFour.setOnClickListener {
            updateGrid(GridType.FOUR)
        }
    }

    override fun showLoading() {
    }

    private fun updateGrid(gridType: GridType) {
        if (currentGridType == gridType && previewImageFile != null && pieceFiles.isNotEmpty()) {
            return
        }
        currentGridType = gridType
        val selectedColor = Color.parseColor("#FFC13B")
        val normalColor = ContextCompat.getColor(this, R.color.color_333333)
        if (gridType == GridType.NINE) {
            binding.tvTitle.text = "九宫格"
            binding.tvNine.setTextColor(selectedColor)
            binding.tvFour.setTextColor(normalColor)
        } else {
            binding.tvTitle.text = "四宫格"
            binding.tvFour.setTextColor(selectedColor)
            binding.tvNine.setTextColor(normalColor)
        }
        binding.ivNine.isSelected = gridType == GridType.NINE
        binding.ivFour.isSelected = gridType == GridType.FOUR
        binding.ivNine.backgroundTintList = ColorStateList.valueOf(
            if (gridType == GridType.NINE) selectedColor else normalColor
        )
        binding.ivFour.backgroundTintList = ColorStateList.valueOf(
            if (gridType == GridType.FOUR) selectedColor else normalColor
        )
        generatePiecesAndPreview()
    }

    private fun generatePiecesAndPreview() {
        val uri = imageUri ?: return
        pieceFiles.forEach {
            if (it.exists()) {
                it.delete()
            }
        }
        pieceFiles.clear()
        previewImageFile?.let {
            if (it.exists()) {
                it.delete()
            }
        }
        previewImageFile = null
        val input = contentResolver.openInputStream(uri) ?: return
        val bitmap = BitmapFactory.decodeStream(input)
        input.close()
        if (bitmap == null) {
            return
        }
        val columns = if (currentGridType == GridType.NINE) 3 else 2
        val rows = if (currentGridType == GridType.NINE) 3 else 2
        if (bitmap.width < columns || bitmap.height < rows) {
            return
        }
        val cellWidth = bitmap.width / columns
        val cellHeight = bitmap.height / rows
        if (cellWidth <= 0 || cellHeight <= 0) {
            return
        }
        val mosaicWidth = cellWidth * columns
        val mosaicHeight = cellHeight * rows
        val mosaicBitmap =
            Bitmap.createBitmap(mosaicWidth, mosaicHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(mosaicBitmap)
        val baseTime = System.currentTimeMillis()
        var index = 0
        for (row in 0 until rows) {
            for (col in 0 until columns) {
                val x = col * cellWidth
                val y = row * cellHeight
                val piece =
                    Bitmap.createBitmap(bitmap, x, y, cellWidth, cellHeight)
                canvas.drawBitmap(
                    piece,
                    x.toFloat(),
                    y.toFloat(),
                    null
                )
                val pieceFile =
                    File(cacheDir, "grid_piece_${columns}_${rows}_${baseTime}_$index.jpg")
                val output = FileOutputStream(pieceFile)
                piece.compress(Bitmap.CompressFormat.JPEG, 100, output)
                output.flush()
                output.close()
                pieceFiles.add(pieceFile)
                index++
            }
        }
        val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            strokeWidth = (cellWidth.coerceAtMost(cellHeight) / 100f).coerceAtLeast(2f)
        }
        for (i in 1 until columns) {
            val x = (i * cellWidth).toFloat()
            canvas.drawLine(x, 0f, x, mosaicHeight.toFloat(), linePaint)
        }
        for (j in 1 until rows) {
            val y = (j * cellHeight).toFloat()
            canvas.drawLine(0f, y, mosaicWidth.toFloat(), y, linePaint)
        }
        val previewFile =
            File(cacheDir, "grid_preview_${columns}_${rows}_${System.currentTimeMillis()}.jpg")
        val previewOutput = FileOutputStream(previewFile)
        mosaicBitmap.compress(Bitmap.CompressFormat.JPEG, 100, previewOutput)
        previewOutput.flush()
        previewOutput.close()
        previewImageFile = previewFile
        Glide.with(this)
            .load(previewFile)
            .into(binding.ivRes)
    }

    private fun saveToAlbum() {
        if (pieceFiles.isEmpty()) {
            return
        }
        val resolver = contentResolver
        val baseName =
            if (currentGridType == GridType.NINE) "beautycamera_nine" else "beautycamera_four"
        val expectedCount = if (currentGridType == GridType.NINE) 9 else 4
        val baseTimeMs = System.currentTimeMillis()
        var savedCount = 0
        pieceFiles.forEachIndexed { index, file ->
            if (!file.exists()) {
                return@forEachIndexed
            }
            // 顺序命名：01, 02 ... 09 / 04，确保按序查看更直观
            val orderNo = index + 1
            val orderText = orderNo.toString().padStart(2, '0')
            val fileName =
                "${baseName}_${baseTimeMs}_$orderText.jpg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
                // 使用递增时间戳，保证图库按时间排序时也与切图顺序一致
                put(MediaStore.Images.Media.DATE_ADDED, (baseTimeMs + index) / 1000)
                put(MediaStore.Images.Media.DATE_MODIFIED, (baseTimeMs + index) / 1000)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "DCIM/BeautyCamera"
                    )
                }
            }
            val destUri =
                resolver.insert(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    values
                ) ?: return@forEachIndexed
            val outputStream = resolver.openOutputStream(destUri) ?: return@forEachIndexed
            val inputStream = file.inputStream()
            inputStream.use { input ->
                outputStream.use { out ->
                    input.copyTo(out)
                }
            }
            savedCount++
        }
        if (savedCount > 0) {
            "已按顺序保存${savedCount}张${if (expectedCount == 9) "九宫格" else "四宫格"}图片".toast()
        } else {
            "保存失败".toast()
        }
    }

    enum class GridType {
        NINE,
        FOUR
    }

    companion object {
        const val EXTRA_IMAGE_URI = "extra_image_uri"
    }
}
