package com.hzyyg.syxjzddk.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.graphics.Paint
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.dream.baselib.utils.GlobalUtils
import com.dream.baselib.utils.LogUtil
import com.hzyyg.syxjzddk.R
import java.io.File
import java.io.FileOutputStream

object ToolUtils {

    private const val REFERENCE_WIDTH = 1080f
    private const val WATERMARK_RENDER_SUPERSAMPLE_MAX = 8f

    fun toAirQualityLabel(raw: String?): String {
        val text = raw.orEmpty().trim()
        if (text.isBlank()) return ""
        val numeric = Regex("-?\\d+(?:\\.\\d+)?").find(text)?.value?.toDoubleOrNull()
        if (numeric == null) {
            return text
        }
        return when {
            numeric <= 50.0 -> "优"
            numeric <= 100.0 -> "良"
            numeric <= 150.0 -> "轻度污染"
            numeric <= 200.0 -> "中度污染"
            numeric <= 300.0 -> "重度污染"
            else -> "严重污染"
        }
    }

    /**
     * 将水印渲染到位图上
     * 按照图片大小衡量水印大小，使用固定的参考宽度 (1080px) 进行布局和缩放计算，
     * 确保在不同分辨率的图片和不同尺寸的屏幕上，水印所占图片的比例保持一致。
     */
    fun addWatermarkToBitmap(
        originalBitmap: Bitmap,
        watermarkView: View,
        containerWidth: Int = 0,
        scaleFactor: Float = 1.0f,
        rotation: Float = 0f,
        alignRight: Boolean = false,
        alignBottom: Boolean = true,
        alignCenterHorizontal: Boolean = false,
        alignCenterVertical: Boolean = false,
        offsetX: Float = 0f,
        offsetY: Float = 0f,
        containerHeight: Int = 0,
        marginFraction: Float = 0.05f,
        renderSupersampleFloor: Float = 1f
    ): Bitmap {
        var resultBitmap = originalBitmap
        try {
            // 记录水印视图原始缩放和旋转，导出时统一按 1 倍绘制，旋转由 Matrix 控制
            val originalScaleX = watermarkView.scaleX
            val originalScaleY = watermarkView.scaleY
            val originalRotation = watermarkView.rotation
            watermarkView.scaleX = 1f
            watermarkView.scaleY = 1f
            watermarkView.rotation = 0f

            // 参考宽度用于控制“水印占整张图片的比例”，不强制改变当前视图在界面上的宽度
            val referenceWidth =
                if (containerWidth > 0) containerWidth else REFERENCE_WIDTH.toInt()

            val needMeasure = watermarkView.width == 0 || watermarkView.height == 0
            LogUtil.d(
                "ToolUtils",
                "addWatermarkToBitmap start bw=${originalBitmap.width}x${originalBitmap.height} " +
                        "view=${watermarkView.width}x${watermarkView.height} containerWidth=$containerWidth " +
                        "containerHeight=$containerHeight referenceWidth=$referenceWidth needMeasure=$needMeasure scaleFactor=$scaleFactor " +
                        "marginFraction=$marginFraction"
            )

            // 仅在尚未布局完成时做一次离屏测量，避免破坏主界面的布局位置
            if (needMeasure) {
                val measureWidth = referenceWidth
                watermarkView.measure(
                    View.MeasureSpec.makeMeasureSpec(measureWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
                watermarkView.layout(
                    0,
                    0,
                    watermarkView.measuredWidth,
                    watermarkView.measuredHeight
                )
                LogUtil.d(
                    "ToolUtils",
                    "addWatermarkToBitmap measure view=${watermarkView.measuredWidth}x${watermarkView.measuredHeight}"
                )
            }

            val viewWidth = watermarkView.measuredWidth
            val viewHeight = watermarkView.measuredHeight
            if (viewWidth <= 0 || viewHeight <= 0) {
                LogUtil.e("ToolUtils", "addWatermarkToBitmap invalid view size $viewWidth x $viewHeight")
                watermarkView.scaleX = originalScaleX
                watermarkView.scaleY = originalScaleY
                return resultBitmap
            }

            // 计算缩放比例：使水印在原图上的比例与在参考宽度下的比例一致
            // scale = (原图宽度 / 参考宽度) * 控制滑杆缩放系数
            val scale = (resultBitmap.width.toFloat() / referenceWidth.toFloat()) * scaleFactor
            val renderScale = scale
                .coerceAtLeast(renderSupersampleFloor.coerceAtLeast(1f))
                .coerceAtMost(WATERMARK_RENDER_SUPERSAMPLE_MAX)
            val renderWidth = (viewWidth * renderScale).toInt().coerceAtLeast(1)
            val renderHeight = (viewHeight * renderScale).toInt().coerceAtLeast(1)

            val viewBitmap = Bitmap.createBitmap(
                renderWidth,
                renderHeight,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(viewBitmap)
            canvas.scale(renderScale, renderScale)
            watermarkView.draw(canvas)

            val result = Bitmap.createBitmap(
                resultBitmap.width,
                resultBitmap.height,
                Bitmap.Config.ARGB_8888
            )
            val resultCanvas = Canvas(result)
            val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG or Paint.DITHER_FLAG)
            resultCanvas.drawBitmap(resultBitmap, 0f, 0f, bitmapPaint)

            val matrix = Matrix()
            // 1. 缩放
            val bitmapScale = scale / renderScale
            matrix.postScale(bitmapScale, bitmapScale)

            // 2. 旋转 (在缩放之后旋转，确保旋转中心正确)
            if (rotation != 0f) {
                // 以水印左上角 (0,0) 为旋转中心，旋转后需要根据旋转角度重新计算宽高偏移
                matrix.postRotate(rotation)
            }

            val scaledWidth = renderWidth * bitmapScale
            val scaledHeight = renderHeight * bitmapScale

            // 根据旋转调整实际占用的宽高
            val (finalWatermarkWidth, finalWatermarkHeight) = when (rotation) {
                90f, -90f, 270f -> scaledHeight to scaledWidth
                180f, -180f -> scaledWidth to scaledHeight
                else -> scaledWidth to scaledHeight
            }

            val marginX = resultBitmap.width * marginFraction
            val marginY = resultBitmap.height * marginFraction

            // offsetX / offsetY 由 UI 拖拽产生：X 向右为正、Y 向上为正
            // X 用宽度比例映射；Y 用高度比例映射（否则在不同宽高比图片上会出现偏移放大/缩小）
            val offsetScaleX = resultBitmap.width.toFloat() / referenceWidth.toFloat()
            val offsetScaleY = if (containerHeight > 0) {
                resultBitmap.height.toFloat() / containerHeight.toFloat()
            } else {
                offsetScaleX
            }
            val dx = offsetX * offsetScaleX
            val dy = offsetY * offsetScaleY

            val rawPosX = if (alignCenterHorizontal) {
                (resultBitmap.width - finalWatermarkWidth) / 2f + dx
            } else if (alignRight) {
                resultBitmap.width - finalWatermarkWidth - marginX + dx
            } else {
                marginX + dx
            }
            val rawPosY = if (alignCenterVertical) {
                (resultBitmap.height - finalWatermarkHeight) / 2f - dy
            } else if (alignBottom) {
                resultBitmap.height - finalWatermarkHeight - marginY - dy
            } else {
                marginY + dy
            }

            val clampedPosX = rawPosX.coerceIn(0f, (resultBitmap.width - finalWatermarkWidth).coerceAtLeast(0f))
            val clampedPosY = rawPosY.coerceIn(0f, (resultBitmap.height - finalWatermarkHeight).coerceAtLeast(0f))

            if (clampedPosX != rawPosX || clampedPosY != rawPosY) {
                LogUtil.d(
                    "ToolUtils",
                    "addWatermarkToBitmap clamp rawPos=($rawPosX,$rawPosY) clampedPos=($clampedPosX,$clampedPosY) " +
                            "finalSize=($finalWatermarkWidth,$finalWatermarkHeight) bitmap=${resultBitmap.width}x${resultBitmap.height}"
                )
            }

            var posX = clampedPosX
            var posY = clampedPosY

            // 如果旋转了，Matrix 的平移需要考虑旋转后的坐标原点偏移
            when (rotation) {
                90f -> {
                    // 顺时针 90 度：原 (0,0) 到了 (height, 0)
                    posX += finalWatermarkWidth
                }
                -90f, 270f -> {
                    // 逆时针 90 度：原 (0,0) 到了 (0, width)
                    posY += finalWatermarkHeight
                }
                180f, -180f -> {
                    // 180 度：原 (0,0) 到了 (width, height)
                    posX += finalWatermarkWidth
                    posY += finalWatermarkHeight
                }
            }

            matrix.postTranslate(posX, posY)
            resultCanvas.drawBitmap(viewBitmap, matrix, bitmapPaint)

            resultBitmap = result
            viewBitmap.recycle()

            // 还原视图状态，保证主界面的水印预览不被导出逻辑影响
            watermarkView.scaleX = originalScaleX
            watermarkView.scaleY = originalScaleY
            watermarkView.rotation = originalRotation

            LogUtil.d(
                "ToolUtils",
                "addWatermarkToBitmap done result=${resultBitmap.width}x${resultBitmap.height} " +
                        "view=$viewWidth x $viewHeight scale=$scale renderScale=$renderScale bitmapScale=$bitmapScale " +
                        "renderSize=${renderWidth}x${renderHeight} rotation=$rotation pos=($posX,$posY) " +
                        "alignRight=$alignRight alignBottom=$alignBottom alignCenterHorizontal=$alignCenterHorizontal alignCenterVertical=$alignCenterVertical " +
                        "offsetX=$offsetX offsetY=$offsetY offsetScaleX=$offsetScaleX offsetScaleY=$offsetScaleY " +
                        "containerWidth=$containerWidth containerHeight=$containerHeight marginFraction=$marginFraction " +
                        "renderSupersampleFloor=$renderSupersampleFloor"
            )
        } catch (e: Exception) {
            LogUtil.e("ToolUtils", "addWatermarkToBitmap exception=${e.message}")
        }
        return resultBitmap
    }

    /**
     * 保存 Bitmap 到缓存目录
     */
    fun saveBitmapToCache(context: Context, bitmap: Bitmap, fileName: String): String? {
        val cacheDir = File(context.cacheDir, "watermark_images")
        if (!cacheDir.exists()) cacheDir.mkdirs()
        val file = File(cacheDir, fileName)
        return try {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)
            }
            file.absolutePath
        } catch (e: Exception) {
            LogUtil.e("ToolUtils", "saveBitmapToCache error: ${e.message}")
            null
        }
    }

