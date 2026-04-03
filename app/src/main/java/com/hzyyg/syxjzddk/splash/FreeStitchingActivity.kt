package com.hzyyg.syxjzddk.splash

import android.content.ContentValues
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.view.View
import com.bumptech.glide.Glide
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.toast
import com.dream.common.adn.AdManager
import com.hzyyg.syxjzddk.R
import com.hzyyg.syxjzddk.databinding.ActivityFreeStitchingBinding
import java.io.File
import java.io.FileOutputStream
import kotlin.math.ceil
import kotlin.math.sqrt

class FreeStitchingActivity : BaseActivity<ActivityFreeStitchingBinding>() {

    private val imageUris = mutableListOf<Uri>()
    private val bitmaps = mutableListOf<Bitmap>()
    private var previewFile: File? = null
    private var currentTemplate: TemplateType = TemplateType.GRID_AUTO

    enum class TemplateType {
        GRID_ROW,
        GRID_COLUMN,
        GRID_TWO_ROWS,
        GRID_TWO_COLUMNS,
        GRID_AUTO
    }

    override fun outNavigationBars(): View? {
        return binding.root
    }

    override fun initView() {
        AdManager.showHalfScreenAd("interstitial_ad_on_free_stitch", this)
        binding.tvTitle.text = "自由拼接"
        val uriStrings = intent.getStringArrayListExtra(EXTRA_IMAGE_URIS) ?: arrayListOf()
        uriStrings.forEach {
            imageUris.add(Uri.parse(it))
        }
        loadBitmaps()
        updateTemplateIcons()
        updateTemplate(TemplateType.GRID_ROW)
    }

    override fun initData() {
    }

    override fun observeData() {
    }

    override fun setListeners() {
        binding.ivBack.setDebounceClickListener {
            finish()
        }
        binding.ivSave.setDebounceClickListener {
            saveToAlbum()
        }
        binding.llTemplate1.setDebounceClickListener {
            updateTemplate(TemplateType.GRID_ROW)
        }
        binding.llTemplate2.setDebounceClickListener {
            updateTemplate(TemplateType.GRID_COLUMN)
        }
        binding.llTemplate3.setDebounceClickListener {
            updateTemplate(TemplateType.GRID_TWO_ROWS)
        }
        binding.llTemplate4.setDebounceClickListener {
            updateTemplate(TemplateType.GRID_TWO_COLUMNS)
        }
        binding.llTemplate5.setDebounceClickListener {
            updateTemplate(TemplateType.GRID_AUTO)
        }
    }

    override fun showLoading() {
    }

    private fun loadBitmaps() {
        bitmaps.clear()
        imageUris.forEach { uri ->
            val input = contentResolver.openInputStream(uri) ?: return@forEach
            val bitmap = BitmapFactory.decodeStream(input)
            input.close()
            if (bitmap != null) {
                bitmaps.add(bitmap)
            }
        }
    }

    private fun updateTemplate(templateType: TemplateType) {
        if (bitmaps.isEmpty()) {
            return
        }
        currentTemplate = templateType
        updateTemplateSelection()
        generatePreview()
    }

    private fun updateTemplateSelection() {
        val alphaSelected = 1f
        val alphaNormal = 0.6f
        val selectedColor = Color.parseColor("#FF1C6C")
        val items = listOf(
            binding.ivTemplate1 to TemplateType.GRID_ROW,
            binding.ivTemplate2 to TemplateType.GRID_COLUMN,
            binding.ivTemplate3 to TemplateType.GRID_TWO_ROWS,
            binding.ivTemplate4 to TemplateType.GRID_TWO_COLUMNS,
            binding.ivTemplate5 to TemplateType.GRID_AUTO
        )
        items.forEach { pair ->
            val iv = pair.first
            val type = pair.second
            val selected = type == currentTemplate
            iv.alpha = if (selected) alphaSelected else alphaNormal
            if (selected) {
                iv.setColorFilter(selectedColor)
            } else {
                iv.clearColorFilter()
            }
        }
    }

    private fun generatePreview() {
        val count = bitmaps.size
        if (count == 0) {
            return
        }
        when (count) {
            2 -> {
                generatePreviewForTwo()
                return
            }
            3 -> {
                generatePreviewForThree()
                return
            }
            4 -> {
                generatePreviewForFour()
                return
            }
            5 -> {
                generatePreviewForFive()
                return
            }
            6 -> {
                generatePreviewForSix()
                return
            }
            7 -> {
                generatePreviewForSeven()
                return
            }
            8 -> {
                generatePreviewForEight()
                return
            }
            9 -> {
                generatePreviewForNine()
                return
            }
        }
        val grid = getGridSize(currentTemplate, count)
        val rows = grid.first
        val cols = grid.second
        if (rows <= 0 || cols <= 0) {
            return
        }
        val baseWidth = 1080
        val cellWidth = baseWidth / cols
        val cellHeight = cellWidth
        val width = cellWidth * cols
        val height = cellHeight * rows
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        for (index in 0 until count) {
            val row = index / cols
            val col = index % cols
            if (row >= rows) {
                break
            }
            val destLeft = col * cellWidth
            val destTop = row * cellHeight
            val destRight = destLeft + cellWidth
            val destBottom = destTop + cellHeight
            val destRect = Rect(destLeft, destTop, destRight, destBottom)
            val src = bitmaps[index]
            drawCenterCrop(src, canvas, destRect, paint)
        }
        showPreviewBitmap(result)
    }

