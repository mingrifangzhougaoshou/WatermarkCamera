//package com.hfgqzl.jrmfsyxjdk.example
//
//import android.app.Activity
//import android.content.ContentValues
//import android.content.Intent
//import android.graphics.Bitmap
//import android.graphics.BitmapFactory
//import android.graphics.Canvas
//import android.os.Build
//import android.provider.MediaStore
//import android.view.View
//import android.widget.ImageView
//import android.widget.LinearLayout
//import androidx.activity.result.contract.ActivityResultContracts
//import androidx.camera.core.Camera
//import androidx.camera.core.CameraSelector
//import androidx.camera.core.ImageCapture
//import androidx.camera.core.ImageCaptureException
//import androidx.camera.core.Preview
//import androidx.camera.lifecycle.ProcessCameraProvider
//import androidx.core.content.ContextCompat
//import androidx.core.graphics.toColorInt
//import androidx.core.widget.ImageViewCompat
//import androidx.lifecycle.lifecycleScope
//import com.dream.baselib.base.BaseActivity
//import com.dream.baselib.ext.setDebounceClickListener
//import com.dream.baselib.ext.toast
//import com.dream.common.adn.AdManager
//import com.dream.senalib.advanced_popup.CenterConfirmPopup
//import com.dream.senalib.advanced_popup.tools.quickShow
//import com.hfjzyh.myptxj.R
//import com.hfjzyh.myptxj.databinding.ActivityPictureWithTakeBinding
//import com.hfjzyh.myptxj.db.MyWorkDatabase
//import com.hfjzyh.myptxj.db.MyWorkEntity
//import com.hfjzyh.myptxj.utils.VipHelper
//import java.io.File
//import java.io.FileOutputStream
//import kotlinx.coroutines.Dispatchers
//import kotlinx.coroutines.launch
//
///**
// * 边拍边拼
// */
//class PictureWithTakeActivity : BaseActivity<ActivityPictureWithTakeBinding>() {
//
//    private var flashState: FlashState = FlashState.OFF
//    private var zoomIndex = 1
//    private val zoomLevels = listOf(0.5f, 1f, 2f, 3f)
//    private var shotCount = 0
//    private var maxShotCount = 3
//    private var currentLayoutPattern: LayoutPattern = LayoutPattern.SINGLE
//
//    private var imageCapture: ImageCapture? = null
//    private var cameraSelector: CameraSelector = CameraSelector.DEFAULT_BACK_CAMERA
//    private var camera: Camera? = null
//    private val indicatorCells = mutableListOf<View>()
//    private val capturedFiles = mutableListOf<File>()
//    private var isCapturing = false
//
//    private enum class PendingAction {
//        NONE,
//        AUTO_STITCH,
//        MANUAL_STITCH
//    }
//
//    private var pendingAction: PendingAction = PendingAction.NONE
//
//    private val vipLauncher =
//        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
//            if (result.resultCode == Activity.RESULT_OK && VipHelper.isValidVip()) {
//                when (pendingAction) {
//                    PendingAction.AUTO_STITCH -> {
//                        pendingAction = PendingAction.NONE
//                        performAutoCompleteAfterVip()
//                    }
//                    PendingAction.MANUAL_STITCH -> {
//                        pendingAction = PendingAction.NONE
//                        performManualCompleteAfterVip()
//                    }
//                    else -> {
//                        pendingAction = PendingAction.NONE
//                    }
//                }
//            } else {
//                pendingAction = PendingAction.NONE
//            }
//        }
//
//    override fun outNavigationBars(): View? {
//        return binding.root
//    }
//
//    override fun initView() {
//        startCamera()
//        updateFlashIcon()
//        updateZoomText()
//        updateShotStatus()
//        updateCompleteState()
//        updateLayoutPatternSelection(LayoutPattern.SINGLE)
//    }
//
//    override fun initData() {
//        AdManager.showHalfScreenAd("ad_photo_take_half", this)
//
//    }
//
//    override fun observeData() {
//
//    }
//
//    override fun setListeners() {
//        binding.ivBack.setDebounceClickListener {
//            CenterConfirmPopup(this).apply {
//                setTitle("温馨提示")
//                setContent("退出连拍会丢弃刚才拍摄的照片")
//                setLeftText("确认退出")
//                setRightText("取消")
//                setLeftTextColor("#333333".toColorInt())
//                setRightTextColor("#3871FF".toColorInt())
//                setLeftBackground(R.drawable.shape_tran_color)
//                setRightBackground(R.drawable.shape_tran_color)
//                setOnLeftClickListener {
//                    finish()
//                }
//            }.quickShow(this)
//        }
//        binding.ivFlash.setDebounceClickListener {
//            flashState = when (flashState) {
//                FlashState.OFF -> FlashState.ON
//                FlashState.ON -> FlashState.AUTO
//                FlashState.AUTO -> FlashState.TORCH
//                FlashState.TORCH -> FlashState.OFF
//            }
//            updateFlashIcon()
//        }
//        binding.tvZoom.setDebounceClickListener {
//            zoomIndex = (zoomIndex + 1) % zoomLevels.size
//            updateZoomText()
//        }
//        binding.viewShutter.setDebounceClickListener {
//            capturePhoto()
//        }
//        binding.llUndo.setDebounceClickListener {
//            if (shotCount <= 0) {
//                return@setDebounceClickListener
//            }
//            CenterConfirmPopup(this).apply {
//                setTitle("温馨提示")
//                setContent("撤销后将无法恢复，确定要撤销?")
//                setLeftText("撤销")
//                setRightText("取消")
//                setLeftTextColor("#333333".toColorInt())
//                setRightTextColor("#3871FF".toColorInt())
//                setLeftBackground(R.drawable.shape_tran_color)
//                setRightBackground(R.drawable.shape_tran_color)
//                setOnLeftClickListener {
//                        if (shotCount > 0) {
//                            if (shotCount <= capturedFiles.size) {
//                                val index = shotCount - 1
//                                val file = capturedFiles.getOrNull(index)
//                                if (file != null && file.exists()) {
//                                    file.delete()
//                                }
//                                if (index in capturedFiles.indices) {
//                                    capturedFiles.removeAt(index)
//                                }
//                            }
//                            shotCount -= 1
//                            updateShotStatus()
//                            updateCompleteState()
//                        }
//                }
//            }.quickShow(this)
//        }
//        binding.llLayout.setDebounceClickListener {
//            binding.clLayoutPanel.visibility = View.VISIBLE
//        }
//        binding.ivLayoutClose.setDebounceClickListener {
//            binding.clLayoutPanel.visibility = View.GONE
//        }
//        binding.llSwitchCamera.setDebounceClickListener {
//            cameraSelector =
//                if (cameraSelector == CameraSelector.DEFAULT_BACK_CAMERA) {
//                    CameraSelector.DEFAULT_FRONT_CAMERA
//                } else {
//                    CameraSelector.DEFAULT_BACK_CAMERA
//                }
//            startCamera()
//        }
//        binding.llComplete.setDebounceClickListener {
//            completeStitchManually()
//        }
//        binding.llPatternSingle.setDebounceClickListener {
//            updateLayoutPatternSelection(LayoutPattern.SINGLE)
//        }
//        binding.llPatternDouble.setDebounceClickListener {
//            updateLayoutPatternSelection(LayoutPattern.DOUBLE)
//        }
//        binding.llPatternTriple.setDebounceClickListener {
//            updateLayoutPatternSelection(LayoutPattern.TRIPLE)
//        }
//        binding.llPatternQuad.setDebounceClickListener {
//            updateLayoutPatternSelection(LayoutPattern.QUAD)
//        }
//        binding.tvAutoMinus.setDebounceClickListener {
//            if (maxShotCount > 2) {
//                maxShotCount -= 1
//                updateAutoCount()
//                rebuildIndicator()
//                updateCompleteState()
//            }
//        }
//        binding.tvAutoPlus.setDebounceClickListener {
//            if (maxShotCount < 20) {
//                maxShotCount += 1
//                updateAutoCount()
//                rebuildIndicator()
//                updateCompleteState()
//            }
//        }
//    }
//
//    override fun showLoading() {
//
//    }
//
//    private fun tryAutoComplete() {
//        if (shotCount < maxShotCount) {
//            return
//        }
//        val result = composeResultBitmap() ?: return
//        if (AdManager.isReviewMode()){
//            saveResultToAlbum(result)
//            resetToInitialState()
//        }else{
//            if (VipHelper.isValidVip()){
//                saveResultToAlbum(result)
//                resetToInitialState()
//            }else{
//                pendingAction = PendingAction.AUTO_STITCH
//                val intent = Intent(this, VipInfoActivity::class.java)
//                vipLauncher.launch(intent)
//            }
//        }
//    }
//
//    private fun completeStitchManually() {
//        if (shotCount < 2 || capturedFiles.size < 2) {
//            return
//        }
//        val result = composeResultBitmap() ?: return
//        if (AdManager.isReviewMode()) {
//            saveResultToAlbum(result)
//            resetToInitialState()
//        } else {
//            if (VipHelper.isValidVip()) {
//                saveResultToAlbum(result)
//                resetToInitialState()
//            } else {
//                pendingAction = PendingAction.MANUAL_STITCH
//                val intent = Intent(this, VipInfoActivity::class.java)
//                vipLauncher.launch(intent)
//            }
//        }
//    }
//
//    private fun performAutoCompleteAfterVip() {
//        if (shotCount < maxShotCount) {
//            return
//        }
//        val result = composeResultBitmap() ?: return
//        saveResultToAlbum(result)
//        resetToInitialState()
//    }
//
//    private fun performManualCompleteAfterVip() {
//        if (shotCount < 2 || capturedFiles.size < 2) {
//            return
//        }
//        val result = composeResultBitmap() ?: return
//        saveResultToAlbum(result)
//        resetToInitialState()
//    }
//
//    private fun capturePhoto() {
//        val imageCapture = imageCapture ?: return
//        if (shotCount >= maxShotCount || isCapturing) {
//            return
//        }
//        val photoFile = File(cacheDir, "bpbp_${System.currentTimeMillis()}.jpg")
//        val outputOptions = ImageCapture.OutputFileOptions.Builder(photoFile).build()
//        isCapturing = true
//        imageCapture.takePicture(
//            outputOptions,
//            ContextCompat.getMainExecutor(this),
//            object : ImageCapture.OnImageSavedCallback {
//                override fun onImageSaved(outputFileResults: ImageCapture.OutputFileResults) {
//                    isCapturing = false
//                    capturedFiles.add(photoFile)
//                    shotCount += 1
//                    updateShotStatus()
//                    updateCompleteState()
//                    tryAutoComplete()
//                }
//                override fun onError(exception: ImageCaptureException) {
//                    isCapturing = false
//                }
//            }
//        )
//    }
//
//    private fun startCamera() {
//        val cameraProviderFuture = ProcessCameraProvider.getInstance(this)
//        cameraProviderFuture.addListener({
//            val cameraProvider = cameraProviderFuture.get()
//            val preview = Preview.Builder().build().also {
//                it.setSurfaceProvider(binding.previewView.surfaceProvider)
//            }
//            imageCapture = ImageCapture.Builder().build()
//            cameraProvider.unbindAll()
//            camera = cameraProvider.bindToLifecycle(
//                this,
//                cameraSelector,
//                preview,
//                imageCapture
//            )
//            updateFlashIcon()
//            updateZoomText()
//        }, ContextCompat.getMainExecutor(this))
//    }
//
//    private fun updateFlashIcon() {
//        val resId = when (flashState) {
//            FlashState.OFF -> R.drawable.icon_bpbp_sgd_gb
//            FlashState.ON -> R.drawable.icon_bpbp_sgd_kq
//            FlashState.AUTO -> R.drawable.icon_bpbp_sgd_zd
//            FlashState.TORCH -> R.drawable.icon_bpbp_cl
//        }
//        binding.ivFlash.setImageResource(resId)
//        when (flashState) {
//            FlashState.OFF -> {
//                camera?.cameraControl?.enableTorch(false)
//                imageCapture?.flashMode = ImageCapture.FLASH_MODE_OFF
//            }
//            FlashState.ON -> {
//                camera?.cameraControl?.enableTorch(false)
//                imageCapture?.flashMode = ImageCapture.FLASH_MODE_ON
//            }
//            FlashState.AUTO -> {
//                camera?.cameraControl?.enableTorch(false)
//                imageCapture?.flashMode = ImageCapture.FLASH_MODE_AUTO
//            }
//            FlashState.TORCH -> {
//                camera?.cameraControl?.enableTorch(true)
//                imageCapture?.flashMode = ImageCapture.FLASH_MODE_OFF
//            }
//        }
//    }
//
//    private fun updateZoomText() {
//        val desiredZoom = zoomLevels[zoomIndex]
//        var displayZoom = desiredZoom
//        camera?.let { cam ->
//            val zoomState = cam.cameraInfo.zoomState.value
//            val min = zoomState?.minZoomRatio ?: 1f
//            val max = zoomState?.maxZoomRatio ?: desiredZoom
//            val target = desiredZoom.coerceIn(min, max)
//            displayZoom = target
//            cam.cameraControl.setZoomRatio(target)
//        }
//        val text = if (displayZoom % 1f == 0f) {
//            "${displayZoom.toInt()}X"
//        } else {
//            "${displayZoom}X"
//        }
//        binding.tvZoom.text = text
//    }
//
//    private fun updateShotStatus() {
//        if (shotCount <= 0) {
//            binding.tvShotStatus.text = "连续拍照 合成一张"
//        } else {
//            binding.tvShotStatus.text = "已拍摄${shotCount}张"
//        }
//    }
//
//    private fun updateCompleteState() {
//        updateShotIndicator()
//        val enabled = shotCount >= 2 && capturedFiles.size >= 2
//        if (enabled) {
//            binding.ivComplete.setImageResource(R.drawable.icon_bpbp_wc_yes)
//            binding.tvComplete.setTextColor(0xFF3871FF.toInt())
//            binding.tvComplete.text = "完成(${shotCount}张)"
//        } else {
//            binding.ivComplete.setImageResource(R.drawable.icon_bpbp_wc_no)
//            binding.tvComplete.setTextColor(resources.getColor(R.color.color_333333))
//            binding.tvComplete.text = "完成"
//        }
//        binding.llComplete.isEnabled = enabled
//    }
//
//    private fun updateShotIndicator() {
//        if (indicatorCells.isEmpty()) {
//            return
//        }
//        val filledColor = 0xFF3871FF.toInt()
//        val emptyColor = 0x80DDEAF3.toInt()
//        val count = shotCount.coerceAtMost(indicatorCells.size)
//        indicatorCells.forEachIndexed { index, view ->
//            view.setBackgroundColor(if (index < count) filledColor else emptyColor)
//        }
//    }
//
//    private fun rebuildIndicator() {
//        indicatorCells.clear()
//        binding.llStitchPreview.removeAllViews()
//        val baseWidth = resources.getDimensionPixelSize(R.dimen.dp_20)
//        val containerParams = binding.llStitchPreview.layoutParams
//        containerParams.width = when (currentLayoutPattern) {
//            LayoutPattern.SINGLE -> baseWidth
//            LayoutPattern.DOUBLE -> baseWidth * 2
//            LayoutPattern.TRIPLE -> baseWidth * 3
//            LayoutPattern.QUAD -> baseWidth * 4
//        }
//        binding.llStitchPreview.layoutParams = containerParams
//
//        val columns = when (currentLayoutPattern) {
//            LayoutPattern.SINGLE -> 1
//            LayoutPattern.DOUBLE -> 2
//            LayoutPattern.TRIPLE -> 3
//            LayoutPattern.QUAD -> 4
//        }
//        val totalCells = maxShotCount
//        if (totalCells <= 0) {
//            return
//        }
//        val rows = (totalCells + columns - 1) / columns
//        val cellMargin = resources.getDimensionPixelSize(R.dimen.dp_1)
//        var index = 0
//        for (row in 0 until rows) {
//            val rowLayout = LinearLayout(this).apply {
//                orientation = LinearLayout.HORIZONTAL
//                layoutParams = LinearLayout.LayoutParams(
//                    LinearLayout.LayoutParams.MATCH_PARENT,
//                    0,
//                    1f
//                )
//            }
//            val isLastRow = row == rows - 1
//            if ((currentLayoutPattern == LayoutPattern.DOUBLE ||
//                        currentLayoutPattern == LayoutPattern.TRIPLE ||
//                        currentLayoutPattern == LayoutPattern.QUAD) && isLastRow
//            ) {
//                val remaining = totalCells - index
//                val realCellsInRow = remaining.coerceAtMost(columns)
//                val placeholderCount = columns - realCellsInRow
//
//                for (i in 0 until realCellsInRow) {
//                    if (index >= totalCells) {
//                        break
//                    }
//                    val cellParams = LinearLayout.LayoutParams(
//                        0,
//                        LinearLayout.LayoutParams.MATCH_PARENT,
//                        1f
//                    ).apply {
//                        setMargins(cellMargin, cellMargin, cellMargin, cellMargin)
//                    }
//                    val cell = View(this).apply {
//                        layoutParams = cellParams
//                        setBackgroundColor(0x80DDEAF3.toInt())
//                    }
//                    rowLayout.addView(cell)
//                    indicatorCells.add(cell)
//                    index++
//                }
//
//                for (i in 0 until placeholderCount) {
//                    val placeholderParams = LinearLayout.LayoutParams(
//                        0,
//                        LinearLayout.LayoutParams.MATCH_PARENT,
//                        1f
//                    ).apply {
//                        setMargins(cellMargin, cellMargin, cellMargin, cellMargin)
//                    }
//                    val placeholder = View(this).apply {
//                        layoutParams = placeholderParams
//                        setBackgroundColor(0x00000000)
//                    }
//                    rowLayout.addView(placeholder)
//                }
//            } else {
//                for (col in 0 until columns) {
//                    if (index >= totalCells) {
//                        break
//                    }
//                    val cellParams = LinearLayout.LayoutParams(
//                        0,
//                        LinearLayout.LayoutParams.MATCH_PARENT,
//                        1f
//                    ).apply {
//                        setMargins(cellMargin, cellMargin, cellMargin, cellMargin)
//                    }
//                    val cell = View(this).apply {
//                        layoutParams = cellParams
//                        setBackgroundColor(0x80DDEAF3.toInt())
//                    }
//                    rowLayout.addView(cell)
//                    indicatorCells.add(cell)
//                    index++
//                }
//            }
//            binding.llStitchPreview.addView(rowLayout)
//        }
//    }
//
//    private fun updateLayoutPatternSelection(pattern: LayoutPattern) {
//        currentLayoutPattern = pattern
//        val columns = when (pattern) {
//            LayoutPattern.SINGLE -> 1
//            LayoutPattern.DOUBLE -> 2
//            LayoutPattern.TRIPLE -> 3
//            LayoutPattern.QUAD -> 4
//        }
//        val baseMax = 3 * columns
//        maxShotCount = if (shotCount >= baseMax) {
//            shotCount + 1
//        } else {
//            baseMax
//        }
//        updateAutoCount()
//        rebuildIndicator()
//        updateShotStatus()
//        updateCompleteState()
//
//        val selectedColor = resources.getColor(R.color.color_010101)
//        val normalColor = resources.getColor(R.color.color_333333)
//        val selectedIconColor = 0xFFFF1C6C.toInt()
//        val normalIconColor = resources.getColor(R.color.color_333333)
//
//        binding.viewPatternSingle.setBackgroundResource(
//            if (pattern == LayoutPattern.SINGLE) R.drawable.icon_lp_1_select else R.drawable.icon_lp_1
//        )
//        binding.viewPatternDouble.setBackgroundResource(
//            if (pattern == LayoutPattern.DOUBLE) R.drawable.icon_lp_2_select else R.drawable.icon_lp_2
//        )
//        binding.viewPatternTriple.setBackgroundResource(
//            if (pattern == LayoutPattern.TRIPLE) R.drawable.icon_lp_3_select else R.drawable.icon_lp_3
//        )
//        binding.viewPatternQuad.setBackgroundResource(
//            if (pattern == LayoutPattern.QUAD) R.drawable.icon_lp_4_select else R.drawable.icon_lp_4
//        )
//
//        binding.tvPatternSingle.setTextColor(if (pattern == LayoutPattern.SINGLE) selectedColor else normalColor)
//        binding.tvPatternDouble.setTextColor(if (pattern == LayoutPattern.DOUBLE) selectedColor else normalColor)
//        binding.tvPatternTriple.setTextColor(if (pattern == LayoutPattern.TRIPLE) selectedColor else normalColor)
//        binding.tvPatternQuad.setTextColor(if (pattern == LayoutPattern.QUAD) selectedColor else normalColor)
//
//        /*val singleIcon = binding.llPatternSingle.getChildAt(0)
//        if (singleIcon is ImageView) {
//            val color = if (pattern == LayoutPattern.SINGLE) selectedIconColor else normalIconColor
//            ImageViewCompat.setImageTintList(singleIcon, android.content.res.ColorStateList.valueOf(color))
//        }
//        val doubleIcon = binding.llPatternDouble.getChildAt(0)
//        if (doubleIcon is ImageView) {
//            val color = if (pattern == LayoutPattern.DOUBLE) selectedIconColor else normalIconColor
//            ImageViewCompat.setImageTintList(doubleIcon, android.content.res.ColorStateList.valueOf(color))
//        }
//        val tripleIcon = binding.llPatternTriple.getChildAt(0)
//        if (tripleIcon is ImageView) {
//            val color = if (pattern == LayoutPattern.TRIPLE) selectedIconColor else normalIconColor
//            ImageViewCompat.setImageTintList(tripleIcon, android.content.res.ColorStateList.valueOf(color))
//        }
//        val quadIcon = binding.llPatternQuad.getChildAt(0)
//        if (quadIcon is ImageView) {
//            val color = if (pattern == LayoutPattern.QUAD) selectedIconColor else normalIconColor
//            ImageViewCompat.setImageTintList(quadIcon, android.content.res.ColorStateList.valueOf(color))
//        }*/
//    }
//
//    private fun updateAutoCount() {
//        binding.tvAutoCount.text = maxShotCount.toString()
//    }
//
//    private fun composeResultBitmap(): Bitmap? {
//        if (shotCount <= 0) {
//            return null
//        }
//        val count = minOf(shotCount, capturedFiles.size)
//        if (count <= 0) {
//            return null
//        }
//        val bitmaps = mutableListOf<Bitmap>()
//        for (i in 0 until count) {
//            val file = capturedFiles[i]
//            if (file.exists()) {
//                val bitmap = BitmapFactory.decodeFile(file.absolutePath)
//                if (bitmap != null) {
//                    bitmaps.add(bitmap)
//                }
//            }
//        }
//        if (bitmaps.isEmpty()) {
//            return null
//        }
//        val columns = when (currentLayoutPattern) {
//            LayoutPattern.SINGLE -> 1
//            LayoutPattern.DOUBLE -> 2
//            LayoutPattern.TRIPLE -> 3
//            LayoutPattern.QUAD -> 4
//        }
//        val rows = (count + columns - 1) / columns
//        val cellWidth = bitmaps.minOf { it.width }
//        val cellHeight = bitmaps.minOf { it.height }
//        val resultBitmap = Bitmap.createBitmap(
//            cellWidth * columns,
//            cellHeight * rows,
//            Bitmap.Config.ARGB_8888
//        )
//        val canvas = Canvas(resultBitmap)
//        bitmaps.forEachIndexed { index, bitmap ->
//            val cropX = ((bitmap.width - cellWidth) / 2).coerceAtLeast(0)
//            val cropY = ((bitmap.height - cellHeight) / 2).coerceAtLeast(0)
//            val cropped = Bitmap.createBitmap(
//                bitmap,
//                cropX,
//                cropY,
//                cellWidth.coerceAtMost(bitmap.width - cropX),
//                cellHeight.coerceAtMost(bitmap.height - cropY)
//            )
//            val row = index / columns
//            val col = index % columns
//            val left = (col * cellWidth).toFloat()
//            val top = (row * cellHeight).toFloat()
//            canvas.drawBitmap(cropped, left, top, null)
//        }
//        return resultBitmap
//    }
//
//    private fun saveResultToAlbum(resultBitmap: Bitmap) {
//        val file = File(cacheDir, "bpbp_stitch_${System.currentTimeMillis()}.jpg")
//        val output = FileOutputStream(file)
//        resultBitmap.compress(Bitmap.CompressFormat.JPEG, 90, output)
//        output.flush()
//        output.close()
//        val fileName = "beautycamera_bpbp_${System.currentTimeMillis()}.jpg"
//        val values = ContentValues().apply {
//            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
//            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
//            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
//                put(MediaStore.Images.Media.RELATIVE_PATH, "DCIM/BeautyCamera")
//            }
//        }
//        val resolver = contentResolver
//        val destUri =
//            resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return
//        val outputStream = resolver.openOutputStream(destUri) ?: return
//        val inputStream = file.inputStream()
//        inputStream.use { input ->
//            outputStream.use { out ->
//                input.copyTo(out)
//            }
//        }
//        val destUriString = destUri.toString()
//        val now = System.currentTimeMillis()
//        lifecycleScope.launch(Dispatchers.IO) {
//            val dao = MyWorkDatabase.getInstance(applicationContext).myWorkDao()
//            val entity = MyWorkEntity(
//                uri = destUriString,
//                displayName = fileName,
//                createdTime = now
//            )
//            dao.insert(entity)
//        }
//        "图片保存成功".toast()
//    }
//
//    private fun resetToInitialState() {
//        flashState = FlashState.OFF
//        zoomIndex = 1
//        clearCapturedFiles()
//        updateFlashIcon()
//        updateZoomText()
//        updateShotStatus()
//        updateLayoutPatternSelection(LayoutPattern.SINGLE)
//        updateCompleteState()
//    }
//
//    private fun clearCapturedFiles() {
//        capturedFiles.forEach {
//            if (it.exists()) {
//                it.delete()
//            }
//        }
//        capturedFiles.clear()
//        shotCount = 0
//    }
//
//    private enum class LayoutPattern {
//        SINGLE,
//        DOUBLE,
//        TRIPLE,
//        QUAD
//    }
//
//    private enum class FlashState {
//        OFF,
//        ON,
//        AUTO,
//        TORCH
//    }
//
//}