    /**
     * 将图片文件保存/同步到系统相册
     */
    fun saveImageToGallery(context: Context, filePath: String): String? {
        val file = File(filePath)
        if (!file.exists()) return null
        
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val nowSec = System.currentTimeMillis() / 1000
            val nowMs = System.currentTimeMillis()
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "Watermark_${System.currentTimeMillis()}.jpg")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/WatermarkCamera")
                put(MediaStore.MediaColumns.DATE_ADDED, nowSec)
                put(MediaStore.MediaColumns.DATE_MODIFIED, nowSec)
                put(MediaStore.Images.Media.DATE_TAKEN, nowMs)
                put(MediaStore.MediaColumns.IS_PENDING, 1)
            }

            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            try {
                uri?.let {
                    resolver.openOutputStream(it)?.use { out ->
                        file.inputStream().use { input -> input.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                    resolver.notifyChange(uri, null)
                    uri.toString()
                }
            } catch (e: Exception) {
                LogUtil.e("ToolUtils", "saveImageToGallery Q error: ${e.message}")
                null
            }
        } else {
            val galleryDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
            val destFile = File(galleryDir, "WatermarkCamera/${file.name}")
            if (!destFile.parentFile.exists()) destFile.parentFile.mkdirs()
            
            try {
                file.inputStream().use { input ->
                    destFile.outputStream().use { out -> input.copyTo(out) }
                }
                MediaScannerConnection.scanFile(context, arrayOf(destFile.absolutePath), arrayOf("image/jpeg"), null)
                destFile.absolutePath
            } catch (e: Exception) {
                LogUtil.e("ToolUtils", "saveImageToGallery legacy error: ${e.message}")
                null
            }
        }
    }

    fun dpToPx(dp: Int): Int {
        val density = GlobalUtils.globalContext.resources.displayMetrics.density
        return (dp * density + 0.5f).toInt()
    }

    fun speedToWindLevel(speed: Double): Int {
        val v = speed
        return when {
            v < 0.3 -> 0
            v < 1.6 -> 1
            v < 3.4 -> 2
            v < 5.5 -> 3
            v < 8.0 -> 4
            v < 10.8 -> 5
            v < 13.9 -> 6
            v < 17.2 -> 7
            v < 20.8 -> 8
            v < 24.5 -> 9
            v < 28.5 -> 10
            v < 32.7 -> 11
            else -> 12
        }
    }

    fun String.apiTypeToTennkiStr(): String {
        return when (this) {
            "CLEAR_DAY", "CLEAR_NIGHT" -> "晴"
            "PARTLY_CLOUDY_DAY", "PARTLY_CLOUDY_NIGHT" -> "多云"
            "CLOUDY" -> "阴"
            "LIGHT_HAZE", "MODERATE_HAZE", "HEAVY_HAZE" -> "雾霾"
            "LIGHT_RAIN" -> "小雨"
            "MODERATE_RAIN" -> "中雨"
            "HEAVY_RAIN" -> "大雨"
            "STORM_RAIN" -> "暴雨"
            "FOG" -> "雾"
            "LIGHT_SNOW" -> "小雪"
            "MODERATE_SNOW" -> "中雪"
            "HEAVY_SNOW" -> "大雪"
            "STORM_SNOW" -> "暴雪"
            "DUST" -> "浮尘"
            "SAND" -> "沙尘"
            "WIND" -> "大风"
            else -> ""
        }
    }

    /**
     * 将风向角度转换为中文风向描述（如：东南、西北）
     */
    fun getWindDirectionText(direction: Double): String {
        // 归一化角度到 0~360 范围
        val normalized = ((direction % 360) + 360) % 360
        val directions = arrayOf("北", "东北", "东", "东南", "南", "西南", "西", "西北")
        val index = ((normalized + 22.5) / 45.0).toInt() % directions.size
        return directions[index]
    }

    /**
     * 应用水印缩放比例到视图上
     * @param view 需要缩放的视图
     * @param progress 缩放进度 (0-100)
     * @param useBottomLeftPivot 是否以左下角为缩放中心点
     * @param useBenchmark 是否使用标准参考宽度 (1080px) 进行缩放补偿。
     *                     如果为 true，则预览效果将与基于 1080px 基准的导出一致。
     *                     如果为 false，则为原生的屏幕测量缩放。
     */
    fun applyWatermarkScale(
        view: View?,
        progress: Int,
        useBottomLeftPivot: Boolean = false,
        useBenchmark: Boolean = false,
        limitToScreenWidth: Boolean = true,
        logTag: String = "WatermarkScale"
    ) {
        if (view == null) {
            LogUtil.d(logTag, "applyWatermarkScale view is null")
            return
        }
        val fraction = progress / 100f
        val minScale = 0.8f
        val maxScale = 1.3f
        val baseScale = minScale + (maxScale - minScale) * fraction
        
        val screenWidth = GlobalUtils.globalContext.resources.displayMetrics.widthPixels
        var finalScale = if (useBenchmark) {
            // 使用 1080px 基准模式：预览缩放需要乘以 (当前屏幕宽度 / 标准参考宽度)
            baseScale * (screenWidth.toFloat() / REFERENCE_WIDTH)
        } else {
            // 使用屏幕测量模式：预览缩放直接使用基础比例
            baseScale
        }

        // 不限宽模式下 finalScale 不依赖 view 的实际宽度，提前应用可以避免首次渲染出现“先 1 倍再缩放”的闪动
        if (!limitToScreenWidth) {
            view.scaleX = finalScale
            view.scaleY = finalScale
        }

        view.post {
            val currentWidth = view.width
            // 如果缩放后的宽度超过了屏幕，进行限宽处理
            if (limitToScreenWidth && currentWidth > 0) {
                if (currentWidth * finalScale > screenWidth) {
                    finalScale = screenWidth.toFloat() / currentWidth
                    LogUtil.d(
                        logTag,
                        "applyWatermarkScale baseScale=$baseScale limited to $finalScale because width=$currentWidth exceeds screenWidth=$screenWidth"
                    )
                }
            }
            if (useBottomLeftPivot) {
                view.pivotX = 0f
                view.pivotY = view.height.toFloat()
            } else {
                view.pivotX = view.width / 2f
                view.pivotY = view.height / 2f
            }
            view.scaleX = finalScale
            view.scaleY = finalScale
            LogUtil.d(
                logTag,
                "applyWatermarkScale progress=$progress finalScale=$finalScale width=$currentWidth height=${view.height} useBottomLeftPivot=$useBottomLeftPivot pivotX=${view.pivotX} pivotY=${view.pivotY}"
            )
        }
    }

    /**
     * 主水印（1-14）里「经纬度/海拔/备注」三行在部分样式（id=2/9）需要居中对齐。
     * 其它样式保持默认左对齐，避免影响历史模板。
     */
    fun applyMainWatermarkOtherInfoAlignment(root: View?, mode: Int) {
        if (root == null) {
            return
        }

        val shouldCenter = mode == 2 || mode == 9
        val layoutGravity = if (shouldCenter) Gravity.CENTER_HORIZONTAL else -1
        val containerGravity = if (shouldCenter) Gravity.CENTER_HORIZONTAL else Gravity.NO_GRAVITY

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        // 让 ll_other 以及每一行作为子 View 在父容器内居中（不改变宽度，避免触发整体水印变宽导致缩放）
        applyLinearLayoutChildGravity(otherContainer, layoutGravity)
        applyLinearLayoutChildGravity(latLngContainer, layoutGravity)
        applyLinearLayoutChildGravity(altitudeContainer, layoutGravity)
        applyLinearLayoutChildGravity(remarkContainer, layoutGravity)

        // 同时让容器自身对齐其子元素（用于 ll_other 宽度大于子项时，仍可居中）
        (otherContainer as? LinearLayout)?.gravity = containerGravity
        (latLngContainer as? LinearLayout)?.gravity = containerGravity
        (altitudeContainer as? LinearLayout)?.gravity = containerGravity
        (remarkContainer as? LinearLayout)?.gravity = containerGravity

        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)
        applyTextViewHorizontalAlignment(latValueView, shouldCenter)
        applyTextViewHorizontalAlignment(altitudeValueView, shouldCenter)
        applyTextViewHorizontalAlignment(remarkValueView, shouldCenter)

        LogUtil.d(
            "ToolUtils",
            "applyMainWatermarkOtherInfoAlignment mode=$mode shouldCenter=$shouldCenter"
        )
    }

    private fun applyLinearLayoutChildGravity(view: View?, gravity: Int) {
        val lp = view?.layoutParams as? LinearLayout.LayoutParams ?: return
        lp.gravity = gravity
        view.layoutParams = lp
    }

    private fun applyTextViewHorizontalAlignment(view: TextView?, center: Boolean) {
        if (view == null) {
            return
        }
        if (center) {
            view.gravity = Gravity.CENTER_HORIZONTAL
            view.textAlignment = View.TEXT_ALIGNMENT_CENTER
            return
        }
        view.gravity = Gravity.START
        view.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
    }
}