    private fun getGridSize(type: TemplateType, count: Int): Pair<Int, Int> {
        if (count <= 0) {
            return 1 to 1
        }
        return when (type) {
            TemplateType.GRID_ROW -> {
                1 to count
            }
            TemplateType.GRID_COLUMN -> {
                count to 1
            }
            TemplateType.GRID_TWO_ROWS -> {
                val rows = 2
                val cols = ceil(count / rows.toDouble()).toInt()
                rows to cols
            }
            TemplateType.GRID_TWO_COLUMNS -> {
                val cols = 2
                val rows = ceil(count / cols.toDouble()).toInt()
                rows to cols
            }
            TemplateType.GRID_AUTO -> {
                val cols = ceil(sqrt(count.toDouble())).toInt()
                val rows = ceil(count / cols.toDouble()).toInt()
                rows to cols
            }
        }
    }

    private fun generatePreviewForTwo() {
        if (bitmaps.size < 2) {
            return
        }
        val first = bitmaps[0]
        val second = bitmaps[1]
        val baseWidth = 1080
        val width: Int
        val height: Int
        val rect1: Rect
        val rect2: Rect
        when (currentTemplate) {
            TemplateType.GRID_ROW -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val half = height / 2
                rect1 = Rect(0, 0, width, half)
                rect2 = Rect(0, half, width, height)
            }
            TemplateType.GRID_COLUMN -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val half = width / 2
                rect1 = Rect(0, 0, half, height)
                rect2 = Rect(half, 0, width, height)
            }
            TemplateType.GRID_TWO_ROWS -> {
                width = baseWidth
                height = baseWidth
                val half = width / 2
                rect1 = Rect(0, 0, half, height)
                rect2 = Rect(half, 0, width, height)
            }
            TemplateType.GRID_TWO_COLUMNS -> {
                width = baseWidth
                height = baseWidth
                val half = height / 2
                rect1 = Rect(0, 0, width, half)
                rect2 = Rect(0, half, width, height)
            }
            TemplateType.GRID_AUTO -> {
                width = baseWidth
                height = baseWidth * 3 / 4
                val half = width / 2
                rect1 = Rect(0, 0, half, height)
                rect2 = Rect(half, 0, width, height)
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        drawCenterCrop(first, canvas, rect1, paint)
        drawCenterCrop(second, canvas, rect2, paint)
        showPreviewBitmap(result)
    }

    private fun generatePreviewForThree() {
        if (bitmaps.size < 3) {
            return
        }
        val baseWidth = 1080
        var width = baseWidth
        var height = baseWidth
        val rects = when (currentTemplate) {
            TemplateType.GRID_ROW -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val topHeight = height / 2
                val bottomStart = topHeight
                val halfWidth = width / 2
                listOf(
                    Rect(0, 0, width, topHeight),
                    Rect(0, bottomStart, halfWidth, height),
                    Rect(halfWidth, bottomStart, width, height)
                )
            }
            TemplateType.GRID_COLUMN -> {
                width = baseWidth
                height = baseWidth * 3 / 4
                val cellWidth = width / 3
                listOf(
                    Rect(0, 0, cellWidth, height),
                    Rect(cellWidth, 0, cellWidth * 2, height),
                    Rect(cellWidth * 2, 0, width, height)
                )
            }
            TemplateType.GRID_TWO_ROWS -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val leftWidth = width / 2
                val rightStart = leftWidth
                val halfHeight = height / 2
                listOf(
                    Rect(0, 0, leftWidth, height),
                    Rect(rightStart, 0, width, halfHeight),
                    Rect(rightStart, halfHeight, width, height)
                )
            }
            TemplateType.GRID_TWO_COLUMNS -> {
                width = baseWidth
                height = width * 4 / 3
                val itemHeight = height / 3
                val bottomStart = itemHeight
                val halfWidth = width / 2
                listOf(
                    Rect(0, 0, width, itemHeight),
                    Rect(0, itemHeight, width, bottomStart*2),
                    Rect(0, itemHeight*2, width, bottomStart*3)
                )
            }
            TemplateType.GRID_AUTO -> {
                width = baseWidth
                height = baseWidth
                val leftWidth = width / 2
                val rightStart = leftWidth
                val halfHeight = height / 2
                listOf(
                    Rect(0, 0, leftWidth, height),
                    Rect(rightStart, 0, width, halfHeight),
                    Rect(rightStart, halfHeight, width, height)
                )
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        for (i in 0 until 3) {
            drawCenterCrop(bitmaps[i], canvas, rects[i], paint)
        }
        showPreviewBitmap(result)
    }

