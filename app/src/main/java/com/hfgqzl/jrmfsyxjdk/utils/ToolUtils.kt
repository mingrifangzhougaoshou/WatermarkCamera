package com.hfgqzl.jrmfsyxjdk.utils

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Matrix
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.View
import com.dream.baselib.utils.GlideUtils
import com.dream.baselib.utils.GlobalUtils
import com.dream.baselib.utils.LogUtil
import java.io.File
import java.io.FileOutputStream

object ToolUtils {

    private const val REFERENCE_WIDTH = 1080f

    /**
     * 将水印渲染到位图上
     * 按照图片大小衡量水印大小，使用固定的参考宽度 (1080px) 进行布局和缩放计算，
     * 确保在不同分辨率的图片和不同尺寸的屏幕上，水印所占图片的比例保持一致。
     */
    fun addWatermarkToBitmap(
        originalBitmap: Bitmap,
        watermarkView: View,
        containerWidth: Int = 0, // 如果为0，则内部使用 REFERENCE_WIDTH
        scaleFactor: Float = 1.0f
    ): Bitmap {
        var resultBitmap = originalBitmap
        try {
            val originalScaleX = watermarkView.scaleX
            val originalScaleY = watermarkView.scaleY
            watermarkView.scaleX = 1f
            watermarkView.scaleY = 1f
            
            // 使用固定的参考宽度进行测量，以实现“按图片大小衡量”
            // 这样无论屏幕多大，水印内部的布局（如文字换行）都是一致的
            val measureWidth = if (containerWidth > 0) containerWidth else REFERENCE_WIDTH.toInt()
            
            // 确保视图已测量
            if (watermarkView.width == 0 || watermarkView.height == 0 || watermarkView.width != measureWidth) {
                watermarkView.measure(
                    View.MeasureSpec.makeMeasureSpec(measureWidth, View.MeasureSpec.EXACTLY),
                    View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED)
                )
                watermarkView.layout(0, 0, watermarkView.measuredWidth, watermarkView.measuredHeight)
            }

            val viewBitmap = Bitmap.createBitmap(
                watermarkView.measuredWidth,
                watermarkView.measuredHeight,
                Bitmap.Config.ARGB_8888
            )
            val canvas = Canvas(viewBitmap)
            watermarkView.draw(canvas)

            val result = Bitmap.createBitmap(
                resultBitmap.width,
                resultBitmap.height,
                Bitmap.Config.ARGB_8888
            )
            val resultCanvas = Canvas(result)
            resultCanvas.drawBitmap(resultBitmap, 0f, 0f, null)

            // 计算缩放比例：使水印在原图上的比例与在参考宽度下的比例一致
            // 比例 = (原图宽度 / 参考宽度) * 缩放系数
            val scale = (resultBitmap.width.toFloat() / measureWidth.toFloat()) * scaleFactor
            
            val matrix = Matrix()
            matrix.postScale(scale, scale)

            val scaledHeight = watermarkView.measuredHeight * scale
            val posX = resultBitmap.width * 0.05f // 边距 5%
            val posY = resultBitmap.height - scaledHeight - resultBitmap.height * 0.05f

            matrix.postTranslate(posX, posY)
            resultCanvas.drawBitmap(viewBitmap, matrix, null)

            resultBitmap = result
            viewBitmap.recycle()
            
            // 还原视图状态
            watermarkView.scaleX = originalScaleX
            watermarkView.scaleY = originalScaleY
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
            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, "Watermark_${System.currentTimeMillis()}.jpg")
                put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/WatermarkCamera")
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

        view.post {
            val currentWidth = view.width
            // 如果缩放后的宽度超过了屏幕，进行限宽处理
            if (currentWidth > 0) {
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
}