    private fun generatePreviewForFour() {
        if (bitmaps.size < 4) {
            return
        }
        val baseWidth = 1080
        var width = baseWidth
        var height = baseWidth
        val rects = when (currentTemplate) {
            TemplateType.GRID_ROW -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val halfWidth = width / 2
                val halfHeight = height / 2
                listOf(
                    Rect(0, 0, halfWidth, halfHeight),
                    Rect(halfWidth, 0, width, halfHeight),
                    Rect(0, halfHeight, halfWidth, height),
                    Rect(halfWidth, halfHeight, width, height)
                )
            }
            TemplateType.GRID_COLUMN -> {
                width = baseWidth
                height = baseWidth * 3 / 4
                val cellWidth = width / 4
                listOf(
                    Rect(0, 0, cellWidth, height),
                    Rect(cellWidth, 0, cellWidth * 2, height),
                    Rect(cellWidth * 2, 0, cellWidth * 3, height),
                    Rect(cellWidth * 3, 0, width, height)
                )
            }
            TemplateType.GRID_TWO_ROWS -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val leftWidth = width / 2
                val rightStart = leftWidth
                val cellHeight = height / 3
                listOf(
                    Rect(0, 0, leftWidth, height),
                    Rect(rightStart, 0, width, cellHeight),
                    Rect(rightStart, cellHeight, width, cellHeight * 2),
                    Rect(rightStart, cellHeight * 2, width, height)
                )
            }
            TemplateType.GRID_TWO_COLUMNS -> {
                width = baseWidth
                height = baseWidth * 4 / 3

                // 上下拼接，高度各占一半
                val topHeight = height / 2
                val bottomStart = topHeight

                // 上部：两张图片横向拼接，比例为1:2
                // 左边图片占1/3宽度，右边图片占2/3宽度
                val topLeftWidth = width / 3
                val topRightStart = topLeftWidth

                // 下部：两张图片横向拼接，比例为2:1
                // 左边图片占2/3宽度，右边图片占1/3宽度
                val bottomLeftWidth = width * 2 / 3
                val bottomRightStart = bottomLeftWidth

                listOf(
                    // 上部：左边图片（1/3宽度）
                    Rect(0, 0, topLeftWidth, topHeight),
                    // 上部：右边图片（2/3宽度）
                    Rect(topRightStart, 0, width, topHeight),
                    // 下部：左边图片（2/3宽度）
                    Rect(0, bottomStart, bottomLeftWidth, height),
                    // 下部：右边图片（1/3宽度）
                    Rect(bottomRightStart, bottomStart, width, height)
                )
            }
            TemplateType.GRID_AUTO -> {
                width = baseWidth
                height = baseWidth * 4 / 3

                // 纵向拼接：四张图片从上到下垂直排列
                // 每张图片高度相同，都为总高度的1/4
                val cellHeight = height / 4

                listOf(
                    Rect(0, 0, width, cellHeight),  // 第一张
                    Rect(0, cellHeight, width, cellHeight * 2),  // 第二张
                    Rect(0, cellHeight * 2, width, cellHeight * 3),  // 第三张
                    Rect(0, cellHeight * 3, width, height)  // 第四张
                )
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        for (i in 0 until 4) {
            drawCenterCrop(bitmaps[i], canvas, rects[i], paint)
        }
        showPreviewBitmap(result)
    }

    private fun generatePreviewForFive() {
        if (bitmaps.size < 5) {
            return
        }
        val baseWidth = 1080
        var width = baseWidth
        var height = baseWidth * 4 / 3
        val rects = when (currentTemplate) {
            TemplateType.GRID_ROW -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val halfWidth = width / 2
                val leftTopHeight = height / 2
                val leftBottomStart = leftTopHeight
                val rightCellHeight = height / 3
                val rightStart = halfWidth
                listOf(
                    Rect(0, 0, halfWidth, leftTopHeight),
                    Rect(0, leftBottomStart, halfWidth, height),
                    Rect(rightStart, 0, width, rightCellHeight),
                    Rect(rightStart, rightCellHeight, width, rightCellHeight * 2),
                    Rect(rightStart, rightCellHeight * 2, width, height)
                )
            }
            TemplateType.GRID_COLUMN -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val topHeight = height / 3
                val bottomStart = topHeight
                val bottomCellWidth = width / 4
                listOf(
                    Rect(0, 0, width, topHeight),
                    Rect(0, bottomStart, bottomCellWidth, height),
                    Rect(bottomCellWidth, bottomStart, bottomCellWidth * 2, height),
                    Rect(bottomCellWidth * 2, bottomStart, bottomCellWidth * 3, height),
                    Rect(bottomCellWidth * 3, bottomStart, width, height)
                )
            }
            TemplateType.GRID_TWO_ROWS -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val rowHeight = height / 3
                val topRowBottom = rowHeight
                val middleRowBottom = rowHeight * 2
                val halfWidth = width / 2
                listOf(
                    Rect(0, 0, halfWidth, topRowBottom),
                    Rect(halfWidth, 0, width, topRowBottom),
                    Rect(0, topRowBottom, width, middleRowBottom),
                    Rect(0, middleRowBottom, halfWidth, height),
                    Rect(halfWidth, middleRowBottom, width, height)
                )
            }
            TemplateType.GRID_TWO_COLUMNS -> {
                width = baseWidth
                height = baseWidth * 3 / 4

                // 左右拼接，左2右1比例
                // 左2部分：宽度为整个宽度的2/3
                val leftWidth = width * 2 / 3
                val rightStart = leftWidth

                // 左边一张完整图片
                // 右边四张纵向拼接
                val rightCellHeight = height / 4

                listOf(
                    // 左边：一张完整图片（占左2比例）
                    Rect(0, 0, leftWidth, height),

                    // 右边：四张纵向拼接（占右1比例）
                    Rect(rightStart, 0, width, rightCellHeight),
                    Rect(rightStart, rightCellHeight, width, rightCellHeight * 2),
                    Rect(rightStart, rightCellHeight * 2, width, rightCellHeight * 3),
                    Rect(rightStart, rightCellHeight * 3, width, height)
                )
            }
            TemplateType.GRID_AUTO -> {
                width = baseWidth
                height = baseWidth * 3 / 4
                val cellWidth = width / 3
                val leftWidth = cellWidth
                val rightStart = cellWidth * 2
                val halfHeight = height / 2
                listOf(
                    Rect(0, 0, leftWidth, halfHeight),
                    Rect(0, halfHeight, leftWidth, height),
                    Rect(leftWidth, 0, rightStart, height),
                    Rect(rightStart, 0, width, halfHeight),
                    Rect(rightStart, halfHeight, width, height)
                )
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        for (i in 0 until 5) {
            drawCenterCrop(bitmaps[i], canvas, rects[i], paint)
        }
        showPreviewBitmap(result)
    }

    private fun generatePreviewForSix() {
        if (bitmaps.size < 6) {
            return
        }
        val baseWidth = 1080
        var width = baseWidth
        var height = baseWidth * 4 / 3
        val rects = when (currentTemplate) {
            TemplateType.GRID_ROW -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val halfWidth = width / 2
                val cellHeight = height / 3
                val rightStart = halfWidth
                listOf(
                    Rect(0, 0, halfWidth, cellHeight),
                    Rect(0, cellHeight, halfWidth, cellHeight * 2),
                    Rect(0, cellHeight * 2, halfWidth, height),
                    Rect(rightStart, 0, width, cellHeight),
                    Rect(rightStart, cellHeight, width, cellHeight * 2),
                    Rect(rightStart, cellHeight * 2, width, height)
                )
            }
            TemplateType.GRID_COLUMN -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val halfHeight = height / 2
                val cellWidth = width / 3
                val bottomStart = halfHeight
                listOf(
                    Rect(0, 0, cellWidth, halfHeight),
                    Rect(cellWidth, 0, cellWidth * 2, halfHeight),
                    Rect(cellWidth * 2, 0, width, halfHeight),
                    Rect(0, bottomStart, cellWidth, height),
                    Rect(cellWidth, bottomStart, cellWidth * 2, height),
                    Rect(cellWidth * 2, bottomStart, width, height)
                )
            }
            TemplateType.GRID_TWO_ROWS -> {
                width = baseWidth
                height = baseWidth
                val leftWidth = width / 2
                val rightStart = leftWidth
                val cellHeight = height / 3
                listOf(
                    Rect(0, 0, leftWidth, cellHeight),
                    Rect(0, cellHeight, leftWidth, cellHeight * 2),
                    Rect(0, cellHeight * 2, leftWidth, height),
                    Rect(rightStart, 0, width, cellHeight),
                    Rect(rightStart, cellHeight, width, cellHeight * 2),
                    Rect(rightStart, cellHeight * 2, width, height)
                )
            }
            TemplateType.GRID_TWO_COLUMNS -> {
                width = baseWidth
                height = baseWidth * 3 / 4
                val halfHeight = height / 2
                val cellWidth = width / 3
                val bottomStart = halfHeight
                listOf(
                    Rect(0, 0, cellWidth, halfHeight),
                    Rect(cellWidth, 0, cellWidth * 2, halfHeight),
                    Rect(cellWidth * 2, 0, width, halfHeight),
                    Rect(0, bottomStart, cellWidth, height),
                    Rect(cellWidth, bottomStart, cellWidth * 2, height),
                    Rect(cellWidth * 2, bottomStart, width, height)
                )
            }
            TemplateType.GRID_AUTO -> {
                width = baseWidth
                height = baseWidth * 3 / 4
                val halfHeight = height / 2
                val topRowHeight = halfHeight
                val bottomStart = topRowHeight
                val topCellWidth = width / 4
                val bottomCellWidth = width / 2
                listOf(
                    Rect(0, 0, topCellWidth, topRowHeight),
                    Rect(topCellWidth, 0, topCellWidth * 2, topRowHeight),
                    Rect(topCellWidth * 2, 0, topCellWidth * 3, topRowHeight),
                    Rect(topCellWidth * 3, 0, width, topRowHeight),
                    Rect(0, bottomStart, bottomCellWidth, height),
                    Rect(bottomCellWidth, bottomStart, width, height)
                )
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        for (i in 0 until 6) {
            drawCenterCrop(bitmaps[i], canvas, rects[i], paint)
        }
        showPreviewBitmap(result)
    }

    // 七张图拼接方案
    private fun generatePreviewForSeven() {
        if (bitmaps.size < 7) {
            return
        }
        val baseWidth = 1080
        var width = baseWidth
        var height = baseWidth * 4 / 3
        val rects = when (currentTemplate) {
            // 1、上下拼接，上1，中3（左右拼接），下3（左右拼接），3:4
            TemplateType.GRID_ROW -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val rowHeight = height / 3
                val thirdWidth = width / 3
                listOf(
                    Rect(0, 0, width, rowHeight),
                    Rect(0, rowHeight, thirdWidth, rowHeight * 2),
                    Rect(thirdWidth, rowHeight, thirdWidth * 2, rowHeight * 2),
                    Rect(thirdWidth * 2, rowHeight, width, rowHeight * 2),
                    Rect(0, rowHeight * 2, thirdWidth, height),
                    Rect(thirdWidth, rowHeight * 2, thirdWidth * 2, height),
                    Rect(thirdWidth * 2, rowHeight * 2, width, height)
                )
            }
            // 2、上下拼接，上5（左2上下+中1+右2上下），下2横向，3:4
            TemplateType.GRID_COLUMN -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val topHeight = height * 2 / 3
                val bottomStart = topHeight
                val thirdWidth = width / 3
                val topHalfHeight = topHeight / 2
                listOf(
                    Rect(0, 0, thirdWidth, topHalfHeight),
                    Rect(0, topHalfHeight, thirdWidth, topHeight),
                    Rect(thirdWidth, 0, thirdWidth * 2, topHeight),
                    Rect(thirdWidth * 2, 0, width, topHalfHeight),
                    Rect(thirdWidth * 2, topHalfHeight, width, topHeight),
                    Rect(0, bottomStart, width / 2, height),
                    Rect(width / 2, bottomStart, width, height)
                )
            }
            // 3、上下拼接，上3左右拼接，下4左右拼接(左1,中2上下,右1)，1:1
            TemplateType.GRID_TWO_ROWS -> {
                width = baseWidth
                height = baseWidth  // 1:1比例
                val topHeight = height / 2
                val bottomStart = topHeight
                val bottomHeight = height - bottomStart

                // 上部分：3个图片左右拼接
                val topCellWidth = width / 3

                // 下部分：4个图片（左1,中2上下,右1）
                val leftWidth = width / 4
                val rightStart = leftWidth * 3
                val centerWidth = leftWidth * 2
                val bottomHalfHeight = bottomHeight / 2

                listOf(
                    // 上部分：3个左右拼接
                    Rect(0, 0, topCellWidth, topHeight),
                    Rect(topCellWidth, 0, topCellWidth * 2, topHeight),
                    Rect(topCellWidth * 2, 0, width, topHeight),

                    // 下部分：4个图片
                    Rect(0, bottomStart, leftWidth, height),  // 左1
                    Rect(leftWidth, bottomStart, leftWidth + centerWidth, bottomStart + bottomHalfHeight),  // 中上
                    Rect(leftWidth, bottomStart + bottomHalfHeight, leftWidth + centerWidth, height),  // 中下
                    Rect(rightStart, bottomStart, width, height)  // 右1
                )
            }
            // 4、左右拼接，左4上下拼接，右3上下拼接，3:4
            TemplateType.GRID_TWO_COLUMNS -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val leftWidth = width / 2
                val rightStart = leftWidth
                val leftCellHeight = height / 4
                val rightCellHeight = height / 3
                listOf(
                    Rect(0, 0, leftWidth, leftCellHeight),
                    Rect(0, leftCellHeight, leftWidth, leftCellHeight * 2),
                    Rect(0, leftCellHeight * 2, leftWidth, leftCellHeight * 3),
                    Rect(0, leftCellHeight * 3, leftWidth, height),
                    Rect(rightStart, 0, width, rightCellHeight),
                    Rect(rightStart, rightCellHeight, width, rightCellHeight * 2),
                    Rect(rightStart, rightCellHeight * 2, width, height)
                )
            }
            // 5、上下拼接，上4左右拼接，下3左右拼接，3:4
            TemplateType.GRID_AUTO -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val topHeight = height * 2 / 3
                val bottomStart = topHeight
                val topCellWidth = width / 4
                val bottomCellWidth = width / 3
                listOf(
                    Rect(0, 0, topCellWidth, topHeight),
                    Rect(topCellWidth, 0, topCellWidth * 2, topHeight),
                    Rect(topCellWidth * 2, 0, topCellWidth * 3, topHeight),
                    Rect(topCellWidth * 3, 0, width, topHeight),
                    Rect(0, bottomStart, bottomCellWidth, height),
                    Rect(bottomCellWidth, bottomStart, bottomCellWidth * 2, height),
                    Rect(bottomCellWidth * 2, bottomStart, width, height)
                )
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        for (i in 0 until 7) {
            drawCenterCrop(bitmaps[i], canvas, rects[i], paint)
        }
        showPreviewBitmap(result)
    }

    // 八张图拼接方案
    private fun generatePreviewForEight() {
        if (bitmaps.size < 8) {
            return
        }
        val baseWidth = 1080
        var width = baseWidth
        var height = baseWidth * 4 / 3
        val rects = when (currentTemplate) {
            // 1、上下拼接，上2，中3（左右拼接），下3（左右拼接），3:4
            TemplateType.GRID_ROW -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val rowHeight = height / 3
                val halfWidth = width / 2
                val thirdWidth = width / 3
                listOf(
                    // 上 2
                    Rect(0, 0, halfWidth, rowHeight),
                    Rect(halfWidth, 0, width, rowHeight),
                    // 中 3
                    Rect(0, rowHeight, thirdWidth, rowHeight * 2),
                    Rect(thirdWidth, rowHeight, thirdWidth * 2, rowHeight * 2),
                    Rect(thirdWidth * 2, rowHeight, width, rowHeight * 2),
                    // 下 3
                    Rect(0, rowHeight * 2, thirdWidth, height),
                    Rect(thirdWidth, rowHeight * 2, thirdWidth * 2, height),
                    Rect(thirdWidth * 2, rowHeight * 2, width, height)
                )
            }
            // 2、左右拼接，左4（上下拼接），右4（上下拼接），3:4
            TemplateType.GRID_COLUMN -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val halfWidth = width / 2
                val cellHeight = height / 4
                val rightStart = halfWidth
                listOf(
                    // 左 4
                    Rect(0, 0, halfWidth, cellHeight),
                    Rect(0, cellHeight, halfWidth, cellHeight * 2),
                    Rect(0, cellHeight * 2, halfWidth, cellHeight * 3),
                    Rect(0, cellHeight * 3, halfWidth, height),
                    // 右 4
                    Rect(rightStart, 0, width, cellHeight),
                    Rect(rightStart, cellHeight, width, cellHeight * 2),
                    Rect(rightStart, cellHeight * 2, width, cellHeight * 3),
                    Rect(rightStart, cellHeight * 3, width, height)
                )
            }
            // 3、左右拼接，左3（上下），中2（上下），右3（上下），1:1
            TemplateType.GRID_TWO_ROWS -> {
                width = baseWidth
                height = baseWidth
                val columnWidth = width / 3
                val leftWidth = columnWidth
                val centerStart = columnWidth
                val rightStart = columnWidth * 2
                val leftRightCellHeight = height / 3
                val centerCellHeight = height / 2
                listOf(
                    // 左 3（上下）
                    Rect(0, 0, leftWidth, leftRightCellHeight),
                    Rect(0, leftRightCellHeight, leftWidth, leftRightCellHeight * 2),
                    Rect(0, leftRightCellHeight * 2, leftWidth, height),
                    // 中 2（上下）
                    Rect(centerStart, 0, centerStart + columnWidth, centerCellHeight),
                    Rect(centerStart, centerCellHeight, centerStart + columnWidth, height),
                    // 右 3（上下）
                    Rect(rightStart, 0, width, leftRightCellHeight),
                    Rect(rightStart, leftRightCellHeight, width, leftRightCellHeight * 2),
                    Rect(rightStart, leftRightCellHeight * 2, width, height)
                )
            }
            // 4、上下拼接，上3（左右拼接），中2（左右拼接），下3（左右拼接），3:4
            TemplateType.GRID_TWO_COLUMNS -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val rowHeight = height / 3
                val thirdWidth = width / 3
                val halfWidth = width / 2
                listOf(
                    // 上 3（左右）
                    Rect(0, 0, thirdWidth, rowHeight),
                    Rect(thirdWidth, 0, thirdWidth * 2, rowHeight),
                    Rect(thirdWidth * 2, 0, width, rowHeight),
                    // 中 2（左右）
                    Rect(0, rowHeight, halfWidth, rowHeight * 2),
                    Rect(halfWidth, rowHeight, width, rowHeight * 2),
                    // 下 3（左右）
                    Rect(0, rowHeight * 2, thirdWidth, height),
                    Rect(thirdWidth, rowHeight * 2, thirdWidth * 2, height),
                    Rect(thirdWidth * 2, rowHeight * 2, width, height)
                )
            }
            // 5、上下拼接，上4（左右拼接），下4（左右拼接），3:4
            TemplateType.GRID_AUTO -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val halfHeight = height / 2
                val cellWidth = width / 4
                listOf(
                    // 上 4（左右）
                    Rect(0, 0, cellWidth, halfHeight),
                    Rect(cellWidth, 0, cellWidth * 2, halfHeight),
                    Rect(cellWidth * 2, 0, cellWidth * 3, halfHeight),
                    Rect(cellWidth * 3, 0, width, halfHeight),
                    // 下 4（左右）
                    Rect(0, halfHeight, cellWidth, height),
                    Rect(cellWidth, halfHeight, cellWidth * 2, height),
                    Rect(cellWidth * 2, halfHeight, cellWidth * 3, height),
                    Rect(cellWidth * 3, halfHeight, width, height)
                )
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        for (i in 0 until 8) {
            drawCenterCrop(bitmaps[i], canvas, rects[i], paint)
        }
        showPreviewBitmap(result)
    }

    // 九张图拼接方案
    private fun generatePreviewForNine() {
        if (bitmaps.size < 9) {
            return
        }
        val baseWidth = 1080
        var width = baseWidth
        var height = baseWidth * 4 / 3
        val rects = when (currentTemplate) {
            // 1、左中右拼接，左3/中3/右3（每列上下拼接），3:4
            TemplateType.GRID_ROW -> {
                width = baseWidth
                height = baseWidth * 4 / 3
                val columnWidth = width / 3
                val cellHeight = height / 3
                listOf(
                    // 左列 3 张
                    Rect(0, 0, columnWidth, cellHeight),
                    Rect(0, cellHeight, columnWidth, cellHeight * 2),
                    Rect(0, cellHeight * 2, columnWidth, height),
                    // 中列 3 张
                    Rect(columnWidth, 0, columnWidth * 2, cellHeight),
                    Rect(columnWidth, cellHeight, columnWidth * 2, cellHeight * 2),
                    Rect(columnWidth, cellHeight * 2, columnWidth * 2, height),
                    // 右列 3 张
                    Rect(columnWidth * 2, 0, width, cellHeight),
                    Rect(columnWidth * 2, cellHeight, width, cellHeight * 2),
                    Rect(columnWidth * 2, cellHeight * 2, width, height)
                )
            }
            // 2、上中下拼接，上3/中3/下3（每行左右拼接），3:4
            TemplateType.GRID_COLUMN -> {
                width = baseWidth
                height = baseWidth * 3 / 4
                val rowHeight = height / 3
                val cellWidth = width / 3
                listOf(
                    // 上 3
                    Rect(0, 0, cellWidth, rowHeight),
                    Rect(cellWidth, 0, cellWidth * 2, rowHeight),
                    Rect(cellWidth * 2, 0, width, rowHeight),
                    // 中 3
                    Rect(0, rowHeight, cellWidth, rowHeight * 2),
                    Rect(cellWidth, rowHeight, cellWidth * 2, rowHeight * 2),
                    Rect(cellWidth * 2, rowHeight, width, rowHeight * 2),
                    // 下 3
                    Rect(0, rowHeight * 2, cellWidth, height),
                    Rect(cellWidth, rowHeight * 2, cellWidth * 2, height),
                    Rect(cellWidth * 2, rowHeight * 2, width, height)
                )
            }
            // 3、九宫格拼接，1:1
            TemplateType.GRID_TWO_ROWS -> {
                width = baseWidth
                height = baseWidth
                val cellWidth = width / 3
                val cellHeight = height / 3
                listOf(
                    Rect(0, 0, cellWidth, cellHeight),
                    Rect(cellWidth, 0, cellWidth * 2, cellHeight),
                    Rect(cellWidth * 2, 0, width, cellHeight),
                    Rect(0, cellHeight, cellWidth, cellHeight * 2),
                    Rect(cellWidth, cellHeight, cellWidth * 2, cellHeight * 2),
                    Rect(cellWidth * 2, cellHeight, width, cellHeight * 2),
                    Rect(0, cellHeight * 2, cellWidth, height),
                    Rect(cellWidth, cellHeight * 2, cellWidth * 2, height),
                    Rect(cellWidth * 2, cellHeight * 2, width, height)
                )
            }
            // 4、上下拼接，上2/中3/下4（都为左右拼接）
            TemplateType.GRID_TWO_COLUMNS -> {
                width = baseWidth
                height = baseWidth
                val rowHeight = height / 3
                val halfWidth = width / 2
                val thirdWidth = width / 3
                val quarterWidth = width / 4
                listOf(
                    // 上 2
                    Rect(0, 0, halfWidth, rowHeight),
                    Rect(halfWidth, 0, width, rowHeight),
                    // 中 3
                    Rect(0, rowHeight, thirdWidth, rowHeight * 2),
                    Rect(thirdWidth, rowHeight, thirdWidth * 2, rowHeight * 2),
                    Rect(thirdWidth * 2, rowHeight, width, rowHeight * 2),
                    // 下 4
                    Rect(0, rowHeight * 2, quarterWidth, height),
                    Rect(quarterWidth, rowHeight * 2, quarterWidth * 2, height),
                    Rect(quarterWidth * 2, rowHeight * 2, quarterWidth * 3, height),
                    Rect(quarterWidth * 3, rowHeight * 2, width, height)
                )
            }
            // 5、上下拼接，上3/中4/下2（都为左右拼接），3:4
            TemplateType.GRID_AUTO -> {
                width = baseWidth
                height = baseWidth * 3 / 4
                val rowHeight = height / 3
                val thirdWidth = width / 3
                val quarterWidth = width / 4
                val halfWidth = width / 2
                listOf(
                    // 上 3
                    Rect(0, 0, thirdWidth, rowHeight),
                    Rect(thirdWidth, 0, thirdWidth * 2, rowHeight),
                    Rect(thirdWidth * 2, 0, width, rowHeight),
                    // 中 4
                    Rect(0, rowHeight, quarterWidth, rowHeight * 2),
                    Rect(quarterWidth, rowHeight, quarterWidth * 2, rowHeight * 2),
                    Rect(quarterWidth * 2, rowHeight, quarterWidth * 3, rowHeight * 2),
                    Rect(quarterWidth * 3, rowHeight, width, rowHeight * 2),
                    // 下 2
                    Rect(0, rowHeight * 2, halfWidth, height),
                    Rect(halfWidth, rowHeight * 2, width, height)
                )
            }
        }
        val result = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        canvas.drawColor(0xFFFFFFFF.toInt())
        for (i in 0 until 9) {
            drawCenterCrop(bitmaps[i], canvas, rects[i], paint)
        }
        showPreviewBitmap(result)
    }

    private fun drawCenterCrop(src: Bitmap, canvas: Canvas, destRect: Rect, paint: Paint) {
        if (src.isRecycled) {
            return
        }
        val srcWidth = src.width
        val srcHeight = src.height
        if (srcWidth <= 0 || srcHeight <= 0) {
            return
        }
        val destWidth = destRect.width()
        val destHeight = destRect.height()
        if (destWidth <= 0 || destHeight <= 0) {
            return
        }
        val scale = maxOf(
            destWidth.toFloat() / srcWidth.toFloat(),
            destHeight.toFloat() / srcHeight.toFloat()
        )
        val scaledWidth = (srcWidth * scale).toInt()
        val scaledHeight = (srcHeight * scale).toInt()
        if (scaledWidth <= 0 || scaledHeight <= 0) {
            return
        }
        val tempBitmap = Bitmap.createScaledBitmap(src, scaledWidth, scaledHeight, true)
        val left = ((scaledWidth - destWidth) / 2).coerceAtLeast(0)
        val top = ((scaledHeight - destHeight) / 2).coerceAtLeast(0)
        val srcRect = Rect(
            left,
            top,
            (left + destWidth).coerceAtMost(tempBitmap.width),
            (top + destHeight).coerceAtMost(tempBitmap.height)
        )
        canvas.drawBitmap(tempBitmap, srcRect, destRect, paint)
        if (tempBitmap != src) {
            tempBitmap.recycle()
        }
    }

    private fun showPreviewBitmap(result: Bitmap) {
        previewFile?.let {
            if (it.exists()) {
                it.delete()
            }
        }
        val file = File(cacheDir, "free_stitch_preview_${System.currentTimeMillis()}.jpg")
        val output = FileOutputStream(file)
        result.compress(Bitmap.CompressFormat.JPEG, 100, output)
        output.flush()
        output.close()
        previewFile = file
        Glide.with(this)
            .load(file)
            .into(binding.ivRes)
    }

    private fun updateTemplateIcons() {
        val size = bitmaps.size
        val list = when (size) {
            2 -> twoList
            3 -> threeList
            4 -> fourList
            5 -> fiveList
            6 -> sixList
            7 -> sevenList
            8 -> eightList
            9 -> nineList
            else -> null
        }
        val views = listOf(
            binding.ivTemplate1,
            binding.ivTemplate2,
            binding.ivTemplate3,
            binding.ivTemplate4,
            binding.ivTemplate5
        )
        if (list == null || list.size != views.size) {
            return
        }
        views.forEachIndexed { index, imageView ->
            imageView.setImageResource(list[index])
        }
    }

    private fun saveToAlbum() {
        val file = previewFile ?: return
        if (!file.exists()) {
            return
        }
        val resolver = contentResolver
        val fileName = "beautycamera_free_${System.currentTimeMillis()}.jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/BeautyCamera")
            }
        }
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

    private val twoList = listOf(R.drawable.icon_two_1,R.drawable.icon_two_2,R.drawable.icon_two_3,R.drawable.icon_two_4,R.drawable.icon_two_5)
    private val threeList = listOf(R.drawable.icon_three_1,R.drawable.icon_three_2,R.drawable.icon_three_3,R.drawable.icon_three_4,R.drawable.icon_three_5)
    private val fourList = listOf(R.drawable.icon_four_1,R.drawable.icon_four_2,R.drawable.icon_four_3,R.drawable.icon_four_4,R.drawable.icon_four_5)
    private val fiveList = listOf(R.drawable.icon_five_1,R.drawable.icon_five_2,R.drawable.icon_five_3,R.drawable.icon_five_4,R.drawable.icon_five_5)
    private val sixList = listOf(R.drawable.icon_six_1,R.drawable.icon_six_2,R.drawable.icon_six_3,R.drawable.icon_six_4,R.drawable.icon_six_5)
    private val sevenList = listOf(R.drawable.icon_seven_1,R.drawable.icon_seven_2,R.drawable.icon_seven_3,R.drawable.icon_seven_4,R.drawable.icon_seven_5)
    private val eightList = listOf(R.drawable.icon_eight_1,R.drawable.icon_eight_2,R.drawable.icon_eight_3,R.drawable.icon_eight_4,R.drawable.icon_eight_5)
    private val nineList = listOf(R.drawable.icon_night_1,R.drawable.icon_night_2,R.drawable.icon_night_3,R.drawable.icon_night_4,R.drawable.icon_night_5)

    companion object {
        const val EXTRA_IMAGE_URIS = "extra_image_uris"
    }
}
