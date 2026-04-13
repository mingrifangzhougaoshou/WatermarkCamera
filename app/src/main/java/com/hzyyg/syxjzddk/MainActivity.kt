package com.hzyyg.syxjzddk

import android.Manifest
import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageFormat
import android.graphics.Matrix
import android.graphics.PointF
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.hardware.camera2.CameraAccessException
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.params.MeteringRectangle
import android.media.Image
import android.media.ImageReader
import android.media.MediaActionSound
import android.media.MediaMetadataRetriever
import android.media.MediaRecorder
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import android.util.SparseIntArray
import android.view.Gravity
import android.view.KeyCharacterMap
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.OrientationEventListener
import android.view.Surface
import android.view.TextureView
import android.view.View
import android.view.ViewConfiguration
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.lifecycleScope
import com.amap.api.location.AMapLocationClient
import com.amap.api.maps.MapsInitializer
import com.arthenica.mobileffmpeg.Config
import com.hzyyg.syxjzddk.splash.CreameResultActivity
import com.arthenica.mobileffmpeg.FFmpeg
import com.dream.baselib.base.BaseActivity
import com.dream.baselib.ext.setDebounceClickListener
import com.dream.baselib.ext.startActivityExt
import com.dream.baselib.ext.toast
import com.dream.baselib.utils.GsonTools
import com.dream.baselib.utils.LogUtil
import com.dream.baselib.utils.MMKVUtils
import com.dream.baselib.utils.PermissionUtils
import com.dream.baselib.utils.SpUtil
import com.dream.common.adn.AdManager
import com.dream.senalib.advanced_popup.CenterPermissionStatementPopup
import com.dream.senalib.advanced_popup.tools.quickShow
import com.hzyyg.syxjzddk.databinding.ActivtyMainBinding
import com.hzyyg.syxjzddk.entry.ElevtionBean
import com.hzyyg.syxjzddk.entry.WeatherInfo
import com.hzyyg.syxjzddk.entry.waterEntry.GCMarkEntry
import com.hzyyg.syxjzddk.entry.waterEntry.SimpleMarkRntry
import com.hzyyg.syxjzddk.pop.PaiBanPop
import com.hzyyg.syxjzddk.pop.WarmTipPopup
import com.hzyyg.syxjzddk.pop.WatermarkListPopup
import com.hzyyg.syxjzddk.pop.WatermarkMiniPop
import com.hzyyg.syxjzddk.service.CountdownServiceConnector
import com.hzyyg.syxjzddk.splash.SelectImageActivity
import com.hzyyg.syxjzddk.splash.location.ChooseLocationActivity
import com.hzyyg.syxjzddk.splash.watermark.AltitudeDisplayUtils
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark1Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark2Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark3Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark4Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark42Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermark5Activity
import com.hzyyg.syxjzddk.splash.watermark.UpdateWatermarkActivity
import com.hzyyg.syxjzddk.splash.vip.VipShowActivity
import com.hzyyg.syxjzddk.utils.DataUtils
import com.hzyyg.syxjzddk.utils.EnumUtils
import com.hzyyg.syxjzddk.utils.GlVideoWatermarkRecorder
import com.hzyyg.syxjzddk.utils.LocationHelper
import com.hzyyg.syxjzddk.utils.MiniAntiFakeCodeHelper
import com.hzyyg.syxjzddk.utils.SpContent
import com.hzyyg.syxjzddk.utils.ToolUtils
import com.hzyyg.syxjzddk.utils.ToolUtils.apiTypeToTennkiStr
import com.hzyyg.syxjzddk.utils.ToolUtils.toAirQualityLabel
import com.hzyyg.syxjzddk.utils.ToolUtils.dpToPx
import com.hzyyg.syxjzddk.utils.ToolUtils.getWindDirectionText
import com.hzyyg.syxjzddk.utils.ToolUtils.speedToWindLevel
import com.hzyyg.syxjzddk.utils.VipGoodsDebugLogger
import com.hzyyg.syxjzddk.utils.VipHelper
import com.hzyyg.syxjzddk.utils.WatermarkDateTimeUtils
import com.hzyyg.syxjzddk.vm.MainViewModel
import com.lxj.xpopup.XPopup
import com.manager.AccountManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

class MainActivity : BaseActivity<ActivtyMainBinding>() {
    companion object {
        const val EXTRA_LAUNCH_MODE = "extra_launch_mode"
        const val EXTRA_WATERMARK_MODE = "extra_watermark_mode"
        const val LAUNCH_MODE_PHOTO = "photo"
        const val LAUNCH_MODE_VIDEO = "video"
        const val LAUNCH_MODE_STITCH = "stitch"
        private const val LOCAL_AMAP_KEY_FALLBACK = "321afd9dbebcc8f0b4253409a993a5eb"
        private const val SHUTTER_CLICK_DEBOUNCE_MS = 200L
        // TEST FLAG: 功能联调期间临时关闭拍摄会员拦截（保留原有会员逻辑，改回 false 即恢复）
        private const val BYPASS_SHUTTER_VIP_FOR_TEST = true
        private const val ENABLE_REALTIME_VIDEO_WATERMARK = true
        private const val VIDEO_RECORD_HD_LONG_EDGE = 1920
        private const val VIDEO_EXPORT_WATERMARK_SUPERSAMPLE = 3f
        private const val VIDEO_EXPORT_OVERLAY_BITMAP_SCALE = 1f
        private const val VIDEO_WATERMARK_FFMPEG_MIN_TIMEOUT_MS = 45_000L
        private const val VIDEO_WATERMARK_FFMPEG_MAX_TIMEOUT_MS = 360_000L
        private const val VIDEO_WATERMARK_MPEG4_Q_VALUE = "1"
        private const val VIDEO_WATERMARK_H264_CRF_VALUE = "18"
        private const val VIDEO_WATERMARK_H264_PRESET = "veryfast"
        private const val RATIO_9_16_ZOOM_UI_LIFT_DP = 80
        private const val RATIO_9_16_LOCATION_UI_LIFT_DP = 120
        private const val RATIO_9_16_MINI_UI_LIFT_DP = 115
        private const val RATIO_3_4_AND_1_1_ZOOM_UI_LIFT_DP = 100
        private const val RATIO_3_4_AND_1_1_LOCATION_UI_LIFT_DP = 20
        private const val MOBAN_ICON_EXTRA_SHIFT_RIGHT_DP = 20
        private const val MINI_ANTIFAKE_OFFSET_MAX_DP = 300
    }

    private data class VideoWatermarkExportSpec(
        val normalizedX: Float,
        val normalizedY: Float,
        val widthRatio: Float
    )

    private data class FixedUiAnchor(
        val x: Float,
        val y: Float
    )

    private data class FinalVideoInput(
        val inputPath: String,
        val sourceSegmentPaths: List<String>
    )

    /**
     * 当前选中的拍摄模式
     */
    private var currentMode: EnumUtils.ShootMode = EnumUtils.ShootMode.PHOTO

    /**
     * 最近一次触发拍摄时使用的模式（用于区分普通拍照与边拍边拼）
     */
    private var lastCaptureMode: EnumUtils.ShootMode = EnumUtils.ShootMode.PHOTO

    // Snapshot preview ratio at capture time so saved photos match the selected ratio.
    private var lastCapturePreviewRatio: EnumUtils.PreviewRatio = EnumUtils.PreviewRatio.RATIO_3_4
    @Volatile
    private var pendingCapturedPreviewBitmap: Bitmap? = null

    // Snapshot preview ratio at video record start so offline watermarking matches the preview ratio.
    private var lastVideoRecordPreviewRatio: EnumUtils.PreviewRatio = EnumUtils.PreviewRatio.RATIO_3_4
    // Snapshot watermark mode at video record start so post watermarking uses the pre-selected template.
    private var lastVideoRecordWatermarkMode: Int = 1

    /**
     * 是否已经获取相机权限
     */
    private var hasCameraPermission: Boolean = false

    /**
     * 相机是否初始化完成
     */
    private var cameraReady: Boolean = false

    /**
     * 相机是否正在打开中，避免重复调用导致 ERROR_MAX_CAMERAS_IN_USE
     */
    private var isOpeningCamera: Boolean = false

    /**
     * Camera2 相关对象
     */
    private lateinit var cameraManager: CameraManager
    private var cameraId: String = "0"
    private var cameraDevice: CameraDevice? = null
    private var cameraCaptureSession: CameraCaptureSession? = null
    private lateinit var imageReader: ImageReader
    private var previewSize: Size? = null
    private var sensorOrientation: Int = 0
    private var textureViewWidth: Int = 0
    private var textureViewHeight: Int = 0
    private var isFrontCamera: Boolean = false
    private var currentFlashMode: EnumUtils.FlashMode = EnumUtils.FlashMode.OFF
    private var hasFlashUnit: Boolean = false
    private var previewRequestBuilder: CaptureRequest.Builder? = null
    private var activeRepeatingRequestBuilder: CaptureRequest.Builder? = null
    private var cameraViewInitialized: Boolean = false
    private var currentPreviewRatio: EnumUtils.PreviewRatio = EnumUtils.PreviewRatio.RATIO_3_4
    private var pendingPreviewSessionRecreate: Boolean = false

    /**
     * 变焦相关
     */
    private var cameraActiveArrayRect: Rect? = null
    private var maxDigitalZoom: Float = 1f
    private var currentZoom: Float = 1f
    private var isScrollZooming: Boolean = false
    private var scrollZoomStartY: Float = 0f
    private var scrollZoomStartZoom: Float = 1f
    private var isPinchZooming: Boolean = false
    private var pinchStartDistance: Float = 0f
    private var pinchStartZoom: Float = 1f
    private var isZoomButtonLongPressActive: Boolean = false
    private var zoomButtonDownY: Float = 0f
    private var zoomButtonDownTimeMs: Long = 0L
    private var zoomButtonStartRawY: Float = 0f
    private var zoomButtonStartTranslationY: Float = 0f
    private var zoomSliderTravelDistance: Float = 0f
    private var zoomContainerAnchor4x3: FixedUiAnchor? = null
    private var stitchLayoutAnchor4x3: FixedUiAnchor? = null
    private var locationEntryAnchor4x3: FixedUiAnchor? = null
    private var miniWatermarkAnchor4x3: FixedUiAnchor? = null
    private var locationEntryBaseTranslationX: Float? = null
    private var locationEntryBaseTranslationY: Float? = null
    private var miniLogoBaseCenterOffsetPx: Float? = null

    private var orientationListener: OrientationEventListener? = null
    private var deviceOrientationDegrees: Int = 0
    private var lastCaptureRotation: Int = 0
    private var lastCaptureJpegOrientation: Int = 0

    // 水印位置微调参数：正 X 向右，正 Y 向下；按方向分别调整
    private val watermarkMarginDp = 15f
    private val watermarkAdjustDp = mapOf(
        0 to PointF(0f, 0f),
        90 to PointF(0f, 0f),
        180 to PointF(0f, 0f),
        270 to PointF(0f, 0f)
    )
    private var watermarkTouchSlop: Int = 0
    private var watermarkDragStartRawX: Float = 0f
    private var watermarkDragStartRawY: Float = 0f
    private var watermarkDragStartTransX: Float = 0f
    private var watermarkDragStartTransY: Float = 0f
    private var watermarkDragMoved: Boolean = false
    private var watermarkDragDegrees: Int = 0
    private var watermarkDragAlignTop: Boolean = false
    private var watermarkDragBaseTransX: Float = 0f
    private var watermarkDragBaseTransY: Float = 0f
    private var watermarkDragMinTransX: Float = 0f
    private var watermarkDragMaxTransX: Float = 0f
    private var watermarkDragMinTransY: Float = 0f
    private var watermarkDragMaxTransY: Float = 0f

    /**
     * 对焦相关
     */
    private var touchDownX: Float = 0f
    private var touchDownY: Float = 0f
    private var lastTouchDownTime: Long = 0L

    /**
     * 定位相关
     */
    private val mainViewModel: MainViewModel by viewModels<MainViewModel>()
    private var hasLocationPermission: Boolean = false

    // 使用高德 LocationHelper 保存最近一次定位结果（含城市与海拔）
    private var currentLocationInfo: LocationHelper.LocationInfo? = null
    private var pendingForceWeatherApplyMode: Int? = null

    /**
     * 视频录制状态
     */
    private var isVideoRecording: Boolean = false
    private var isVideoPaused: Boolean = false
    private var mediaRecorder: MediaRecorder? = null
    private var glVideoWatermarkRecorder: GlVideoWatermarkRecorder? = null
    private var videoRecordingUseRealtimeWatermark: Boolean = false
    private var videoFilePath: String? = null
    private var videoElapsedSeconds: Int = 0
    private var recorderVideoWidth: Int = 0
    private var recorderVideoHeight: Int = 0
    private var hasRetriedVideoConfigOnce: Boolean = false
    private var forceVideoSafeMode: Boolean = false
    private var forceVideoLowSpecMode: Boolean = false
    private var forceVideoRecordOnlyMode: Boolean = false
    @Volatile
    private var isVideoTransitioning: Boolean = false
    private val pendingVideoSegmentPaths = mutableListOf<String>()
    private var pendingVideoFlipAfterSegmentStop: Boolean = false
    private var pendingVideoRestartAfterCameraSwitch: Boolean = false
    private var preserveVideoElapsedSecondsOnNextStart: Boolean = false

    /**
     * 倒计时
     */
    private lateinit var serviceConnector: CountdownServiceConnector

    /**
     * 拍照声音
     */
    private val mediaActionSound = MediaActionSound()

    /**
     * 拍照白色闪屏动画
     */
    private var shutterFlashAnimator: Animator? = null

    /**
     * 视频录制计时
     */
    private val videoTimerHandler = Handler(Looper.getMainLooper())
    private val videoRetryHandler = Handler(Looper.getMainLooper())
    private val videoTimerRunnable = object : Runnable {
        override fun run() {
            if (!isVideoRecording || isVideoPaused) {
                LogUtil.d(
                    TAG,
                    "videoTimerRunnable stop, recording=$isVideoRecording paused=$isVideoPaused"
                )
                return
            }
            videoElapsedSeconds++
            updateVideoDurationText()
            videoTimerHandler.postDelayed(this, 1000L)
        }
    }

    /**
     * 预览旋转角度
     */
    private val fixedPreviewRotationDegrees: Int = 0

    /**
     * 底部模式 Tab 切换时的模糊缓冲
     */
    private var modeTabBlurJob: Job? = null
    private var blurOverlayBitmap: Bitmap? = null
    private var modeTabBlurToken: Int = 0

    /**
     * 拍照方向映射
     */
    private val orientations = SparseIntArray().apply {
        append(Surface.ROTATION_0, 90)
        append(Surface.ROTATION_90, 0)
        append(Surface.ROTATION_180, 270)
        append(Surface.ROTATION_270, 180)
    }

    /**
     * 水印定时刷新
     */
    private val watermarkHandler = Handler(Looper.getMainLooper())
    private val watermarkUpdateRunnable = object : Runnable {
        override fun run() {
            LogUtil.d(TAG, "watermarkUpdateRunnable refreshWatermarkTexts")
            refreshWatermarkTexts()
            watermarkHandler.postDelayed(this, 60_000L)
        }
    }
    private var currentWatermarkMode: Int = 1
    private var currentWatermarkScaleForCapture: Float = 1f
    private var watermarkTimeView: TextView? = null
    private var watermarkDateView: TextView? = null
    private var watermarkWeekView: TextView? = null
    private var watermarkLocationView: TextView? = null
    private var watermarkExtraView: TextView? = null
    private var watermarkWeatherView: TextView? = null
    private var currentWatermarkWeekPrefix: String = ""

    private var currentWatermarkTimeStr: String = ""
    private var currentWatermarkDateStr: String = ""
    private var currentWatermarkWeekStr: String = ""
    private var currentWatermarkLocationStr: String = "暂无定位"
    private var currentWatermarkExtraStr: String = ""
    private var originalBottomPanelMarginBottom: Int = 0
    private var currentBottomPanelColor: Int = android.graphics.Color.WHITE

    /**
     * 记录当前应用的拍照分辨率，用于比对更新
     */
    private var lastAppliedResolution: String? = null

    /**
     * 延时拍摄（照片/视频）相关
     */
    private var currentTimerSeconds: Int = 0
    private var timerCounting: Boolean = false
    private var timerRemainSeconds: Int = 0
    private var timerTargetMode: EnumUtils.ShootMode = EnumUtils.ShootMode.PHOTO
    private var lastShutterClickAtMs: Long = 0L
    private val timerSwitchLegacySizeDp: Int = 26
    private var defaultPhotoTimerIconWidth: Int? = null
    private var defaultPhotoTimerIconHeight: Int? = null
    /**
     * 相册选图 launcher
     */
    private val pickAlbumImageLauncher =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri == null) {
                LogUtil.d(TAG, "pickAlbumImageLauncher uri is null")
                return@registerForActivityResult
            }
            LogUtil.d(TAG, "pickAlbumImageLauncher uri=$uri")
            try {
                val inputStream = contentResolver.openInputStream(uri)
                if (inputStream == null) {
                    Toast.makeText(this, "无法读取图片", Toast.LENGTH_SHORT).show()
                    return@registerForActivityResult
                }
                val bitmap = android.graphics.BitmapFactory.decodeStream(inputStream)
                inputStream.close()
                if (bitmap == null) {
                    Toast.makeText(this, "图片解码失败", Toast.LENGTH_SHORT).show()
                    return@registerForActivityResult
                }
                refreshWatermarkTexts()
                val resultBitmap = addViewsToPhoto(bitmap)
                saveBitmapToGallery(resultBitmap)
                Toast.makeText(this, "已保存带水印图片", Toast.LENGTH_SHORT).show()
            } catch (e: Exception) {
                LogUtil.e(TAG, "pickAlbumImageLauncher exception=${e.message}")
                e.printStackTrace()
                Toast.makeText(this, "处理相册图片失败", Toast.LENGTH_SHORT).show()
            }
        }

    /**
     * 会员充值结果回调 launcher
     */
    private val vipPayLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            LogUtil.d(TAG, "vipPayLauncher resultCode=${result.resultCode}")
            if (result.resultCode == Activity.RESULT_OK) {
                val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                LogUtil.d(TAG, "vipPayLauncher isVip=$isVip")
                if (isVip) {
                    startCamera()
                } else {
                    Toast.makeText(this, "未开通会员，无法拍照", Toast.LENGTH_SHORT).show()
                }
            }
        }

    /**
     * 定位入口会员开通结果回调
     */
    private val vipLocationLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            LogUtil.d(TAG, "vipLocationLauncher resultCode=${result.resultCode}")
            if (result.resultCode == Activity.RESULT_OK) {
                val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                LogUtil.d(TAG, "vipLocationLauncher isVip=$isVip")
                if (isVip) {
                    startActivityExt<ChooseLocationActivity>()
                } else {
                    Toast.makeText(this, "未开通会员，无法修改地点", Toast.LENGTH_SHORT).show()
                }
            }
        }

    /**
     * 初始化数据
     */
    override fun initData() {
        AdManager.showHalfScreenAd("ad_home_half",this)



        LogUtil.d(TAG, "initData")
        // 初始化Service连接器
        serviceConnector = CountdownServiceConnector(this)
        serviceConnector.bindService()

        lifecycleScope.launch {
            DataUtils.Flag.goodInfo = AccountManager.vipGoodsInfo()
            VipGoodsDebugLogger.logGoods(TAG, DataUtils.Flag.goodInfo)
        }

        cameraManager = getSystemService(CAMERA_SERVICE) as CameraManager
        refreshWatermarkTexts()
        applyWatermarkLayoutForMode(currentWatermarkMode)
        handleLaunchModeFromIntent()
    }

    override fun outNavigationBars(): View? {
        return null
    }

    private fun handleLaunchModeFromIntent() {
        val launchMode = intent.getStringExtra(EXTRA_LAUNCH_MODE)?.lowercase() ?: return
        val launchWatermarkMode = intent.getIntExtra(EXTRA_WATERMARK_MODE, -1)
        currentMode = when (launchMode) {
            LAUNCH_MODE_VIDEO -> EnumUtils.ShootMode.VIDEO
            LAUNCH_MODE_STITCH -> EnumUtils.ShootMode.STITCH
            else -> EnumUtils.ShootMode.PHOTO
        }
        if (launchWatermarkMode > 0) {
            applyWatermarkLayoutForMode(launchWatermarkMode)
        }
        LogUtil.d(
            TAG,
            "handleLaunchModeFromIntent launchMode=$launchMode currentMode=$currentMode launchWatermarkMode=$launchWatermarkMode"
        )
        intent.removeExtra(EXTRA_LAUNCH_MODE)
        intent.removeExtra(EXTRA_WATERMARK_MODE)
        updateModeUi()
    }

    /**
     * 初始化页面视图
     */
    override fun initView() {
        originalBottomPanelMarginBottom =
            (binding.bottomPanel.layoutParams as? ViewGroup.MarginLayoutParams)?.bottomMargin ?: 0
        applyBottomPanelInset()
        // 比例切换后允许辅助控件超出预览容器显示，避免被父容器裁剪导致“看不见”
        binding.flPreviewContainer.clipChildren = false
        binding.flPreviewContainer.clipToPadding = false
        binding.cameraPreviewContainer.clipChildren = false
        binding.cameraPreviewContainer.clipToPadding = false
        binding.flWatermark.clipChildren = false
        binding.flWatermark.clipToPadding = false
        // 设置API Key
        val extInfo = AdManager.queryExtInfo("amap_key").orEmpty().trim()
        val cachedKey = MMKVUtils.getString("amap_key").orEmpty().trim()
        val amapKey = when {
            extInfo.isNotEmpty() -> extInfo
            cachedKey.isNotEmpty() -> cachedKey
            else -> LOCAL_AMAP_KEY_FALLBACK
        }
        LogUtil.e("高德key extInfo=$extInfo cached=$cachedKey final=$amapKey")
        if (amapKey.isNotEmpty()) {
            MMKVUtils.put("amap_key", amapKey)
            AMapLocationClient.setApiKey(amapKey)
            MapsInitializer.setApiKey(amapKey)
        } else {
            LogUtil.e(TAG, "initView amap_key is empty, location may fail")
        }

        // 预览水印拖动阈值，避免轻触误触发拖动
        watermarkTouchSlop = ViewConfiguration.get(this).scaledTouchSlop
        LogUtil.d(TAG, "initView watermarkTouchSlop=$watermarkTouchSlop")

        orientationListener = object : OrientationEventListener(this) {
            override fun onOrientationChanged(orientation: Int) {
                if (orientation == ORIENTATION_UNKNOWN) return
                val newDegrees = when {
                    orientation in 45..134 -> 90
                    orientation in 135..224 -> 180
                    orientation in 225..314 -> 270
                    else -> 0
                }
                if (newDegrees != deviceOrientationDegrees) {
                    deviceOrientationDegrees = newDegrees
                    LogUtil.d(
                        TAG,
                        "orientationListener changed raw=$orientation degrees=$deviceOrientationDegrees"
                    )
                    updatePreviewWatermarkPosition(deviceOrientationDegrees)
                }
            }
        }
        if (orientationListener?.canDetectOrientation() == true) {
            orientationListener?.enable()
            LogUtil.d(TAG, "orientationListener enable success")
        } else {
            LogUtil.d(TAG, "orientationListener canDetectOrientation=false")
            orientationListener = null
        }

        updatePreviewWatermarkPosition(deviceOrientationDegrees)

        LogUtil.d(TAG, "initView")
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                handleMainBackAction()
            }
        })
        updateRatioSwitchIconUi()
        initModeTabs()
        checkCameraPermission()
        binding.flPreviewContainer.post {
            applyPreviewRatio()
        }
        updateAlbumPreviewThumbnail()
        initMiniWatermarkFromSettings()
    }

    /**
     * 订阅数据变更
     */
    override fun observeData() {
        LogUtil.d(TAG, "observeData")
        // 订阅天气数据变化，仅在已开启定位权限时更新水印中的天气文案，并缓存天气信息
        mainViewModel.weatherDayList.observe(this) { list ->
            LogUtil.d(TAG, "observeData weatherDayList size=${list?.size}")
            if (list.isNullOrEmpty()) {
                return@observe
            }
            if (!hasLocationPermission) {
                LogUtil.d(
                    TAG,
                    "observeData ignore weather update because location permission is false"
                )
                return@observe
            }
            // 取当天的天气数据
            val today = list.first()
            // 使用工具方法将天气类型编码解析为中文天气描述
            val dayWeatherCode = today.daytimeWeather.value
            val nightWeatherCode = today.eveningWeather.value
            val dayWeather = dayWeatherCode.apiTypeToTennkiStr()
            val nightWeather = nightWeatherCode.apiTypeToTennkiStr()
            val weatherText =
                if (dayWeather.isNotBlank() && nightWeather.isNotBlank() && dayWeather != nightWeather) {
                    "${dayWeather}转${nightWeather}"
                } else {
                    if (dayWeather.isNotBlank()) dayWeather else nightWeather
                }
            // 日均地表温度取整作为展示温度
            val temp = today.surfaceTemperature.avg.toInt()
            val extraText = if (weatherText.isNotBlank()) {
                "${weatherText} ${temp}℃"
            } else {
                "${temp}℃"
            }

            // 解析风速和风向，生成“东南风3级”格式风速文案
            val windAvg = today.windSpeed.avg
            val windLevel = speedToWindLevel(windAvg.speed)
            val windDirectionText = getWindDirectionText(windAvg.direction)
            val windText = "${windDirectionText}风${windLevel}级"

            // 湿度转为百分比展示（接口可能返回 0~1 或 0~100）
            val humidityAvg = today.humidity.avg
            val humidityPercent = if (humidityAvg <= 1.0) {
                (humidityAvg * 100).roundToInt()
            } else {
                humidityAvg.roundToInt()
            }
            val humidityText = "${humidityPercent}%"

            // 组装 WeatherInfo 并保存到本地 SP（MMKV）
            val weatherInfo = WeatherInfo(
                weather = weatherText,
                temperature = "${temp}℃",
                wind = windText,
                humidity = humidityText,
                airValue = toAirQualityLabel(today.airQuality)
            )
            val weatherJson = GsonTools.toJson(weatherInfo)
            MMKVUtils.put(SpContent.WEATHER_INFO, weatherJson)
            LogUtil.d(TAG, "observeData save WEATHER_INFO json=$weatherJson")

            // 主界面水印天气展示优先使用编辑页保存的 weather；没有保存时才跟随定位接口更新
            val savedWeatherOverride =
                loadSimpleMarkEntryForMode(currentWatermarkMode)?.weather?.takeIf { it.isNotBlank() }
            val forceApply = pendingForceWeatherApplyMode == currentWatermarkMode
            if (savedWeatherOverride.isNullOrBlank() || forceApply) {
                currentWatermarkExtraStr = extraText
                applyWeatherTextToCurrentWatermarkLayout(currentWatermarkMode, extraText)
                pendingForceWeatherApplyMode = null
                LogUtil.d(
                    TAG,
                    "observeData apply api weather to watermark mode=$currentWatermarkMode text=$extraText forceApply=$forceApply"
                )
            } else {
                LogUtil.d(
                    TAG,
                    "observeData skip api weather update because savedWeatherOverride=$savedWeatherOverride mode=$currentWatermarkMode"
                )
            }
        }
    }

    override fun setListeners() {
        LogUtil.d(TAG, "setListeners")

        //相机设置
        setupCameraSettingModule()
        //相册
        setupAlbumModule()
        //拍照
        setupPhotoModule()
        //视频
        setupVideoModule()
        //边拍边拼
        setupStitchModule()
        //水印
        setupWatermarkModule()
        //定位
        setupLocationModule()
        setupPreviewTouchModule()

        // 监听预览容器尺寸变化，确保水印和预览比例始终正确对齐底部
        binding.flPreviewContainer.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (left != oldLeft || top != oldTop || right != oldRight || bottom != oldBottom) {
                val newW = right - left
                val newH = bottom - top
                LogUtil.d(TAG, "flPreviewContainer layout changed: ${newW}x${newH}")
                applyPreviewRatio()
            }
        }
    }

    private fun setupCameraSettingModule() {
        binding.apply {
            ivMine.setDebounceClickListener {
                handleMainBackAction()
            }
            tvRatio11.setOnClickListener {
                LogUtil.d(TAG, "click tv_ratio_11 currentPreviewRatio=$currentPreviewRatio")
                if (isVideoRecording) {
                    Toast.makeText(this@MainActivity, "录制中不可切换比例", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                switchPreviewRatio()
            }
            tvZoomRatio.setOnTouchListener { _, event ->
                handleZoomRatioButtonTouch(event)
            }
            tvZoom1x.setOnClickListener {
                LogUtil.d(TAG, "click tvZoom1x")
                applyZoom(1f)
            }
            tvZoom2x.setOnClickListener {
                LogUtil.d(TAG, "click tvZoom2x")
                applyZoom(2f)
            }
            tvZoom10x.setOnClickListener {
                LogUtil.d(TAG, "click tvZoom10x")
                applyZoom(10f)
            }
            ivFlash.setOnClickListener {
                LogUtil.d(TAG, "click ivFlash currentFlashMode=$currentFlashMode")
                toggleFlash()
            }
            val openLocationEntry: () -> Unit = {
                LogUtil.d(TAG, "click ivLocationEntry")
                if (AdManager.isReviewMode()) {
                    startActivityExt<ChooseLocationActivity>()
                } else {
                    val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                    LogUtil.d(TAG, "click ivLocationEntry reviewMode=false isVip=$isVip")
                    if (isVip) {
                        startActivityExt<ChooseLocationActivity>()
                    } else {
                        val intent = Intent(this@MainActivity, VipShowActivity::class.java).apply {
                            putExtra("vip_from", 0)
                        }
                        vipLocationLauncher.launch(intent)
                    }
                }
            }
            llLocationEntry.apply {
                isClickable = true
                isFocusable = true
                isEnabled = true
                bringToFront()
                setOnClickListener { openLocationEntry() }
                setOnTouchListener(null)
            }
            ivLocationEntry.apply {
                isClickable = true
                isFocusable = true
                isEnabled = true
                setOnClickListener { openLocationEntry() }
            }
            tvLocationEntryLabel.apply {
                isClickable = true
                isFocusable = true
                isEnabled = true
                setOnClickListener { openLocationEntry() }
            }
            itemFlashOff.setOnClickListener {
                applyFlashMode(EnumUtils.FlashMode.OFF, fromUser = true)
            }
            itemFlashAuto.setOnClickListener {
                applyFlashMode(EnumUtils.FlashMode.AUTO, fromUser = true)
            }
            itemFlashOn.setOnClickListener {
                applyFlashMode(EnumUtils.FlashMode.ON, fromUser = true)
            }
            itemFlashAlways.setOnClickListener {
                applyFlashMode(EnumUtils.FlashMode.ALWAYS, fromUser = true)
            }
            rlMini.setOnClickListener {
                LogUtil.d(TAG, "click rlMini show mini watermark popup")
                XPopup.Builder(this@MainActivity)
                    .isDestroyOnDismiss(true)
                    .asCustom(
                        WatermarkMiniPop(
                            this@MainActivity
                        ) {
                            LogUtil.d(TAG, "WatermarkMiniPop onConfigChanged callback")
                            initMiniWatermarkFromSettings()
                        }
                    )
                    .show()
            }
            btnRequestCameraPermission.setOnClickListener {
                LogUtil.d(TAG, "click btnRequestCameraPermission")
                requestCameraPermission()
            }
            textureView.setOnClickListener {
                if (flashModeMenuContainer.visibility == View.VISIBLE) {
                    flashModeMenuContainer.visibility = View.GONE
                }
            }
        }
    }

    private fun setupAlbumModule() {
        binding.tvPhotoAlbum.setOnClickListener {
            LogUtil.d(
                TAG,
                "click tvPhotoAlbum currentMode=$currentMode stitchShotCount=$stitchShotCount"
            )
            if (currentMode == EnumUtils.ShootMode.STITCH && stitchShotCount > 0) {
                LogUtil.d(TAG, "click tvPhotoAlbum in STITCH mode, do undoLastStitchShot")
                undoLastStitchShot()
                return@setOnClickListener
            }
            confirmExitUnsavedVideoIfNeeded("open_album") {
                if (PermissionUtils.isGrantedPermission(
                        this,
                        PermissionUtils.PermissionType.READ_MEDIA_IMAGES
                    )
                ) {
                    startActivityExt<SelectImageActivity>()
                } else {
                    CenterPermissionStatementPopup(this, R.layout.pop_permission_pop).apply {
                        setOnConfirmClickListener {
                            PermissionUtils.requestReadMediaImagesPermission(this@MainActivity) { isApply ->
                                if (isApply) {
                                    startActivityExt<SelectImageActivity>()
                                } else {
                                    "未获得相册读取权限，无法加载图片".toast()
                                }
                            }
                        }
                    }.quickShow(this)
                }
            }
        }
    }

    override fun onBackPressed() {
        handleMainBackAction()
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode == KeyEvent.KEYCODE_BACK) {
            handleMainBackAction()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    private fun handleMainBackAction() {
        if (currentMode == EnumUtils.ShootMode.STITCH && stitchCapturedBitmaps.isNotEmpty()) {
            LogUtil.d(TAG, "handleMainBackAction intercept in STITCH mode, show exit confirm")
            showStitchExitConfirm()
            return
        }
        confirmExitUnsavedVideoIfNeeded("system_back") {
            finish()
        }
    }

    private fun setupPhotoModule() {
        binding.vShutter.setOnClickListener {
            val now = SystemClock.elapsedRealtime()
            if (now - lastShutterClickAtMs < SHUTTER_CLICK_DEBOUNCE_MS) {
                LogUtil.d(TAG, "click vShutter ignored by debounce")
                return@setOnClickListener
            }
            lastShutterClickAtMs = now
            playShutterPressFeedback()
            LogUtil.d(
                TAG,
                "click vShutter hasCameraPermission=$hasCameraPermission cameraReady=$cameraReady currentMode=$currentMode timer=$currentTimerSeconds"
            )
            // TEST PATH: 测试阶段直接放行拍摄，不走会员拦截
            if (BYPASS_SHUTTER_VIP_FOR_TEST) {
                LogUtil.d(TAG, "click vShutter bypass vip interception for test")
                startCamera()
                return@setOnClickListener
            }
            if (AdManager.isReviewMode()) {
                startCamera()
            } else {
                // 非审核模式下，仅会员可以拍照，未开通会员先跳转会员中心
                val isVip = VipHelper.isValidVip() || VipHelper.isPerpetualVip()
                LogUtil.d(TAG, "click vShutter reviewMode=false isVip=$isVip")
                if (isVip) {
                    startCamera()
                } else {
                    LogUtil.d(TAG, "click vShutter not vip, launch VipShowActivity for result")
                    val intent = Intent(this@MainActivity, VipShowActivity::class.java).apply {
                        putExtra("vip_from", 0)
                    }
                    vipPayLauncher.launch(intent)
                }
            }
        }
        binding.tvModePhoto.setOnClickListener {
            confirmExitUnsavedVideoIfNeeded("switch_mode_photo") {
                LogUtil.d(TAG, "switch mode PHOTO")
                cancelTimerCountDown(reason = "switch mode PHOTO")
                if (currentMode != EnumUtils.ShootMode.PHOTO) {
                    startModeTabBlurBuffer()
                }
                currentMode = EnumUtils.ShootMode.PHOTO
                binding.tvRatio11.visibility = View.VISIBLE
                updateModeUi()
            }
        }
        binding.tvPhotoFlip.setOnClickListener {
            LogUtil.d(TAG, "click tvPhotoFlip isFrontCamera=$isFrontCamera")
            switchCamera()
        }
        binding.tvPhotoTimer.setOnClickListener {
            LogUtil.d(
                TAG,
                "click tvPhotoTimer currentMode=$currentMode currentTimerSeconds=$currentTimerSeconds"
            )
            if (currentMode == EnumUtils.ShootMode.STITCH) {
                if (stitchShotCount <= 0) {
                    LogUtil.d(TAG, "click tvPhotoTimer in STITCH mode with no shot, switch timer")
                    switchTimerSeconds()
                } else {
                    completeStitchManually()
                }
            } else {
                switchTimerSeconds()
            }
        }
    }

    private fun startCamera() {
        if (!hasCameraPermission) {
            requestCameraPermission()
        } else if (!cameraReady || cameraDevice == null) {
            Toast.makeText(this, "相机未初始化", Toast.LENGTH_SHORT).show()
        } else {
            when (currentMode) {
                EnumUtils.ShootMode.PHOTO -> {
                    LogUtil.d(TAG, "拍照模式点击快门")
                    handlePhotoShutterClick()
                }

                EnumUtils.ShootMode.VIDEO -> {
                    LogUtil.d(TAG, "视频模式点击快门 isVideoRecording=$isVideoRecording")
                    if (!isVideoRecording) {
                        if (timerCounting) {
                            LogUtil.d(TAG, "视频模式快门点击，但倒计时中，忽略")
                        } else if (currentTimerSeconds > 0) {
                            startTimerCountDown(targetMode = EnumUtils.ShootMode.VIDEO)
                        } else {
                            binding.tvTimerCountdown.visibility = View.GONE
                            startVideoRecording()
                        }
                    } else {
                        stopVideoRecording()
                    }
                }

                EnumUtils.ShootMode.STITCH -> {
                    LogUtil.d(TAG, "边拍边拼模式点击快门")
                    handleStitchShutterClick()
                }
            }
        }
    }

    private fun setupVideoModule() {
        binding.tvModeVideo.setOnClickListener {
            confirmExitUnsavedVideoIfNeeded("switch_mode_video") {
                AdManager.showHalfScreenAd("ad_change_video_half", this)
                LogUtil.d(TAG, "switch mode VIDEO")
                cancelTimerCountDown(reason = "switch mode VIDEO")
                if (currentMode != EnumUtils.ShootMode.VIDEO) {
                    startModeTabBlurBuffer()
                }
                currentMode = EnumUtils.ShootMode.VIDEO
                updateModeUi()
            }
        }
        binding.llVideoRecord.setOnClickListener {
            LogUtil.d(TAG, "click llVideoRecord isVideoRecording=$isVideoRecording")
            if (isVideoRecording) {
                stopVideoRecording()
            }
        }
        binding.llVideoPause.setOnClickListener {
            LogUtil.d(TAG, "click llVideoPause isVideoRecording=$isVideoRecording")
            pauseOrResumeVideoRecording()
        }
        binding.llVideoFlip.setOnClickListener {
            LogUtil.d(TAG, "click llVideoFlip isFrontCamera=$isFrontCamera isVideoRecording=$isVideoRecording")
            if (isVideoRecording) {
                handleVideoFlipDuringRecording()
            } else {
                switchCamera()
            }
        }
    }

    private fun playShutterPressFeedback() {
        binding.vShutter.animate().cancel()
        binding.vShutter.animate()
            .scaleX(0.92f)
            .scaleY(0.92f)
            .setDuration(70L)
            .withEndAction {
                binding.vShutter.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(110L)
                    .start()
            }
            .start()
    }

    private fun setupStitchModule() {
        val queryExtInfo = AdManager.queryExtInfo("amap_key")
        LogUtil.d("queryExtInfo", "$queryExtInfo")

        binding.tvModeStitch.setOnClickListener {
            confirmExitUnsavedVideoIfNeeded("switch_mode_stitch") {
                AdManager.showHalfScreenAd("ad_change_other_half", this)
                LogUtil.d(TAG, "switch mode STITCH")
                cancelTimerCountDown(reason = "switch mode STITCH")
                if (currentMode != EnumUtils.ShootMode.STITCH) {
                    startModeTabBlurBuffer()
                }
                currentMode = EnumUtils.ShootMode.STITCH
                binding.tvRatio11.visibility = View.VISIBLE
                updateModeUi()
            }
        }
        val showStitchLayoutPopup: () -> Unit = {
            LogUtil.d(
                TAG,
                "click ivMoban currentPattern=$currentStitchLayoutPattern stitchMaxCount=$stitchMaxCount"
            )
            val currentColumns = when (currentStitchLayoutPattern) {
                EnumUtils.StitchLayoutPattern.SINGLE -> 1
                EnumUtils.StitchLayoutPattern.DOUBLE -> 2
                EnumUtils.StitchLayoutPattern.TRIPLE -> 3
                EnumUtils.StitchLayoutPattern.QUAD -> 4
            }
            val popup = PaiBanPop(
                this,
                onLayoutSelected = { columns ->
                    LogUtil.d(TAG, "PaiBanPop onLayoutSelected columns=$columns")
                    val pattern = when (columns) {
                        1 -> EnumUtils.StitchLayoutPattern.SINGLE
                        2 -> EnumUtils.StitchLayoutPattern.DOUBLE
                        3 -> EnumUtils.StitchLayoutPattern.TRIPLE
                        4 -> EnumUtils.StitchLayoutPattern.QUAD
                        else -> EnumUtils.StitchLayoutPattern.SINGLE
                    }
                    updateStitchLayoutPatternSelection(pattern)
                },
                onAutoCountChanged = { count ->
                    LogUtil.d(TAG, "PaiBanPop onAutoCountChanged count=$count")
                    stitchMaxCount = count
                    updateStitchAutoCount()
                    updateStitchPreviewIndicator()
                    updateStitchCompleteState()
                },
                initialColumns = currentColumns,
                initialAutoCount = stitchMaxCount,
                alreadyShotCount = stitchShotCount
            )
            XPopup.Builder(this)
                .dismissOnTouchOutside(true)
                .asCustom(popup)
                .show()
        }
        // 边拍边拼 4:3 下排版样式区域会与定位入口发生重叠，重叠区域统一转发给定位入口。
        binding.ivMoban.setOnClickListener(null)
        var redirectMobanTouchToLocation = false
        val mobanTouchRedirectListener = View.OnTouchListener { _, event ->
            val locationEntryRect = getLocationEntryTouchRectForOverlayRedirect()
            val touchInLocationEntry =
                locationEntryRect?.contains(event.rawX.toInt(), event.rawY.toInt()) == true
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    redirectMobanTouchToLocation = touchInLocationEntry
                    redirectMobanTouchToLocation
                }
                MotionEvent.ACTION_MOVE -> {
                    redirectMobanTouchToLocation
                }
                MotionEvent.ACTION_UP -> {
                    if (redirectMobanTouchToLocation) {
                        redirectMobanTouchToLocation = false
                        binding.tvLocationEntryLabel.performClick()
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_CANCEL -> {
                    val handled = redirectMobanTouchToLocation
                    redirectMobanTouchToLocation = false
                    handled
                }
                else -> false
            }
        }
        binding.ivMoban.setOnTouchListener(mobanTouchRedirectListener)
        binding.ivMobanIcon.setOnTouchListener(mobanTouchRedirectListener)
        binding.ivMobanIcon.setOnClickListener {
            showStitchLayoutPopup()
        }
        binding.tvStitchExit.setOnClickListener {
            LogUtil.d(TAG, "click tvStitchExit")
            showStitchExitConfirm()
        }
    }

    private fun startModeTabBlurBuffer(durationMs: Long = 1000L) {
        if (!hasCameraPermission || binding.cameraPreviewContainer.visibility != View.VISIBLE) {
            LogUtil.d(
                TAG,
                "startModeTabBlurBuffer skip hasCameraPermission=$hasCameraPermission cameraPreviewVisible=${binding.cameraPreviewContainer.visibility}"
            )
            return
        }
        if (binding.cameraPreviewContainer.width <= 0 || binding.cameraPreviewContainer.height <= 0) {
            LogUtil.d(
                TAG,
                "startModeTabBlurBuffer skip invalid preview size w=${binding.cameraPreviewContainer.width} h=${binding.cameraPreviewContainer.height}"
            )
            return
        }

        modeTabBlurJob?.cancel()
        val token = ++modeTabBlurToken
        modeTabBlurJob = lifecycleScope.launch {
            val snapshot = capturePreviewBitmapForBlur(maxSide = 420)
            val blurCandidate =
                if (snapshot != null && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
                    try {
                        snapshot.copy(Bitmap.Config.ARGB_8888, true)
                    } catch (e: Exception) {
                        null
                    }
                } else {
                    null
                }

            if (token != modeTabBlurToken) {
                snapshot?.recycle()
                blurCandidate?.recycle()
                return@launch
            }

            showPreviewBlurOverlay(
                bitmap = snapshot,
                useRenderEffect = snapshot != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
            )

            val hideJob = launch {
                delay(durationMs)
                if (token == modeTabBlurToken) {
                    hidePreviewBlurOverlay()
                }
            }

            if (blurCandidate != null) {
                try {
                    withContext(Dispatchers.Default) {
                        stackBlurInPlace(blurCandidate, radius = 14)
                    }
                    if (token == modeTabBlurToken && hideJob.isActive) {
                        showPreviewBlurOverlay(bitmap = blurCandidate, useRenderEffect = false)
                    } else {
                        blurCandidate.recycle()
                    }
                } catch (e: Exception) {
                    LogUtil.e(TAG, "startModeTabBlurBuffer blur exception=${e.message}")
                    blurCandidate.recycle()
                }
            }

            hideJob.join()
        }
    }

    private fun showPreviewBlurOverlay(bitmap: Bitmap?, useRenderEffect: Boolean) {
        setBlurOverlayBitmap(bitmap)
        binding.ivPreviewBlurOverlay.visibility = View.VISIBLE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val effect = if (useRenderEffect) {
                android.graphics.RenderEffect.createBlurEffect(
                    24f,
                    24f,
                    Shader.TileMode.CLAMP
                )
            } else {
                null
            }
            binding.ivPreviewBlurOverlay.setRenderEffect(effect)
        }
    }

    private fun hidePreviewBlurOverlay() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            binding.ivPreviewBlurOverlay.setRenderEffect(null)
        }
        binding.ivPreviewBlurOverlay.visibility = View.GONE
        setBlurOverlayBitmap(null)
    }

    private fun setBlurOverlayBitmap(bitmap: Bitmap?) {
        if (bitmap === blurOverlayBitmap) {
            return
        }
        val old = blurOverlayBitmap
        blurOverlayBitmap = bitmap
        binding.ivPreviewBlurOverlay.setImageBitmap(bitmap)
        if (old != null && old !== bitmap && !old.isRecycled) {
            try {
                old.recycle()
            } catch (_: Exception) {
                // ignore
            }
        }
    }

    private fun capturePreviewBitmapForBlur(maxSide: Int): Bitmap? {
        // Only capture the camera preview itself (TextureView) so mode switching blur won't blur watermark.
        val view = binding.textureView
        val viewWidth = view.width
        val viewHeight = view.height
        if (viewWidth <= 0 || viewHeight <= 0) {
            return null
        }
        val maxDim = max(viewWidth, viewHeight)
        val scale = if (maxDim > maxSide) {
            maxSide.toFloat() / maxDim.toFloat()
        } else {
            1f
        }
        val targetW = max(1, (viewWidth * scale).roundToInt())
        val targetH = max(1, (viewHeight * scale).roundToInt())
        return try {
            val bitmap = try {
                view.getBitmap(targetW, targetH)
            } catch (_: Exception) {
                null
            }
            bitmap ?: run {
                // Fallback: draw TextureView into a scaled Canvas.
                val fallback = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(fallback)
                canvas.scale(scale, scale)
                view.draw(canvas)
                fallback
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "capturePreviewBitmapForBlur exception=${e.message}")
            null
        }
    }

    private fun captureCurrentPreviewBitmapExact(): Bitmap? {
        val view = binding.textureView
        val targetW = binding.cameraPreviewContainer.width.takeIf { it > 0 }
            ?: view.width.takeIf { it > 0 }
            ?: return null
        val targetH = binding.cameraPreviewContainer.height.takeIf { it > 0 }
            ?: view.height.takeIf { it > 0 }
            ?: return null
        return try {
            view.getBitmap(targetW, targetH)
        } catch (e: Exception) {
            LogUtil.e(TAG, "captureCurrentPreviewBitmapExact exception=${e.message}")
            null
        }
    }

    @Synchronized
    private fun replacePendingCapturedPreviewBitmap(bitmap: Bitmap?) {
        if (pendingCapturedPreviewBitmap === bitmap) {
            return
        }
        try {
            pendingCapturedPreviewBitmap?.takeIf { it != bitmap && !it.isRecycled }?.recycle()
        } catch (_: Exception) {
        }
        pendingCapturedPreviewBitmap = bitmap
    }

    @Synchronized
    private fun consumePendingCapturedPreviewBitmap(): Bitmap? {
        val bitmap = pendingCapturedPreviewBitmap
        pendingCapturedPreviewBitmap = null
        return bitmap
    }

    private fun stackBlurInPlace(bitmap: Bitmap, radius: Int) {
        if (radius < 1) {
            return
        }
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return
        }

        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

        val wm = width - 1
        val hm = height - 1
        val wh = width * height
        val div = radius + radius + 1

        val r = IntArray(wh)
        val g = IntArray(wh)
        val b = IntArray(wh)
        val vmin = IntArray(max(width, height))

        var divsum = (div + 1) shr 1
        divsum *= divsum
        val dv = IntArray(256 * divsum)
        for (i in dv.indices) {
            dv[i] = i / divsum
        }

        val stack = Array(div) { IntArray(3) }
        val r1 = radius + 1

        var yi = 0
        var yw = 0

        for (y in 0 until height) {
            var rinsum = 0
            var ginsum = 0
            var binsum = 0
            var routsum = 0
            var goutsum = 0
            var boutsum = 0
            var rsum = 0
            var gsum = 0
            var bsum = 0

            for (i in -radius..radius) {
                val p = pixels[yi + min(wm, max(i, 0))]
                val sir = stack[i + radius]
                sir[0] = (p shr 16) and 0xFF
                sir[1] = (p shr 8) and 0xFF
                sir[2] = p and 0xFF
                val rbs = r1 - abs(i)
                rsum += sir[0] * rbs
                gsum += sir[1] * rbs
                bsum += sir[2] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
            }

            var stackPointer = radius
            for (x in 0 until width) {
                r[yi] = dv[rsum]
                g[yi] = dv[gsum]
                b[yi] = dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                val stackStart = stackPointer - radius + div
                val sir = stack[stackStart % div]

                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (y == 0) {
                    vmin[x] = min(x + r1, wm)
                }
                val p = pixels[yw + vmin[x]]
                sir[0] = (p shr 16) and 0xFF
                sir[1] = (p shr 8) and 0xFF
                sir[2] = p and 0xFF

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackPointer = (stackPointer + 1) % div
                val sirNext = stack[stackPointer]

                routsum += sirNext[0]
                goutsum += sirNext[1]
                boutsum += sirNext[2]

                rinsum -= sirNext[0]
                ginsum -= sirNext[1]
                binsum -= sirNext[2]

                yi++
            }
            yw += width
        }

        for (x in 0 until width) {
            var rinsum = 0
            var ginsum = 0
            var binsum = 0
            var routsum = 0
            var goutsum = 0
            var boutsum = 0
            var rsum = 0
            var gsum = 0
            var bsum = 0

            var yp = -radius * width
            for (i in -radius..radius) {
                val yi2 = max(0, yp) + x
                val sir = stack[i + radius]
                sir[0] = r[yi2]
                sir[1] = g[yi2]
                sir[2] = b[yi2]
                val rbs = r1 - abs(i)
                rsum += r[yi2] * rbs
                gsum += g[yi2] * rbs
                bsum += b[yi2] * rbs
                if (i > 0) {
                    rinsum += sir[0]
                    ginsum += sir[1]
                    binsum += sir[2]
                } else {
                    routsum += sir[0]
                    goutsum += sir[1]
                    boutsum += sir[2]
                }
                if (i < hm) {
                    yp += width
                }
            }

            var yi3 = x
            var stackPointer = radius
            for (y in 0 until height) {
                val alpha = pixels[yi3] and -0x1000000
                pixels[yi3] = alpha or (dv[rsum] shl 16) or (dv[gsum] shl 8) or dv[bsum]

                rsum -= routsum
                gsum -= goutsum
                bsum -= boutsum

                val stackStart = stackPointer - radius + div
                val sir = stack[stackStart % div]

                routsum -= sir[0]
                goutsum -= sir[1]
                boutsum -= sir[2]

                if (x == 0) {
                    vmin[y] = min(y + r1, hm) * width
                }
                val p = x + vmin[y]
                sir[0] = r[p]
                sir[1] = g[p]
                sir[2] = b[p]

                rinsum += sir[0]
                ginsum += sir[1]
                binsum += sir[2]

                rsum += rinsum
                gsum += ginsum
                bsum += binsum

                stackPointer = (stackPointer + 1) % div
                val sirNext = stack[stackPointer]

                routsum += sirNext[0]
                goutsum += sirNext[1]
                boutsum += sirNext[2]

                rinsum -= sirNext[0]
                ginsum -= sirNext[1]
                binsum -= sirNext[2]

                yi3 += width
            }
        }

        bitmap.setPixels(pixels, 0, width, 0, 0, width, height)
    }

    private fun setupWatermarkModule() {
        binding.tvPhotoWatermark.setDebounceClickListener {
            LogUtil.d(TAG, "click tvPhotoWatermark")
            showWatermarkListPopup()
        }
        binding.flWatermark.setOnTouchListener { _, event ->
            if (binding.flWatermark.visibility != View.VISIBLE) {
                return@setOnTouchListener false
            }
            val watermarkView = binding.llWatermarkContent
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    // 只有点到具体水印内容区域才响应拖拽/弹窗，避免整层 flWatermark 拦截预览触摸（变焦/对焦等）
                    val followRotation = !isWatermarkFixedDirection()
                    val degreesForLayout = if (followRotation) deviceOrientationDegrees else 0
                    val normalizedDegrees = normalizeWatermarkDegrees(degreesForLayout)
                    val rotation = if (followRotation) {
                        when (normalizedDegrees) {
                            90 -> -90f
                            180 -> 180f
                            270 -> 90f
                            else -> 0f
                        }
                    } else {
                        0f
                    }
                    val density = resources.displayMetrics.density
                    val viewWidth = watermarkView.width.toFloat()
                    val viewHeight = watermarkView.height.toFloat()
                    if (viewWidth <= 0f || viewHeight <= 0f) {
                        return@setOnTouchListener false
                    }
                    val transformedBounds = calculateTransformedBounds(
                        width = viewWidth,
                        height = viewHeight,
                        scaleX = watermarkView.scaleX,
                        scaleY = watermarkView.scaleY,
                        rotationDegrees = rotation,
                        pivotX = watermarkView.pivotX,
                        pivotY = watermarkView.pivotY
                    )
                    val hitPadding = 8f * density
                    val hitRect = RectF(
                        watermarkView.x + transformedBounds.left - hitPadding,
                        watermarkView.y + transformedBounds.top - hitPadding,
                        watermarkView.x + transformedBounds.right + hitPadding,
                        watermarkView.y + transformedBounds.bottom + hitPadding
                    )
                    if (!hitRect.contains(event.x, event.y)) {
                        LogUtil.d(TAG, "watermark down outside content, pass through x=${event.x} y=${event.y} rect=$hitRect")
                        return@setOnTouchListener false
                    }

                    watermarkDragMoved = false
                    watermarkDragStartRawX = event.rawX
                    watermarkDragStartRawY = event.rawY
                    watermarkDragStartTransX = watermarkView.translationX
                    watermarkDragStartTransY = watermarkView.translationY

                    watermarkDragDegrees = normalizedDegrees
                    val parentWidth = binding.flWatermark.width.toFloat()
                    val parentHeight = binding.flWatermark.height.toFloat()
                    if (parentWidth <= 0f || parentHeight <= 0f || viewWidth <= 0f || viewHeight <= 0f) {
                        LogUtil.d(TAG, "watermark drag down skip: invalid size")
                        return@setOnTouchListener true
                    }

                    val alignLeft = normalizedDegrees == 0 || normalizedDegrees == 270
                    val alignTop = normalizedDegrees == 180 || normalizedDegrees == 270
                    watermarkDragAlignTop = alignTop

                    val margin = watermarkMarginDp * density
                    val adjustDp =
                        watermarkAdjustDp[normalizedDegrees] ?: watermarkAdjustDp[0] ?: PointF(0f, 0f)
                    val adjustX = adjustDp.x * density
                    val adjustY = adjustDp.y * density

                    val desiredLeft = margin
                    val desiredRight = parentWidth - margin
                    val desiredTop = margin
                    val desiredBottom = parentHeight - margin

                    watermarkDragMinTransX = desiredLeft - transformedBounds.left + adjustX
                    watermarkDragMaxTransX = desiredRight - transformedBounds.right + adjustX
                    watermarkDragMinTransY = desiredTop - transformedBounds.top + adjustY
                    watermarkDragMaxTransY = desiredBottom - transformedBounds.bottom + adjustY

                    watermarkDragBaseTransX =
                        if (alignLeft) watermarkDragMinTransX else watermarkDragMaxTransX
                    watermarkDragBaseTransY =
                        if (alignTop) watermarkDragMinTransY else watermarkDragMaxTransY

                    LogUtil.d(
                        TAG,
                        "watermark drag down degrees=$normalizedDegrees alignLeft=$alignLeft alignTop=$alignTop " +
                                "base=(${watermarkDragBaseTransX},${watermarkDragBaseTransY}) " +
                                "rangeX=(${watermarkDragMinTransX},${watermarkDragMaxTransX}) " +
                                "rangeY=(${watermarkDragMinTransY},${watermarkDragMaxTransY})"
                    )
                    return@setOnTouchListener true
                }

                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - watermarkDragStartRawX
                    val dy = event.rawY - watermarkDragStartRawY
                    if (!watermarkDragMoved) {
                        val distance = sqrt(dx * dx + dy * dy)
                        if (distance > watermarkTouchSlop) {
                            watermarkDragMoved = true
                            LogUtil.d(
                                TAG,
                                "watermark drag start degrees=$watermarkDragDegrees slop=$watermarkTouchSlop distance=$distance"
                            )
                        }
                    }
                    val targetX = (watermarkDragStartTransX + dx)
                        .coerceIn(watermarkDragMinTransX, watermarkDragMaxTransX)
                    val targetY = (watermarkDragStartTransY + dy)
                        .coerceIn(watermarkDragMinTransY, watermarkDragMaxTransY)
                    watermarkView.translationX = targetX
                    watermarkView.translationY = targetY
                    return@setOnTouchListener true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    if (watermarkDragMoved) {
                        val density = resources.displayMetrics.density
                        val offsetXdp =
                            ((watermarkView.translationX - watermarkDragBaseTransX) / density).roundToInt()
                        val offsetYdp =
                            ((watermarkView.translationY - watermarkDragBaseTransY) / density).roundToInt()
                        saveWatermarkOffsetDp(watermarkDragDegrees, offsetXdp, offsetYdp)
                        LogUtil.d(
                            TAG,
                            "watermark drag save degrees=$watermarkDragDegrees offsetDp=($offsetXdp,$offsetYdp) " +
                                    "trans=(${watermarkView.translationX},${watermarkView.translationY})"
                        )
                    } else if (event.actionMasked == MotionEvent.ACTION_UP) {
                        LogUtil.d(TAG, "watermark tap open edit mode=$currentWatermarkMode")
                        openWatermarkEditForMode(currentWatermarkMode)
                    } else {
                        LogUtil.d(TAG, "watermark tap canceled")
                    }
                    return@setOnTouchListener true
                }

                else -> return@setOnTouchListener false
            }
        }
    }

    private fun openWatermarkEditForMode(mode: Int) {
        if (mode <= 0) {
            LogUtil.d(TAG, "openWatermarkEditForMode skip invalid mode=$mode")
            return
        }

        val intent = when {
            // Common & checkin -> UpdateWatermarkActivity
            mode in 1..14 -> {
                Intent(this, UpdateWatermarkActivity::class.java).apply {
                    putExtra(UpdateWatermarkActivity.EXTRA_WATERMARK_MODE, mode)
                }
            }
            // Project -> UpdateWatermark1Activity
            mode in 15..20 -> {
                Intent(this, UpdateWatermark1Activity::class.java).apply {
                    putExtra(UpdateWatermark1Activity.EXTRA_WATERMARK_MODE, mode)
                }
            }
            // Property -> choose editor by template
            mode in 21..26 -> {
                val templateIndex = mode - 20
                when (templateIndex) {
                    // Template 1-2 -> UpdateWatermark2Activity
                    1, 2 -> {
                        Intent(this, UpdateWatermark2Activity::class.java).apply {
                            putExtra(UpdateWatermark2Activity.EXTRA_WATERMARK_MODE, mode)
                        }
                    }
                    // Template 3 -> UpdateWatermark3Activity
                    3 -> {
                        Intent(this, UpdateWatermark3Activity::class.java).apply {
                            putExtra(UpdateWatermark3Activity.EXTRA_WATERMARK_MODE, mode)
                        }
                    }
                    // Template 4 -> UpdateWatermark4Activity
                    4 -> {
                        Intent(this, UpdateWatermark4Activity::class.java).apply {
                            putExtra(UpdateWatermark4Activity.EXTRA_WATERMARK_MODE, mode)
                        }
                    }
                    // Template 5 -> UpdateWatermark42Activity
                    5 -> {
                        Intent(this, UpdateWatermark42Activity::class.java).apply {
                            putExtra(UpdateWatermark42Activity.EXTRA_WATERMARK_MODE, mode)
                        }
                    }
                    // Template 6 -> UpdateWatermark5Activity
                    6 -> {
                        Intent(this, UpdateWatermark5Activity::class.java).apply {
                            putExtra(UpdateWatermark5Activity.EXTRA_WATERMARK_MODE, mode)
                        }
                    }
                    // Unknown template -> UpdateWatermark2Activity
                    else -> {
                        Intent(this, UpdateWatermark2Activity::class.java).apply {
                            putExtra(UpdateWatermark2Activity.EXTRA_WATERMARK_MODE, mode)
                        }
                    }
                }
            }
            // Fallback -> UpdateWatermarkActivity
            else -> {
                Intent(this, UpdateWatermarkActivity::class.java).apply {
                    putExtra(UpdateWatermarkActivity.EXTRA_WATERMARK_MODE, mode)
                }
            }
        }

        LogUtil.d(TAG, "openWatermarkEditForMode start activity=${intent.component} mode=$mode")
        startActivity(intent)
    }

    private fun setupLocationModule() {
        binding.tvOpenLocation.setOnClickListener {
            LogUtil.d(TAG, "click tvOpenLocation")
            requestLocationPermission()
        }
        binding.ivClose.setOnClickListener {
            LogUtil.d(
                TAG,
                "click iv_close close locationTipContainer without requesting location permission"
            )
            // 用户主动关闭定位引导，不再弹出提示；保留时间与天气，仅隐藏定位行
            binding.locationTipContainer.visibility = View.GONE
            currentWatermarkLocationStr = normalizeLocationTextForDisplay("未开启定位")
            watermarkLocationView?.visibility = View.GONE
            watermarkLocationView?.text =
                formatLocationTextForMode(currentWatermarkMode, currentWatermarkLocationStr)
            watermarkExtraView?.visibility = View.VISIBLE
        }
        
    }

    private fun setupPreviewTouchModule() {
        binding.textureView.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    if (binding.flashModeMenuContainer.visibility == View.VISIBLE) {
                        binding.flashModeMenuContainer.visibility = View.GONE
                    }
                    // 记录按下位置，重置缩放相关状态
                    touchDownX = event.x
                    touchDownY = event.y
                    lastTouchDownTime = System.currentTimeMillis()
                    isScrollZooming = false
                    isPinchZooming = false
                    return@setOnTouchListener true
                }

                MotionEvent.ACTION_POINTER_DOWN -> {
                    // 双指按下开始捏合缩放
                    if (event.pointerCount >= 2) {
                        isPinchZooming = true
                        isScrollZooming = false
                        pinchStartDistance = distanceBetweenFingers(event)
                        pinchStartZoom = currentZoom
                        LogUtil.d(
                            TAG,
                            "onTouch pinch start distance=$pinchStartDistance zoom=$pinchStartZoom"
                        )
                        return@setOnTouchListener true
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    // 双指移动时根据距离比例实时调整缩放
                    if (isPinchZooming && event.pointerCount >= 2) {
                        val newDistance = distanceBetweenFingers(event)
                        if (pinchStartDistance > 0f) {
                            val scale = newDistance / pinchStartDistance
                            val targetZoom = (pinchStartZoom * scale).coerceAtLeast(1f)
                            applyZoom(targetZoom)
                            LogUtil.d(
                                TAG,
                                "onTouch pinch move distance=$newDistance scale=$scale targetZoom=$targetZoom"
                            )
                        }
                        return@setOnTouchListener true
                    }
                }

                MotionEvent.ACTION_UP,
                MotionEvent.ACTION_CANCEL -> {
                    if (event.actionMasked == MotionEvent.ACTION_UP) {
                        val moveX = kotlin.math.abs(event.x - touchDownX)
                        val moveY = kotlin.math.abs(event.y - touchDownY)
                        val pressDuration = System.currentTimeMillis() - lastTouchDownTime
                        val isTap = moveX <= watermarkTouchSlop &&
                                moveY <= watermarkTouchSlop &&
                                pressDuration <= 260L
                        if (isTap) {
                            triggerTapFocus(event.x, event.y)
                        }
                    }
                    // 手指抬起时重置状态
                    isPinchZooming = false
                    isScrollZooming = false
                    return@setOnTouchListener true
                }
            }
            false
        }
    }

    /**
     * 变焦滑杆区域触摸事件处理（持续调焦模式）
     */
    private fun handleZoomSliderTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                isScrollZooming = true
                isPinchZooming = false
                scrollZoomStartY = event.rawY
                scrollZoomStartZoom = currentZoom
                zoomButtonStartRawY = event.rawY
                zoomButtonStartTranslationY = binding.tvZoomRatio.translationY
                ensureZoomSliderTravelReady()
                setZoomGuideVisibility(true)
                LogUtil.d(
                    TAG,
                    "handleZoomSliderTouch ACTION_DOWN y=$scrollZoomStartY zoom=$scrollZoomStartZoom"
                )
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (!isScrollZooming) return false
                ensureZoomSliderTravelReady()
                val travel = zoomSliderTravelDistance
                if (travel <= 0f) return false
                val dy = event.rawY - zoomButtonStartRawY
                val targetTranslation = (zoomButtonStartTranslationY + dy).coerceIn(-travel, travel)
                binding.tvZoomRatio.translationY = targetTranslation

                val progress = ((travel - targetTranslation) / (2f * travel)).coerceIn(0f, 1f)
                val maxZoomValue = getZoomUpperBound()
                val targetZoom = 1f + progress * (maxZoomValue - 1f)
                applyZoom(targetZoom)
                LogUtil.d(
                    TAG,
                    "handleZoomSliderTouch ACTION_MOVE dy=$dy translation=$targetTranslation targetZoom=$targetZoom"
                )
                return true
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                isScrollZooming = false
                setZoomGuideVisibility(false)
                LogUtil.d(TAG, "handleZoomSliderTouch ACTION_UP")
                return true
            }
        }
        return false
    }

    /**
     * 倍率按钮手势：
     * 1. 轻触抬起：快捷切换 1x / 2x / 10x
     * 2. 触摸后立即可上下滑动：实时连续调焦
     */
    private fun handleZoomRatioButtonTouch(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                zoomButtonDownY = event.y
                zoomButtonDownTimeMs = System.currentTimeMillis()
                // 按下立即进入拖动模式，不再等待长按阈值
                isZoomButtonLongPressActive = true
                isPinchZooming = false
                isScrollZooming = true
                scrollZoomStartY = event.rawY
                scrollZoomStartZoom = currentZoom
                zoomButtonStartRawY = event.rawY
                zoomButtonStartTranslationY = binding.tvZoomRatio.translationY
                ensureZoomSliderTravelReady()
                setZoomGuideVisibility(true)
                binding.tvZoomRatio.animate().cancel()
                // 边界拖动时保持原始尺寸，避免图标在最上/最下因放大被裁切
                binding.tvZoomRatio.scaleX = 1f
                binding.tvZoomRatio.scaleY = 1f
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                if (isZoomButtonLongPressActive) {
                    return handleZoomSliderTouch(event)
                }
                return true
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_CANCEL -> {
                val pressDuration = System.currentTimeMillis() - zoomButtonDownTimeMs
                val moveDistance = abs(event.y - zoomButtonDownY)
                val isClick =
                    event.actionMasked == MotionEvent.ACTION_UP &&
                            pressDuration < 220L &&
                            moveDistance <= watermarkTouchSlop
                if (isZoomButtonLongPressActive) {
                    handleZoomSliderTouch(event)
                }
                if (isClick) {
                    LogUtil.d(TAG, "click tvZoomRatio")
                    switchQuickZoomLevel()
                }
                binding.tvZoomRatio.animate().cancel()
                binding.tvZoomRatio.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .setDuration(90L)
                    .start()
                isZoomButtonLongPressActive = false
                return true
            }
        }
        return false
    }

    /**
     * 点击预览区域触发对焦（含动画反馈）
     */
    private fun triggerTapFocus(tapX: Float, tapY: Float) {
        val textureWidth = binding.textureView.width
        val textureHeight = binding.textureView.height
        if (textureWidth <= 0 || textureHeight <= 0) return

        showTapFocusIndicator(tapX, tapY)

        val session = cameraCaptureSession ?: return
        val builder = previewRequestBuilder ?: return
        val activeRect = cameraActiveArrayRect ?: return

        try {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val maxAfRegions =
                characteristics.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AF) ?: 0
            val maxAeRegions =
                characteristics.get(CameraCharacteristics.CONTROL_MAX_REGIONS_AE) ?: 0

            val sensorX = (tapX / textureWidth.toFloat() * activeRect.width() + activeRect.left).toInt()
            val sensorY = (tapY / textureHeight.toFloat() * activeRect.height() + activeRect.top).toInt()
            val areaSize = (activeRect.width().coerceAtMost(activeRect.height()) * 0.12f).toInt()
                .coerceAtLeast(120)
            val halfSize = areaSize / 2

            val left = (sensorX - halfSize).coerceIn(activeRect.left, activeRect.right - 1)
            val top = (sensorY - halfSize).coerceIn(activeRect.top, activeRect.bottom - 1)
            val right = (sensorX + halfSize).coerceIn(left + 1, activeRect.right)
            val bottom = (sensorY + halfSize).coerceIn(top + 1, activeRect.bottom)
            val meteringRectangle = MeteringRectangle(
                Rect(left, top, right, bottom),
                MeteringRectangle.METERING_WEIGHT_MAX - 1
            )

            if (maxAfRegions > 0) {
                builder.set(CaptureRequest.CONTROL_AF_REGIONS, arrayOf(meteringRectangle))
            }
            if (maxAeRegions > 0) {
                builder.set(CaptureRequest.CONTROL_AE_REGIONS, arrayOf(meteringRectangle))
            }

            builder.set(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_AUTO)
            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_START)
            session.capture(builder.build(), null, null)

            builder.set(CaptureRequest.CONTROL_AF_TRIGGER, CaptureRequest.CONTROL_AF_TRIGGER_IDLE)
            builder.set(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
            session.setRepeatingRequest(builder.build(), null, null)

            LogUtil.d(
                TAG,
                "triggerTapFocus tap=($tapX,$tapY) sensor=($sensorX,$sensorY) rect=$meteringRectangle"
            )
        } catch (e: Exception) {
            LogUtil.e(TAG, "triggerTapFocus exception=${e.message}")
            e.printStackTrace()
        }
    }

    /**
     * 对焦框动画反馈
     */
    private fun showTapFocusIndicator(tapX: Float, tapY: Float) {
        val focusView = binding.ivFocusIndicator
        val parentWidth = binding.flWatermark.width
        val parentHeight = binding.flWatermark.height
        if (parentWidth <= 0 || parentHeight <= 0) return

        val indicatorWidth = if (focusView.width > 0) focusView.width else (84f * resources.displayMetrics.density).toInt()
        val indicatorHeight = if (focusView.height > 0) focusView.height else (64f * resources.displayMetrics.density).toInt()

        val focusFrameWidth = (64f * resources.displayMetrics.density).toInt()
        val targetX = (tapX - focusFrameWidth / 2f).coerceIn(0f, (parentWidth - indicatorWidth).toFloat())
        val targetY = (tapY - indicatorHeight / 2f).coerceIn(0f, (parentHeight - indicatorHeight).toFloat())

        focusView.animate().cancel()
        focusView.x = targetX
        focusView.y = targetY
        focusView.scaleX = 1.35f
        focusView.scaleY = 1.35f
        focusView.alpha = 1f
        focusView.visibility = View.VISIBLE

        focusView.animate()
            .scaleX(1f)
            .scaleY(1f)
            .setDuration(180L)
            .withEndAction {
                focusView.animate()
                    .alpha(0f)
                    .setDuration(320L)
                    .withEndAction {
                        focusView.visibility = View.GONE
                        focusView.alpha = 1f
                    }
                    .start()
            }
            .start()
    }

    /**
     * 水印弹窗
     */
    private fun showWatermarkListPopup() {
        val isWatermarkVisible = binding.flWatermark.visibility == View.VISIBLE
        val timeText = currentWatermarkTimeStr
        val dateText = currentWatermarkDateStr
        val locationText = currentWatermarkLocationStr
        val extraText = currentWatermarkExtraStr
        LogUtil.d(
            TAG,
            "showWatermarkListPopup isWatermarkVisible=$isWatermarkVisible currentWatermarkMode=$currentWatermarkMode time=$timeText date=$dateText location=$locationText extra=$extraText"
        )
        val popup = WatermarkListPopup(
            this,
            currentWatermarkMode,
            isWatermarkVisible,
            timeText,
            dateText,
            locationText,
            extraText,
            useBenchmark = false
        )
        val previewWatermarkAlpha = binding.flWatermark.alpha
        popup.setOnPopupShowListener {
            // 弹窗展示时隐藏相机预览水印，避免与弹窗内预览水印叠加
            binding.flWatermark.alpha = 0f
        }
        popup.setOnPopupDismissListener {
            // 弹窗关闭时恢复相机预览水印显示（实际是否显示仍由 flWatermark.visibility 决定）
            binding.flWatermark.alpha = previewWatermarkAlpha
        }
        popup.setOnItemClickListener { mode ->
            LogUtil.d(TAG, "showWatermarkListPopup onItemClick mode=$mode")
            applyWatermarkLayoutForMode(mode)
            refreshWeatherImmediatelyIfNeeded(mode)
        }
        popup.setOnWatermarkStatusChangeListener { isShow ->
            LogUtil.d(TAG, "showWatermarkListPopup onWatermarkStatusChange isShow=$isShow")
            binding.flWatermark.visibility = if (isShow) View.VISIBLE else View.GONE
        }
        XPopup.Builder(this)
            .isDestroyOnDismiss(true)
            .asCustom(popup)
            .show()
        LogUtil.d(TAG, "showWatermarkListPopup show popup")
    }

    /**
     * 拍照模式下快门点击处理，支持延时拍照
     */
    private fun handlePhotoShutterClick() {
        if (timerCounting) {
            LogUtil.d(TAG, "handlePhotoShutterClick timerCounting, ignore click")
            return
        }
        if (currentTimerSeconds <= 0) {
            binding.tvTimerCountdown.visibility = View.GONE
            lastCaptureMode = EnumUtils.ShootMode.PHOTO
            takePicture()
            return
        }
        startTimerCountDown(targetMode = EnumUtils.ShootMode.PHOTO)
    }

    private fun startTimerCountDown(targetMode: EnumUtils.ShootMode) {
        if (timerCounting) {
            LogUtil.d(TAG, "startTimerCountDown timerCounting=true, skip")
            return
        }
        if (currentTimerSeconds <= 0) {
            LogUtil.d(TAG, "startTimerCountDown currentTimerSeconds<=0, skip")
            binding.tvTimerCountdown.visibility = View.GONE
            return
        }
        timerCounting = true
        timerTargetMode = targetMode
        timerRemainSeconds = currentTimerSeconds
        LogUtil.d(TAG, "startTimerCountDown target=$timerTargetMode second=$timerRemainSeconds")
        updateTimerCountdownText()
        watermarkHandler.postDelayed(timerCountDownRunnable, 1000L)
    }

    private fun cancelTimerCountDown(reason: String) {
        if (!timerCounting) return
        LogUtil.d(
            TAG,
            "cancelTimerCountDown reason=$reason remain=$timerRemainSeconds target=$timerTargetMode"
        )
        watermarkHandler.removeCallbacks(timerCountDownRunnable)
        timerCounting = false
        timerRemainSeconds = 0
        timerTargetMode = EnumUtils.ShootMode.PHOTO
        binding.tvTimerCountdown.visibility = View.GONE
    }

    /**
     * 边拍边拼模式下快门点击处理
     */
    private fun handleStitchShutterClick() {
        if (timerCounting) {
            LogUtil.d(TAG, "handleStitchShutterClick timerCounting, ignore click")
            return
        }
        if (!hasCameraPermission || !cameraReady || cameraDevice == null) {
            LogUtil.d(
                TAG,
                "handleStitchShutterClick skip, permission=$hasCameraPermission ready=$cameraReady device=$cameraDevice"
            )
            Toast.makeText(this, "相机未准备好", Toast.LENGTH_SHORT).show()
            return
        }
        if (currentTimerSeconds > 0) {
            LogUtil.d(
                TAG,
                "handleStitchShutterClick startTimerCountDown second=$currentTimerSeconds"
            )
            startTimerCountDown(targetMode = EnumUtils.ShootMode.STITCH)
            return
        }
        lastCaptureMode = EnumUtils.ShootMode.STITCH
        LogUtil.d(TAG, "handleStitchShutterClick takePicture for stitch")
        takePicture()
    }

    /**
     * 开始视频录制，仅处理 UI 和状态，后续补充真正录制逻辑
     */
    private fun startVideoRecording() {
        if (isVideoRecording) {
            LogUtil.d(TAG, "startVideoRecording already recording")
            return
        }
        if (isVideoTransitioning) {
            LogUtil.d(TAG, "startVideoRecording ignore because transitioning")
            return
        }
        if (!hasCameraPermission || !cameraReady || cameraDevice == null) {
            LogUtil.d(
                TAG,
                "startVideoRecording skip, camera not ready permission=$hasCameraPermission ready=$cameraReady device=$cameraDevice"
            )
            Toast.makeText(this, "相机未准备好", Toast.LENGTH_SHORT).show()
            return
        }
        isVideoTransitioning = true
        lastVideoRecordPreviewRatio = currentPreviewRatio
        lastVideoRecordWatermarkMode = currentWatermarkMode
        try {
            // 实时水印路径：尽量不依赖 MediaRecorder 的旋转 metadata，避免“竖屏录出来变横屏”的问题
            LogUtil.d(TAG, "startVideoRecording prepare MediaRecorder (try realtime watermark, no orientation hint)")
            val texture = binding.textureView.surfaceTexture
            val currentPreviewSize = previewSize
            if (texture == null || currentPreviewSize == null) {
                LogUtil.d(TAG, "startVideoRecording texture or previewSize null")
                Toast.makeText(this, "预览未准备好", Toast.LENGTH_SHORT).show()
                isVideoTransitioning = false
                return
            }
            val outputSize = when {
                forceVideoLowSpecMode -> {
                    val low = getSessionLowSpecRecordSize(
                        previewWidth = currentPreviewSize.width,
                        previewHeight = currentPreviewSize.height
                    )
                    LogUtil.d(TAG, "startVideoRecording use low-spec session size=${low.first}x${low.second}")
                    low
                }

                forceVideoSafeMode -> {
                    val safe = getSessionSafeRecordSize(
                        previewWidth = currentPreviewSize.width,
                        previewHeight = currentPreviewSize.height
                    )
                    LogUtil.d(TAG, "startVideoRecording use safe session size=${safe.first}x${safe.second}")
                    safe
                }

                else -> {
                    val targetAspect = getTargetVideoAspectRatio()
                    ensureHdVideoRecordSize(
                        baseSize = calculateVideoOutputSize(
                            inputWidth = currentPreviewSize.width,
                            inputHeight = currentPreviewSize.height,
                            targetAspect = targetAspect
                        ),
                        targetAspect = targetAspect
                    )
                }
            }
            var useLegacyRecorderParams = false
            val recorderOrientationHint = if (ENABLE_REALTIME_VIDEO_WATERMARK) 0 else 90
            try {
                prepareMediaRecorderCompat(
                    orientationHint = recorderOrientationHint,
                    videoWidth = outputSize.first,
                    videoHeight = outputSize.second
                )
            } catch (e: Exception) {
                // 部分机型不支持当前比例下的录制尺寸（例如 1:1 / 竖向尺寸），
                // 首次初始化失败时自动回退到兼容性更高的预览尺寸参数，避免直接无法录制。
                LogUtil.e(
                    TAG,
                    "startVideoRecording primary prepareMediaRecorder failed, fallback to preview size. err=${e.message}"
                )
                e.printStackTrace()
                try {
                    val fallbackSize = when {
                        forceVideoLowSpecMode -> {
                            getSessionLowSpecRecordSize(
                                previewWidth = currentPreviewSize.width,
                                previewHeight = currentPreviewSize.height
                            )
                        }

                        forceVideoSafeMode -> {
                            getSessionSafeRecordSize(
                                previewWidth = currentPreviewSize.width,
                                previewHeight = currentPreviewSize.height
                            )
                        }

                        else -> {
                            currentPreviewSize.width to currentPreviewSize.height
                        }
                    }
                    prepareMediaRecorderCompat(
                        orientationHint = 90,
                        videoWidth = fallbackSize.first,
                        videoHeight = fallbackSize.second
                    )
                    useLegacyRecorderParams = true
                } catch (fallbackError: Exception) {
                    LogUtil.e(
                        TAG,
                        "startVideoRecording fallback prepareMediaRecorder also failed err=${fallbackError.message}"
                    )
                    fallbackError.printStackTrace()
                    Toast.makeText(this, "视频录制初始化失败", Toast.LENGTH_SHORT).show()
                    isVideoTransitioning = false
                    return
                }
            }
            texture.setDefaultBufferSize(currentPreviewSize.width, currentPreviewSize.height)
            val previewSurface = if (forceVideoRecordOnlyMode) null else Surface(texture)
            val encoderSurface = mediaRecorder?.surface
            if (encoderSurface == null) {
                LogUtil.e(TAG, "startVideoRecording encoderSurface is null")
                Toast.makeText(this, "视频录制初始化失败", Toast.LENGTH_SHORT).show()
                isVideoTransitioning = false
                return
            }

            // 录制期实时加水印：相机输出 -> OES SurfaceTexture -> OpenGL 叠加水印 -> MediaRecorder Surface
            releaseGlVideoWatermarkRecorder(reason = "startVideoRecording re-init")
            var recordInputSurface: Surface = encoderSurface
            videoRecordingUseRealtimeWatermark = false
            if (!useLegacyRecorderParams && ENABLE_REALTIME_VIDEO_WATERMARK) {
                try {
                lastCaptureRotation = deviceOrientationDegrees
                refreshWatermarkTexts()
                val watermarkBitmap = generateWatermarkBitmapForVideo()
                val followRotation = !isWatermarkFixedDirection()
                val alignRightMain: Boolean
                val alignBottomMain: Boolean
                when (lastCaptureRotation) {
                    0 -> {
                        alignRightMain = false
                        alignBottomMain = true
                    }

                    90 -> {
                        alignRightMain = true
                        alignBottomMain = true
                    }

                    180 -> {
                        alignRightMain = true
                        alignBottomMain = false
                    }

                    270 -> {
                        alignRightMain = false
                        alignBottomMain = false
                    }

                    else -> {
                        alignRightMain = false
                        alignBottomMain = true
                    }
                }
                val finalAlignRightMain = if (followRotation) alignRightMain else false
                val finalAlignBottomMain = if (followRotation) alignBottomMain else true
                val normalizedDegrees =
                    normalizeWatermarkDegrees(if (followRotation) lastCaptureRotation else 0)
                // 录制水印位置沿用拍照逻辑：按“最终跟随旋转后的方向”决定用哪套 offset key
                val (mainOffsetXdp, mainOffsetYdp) = getWatermarkOffsetDp(normalizedDegrees)
                // OpenGL 里 bottom 基准使用“向上为正”的 dy；alignTop 则沿用“向下为正”的 dy（与拍照导出一致）
                val exportOffsetYdp = if (finalAlignBottomMain) -mainOffsetYdp else mainOffsetYdp
                val density = resources.displayMetrics.density
                val exportOffsetXpx = mainOffsetXdp * density
                val exportOffsetYpx = exportOffsetYdp * density
                val containerW = binding.flWatermark.width
                val containerH = binding.flWatermark.height
                val actualOutputW = recorderVideoWidth.takeIf { it > 0 } ?: outputSize.first
                val actualOutputH = recorderVideoHeight.takeIf { it > 0 } ?: outputSize.second
                LogUtil.d(
                    TAG,
                    "startVideoRecording realtime watermark config " +
                            "rotation=$lastCaptureRotation followRotation=$followRotation " +
                            "alignRight=$finalAlignRightMain alignBottom=$finalAlignBottomMain " +
                            "offsetDp=($mainOffsetXdp,$mainOffsetYdp) exportOffsetPx=($exportOffsetXpx,$exportOffsetYpx) " +
                            "container=(${containerW}x${containerH}) preview=${currentPreviewSize.width}x${currentPreviewSize.height} " +
                            "output=${actualOutputW}x${actualOutputH}"
                )
                val glRecorder = GlVideoWatermarkRecorder(
                    inputWidth = currentPreviewSize.width,
                    inputHeight = currentPreviewSize.height,
                    outputWidth = actualOutputW,
                    outputHeight = actualOutputH,
                    rotationDegrees = 0,
                    watermarkBitmap = watermarkBitmap,
                    watermarkScale = currentWatermarkScaleForCapture,
                    watermarkMarginRatio = 0.05f,
                    watermarkAlignRight = finalAlignRightMain,
                    watermarkAlignBottom = finalAlignBottomMain,
                    watermarkOffsetX = exportOffsetXpx,
                    watermarkOffsetY = exportOffsetYpx,
                    containerWidth = containerW,
                    containerHeight = containerH,
                )
                recordInputSurface = glRecorder.init(encoderSurface)
                glVideoWatermarkRecorder = glRecorder
                videoRecordingUseRealtimeWatermark = true
                LogUtil.d(
                    TAG,
                    "startVideoRecording realtime watermark enabled inputSurface=$recordInputSurface"
                )
                } catch (t: Throwable) {
                    LogUtil.e(
                        TAG,
                        "startVideoRecording realtime watermark init failed err=${t.message}"
                    )
                    releaseGlVideoWatermarkRecorder(reason = "init failed")
                    videoRecordingUseRealtimeWatermark = false
                    // 实时水印失败：回退到旧录制逻辑（依赖 metadata 旋转），并在停止录制后走离线 ffmpeg 加水印
                    LogUtil.d(TAG, "startVideoRecording fallback to legacy recorder orientationHint=90")
                    try {
                        prepareMediaRecorderCompat(
                            orientationHint = 90,
                            videoWidth = currentPreviewSize.width,
                            videoHeight = currentPreviewSize.height
                        )
                    } catch (e: Exception) {
                        LogUtil.e(TAG, "startVideoRecording fallback prepareMediaRecorder failed err=${e.message}")
                        Toast.makeText(this, "视频录制初始化失败", Toast.LENGTH_SHORT).show()
                        isVideoTransitioning = false
                        return
                    }
                    val fallbackSurface = mediaRecorder?.surface
                    if (fallbackSurface == null) {
                        LogUtil.e(TAG, "startVideoRecording fallback encoderSurface is null")
                        Toast.makeText(this, "视频录制初始化失败", Toast.LENGTH_SHORT).show()
                        isVideoTransitioning = false
                        return
                    }
                    recordInputSurface = fallbackSurface
                }
            } else {
                LogUtil.d(
                    TAG,
                    "startVideoRecording skip realtime watermark useLegacy=$useLegacyRecorderParams enableRt=$ENABLE_REALTIME_VIDEO_WATERMARK"
                )
            }

            val recordRequestBuilder = cameraDevice?.createCaptureRequest(
                android.hardware.camera2.CameraDevice.TEMPLATE_RECORD
            ) ?: run {
                isVideoTransitioning = false
                return
            }
            if (previewSurface != null) {
                recordRequestBuilder.addTarget(previewSurface)
            }
            recordRequestBuilder.addTarget(recordInputSurface)
            recordRequestBuilder.set(
                android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE,
                android.hardware.camera2.CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO
            )
            applyFlashToRequestBuilder(
                recordRequestBuilder,
                currentFlashMode,
                forStillCapture = false
            )
            applyZoomToRequestBuilder(recordRequestBuilder, currentZoom)
            val sessionOutputs = mutableListOf<Surface>()
            if (previewSurface != null) {
                sessionOutputs += previewSurface
            }
            sessionOutputs += recordInputSurface
            try {
                cameraCaptureSession?.stopRepeating()
            } catch (_: Exception) {
            }
            try {
                cameraCaptureSession?.abortCaptures()
            } catch (_: Exception) {
            }
            try {
                cameraCaptureSession?.close()
            } catch (_: Exception) {
            }
            cameraCaptureSession = null

            cameraDevice?.createCaptureSession(
                sessionOutputs,
                object : android.hardware.camera2.CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: android.hardware.camera2.CameraCaptureSession) {
                        cameraCaptureSession = session
                        try {
                            LogUtil.d(
                                TAG,
                                "startVideoRecording onConfigured, start repeating and recorder"
                            )
                            activeRepeatingRequestBuilder = recordRequestBuilder
                            session.setRepeatingRequest(recordRequestBuilder.build(), null, null)
                            mediaRecorder?.start()
                            if (videoRecordingUseRealtimeWatermark) {
                                glVideoWatermarkRecorder?.setPaused(false)
                                glVideoWatermarkRecorder?.startRecording()
                            }
                            isVideoRecording = true
                            isVideoPaused = false
                            if (!preserveVideoElapsedSecondsOnNextStart) {
                                videoElapsedSeconds = 0
                            }
                            binding.tvVideoPauseLabel.text = "暂停"
                            binding.ivVideoPause.setImageResource(R.drawable.tab2_icon_17)
                            preserveVideoElapsedSecondsOnNextStart = false
                            updateModeUi()
                            updateVideoDurationText()
                            videoTimerHandler.removeCallbacks(videoTimerRunnable)
                            videoTimerHandler.postDelayed(videoTimerRunnable, 1000L)
                            hasRetriedVideoConfigOnce = false
                            forceVideoSafeMode = false
                            forceVideoLowSpecMode = false
                            forceVideoRecordOnlyMode = false
                            isVideoTransitioning = false
                        } catch (e: Exception) {
                            LogUtil.e(
                                TAG,
                                "startVideoRecording onConfigured exception=${e.message}"
                            )
                            e.printStackTrace()
                            Toast.makeText(this@MainActivity, "开始录制失败", Toast.LENGTH_SHORT)
                                .show()
                            releaseMediaRecorder()
                            isVideoTransitioning = false
                        }
                    }

                    override fun onConfigureFailed(session: android.hardware.camera2.CameraCaptureSession) {
                        LogUtil.e(TAG, "startVideoRecording onConfigureFailed")
                        traceVideoSave("startVideoRecording onConfigureFailed")
                        releaseMediaRecorder()
                        if (!hasRetriedVideoConfigOnce) {
                            hasRetriedVideoConfigOnce = true
                            LogUtil.d(TAG, "startVideoRecording onConfigureFailed retry once with flash OFF")
                            runOnUiThread {
                                currentFlashMode = EnumUtils.FlashMode.OFF
                                binding.flashModeMenuContainer.visibility = View.GONE
                                retryStartVideoRecording(150L)
                            }
                        } else if (!forceVideoSafeMode) {
                            LogUtil.d(TAG, "startVideoRecording onConfigureFailed retry safe mode 720p")
                            runOnUiThread {
                                forceVideoSafeMode = true
                                currentFlashMode = EnumUtils.FlashMode.OFF
                                binding.flashModeMenuContainer.visibility = View.GONE
                                retryStartVideoRecording(160L)
                            }
                        } else if (!forceVideoLowSpecMode) {
                            LogUtil.d(TAG, "startVideoRecording onConfigureFailed retry low-spec mode 480p")
                            runOnUiThread {
                                forceVideoLowSpecMode = true
                                currentFlashMode = EnumUtils.FlashMode.OFF
                                binding.flashModeMenuContainer.visibility = View.GONE
                                retryStartVideoRecording(180L)
                            }
                        } else if (!forceVideoRecordOnlyMode) {
                            LogUtil.d(TAG, "startVideoRecording onConfigureFailed retry record-only session")
                            runOnUiThread {
                                forceVideoRecordOnlyMode = true
                                currentFlashMode = EnumUtils.FlashMode.OFF
                                binding.flashModeMenuContainer.visibility = View.GONE
                                retryStartVideoRecording(220L)
                            }
                        } else {
                            Toast.makeText(this@MainActivity, "视频配置失败", Toast.LENGTH_SHORT).show()
                            hasRetriedVideoConfigOnce = false
                            forceVideoSafeMode = false
                            forceVideoLowSpecMode = false
                            forceVideoRecordOnlyMode = false
                            isVideoTransitioning = false
                        }
                    }
                },
                null
            )
        } catch (e: Exception) {
            LogUtil.e(TAG, "startVideoRecording exception=${e.message}")
            e.printStackTrace()
            Toast.makeText(this, "开始录制失败", Toast.LENGTH_SHORT).show()
            releaseMediaRecorder()
            forceVideoSafeMode = false
            forceVideoLowSpecMode = false
            forceVideoRecordOnlyMode = false
            isVideoTransitioning = false
        }
    }

    /**
     * 停止视频录制，仅处理 UI 和状态，后续补充真正录制逻辑
     */
    private fun stopVideoRecording(saveResult: Boolean = true, preserveSegmentForConcat: Boolean = false) {
        if (!isVideoRecording) {
            LogUtil.d(TAG, "stopVideoRecording not recording")
            traceVideoSave("stopVideoRecording not recording")
            return
        }
        if (isVideoTransitioning) {
            LogUtil.d(TAG, "stopVideoRecording ignore because transitioning")
            traceVideoSave("stopVideoRecording ignore because transitioning")
            return
        }
        isVideoTransitioning = true
        LogUtil.d(
            TAG,
            "stopVideoRecording stop recorder saveResult=$saveResult preserveSegmentForConcat=$preserveSegmentForConcat"
        )
        traceVideoSave("stopVideoRecording stop recorder saveResult=$saveResult preserveSegmentForConcat=$preserveSegmentForConcat")
        val inputPath = videoFilePath
        val useRealtimeWatermark = videoRecordingUseRealtimeWatermark
        val previousSegmentPaths = if (saveResult) pendingVideoSegmentPaths.toList() else emptyList()
        if (saveResult) {
            pendingVideoSegmentPaths.clear()
        }
        try {
            videoTimerHandler.removeCallbacks(videoTimerRunnable)
            try {
                if (useRealtimeWatermark) {
                    glVideoWatermarkRecorder?.stopRecording()
                    glVideoWatermarkRecorder?.setPaused(false)
                }
                mediaRecorder?.stop()
            } catch (e: Exception) {
                LogUtil.e(TAG, "stopVideoRecording mediaRecorder stop exception=${e.message}")
                traceVideoSave("stopVideoRecording mediaRecorder stop exception=${e.message}")
                e.printStackTrace()
            }
            LogUtil.d(TAG, "stopVideoRecording recorder stopped, path=$inputPath")
            traceVideoSave("stopVideoRecording recorder stopped, path=$inputPath")
        } finally {
            releaseMediaRecorder()
            isVideoRecording = false
            isVideoPaused = false
            if (!preserveVideoElapsedSecondsOnNextStart) {
                videoElapsedSeconds = 0
                binding.tvVideoDuration.text = "00:00"
            }
            binding.tvVideoPauseLabel.text = "暂停"
            binding.ivVideoPause.setImageResource(R.drawable.tab2_icon_17)
            updateModeUi()
            if (preserveVideoElapsedSecondsOnNextStart) {
                updateVideoDurationText()
            }
            traceVideoSave("stopVideoRecording before restoreCameraPreviewSafely")
            restoreCameraPreviewSafely("stop_video_recording")
            traceVideoSave("stopVideoRecording after restoreCameraPreviewSafely inputPath=$inputPath useRealtimeWatermark=$useRealtimeWatermark")

            if (!saveResult) {
                if (preserveSegmentForConcat) {
                    appendPendingVideoSegment(inputPath)
                } else if (!inputPath.isNullOrEmpty()) {
                    try {
                        val inputFile = File(inputPath)
                        if (inputFile.exists()) {
                            val deleted = inputFile.delete()
                            LogUtil.d(
                                TAG,
                                "stopVideoRecording discard current video deleted=$deleted path=$inputPath"
                            )
                        }
                    } catch (e: Exception) {
                        LogUtil.e(TAG, "stopVideoRecording discard exception=${e.message}")
                    }
                }
                if (!preserveSegmentForConcat) {
                    Toast.makeText(this, "已退出并放弃当前视频", Toast.LENGTH_SHORT).show()
                }
                videoRecordingUseRealtimeWatermark = false
                isVideoTransitioning = false
                if (pendingVideoFlipAfterSegmentStop) {
                    pendingVideoFlipAfterSegmentStop = false
                    switchCamera()
                }
                return
            }

            if (!inputPath.isNullOrEmpty()) {
                traceVideoSave("stopVideoRecording branch inputPath valid useRealtimeWatermark=$useRealtimeWatermark previousSegments=${previousSegmentPaths.size}")
                if (useRealtimeWatermark) {
                    LogUtil.d(TAG, "stopVideoRecording realtime watermark, save direct input=$inputPath")
                    traceVideoSave("stopVideoRecording realtime watermark, save direct input=$inputPath")
                    Toast.makeText(this, "正在保存视频，请稍候", Toast.LENGTH_SHORT).show()
                    Thread {
                        val preparedInput = prepareVideoInputForFinalSave(inputPath, previousSegmentPaths)
                        if (preparedInput == null) {
                            traceVideoSave("stopVideoRecording prepareVideoInputForFinalSave failed input=$inputPath previousSegments=${previousSegmentPaths.size}")
                            val rawPaths = previousSegmentPaths.plus(inputPath).distinct()
                                .filter { it.isNotBlank() && File(it).exists() }
                            if (rawPaths.isNotEmpty()) {
                                MediaScannerConnection.scanFile(
                                    this,
                                    rawPaths.toTypedArray(),
                                    Array(rawPaths.size) { "video/mp4" },
                                    null
                                )
                            }
                            runOnUiThread {
                                Toast.makeText(this, "视频合成失败，已保留原始分段", Toast.LENGTH_SHORT).show()
                            }
                            return@Thread
                        }
                        val finalInputPath = preparedInput.inputPath
                        val sourceSegmentPaths = preparedInput.sourceSegmentPaths
                        val savedPathOrUri = saveVideoToGallery(finalInputPath)
                        if (!savedPathOrUri.isNullOrEmpty()) {
                            LogUtil.d(
                                TAG,
                                "stopVideoRecording saveVideoToGallery success pathOrUri=$savedPathOrUri"
                            )
                            traceVideoSave("stopVideoRecording saveVideoToGallery success pathOrUri=$savedPathOrUri")
                            recordRecentWatermark()
                            deleteVideoFiles(sourceSegmentPaths)
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                deleteVideoFiles(listOf(finalInputPath))
                            }
                            runOnUiThread {
                                Toast.makeText(this, "已生成带水印视频", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            LogUtil.d(TAG, "stopVideoRecording saveVideoToGallery failed, fallback scanFile")
                            traceVideoSave("stopVideoRecording saveVideoToGallery failed, fallback scanFile")
                            MediaScannerConnection.scanFile(
                                this,
                                arrayOf(finalInputPath),
                                arrayOf("video/mp4"),
                                null
                            )
                            deleteVideoFiles(sourceSegmentPaths)
                            runOnUiThread {
                                Toast.makeText(this, "保存视频失败，已保留合成视频", Toast.LENGTH_SHORT)
                                    .show()
                            }
                        }
                    }.start()
                } else {
                    LogUtil.d(TAG, "stopVideoRecording start watermark process input=$inputPath")
                    traceVideoSave("stopVideoRecording start watermark process input=$inputPath")
                    Toast.makeText(this, "正在生成带水印视频，请稍候", Toast.LENGTH_SHORT).show()
                    startVideoWatermarkTask(inputPath, previousSegmentPaths)
                }
            } else {
                LogUtil.d(TAG, "stopVideoRecording inputPath is null, skip watermark")
                traceVideoSave("stopVideoRecording inputPath is null, skip watermark")
            }
            videoRecordingUseRealtimeWatermark = false
            isVideoTransitioning = false
        }
    }

    private fun handleVideoFlipDuringRecording() {
        if (!isVideoRecording) {
            switchCamera()
            return
        }
        if (isVideoTransitioning) {
            LogUtil.d(TAG, "handleVideoFlipDuringRecording ignore because video transitioning")
            return
        }
        pendingVideoFlipAfterSegmentStop = true
        pendingVideoRestartAfterCameraSwitch = true
        preserveVideoElapsedSecondsOnNextStart = true
        traceVideoSave("handleVideoFlipDuringRecording stop current segment and restart after camera switch")
        stopVideoRecording(saveResult = false, preserveSegmentForConcat = true)
    }

    private fun appendPendingVideoSegment(path: String?) {
        if (path.isNullOrBlank()) {
            return
        }
        val file = File(path)
        if (!file.exists() || file.length() <= 0L) {
            traceVideoSave("appendPendingVideoSegment ignore invalid path=$path")
            return
        }
        if (!pendingVideoSegmentPaths.contains(path)) {
            pendingVideoSegmentPaths.add(path)
        }
        traceVideoSave("appendPendingVideoSegment size=${pendingVideoSegmentPaths.size} path=$path")
    }

    private fun prepareVideoInputForFinalSave(
        currentInputPath: String,
        previousSegmentPaths: List<String>,
    ): FinalVideoInput? {
        val validSegments = linkedSetOf<String>()
        previousSegmentPaths.forEach { path ->
            if (path.isNotBlank() && File(path).exists()) {
                validSegments.add(path)
            }
        }
        if (currentInputPath.isNotBlank() && File(currentInputPath).exists()) {
            validSegments.add(currentInputPath)
        }
        val segmentList = validSegments.toList()
        traceVideoSave("prepareVideoInputForFinalSave current=$currentInputPath segmentCount=${segmentList.size}")
        if (segmentList.isEmpty()) {
            return null
        }
        if (segmentList.size == 1) {
            return FinalVideoInput(segmentList.first(), emptyList())
        }
        val mergedOutputFile = createVideoOutputFile() ?: return null
        val mergedOutputPath = mergedOutputFile.absolutePath
        val mergeSuccess = mergeVideoSegments(segmentList, mergedOutputPath)
        if (!mergeSuccess) {
            deleteVideoFiles(listOf(mergedOutputPath))
            return null
        }
        return FinalVideoInput(
            inputPath = mergedOutputPath,
            sourceSegmentPaths = segmentList
        )
    }

    private fun mergeVideoSegments(segmentPaths: List<String>, outputPath: String): Boolean {
        if (segmentPaths.size <= 1) {
            return segmentPaths.singleOrNull()?.let { it == outputPath || File(it).exists() } ?: false
        }
        val concatDir = File(cacheDir, "video_concat")
        if (!concatDir.exists()) {
            concatDir.mkdirs()
        }
        val listFile = File(concatDir, "segments_${System.currentTimeMillis()}.txt")
        return try {
            val listContent = segmentPaths.joinToString("\n") { path ->
                "file '$path'"
            }
            FileOutputStream(listFile).use { out ->
                out.write(listContent.toByteArray())
            }
            val durationMs = segmentPaths.mapNotNull { readVideoDurationMsForWatermarkExport(it) }.sum()
            val timeoutMs = if (durationMs > 0L) {
                (durationMs * 3L).coerceIn(
                    VIDEO_WATERMARK_FFMPEG_MIN_TIMEOUT_MS,
                    VIDEO_WATERMARK_FFMPEG_MAX_TIMEOUT_MS
                )
            } else {
                VIDEO_WATERMARK_FFMPEG_MAX_TIMEOUT_MS
            }
            val commandCandidates = listOf(
                "segment_concat_copy" to arrayOf(
                    "-y",
                    "-f", "concat",
                    "-safe", "0",
                    "-i", listFile.absolutePath,
                    "-c", "copy",
                    outputPath
                ),
                "segment_concat_reencode" to arrayOf(
                    "-y",
                    "-f", "concat",
                    "-safe", "0",
                    "-i", listFile.absolutePath,
                    "-an",
                    "-c:v", "libx264",
                    "-crf", VIDEO_WATERMARK_H264_CRF_VALUE,
                    "-preset", VIDEO_WATERMARK_H264_PRESET,
                    "-pix_fmt", "yuv420p",
                    outputPath
                )
            )
            var rc = Config.RETURN_CODE_CANCEL
            commandCandidates.forEachIndexed { index, candidate ->
                if (rc == Config.RETURN_CODE_SUCCESS) {
                    return@forEachIndexed
                }
                deleteVideoFiles(listOf(outputPath))
                val stage = candidate.first
                val command = candidate.second
                traceVideoSave("mergeVideoSegments ffmpeg command stage=$stage ${command.joinToString(" ")}")
                rc = executeFfmpegCommandWithTimeout(
                    command = command,
                    stage = stage,
                    filterIndex = index,
                    timeoutMs = timeoutMs
                )
                if (rc != Config.RETURN_CODE_SUCCESS) {
                    val lastOutput = try {
                        Config.getLastCommandOutput()
                    } catch (e: Exception) {
                        "getLastCommandOutput exception=${e.message}"
                    }
                    if (!lastOutput.isNullOrBlank()) {
                        traceVideoSave("mergeVideoSegments ffmpeg output stage=$stage $lastOutput")
                    }
                }
            }
            traceVideoSave("mergeVideoSegments result=$rc output=$outputPath")
            rc == Config.RETURN_CODE_SUCCESS && File(outputPath).exists() && File(outputPath).length() > 0L
        } catch (e: Exception) {
            traceVideoSave("mergeVideoSegments exception=${e.message}")
            false
        } finally {
            deleteVideoFiles(listOf(listFile.absolutePath))
        }
    }

    private fun deleteVideoFiles(paths: Collection<String>) {
        paths.distinct().forEach { path ->
            if (path.isBlank()) {
                return@forEach
            }
            try {
                val file = File(path)
                if (file.exists()) {
                    val deleted = file.delete()
                    traceVideoSave("deleteVideoFiles deleted=$deleted path=$path")
                }
            } catch (e: Exception) {
                traceVideoSave("deleteVideoFiles exception path=$path err=${e.message}")
            }
        }
    }

    private fun applyBottomPanelInset() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { _, insets ->
            val bottomInset = resolveBottomNavigationInset(insets)
            (binding.bottomPanel.layoutParams as? ViewGroup.MarginLayoutParams)?.let { lp ->
                val targetBottomMargin = originalBottomPanelMarginBottom + bottomInset
                if (lp.bottomMargin != targetBottomMargin) {
                    lp.bottomMargin = targetBottomMargin
                    binding.bottomPanel.layoutParams = lp
                }
            }
            syncNavigationBarColor(currentBottomPanelColor)
            insets
        }
        binding.root.requestApplyInsets()
    }

    private fun resolveBottomNavigationInset(insets: WindowInsetsCompat): Int {
        val navBars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())
        val navBarsIgnoringVisibility =
            insets.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())
        val systemGestures = insets.getInsets(WindowInsetsCompat.Type.systemGestures())
        val insetBottom = max(navBars.bottom, max(navBarsIgnoringVisibility.bottom, systemGestures.bottom))
        if (insetBottom > 0) return insetBottom
        if (!isLikelyUsingSoftwareNavigationKeys()) return 0
        return getNavigationBarHeightFromRes()
    }

    private fun syncNavigationBarColor(bottomColor: Int) {
        val insets = ViewCompat.getRootWindowInsets(binding.root)
        val navBottom = insets?.getInsets(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        val navBottomIgnoringVisibility =
            insets?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.navigationBars())?.bottom ?: 0
        val hasVirtualNavBar = navBottom > 0 || isLikelyUsingSoftwareNavigationKeys()
            || navBottomIgnoringVisibility > 0
        val targetNavColor = if (hasVirtualNavBar) {
            android.graphics.Color.WHITE
        } else if (bottomColor == android.graphics.Color.TRANSPARENT) {
            android.graphics.Color.BLACK
        } else {
            bottomColor
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        window.navigationBarColor = targetNavColor
        WindowInsetsControllerCompat(window, window.decorView).isAppearanceLightNavigationBars =
            targetNavColor == android.graphics.Color.WHITE
    }

    private fun isLikelyUsingSoftwareNavigationKeys(): Boolean {
        val hasMenuKey = ViewConfiguration.get(this).hasPermanentMenuKey()
        val hasBackKey = KeyCharacterMap.deviceHasKey(KeyEvent.KEYCODE_BACK)
        return !hasMenuKey && !hasBackKey
    }

    private fun getNavigationBarHeightFromRes(): Int {
        val resId = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (resId > 0) resources.getDimensionPixelSize(resId) else 0
    }

    /**
     * 暂停或继续视频录制
     */
    private fun pauseOrResumeVideoRecording() {
        if (!isVideoRecording || mediaRecorder == null) {
            LogUtil.d(
                TAG,
                "pauseOrResumeVideoRecording skip, recording=$isVideoRecording mediaRecorder=$mediaRecorder"
            )
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) {
            LogUtil.d(
                TAG,
                "pauseOrResumeVideoRecording not support pause on sdk=${Build.VERSION.SDK_INT}"
            )
            Toast.makeText(this, "当前系统不支持暂停录制", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            if (!isVideoPaused) {
                LogUtil.d(TAG, "pauseOrResumeVideoRecording pause video")
                mediaRecorder?.pause()
                if (videoRecordingUseRealtimeWatermark) {
                    glVideoWatermarkRecorder?.setPaused(true)
                }
                isVideoPaused = true
                binding.tvVideoPauseLabel.text = "继续"
                binding.ivVideoPause.setImageResource(R.drawable.tab2_icon_18)
            } else {
                LogUtil.d(TAG, "pauseOrResumeVideoRecording resume video")
                mediaRecorder?.resume()
                if (videoRecordingUseRealtimeWatermark) {
                    glVideoWatermarkRecorder?.setPaused(false)
                }
                isVideoPaused = false
                binding.tvVideoPauseLabel.text = "暂停"
                binding.ivVideoPause.setImageResource(R.drawable.tab2_icon_17)
                videoTimerHandler.removeCallbacks(videoTimerRunnable)
                videoTimerHandler.postDelayed(videoTimerRunnable, 1000L)
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "pauseOrResumeVideoRecording exception=${e.message}")
            e.printStackTrace()
            Toast.makeText(this, "操作失败", Toast.LENGTH_SHORT).show()
        }
    }

    private fun retryStartVideoRecording(delayMs: Long) {
        isVideoTransitioning = false
        videoRetryHandler.removeCallbacksAndMessages(null)
        videoRetryHandler.postDelayed({
            startVideoRecording()
        }, delayMs)
    }

    /**
     * 准备 MediaRecorder
     */
    private fun prepareMediaRecorder(
        orientationHint: Int,
        videoWidth: Int,
        videoHeight: Int,
    ) {
        releaseMediaRecorder()
        val recorder = MediaRecorder()
        mediaRecorder = recorder

        val outputFile = createVideoOutputFile()
        if (outputFile == null) {
            LogUtil.e(TAG, "prepareMediaRecorder outputFile is null")
            throw IllegalStateException("outputFile is null")
        }
        videoFilePath = outputFile.absolutePath

        recorder.setVideoSource(MediaRecorder.VideoSource.SURFACE)
        recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        recorder.setOutputFile(videoFilePath)
        recorder.setVideoEncoder(MediaRecorder.VideoEncoder.H264)

        recorder.setVideoSize(videoWidth, videoHeight)
        val targetFrameRate = 30
        val targetBitRate = calculateVideoEncodeBitRate(
            videoWidth = videoWidth,
            videoHeight = videoHeight,
            frameRate = targetFrameRate
        )
        recorder.setVideoEncodingBitRate(targetBitRate)
        recorder.setVideoFrameRate(targetFrameRate)

        // orientationHint 是 metadata 旋转（非真正旋转像素）。实时水印默认使用 0，避免二次旋转导致方向错误。
        recorder.setOrientationHint(orientationHint)

        recorder.prepare()
        recorderVideoWidth = videoWidth
        recorderVideoHeight = videoHeight
        LogUtil.d(
            TAG,
            "prepareMediaRecorder success output=$videoFilePath size=${videoWidth}x${videoHeight} " +
                    "bitRate=$targetBitRate frameRate=$targetFrameRate hint=$orientationHint"
        )
    }

    private fun calculateVideoEncodeBitRate(
        videoWidth: Int,
        videoHeight: Int,
        frameRate: Int
    ): Int {
        val safeWidth = videoWidth.coerceAtLeast(2)
        val safeHeight = videoHeight.coerceAtLeast(2)
        val safeFrameRate = frameRate.coerceAtLeast(24)
        val bitsPerPixel = 0.45f
        val calculated = (safeWidth.toLong() * safeHeight.toLong() * safeFrameRate.toLong() * bitsPerPixel)
            .roundToInt()
        return calculated.coerceIn(12_000_000, 50_000_000)
    }

    private fun ensureHdVideoRecordSize(
        baseSize: Pair<Int, Int>,
        targetAspect: Float
    ): Pair<Int, Int> {
        val safeAspect = targetAspect.takeIf { it.isFinite() && it > 0f } ?: return baseSize
        val baseWidth = baseSize.first.coerceAtLeast(2)
        val baseHeight = baseSize.second.coerceAtLeast(2)
        val baseLongEdge = maxOf(baseWidth, baseHeight)
        if (baseLongEdge >= VIDEO_RECORD_HD_LONG_EDGE) {
            return baseWidth to baseHeight
        }

        val portrait = baseHeight >= baseWidth
        val targetWidth: Int
        val targetHeight: Int
        if (portrait) {
            targetHeight = VIDEO_RECORD_HD_LONG_EDGE
            targetWidth = (targetHeight * safeAspect).roundToInt().coerceAtLeast(2)
        } else {
            targetWidth = VIDEO_RECORD_HD_LONG_EDGE
            targetHeight = (targetWidth / safeAspect).roundToInt().coerceAtLeast(2)
        }
        val evenWidth = (targetWidth / 2) * 2
        val evenHeight = (targetHeight / 2) * 2
        LogUtil.d(
            TAG,
            "ensureHdVideoRecordSize base=${baseWidth}x${baseHeight} targetAspect=$safeAspect upgraded=${evenWidth}x${evenHeight}"
        )
        return evenWidth to evenHeight
    }

    private fun buildSafeRecordPreviewSize(
        previewWidth: Int,
        previewHeight: Int,
        videoWidth: Int,
        videoHeight: Int
    ): Pair<Int, Int> {
        val maxW = 1920
        val maxH = 1080
        val pw = previewWidth.coerceAtLeast(2)
        val ph = previewHeight.coerceAtLeast(2)
        val vw = videoWidth.coerceAtLeast(2)
        val vh = videoHeight.coerceAtLeast(2)

        val previewLandscape = pw >= ph
        val targetW: Int
        val targetH: Int
        if (previewLandscape) {
            targetW = minOf(pw, maxW, maxOf(vw, vh))
            targetH = minOf(ph, maxH, minOf(vw, vh))
        } else {
            targetW = minOf(pw, maxH, minOf(vw, vh))
            targetH = minOf(ph, maxW, maxOf(vw, vh))
        }
        val evenW = (targetW / 2) * 2
        val evenH = (targetH / 2) * 2
        return evenW.coerceAtLeast(2) to evenH.coerceAtLeast(2)
    }

    private fun getSessionSafeRecordSize(previewWidth: Int, previewHeight: Int): Pair<Int, Int> {
        val portrait = previewHeight >= previewWidth
        return if (portrait) {
            720 to 1280
        } else {
            1280 to 720
        }
    }

    private fun getSessionLowSpecRecordSize(previewWidth: Int, previewHeight: Int): Pair<Int, Int> {
        val portrait = previewHeight >= previewWidth
        return if (portrait) {
            480 to 640
        } else {
            640 to 480
        }
    }

    /**
     * 录制初始化兼容层：
     * 当目标尺寸不被某些机型编码器支持时，自动降级到更通用分辨率，避免“无法开始录制”。
     */
    private fun prepareMediaRecorderCompat(
        orientationHint: Int,
        videoWidth: Int,
        videoHeight: Int,
    ) {
        val portrait = videoHeight >= videoWidth
        val requestedAspectRaw = videoWidth.toFloat() / videoHeight.toFloat()
        val requestedNormAspect =
            maxOf(videoWidth, videoHeight).toFloat() / minOf(videoWidth, videoHeight).toFloat()
        val isSquareTarget = abs(requestedNormAspect - 1f) < 0.08f
        fun normalizeEven(v: Int): Int = (v.coerceAtLeast(2) / 2) * 2
        fun pair(w: Int, h: Int): Pair<Int, Int> {
            val ew = normalizeEven(w)
            val eh = normalizeEven(h)
            return if (portrait) minOf(ew, eh) to maxOf(ew, eh) else maxOf(ew, eh) to minOf(ew, eh)
        }

        fun addByLongEdge(longEdge: Int, out: LinkedHashSet<Pair<Int, Int>>) {
            if (longEdge <= 0) return
            if (isSquareTarget) {
                out += pair(longEdge, longEdge)
                return
            }
            val w: Int
            val h: Int
            if (portrait) {
                h = longEdge
                w = (h * requestedAspectRaw).roundToInt()
            } else {
                w = longEdge
                h = (w / requestedAspectRaw).roundToInt()
            }
            out += pair(w, h)
        }

        val candidates = linkedSetOf<Pair<Int, Int>>()
        val recorderSupported = getRecorderSupportedSizes()
        if (recorderSupported.isNotEmpty()) {
            val targetLong = maxOf(videoWidth, videoHeight)
            val sortedSupported = recorderSupported
                .map { pair(it.first, it.second) }
                .distinct()
                .sortedWith(
                    compareBy<Pair<Int, Int>> {
                        val norm = maxOf(it.first, it.second).toFloat() / minOf(it.first, it.second).toFloat()
                        abs(norm - requestedNormAspect)
                    }.thenBy { abs(maxOf(it.first, it.second) - targetLong) }
                )
            candidates += sortedSupported
            LogUtil.d(
                TAG,
                "prepareMediaRecorderCompat use camera supported sizes count=${sortedSupported.size} target=${videoWidth}x${videoHeight}"
            )
        }

        if (candidates.isNotEmpty()) {
            var lastError: Throwable? = null
            for ((w, h) in candidates) {
                try {
                    prepareMediaRecorder(orientationHint = orientationHint, videoWidth = w, videoHeight = h)
                    if (w != videoWidth || h != videoHeight) {
                        LogUtil.d(TAG, "prepareMediaRecorderCompat fallback(size-supported)=$w x $h")
                    }
                    return
                } catch (e: Throwable) {
                    lastError = e
                    LogUtil.e(TAG, "prepareMediaRecorderCompat failed(size-supported)=$w x $h err=${e.message}")
                    try {
                        releaseMediaRecorder()
                    } catch (_: Throwable) {
                    }
                }
            }
            throw IllegalStateException(
                "prepareMediaRecorderCompat failed with all supported sizes, lastErr=${lastError?.message}",
                lastError
            )
        }

        // 兜底：极少数机型拿不到 supported sizes 时，回退为经验候选。
        candidates.clear()
        // 首选先限幅，避免 3072x3072 这类大尺寸直接触发 prepare 失败。
        run {
            val reqLong = maxOf(videoWidth, videoHeight)
            val reqMax = if (isSquareTarget) 1080 else 1920
            val scale = if (reqLong > reqMax) reqMax.toFloat() / reqLong.toFloat() else 1f
            val safeW = (videoWidth * scale).roundToInt().coerceAtLeast(2)
            val safeH = (videoHeight * scale).roundToInt().coerceAtLeast(2)
            candidates += pair(safeW, safeH)
        }

        if (isSquareTarget) {
            addByLongEdge(1080, candidates)
            addByLongEdge(720, candidates)
            addByLongEdge(480, candidates)
        } else {
            addByLongEdge(1920, candidates)
            addByLongEdge(1440, candidates)
            addByLongEdge(1280, candidates)
            addByLongEdge(1080, candidates)
            addByLongEdge(960, candidates)
            addByLongEdge(720, candidates)
            addByLongEdge(640, candidates)
            addByLongEdge(540, candidates)
            addByLongEdge(480, candidates)
        }

        // 兜底标准尺寸族
        candidates += pair(1080, 1920)
        candidates += pair(720, 1280)
        candidates += pair(540, 960)
        candidates += pair(480, 640)
        candidates += pair(1080, 1080)
        candidates += pair(720, 720)
        candidates += pair(480, 480)

        var lastError: Throwable? = null
        for ((w, h) in candidates) {
            try {
                prepareMediaRecorder(orientationHint = orientationHint, videoWidth = w, videoHeight = h)
                if (w != videoWidth || h != videoHeight) {
                    LogUtil.d(TAG, "prepareMediaRecorderCompat fallback size=$w x $h")
                }
                return
            } catch (e: Throwable) {
                lastError = e
                LogUtil.e(TAG, "prepareMediaRecorderCompat failed size=$w x $h err=${e.message}")
                try {
                    releaseMediaRecorder()
                } catch (_: Throwable) {
                }
            }
        }
        throw IllegalStateException(
            "prepareMediaRecorderCompat failed with all candidates, lastErr=${lastError?.message}",
            lastError
        )
    }

    private fun getRecorderSupportedSizes(): List<Pair<Int, Int>> {
        return try {
            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            val map = characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            val sizes = map?.getOutputSizes(MediaRecorder::class.java) ?: return emptyList()
            sizes.map { it.width to it.height }
        } catch (t: Throwable) {
            LogUtil.e(TAG, "getRecorderSupportedSizes exception=${t.message}")
            emptyList()
        }
    }

    private fun chooseStablePreviewSize(candidates: Array<Size>, preferVideo: Boolean): Size {
        if (candidates.isEmpty()) return Size(1280, 720)
        val targetAspect = if (preferVideo) (16f / 9f) else (4f / 3f)
        val filtered = candidates.filter {
            val longEdge = maxOf(it.width, it.height)
            longEdge <= 1920
        }.ifEmpty { candidates.toList() }
        return filtered.minWithOrNull(
            compareBy<Size> {
                val aspect = maxOf(it.width, it.height).toFloat() / minOf(it.width, it.height).toFloat()
                abs(aspect - targetAspect)
            }.thenByDescending { it.width * it.height }
        ) ?: candidates[0]
    }


    private fun getTargetAspectRatio(ratio: EnumUtils.PreviewRatio): Float {
        return when (ratio) {
            EnumUtils.PreviewRatio.RATIO_1_1 -> 1f
            EnumUtils.PreviewRatio.RATIO_3_4 -> 3f / 4f
            EnumUtils.PreviewRatio.RATIO_9_16 -> 9f / 16f
        }
    }

    private fun getTargetVideoAspectRatio(): Float {
        return getTargetAspectRatio(currentPreviewRatio)
    }

    private fun cropBitmapCenterToAspect(bitmap: Bitmap, targetAspect: Float): Bitmap {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) {
            return bitmap
        }
        val safeTarget = targetAspect.takeIf { it.isFinite() && it > 0f } ?: return bitmap
        val currentAspect = width.toFloat() / height.toFloat()
        if (abs(currentAspect - safeTarget) < 0.002f) {
            return bitmap
        }

        val cropX: Int
        val cropY: Int
        val cropW: Int
        val cropH: Int
        if (currentAspect > safeTarget) {
            // Too wide: crop left/right
            cropH = height
            cropW = (height.toFloat() * safeTarget).roundToInt().coerceIn(1, width)
            cropX = ((width - cropW) / 2).coerceAtLeast(0)
            cropY = 0
        } else {
            // Too tall: crop top/bottom
            cropW = width
            cropH = (width.toFloat() / safeTarget).roundToInt().coerceIn(1, height)
            cropX = 0
            cropY = ((height - cropH) / 2).coerceAtLeast(0)
        }
        if (cropW <= 0 || cropH <= 0 || cropX < 0 || cropY < 0 || cropX + cropW > width || cropY + cropH > height) {
            return bitmap
        }
        if (cropW == width && cropH == height) {
            return bitmap
        }

        return try {
            LogUtil.d(
                TAG,
                "cropBitmapCenterToAspect src=${width}x${height} aspect=$currentAspect target=$safeTarget crop=${cropW}x${cropH} at ($cropX,$cropY)"
            )
            val outConfig = bitmap.config ?: Bitmap.Config.ARGB_8888
            val outBitmap = Bitmap.createBitmap(cropW, cropH, outConfig)
            val canvas = Canvas(outBitmap)
            val srcRect = Rect(cropX, cropY, cropX + cropW, cropY + cropH)
            val dstRect = Rect(0, 0, cropW, cropH)
            canvas.drawBitmap(bitmap, srcRect, dstRect, null)
            outBitmap
        } catch (e: Exception) {
            LogUtil.e(TAG, "cropBitmapCenterToAspect exception=${e.message}")
            bitmap
        }
    }

    private fun calculateVideoOutputSize(
        inputWidth: Int,
        inputHeight: Int,
        targetAspect: Float,
    ): Pair<Int, Int> {
        val inW = inputWidth.coerceAtLeast(1)
        val inH = inputHeight.coerceAtLeast(1)
        val inputAspect = inW.toFloat() / inH.toFloat()

        val rawW: Int
        val rawH: Int
        if (inputAspect > targetAspect) {
            rawH = inH
            rawW = (inH.toFloat() * targetAspect).toInt()
        } else {
            rawW = inW
            rawH = (inW.toFloat() / targetAspect).toInt()
        }
        var outW = (rawW.coerceIn(2, inW) / 2) * 2
        var outH = (rawH.coerceIn(2, inH) / 2) * 2

        // 再做一层硬限幅，避免编码器收到超大尺寸（例如 3072x3072）导致 prepare 失败。
        val isSquareTarget = abs(targetAspect - 1f) < 0.08f
        val maxLongEdge = if (isSquareTarget) 1080 else 1920
        val longEdge = maxOf(outW, outH)
        if (longEdge > maxLongEdge) {
            val scale = maxLongEdge.toFloat() / longEdge.toFloat()
            outW = (((outW * scale).toInt().coerceAtLeast(2)) / 2) * 2
            outH = (((outH * scale).toInt().coerceAtLeast(2)) / 2) * 2
        }

        LogUtil.d(
            TAG,
            "calculateVideoOutputSize input=${inW}x${inH} inputAspect=$inputAspect targetAspect=$targetAspect output=${outW}x${outH} ratio=$currentPreviewRatio"
        )
        return outW to outH
    }

    /**
     * 视频输出文件
     */
    private fun createVideoOutputFile(): File? {
        val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES)
        if (dir == null) {
            LogUtil.e(TAG, "createVideoOutputFile dir is null")
            return null
        }
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val fileName = "Watermark_${System.currentTimeMillis()}.mp4"
        return File(dir, fileName)
    }

    /**
     * 释放 MediaRecorder
     */
    private fun releaseMediaRecorder() {
        try {
            releaseGlVideoWatermarkRecorder(reason = "releaseMediaRecorder")
            mediaRecorder?.reset()
            mediaRecorder?.release()
        } catch (e: Exception) {
            LogUtil.e(TAG, "releaseMediaRecorder exception=${e.message}")
            e.printStackTrace()
        }
        mediaRecorder = null
        activeRepeatingRequestBuilder = previewRequestBuilder
    }

    /**
     * 更新视频录制计时文本
     */
    private fun updateVideoDurationText() {
        val minutes = videoElapsedSeconds / 60
        val seconds = videoElapsedSeconds % 60
        val text = String.format(java.util.Locale.getDefault(), "%02d:%02d", minutes, seconds)
        binding.tvVideoDuration.text = text
    }

    /**
     * 启动视频离线加水印任务
     */
    private fun startVideoWatermarkTask(
        inputPath: String,
        previousSegmentPaths: List<String> = emptyList()
    ) {
        LogUtil.d(TAG, "startVideoWatermarkTask inputPath=$inputPath previousSegments=${previousSegmentPaths.size}")
        traceVideoSave("startVideoWatermarkTask inputPath=$inputPath previousSegments=${previousSegmentPaths.size}")
        val preview = previewSize
        if (preview == null) {
            LogUtil.d(TAG, "startVideoWatermarkTask previewSize is null")
            traceVideoSave("startVideoWatermarkTask previewSize is null")
            Toast.makeText(this, "视频尺寸未知，无法加水印", Toast.LENGTH_SHORT).show()
            return
        }
        if (!File(inputPath).exists()) {
            LogUtil.d(TAG, "startVideoWatermarkTask input file not exist")
            traceVideoSave("startVideoWatermarkTask input file not exist")
            Toast.makeText(this, "原始视频不存在，无法加水印", Toast.LENGTH_SHORT).show()
            return
        }

        val ratioAtRecord = lastVideoRecordPreviewRatio
        val targetAspect = getTargetAspectRatio(ratioAtRecord)
        val safeTargetAspect = targetAspect.takeIf { it.isFinite() && it > 0f } ?: (3f / 4f)
        Thread {
            var inputCacheFile: File? = null
            var effectiveInputPath = inputPath
            var sourceSegmentPathsForCleanup: List<String> = emptyList()
            var watermarkFile: File? = null
            try {
                val preparedInput = prepareVideoInputForFinalSave(inputPath, previousSegmentPaths)
                if (preparedInput == null) {
                    traceVideoSave("startVideoWatermarkTask prepareVideoInputForFinalSave failed input=$inputPath previousSegments=${previousSegmentPaths.size}")
                    val rawPaths = previousSegmentPaths.plus(inputPath).distinct()
                        .filter { it.isNotBlank() && File(it).exists() }
                    if (rawPaths.isNotEmpty()) {
                        MediaScannerConnection.scanFile(
                            this,
                            rawPaths.toTypedArray(),
                            Array(rawPaths.size) { "video/mp4" },
                            null
                        )
                    }
                    runOnUiThread {
                        Toast.makeText(this, "视频合成失败，已保留原始分段", Toast.LENGTH_SHORT).show()
                    }
                    return@Thread
                }
                effectiveInputPath = preparedInput.inputPath
                sourceSegmentPathsForCleanup = preparedInput.sourceSegmentPaths

                traceVideoSave("startVideoWatermarkTask before refreshWatermarkTexts")
                refreshWatermarkTexts()
                syncWatermarkLayoutBeforeVideoExport()
                traceVideoSave("startVideoWatermarkTask after refreshWatermarkTexts")
                traceVideoSave("startVideoWatermarkTask before generateWatermarkImageFile")
                watermarkFile = generateWatermarkImageFile(
                    inputPath = effectiveInputPath,
                    targetAspect = safeTargetAspect
                )
                traceVideoSave("startVideoWatermarkTask after generateWatermarkImageFile file=${watermarkFile?.absolutePath}")
                if (watermarkFile == null || !watermarkFile.exists()) {
                    LogUtil.d(TAG, "startVideoWatermarkTask watermark file create failed")
                    traceVideoSave("startVideoWatermarkTask watermark file create failed")
                    if (sourceSegmentPathsForCleanup.isNotEmpty()) {
                        deleteVideoFiles(sourceSegmentPathsForCleanup)
                    }
                    MediaScannerConnection.scanFile(
                        this,
                        arrayOf(effectiveInputPath),
                        arrayOf("video/mp4"),
                        null
                    )
                    runOnUiThread {
                        Toast.makeText(this, "生成水印失败，已保留原始视频", Toast.LENGTH_SHORT).show()
                    }
                    return@Thread
                }

                val outputFile = createWatermarkedVideoOutputFile()
                if (outputFile == null) {
                    LogUtil.d(TAG, "startVideoWatermarkTask outputFile is null")
                    traceVideoSave("startVideoWatermarkTask outputFile is null")
                    watermarkFile.delete()
                    if (sourceSegmentPathsForCleanup.isNotEmpty()) {
                        deleteVideoFiles(sourceSegmentPathsForCleanup)
                    }
                    MediaScannerConnection.scanFile(
                        this,
                        arrayOf(effectiveInputPath),
                        arrayOf("video/mp4"),
                        null
                    )
                    runOnUiThread {
                        Toast.makeText(this, "创建水印视频失败，已保留原始视频", Toast.LENGTH_SHORT).show()
                    }
                    return@Thread
                }

                val watermark = watermarkFile.absolutePath
                val output = outputFile.absolutePath
                val wmScale = currentWatermarkScaleForCapture.coerceAtLeast(0.1f)
                val input = effectiveInputPath
                LogUtil.d(
                    TAG,
                    "startVideoWatermarkTask thread run, input=$input watermark=$watermark output=$output"
                )
                val ffmpegTimeoutMs = calculateVideoWatermarkTimeoutMs(input)
                traceVideoSave("startVideoWatermarkTask ffmpegTimeoutMs=$ffmpegTimeoutMs input=$input")
                val cropFilter =
                    "crop=" +
                            "w='if(gt(iw/ih,$safeTargetAspect),trunc(ih*$safeTargetAspect/2)*2,trunc(iw/2)*2)'" +
                            ":h='if(gt(iw/ih,$safeTargetAspect),trunc(ih/2)*2,trunc(iw/$safeTargetAspect/2)*2)'" +
                            ":x='(iw-ow)/2':y='(ih-oh)/2'"
                val fullOverlayFilter = buildFullFrameVideoWatermarkFilter(
                    inputPath = input,
                    targetAspect = safeTargetAspect
                )
                val legacyFilter =
                    "[0:v]setsar=1,$cropFilter,setsar=1[base];" +
                            "[1:v]scale=iw*$wmScale:ih*$wmScale:flags=lanczos[wm];" +
                            "[base][wm]overlay=main_w*0.05:main_h*0.95-overlay_h,setsar=1[v]"
                val filterCandidates = buildList {
                    if (!fullOverlayFilter.isNullOrBlank()) {
                        add(fullOverlayFilter)
                    } else {
                        add(legacyFilter)
                    }
                }.distinct()
                var rc = Config.RETURN_CODE_CANCEL
                for ((index, filter) in filterCandidates.withIndex()) {
                    val commandCandidates = listOf(
                        "h264_no_audio" to arrayOf(
                            "-y",
                            "-i", input,
                            "-i", watermark,
                            "-filter_complex", filter,
                            "-map", "[v]",
                            "-c:v", "libx264",
                            "-crf", VIDEO_WATERMARK_H264_CRF_VALUE,
                            "-preset", VIDEO_WATERMARK_H264_PRESET,
                            "-pix_fmt", "yuv420p",
                            output
                        ),
                        "h264_aac_audio" to arrayOf(
                            "-y",
                            "-i", input,
                            "-i", watermark,
                            "-filter_complex", filter,
                            "-map", "[v]",
                            "-map", "0:a?",
                            "-c:v", "libx264",
                            "-crf", VIDEO_WATERMARK_H264_CRF_VALUE,
                            "-preset", VIDEO_WATERMARK_H264_PRESET,
                            "-c:a", "aac",
                            "-b:a", "192k",
                            "-pix_fmt", "yuv420p",
                            output
                        ),
                        "h264_copy_audio" to arrayOf(
                            "-y",
                            "-i", input,
                            "-i", watermark,
                            "-filter_complex", filter,
                            "-map", "[v]",
                            "-map", "0:a?",
                            "-c:v", "libx264",
                            "-crf", VIDEO_WATERMARK_H264_CRF_VALUE,
                            "-preset", VIDEO_WATERMARK_H264_PRESET,
                            "-c:a", "copy",
                            "-pix_fmt", "yuv420p",
                            output
                        ),
                        "mpeg4_no_audio" to arrayOf(
                            "-y",
                            "-i", input,
                            "-i", watermark,
                            "-filter_complex", filter,
                            "-map", "[v]",
                            "-c:v", "mpeg4",
                            "-q:v", VIDEO_WATERMARK_MPEG4_Q_VALUE,
                            "-pix_fmt", "yuv420p",
                            output
                        ),
                        "mpeg4_aac_audio" to arrayOf(
                            "-y",
                            "-i", input,
                            "-i", watermark,
                            "-filter_complex", filter,
                            "-map", "[v]",
                            "-map", "0:a?",
                            "-c:v", "mpeg4",
                            "-q:v", VIDEO_WATERMARK_MPEG4_Q_VALUE,
                            "-c:a", "aac",
                            "-b:a", "128k",
                            "-pix_fmt", "yuv420p",
                            output
                        ),
                        "mpeg4_copy_audio" to arrayOf(
                            "-y",
                            "-i", input,
                            "-i", watermark,
                            "-filter_complex", filter,
                            "-map", "[v]",
                            "-map", "0:a?",
                            "-c:v", "mpeg4",
                            "-q:v", VIDEO_WATERMARK_MPEG4_Q_VALUE,
                            "-c:a", "copy",
                            "-pix_fmt", "yuv420p",
                            output
                        )
                    )
                    for ((stage, command) in commandCandidates) {
                        LogUtil.d(
                            TAG,
                            "startVideoWatermarkTask ffmpeg command filterIndex=$index stage=$stage ${command.joinToString(" ")}"
                        )
                        rc = executeFfmpegCommandWithTimeout(
                            command = command,
                            stage = stage,
                            filterIndex = index,
                            timeoutMs = ffmpegTimeoutMs
                        )
                        if (rc == Config.RETURN_CODE_SUCCESS) {
                            break
                        }
                        val lastOutput = try {
                            Config.getLastCommandOutput()
                        } catch (e: Exception) {
                            "getLastCommandOutput exception=${e.message}"
                        }
                        if (!lastOutput.isNullOrBlank()) {
                            traceVideoSave("startVideoWatermarkTask ffmpeg output stage=$stage filterIndex=$index $lastOutput")
                        }
                        deleteVideoFiles(listOf(output))
                    }
                    if (rc == Config.RETURN_CODE_SUCCESS) {
                        break
                    }
                }
                LogUtil.d(TAG, "startVideoWatermarkTask ffmpeg returnCode=$rc")
                traceVideoSave("startVideoWatermarkTask ffmpeg returnCode=$rc")
                val ffmpegOutput = try {
                    Config.getLastCommandOutput()
                } catch (e: Exception) {
                    "getLastCommandOutput exception=${e.message}"
                }
                if (!ffmpegOutput.isNullOrBlank()) {
                    traceVideoSave("startVideoWatermarkTask ffmpeg output=$ffmpegOutput")
                }
                watermarkFile.delete()
                if (rc == Config.RETURN_CODE_SUCCESS && File(output).exists() && File(output).length() > 0L) {
                    LogUtil.d(TAG, "startVideoWatermarkTask success, output=$output start save to gallery")
                    if (inputCacheFile != null && inputCacheFile.exists()) {
                        inputCacheFile.delete()
                    }
                    deleteVideoFiles(sourceSegmentPathsForCleanup)
                    if (sourceSegmentPathsForCleanup.isNotEmpty() || input != inputPath) {
                        deleteVideoFiles(listOf(input))
                    } else {
                        File(inputPath).delete()
                    }
                    val savedPathOrUri = saveVideoToGallery(output)
                    if (!savedPathOrUri.isNullOrEmpty()) {
                        LogUtil.d(TAG, "startVideoWatermarkTask saveVideoToGallery success pathOrUri=$savedPathOrUri")
                        traceVideoSave("startVideoWatermarkTask saveVideoToGallery success pathOrUri=$savedPathOrUri")
                        recordRecentWatermark()
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            deleteVideoFiles(listOf(output))
                        }
                    } else {
                        LogUtil.d(TAG, "startVideoWatermarkTask saveVideoToGallery failed, fallback scanFile")
                        traceVideoSave("startVideoWatermarkTask saveVideoToGallery failed, fallback scanFile")
                        MediaScannerConnection.scanFile(
                            this,
                            arrayOf(output),
                            arrayOf("video/mp4")
                        ) { path, _ ->
                            LogUtil.d(TAG, "startVideoWatermarkTask fallback scan output path=$path")
                        }
                    }
                    runOnUiThread {
                        Toast.makeText(this, "已生成带水印视频", Toast.LENGTH_SHORT).show()
                    }
                } else {
                    if (inputCacheFile != null && inputCacheFile.exists()) {
                        inputCacheFile.delete()
                    }
                    if (sourceSegmentPathsForCleanup.isNotEmpty()) {
                        deleteVideoFiles(sourceSegmentPathsForCleanup)
                    }
                    LogUtil.d(TAG, "startVideoWatermarkTask ffmpeg failed, keep input video")
                    traceVideoSave("startVideoWatermarkTask ffmpeg failed, keep input video")
                    MediaScannerConnection.scanFile(
                        this,
                        arrayOf(input),
                        arrayOf("video/mp4"),
                        null
                    )
                    runOnUiThread {
                        Toast.makeText(this, "生成带水印视频失败，已保留原始视频", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "startVideoWatermarkTask thread exception=${e.message}")
                traceVideoSave("startVideoWatermarkTask thread exception=${e.message}")
                e.printStackTrace()
                try {
                    watermarkFile?.delete()
                } catch (_: Exception) {
                }
                runOnUiThread {
                    Toast.makeText(this, "生成带水印视频异常，已保留原始视频", Toast.LENGTH_SHORT).show()
                }
            }
        }.start()
    }
    private fun normalizeCapturedBitmapOrientation(bitmap: Bitmap, sourceBytes: ByteArray): Bitmap {
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(sourceBytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

        if (orientation == ExifInterface.ORIENTATION_NORMAL ||
            orientation == ExifInterface.ORIENTATION_UNDEFINED
        ) {
            return bitmap
        }

        return try {
            val matrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> preScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> preScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        postRotate(90f)
                        preScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        postRotate(270f)
                        preScale(-1f, 1f)
                    }
                }
            }
            LogUtil.d(
                TAG,
                "normalizeCapturedBitmapOrientation src=${bitmap.width}x${bitmap.height} orientation=$orientation"
            )
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            LogUtil.e(TAG, "normalizeCapturedBitmapOrientation exception=${e.message}")
            bitmap
        }
    }

    private fun rotateBitmapToMatchPreviewIfNeeded(
        bitmap: Bitmap,
        degrees: Int,
        previewWidth: Int,
        previewHeight: Int
    ): Bitmap {
        val normalized = ((degrees % 360) + 360) % 360
        val targetPreviewWidth = previewWidth.coerceAtLeast(0)
        val targetPreviewHeight = previewHeight.coerceAtLeast(0)
        val previewIsPortrait = targetPreviewHeight > targetPreviewWidth
        val bitmapIsPortrait = bitmap.height > bitmap.width
        val shouldRotateToMatchPreview =
            previewIsPortrait != bitmapIsPortrait && (normalized == 90 || normalized == 270)
        if (!shouldRotateToMatchPreview) {
            return bitmap
        }
        return try {
            val matrix = Matrix().apply {
                postRotate(normalized.toFloat())
            }
            LogUtil.d(
                TAG,
                "rotateBitmapToMatchPreviewIfNeeded src=${bitmap.width}x${bitmap.height} " +
                    "degrees=$normalized preview=${targetPreviewWidth}x${targetPreviewHeight}"
            )
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        } catch (e: Exception) {
            LogUtil.e(TAG, "rotateBitmapToMatchPreviewIfNeeded exception=${e.message}")
            bitmap
        }
    }

    private fun getStillCaptureJpegOrientation(displayRotation: Int): Int {
        val baseOrientation = orientations.get(displayRotation)
        return ((baseOrientation + sensorOrientation + 270) % 360)
    }

    private fun syncWatermarkLayoutBeforeVideoExport() {
        val watermarkRoot = binding.flWatermark
        val rootWidth = watermarkRoot.width
        val rootHeight = watermarkRoot.height
        if (rootWidth <= 0 || rootHeight <= 0) {
            LogUtil.d(
                TAG,
                "syncWatermarkLayoutBeforeVideoExport skip invalid root size=${rootWidth}x${rootHeight}"
            )
            return
        }
        val left = watermarkRoot.left
        val top = watermarkRoot.top
        watermarkRoot.measure(
            View.MeasureSpec.makeMeasureSpec(rootWidth, View.MeasureSpec.EXACTLY),
            View.MeasureSpec.makeMeasureSpec(rootHeight, View.MeasureSpec.EXACTLY)
        )
        watermarkRoot.layout(
            left,
            top,
            left + watermarkRoot.measuredWidth,
            top + watermarkRoot.measuredHeight
        )
        watermarkRoot.invalidate()
        binding.llWatermarkContent.invalidate()
        binding.rlMini.invalidate()
        LogUtil.d(
            TAG,
            "syncWatermarkLayoutBeforeVideoExport root=${watermarkRoot.measuredWidth}x${watermarkRoot.measuredHeight} " +
                "main=${binding.llWatermarkContent.width}x${binding.llWatermarkContent.height} " +
                "mini=${binding.rlMini.width}x${binding.rlMini.height} time=${watermarkTimeView?.text}"
        )
    }

    private fun executeFfmpegCommandWithTimeout(
        command: Array<String>,
        stage: String,
        filterIndex: Int,
        timeoutMs: Long
    ): Int {
        val resultRef = AtomicInteger(Config.RETURN_CODE_CANCEL)
        val latch = CountDownLatch(1)
        traceVideoSave("executeFfmpegCommandWithTimeout start stage=$stage filterIndex=$filterIndex timeoutMs=$timeoutMs")
        val executionId = FFmpeg.executeAsync(command) { callbackExecutionId, returnCode ->
            resultRef.set(returnCode)
            traceVideoSave(
                "executeFfmpegCommandWithTimeout callback stage=$stage filterIndex=$filterIndex " +
                    "executionId=$callbackExecutionId returnCode=$returnCode"
            )
            latch.countDown()
        }
        traceVideoSave(
            "executeFfmpegCommandWithTimeout submitted stage=$stage filterIndex=$filterIndex executionId=$executionId"
        )
        val completed = latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        if (!completed) {
            traceVideoSave(
                "executeFfmpegCommandWithTimeout timeout stage=$stage filterIndex=$filterIndex executionId=$executionId"
            )
            FFmpeg.cancel(executionId)
            latch.await(3, TimeUnit.SECONDS)
        }
        return resultRef.get()
    }

    private fun calculateVideoWatermarkTimeoutMs(inputPath: String): Long {
        val durationMs = readVideoDurationMsForWatermarkExport(inputPath) ?: return VIDEO_WATERMARK_FFMPEG_MIN_TIMEOUT_MS
        val calculated = durationMs * 5L + 15_000L
        return calculated.coerceIn(
            VIDEO_WATERMARK_FFMPEG_MIN_TIMEOUT_MS,
            VIDEO_WATERMARK_FFMPEG_MAX_TIMEOUT_MS
        )
    }

    private fun copyVideoInputToCache(inputPath: String): File? {
        return try {
            val inputFile = File(inputPath)
            if (!inputFile.exists() || inputFile.length() <= 0L) {
                LogUtil.d(TAG, "copyVideoInputToCache invalid input path=$inputPath")
                traceVideoSave("copyVideoInputToCache invalid input path=$inputPath")
                return null
            }
            val outDir = File(cacheDir, "video_input")
            if (!outDir.exists()) {
                outDir.mkdirs()
            }
            val outFile = File(outDir, "input_${System.currentTimeMillis()}.mp4")
            FileInputStream(inputFile).use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                }
            }
            traceVideoSave("copyVideoInputToCache success path=${outFile.absolutePath} size=${outFile.length()}")
            outFile
        } catch (e: Exception) {
            LogUtil.e(TAG, "copyVideoInputToCache exception=${e.message}")
            traceVideoSave("copyVideoInputToCache exception=${e.message}")
            null
        }
    }

    /**
     * 释放实时加水印录制器
     */
    private fun releaseGlVideoWatermarkRecorder(reason: String) {
        val recorder = glVideoWatermarkRecorder ?: return
        LogUtil.d(TAG, "releaseGlVideoWatermarkRecorder reason=$reason")
        try {
            recorder.release()
        } catch (e: Exception) {
            LogUtil.e(TAG, "releaseGlVideoWatermarkRecorder exception=${e.message}")
            e.printStackTrace()
        }
        glVideoWatermarkRecorder = null
    }

    /**
     * 生成当前水印视图对应的 Bitmap（用于录制期实时叠加到视频）
     */
    private fun generateWatermarkBitmapForVideo(): Bitmap? {
        return try {
            val bmp = generateFullVideoOverlayBitmap()
            if (bmp != null) {
                LogUtil.d(
                    TAG,
                    "generateWatermarkBitmapForVideo success size=${bmp.width}x${bmp.height}"
                )
            }
            bmp
        } catch (e: Exception) {
            LogUtil.e(TAG, "generateWatermarkBitmapForVideo exception=${e.message}")
            e.printStackTrace()
            null
        }
    }

    /**
     * 生成当前水印视图对应的 PNG 图片
     */
    private fun generateWatermarkImageFile(
        inputPath: String,
        targetAspect: Float
    ): File? {
        return try {
            val videoSize = readVideoSizeForWatermarkExport(inputPath)
            if (videoSize == null) {
                LogUtil.d(TAG, "generateWatermarkImageFile video size is null input=$inputPath")
                return null
            }
            val outputSize = calculateVideoOutputSize(
                inputWidth = videoSize.first,
                inputHeight = videoSize.second,
                targetAspect = targetAspect
            )
            val renderWidth =
                (outputSize.first * VIDEO_EXPORT_OVERLAY_BITMAP_SCALE).roundToInt().coerceAtLeast(2)
            val renderHeight =
                (outputSize.second * VIDEO_EXPORT_OVERLAY_BITMAP_SCALE).roundToInt().coerceAtLeast(2)
            val bmp = generateVideoExportOverlayBitmap(
                targetWidth = renderWidth,
                targetHeight = renderHeight
            )
            if (bmp == null || bmp.width <= 0 || bmp.height <= 0) {
                LogUtil.d(TAG, "generateWatermarkImageFile export overlay bitmap is null")
                return null
            }
            val dir = File(cacheDir, "video_watermark")
            if (!dir.exists()) {
                dir.mkdirs()
            }
            val file = File(dir, "wm_${System.currentTimeMillis()}.png")
            FileOutputStream(file).use { output ->
                bmp.compress(Bitmap.CompressFormat.PNG, 100, output)
            }
            bmp.recycle()
            LogUtil.d(
                TAG,
                "generateWatermarkImageFile success path=${file.absolutePath} " +
                    "videoSize=${videoSize.first}x${videoSize.second} outputSize=${outputSize.first}x${outputSize.second} " +
                    "renderSize=${renderWidth}x${renderHeight}"
            )
            file
        } catch (e: Exception) {
            LogUtil.e(TAG, "generateWatermarkImageFile exception=${e.message}")
            e.printStackTrace()
            null
        }
    }

    private fun generateVideoExportOverlayBitmap(
        targetWidth: Int,
        targetHeight: Int
    ): Bitmap? {
        if (targetWidth <= 0 || targetHeight <= 0) {
            LogUtil.d(
                TAG,
                "generateVideoExportOverlayBitmap invalid size=${targetWidth}x${targetHeight}"
            )
            return null
        }
        var resultBitmap = Bitmap.createBitmap(
            targetWidth,
            targetHeight,
            Bitmap.Config.ARGB_8888
        )
        resultBitmap.eraseColor(android.graphics.Color.TRANSPARENT)
        var hasContent = false

        val mainBitmap = applyMainWatermarkToBitmap(
            originalBitmap = resultBitmap,
            renderSupersampleFloor = VIDEO_EXPORT_WATERMARK_SUPERSAMPLE
        )
        if (mainBitmap !== resultBitmap) {
            resultBitmap.recycle()
            resultBitmap = mainBitmap
            hasContent = true
        }

        val miniBitmap = applyMiniWatermarkToBitmap(
            originalBitmap = resultBitmap,
            renderSupersampleFloor = VIDEO_EXPORT_WATERMARK_SUPERSAMPLE
        )
        if (miniBitmap !== resultBitmap) {
            resultBitmap.recycle()
            resultBitmap = miniBitmap
            hasContent = true
        }

        if (!hasContent) {
            resultBitmap.recycle()
            LogUtil.d(TAG, "generateVideoExportOverlayBitmap no visible watermark content")
            return null
        }
        LogUtil.d(
            TAG,
            "generateVideoExportOverlayBitmap success size=${resultBitmap.width}x${resultBitmap.height}"
        )
        return resultBitmap
    }

    private fun buildFullFrameVideoWatermarkFilter(
        inputPath: String,
        targetAspect: Float
    ): String? {
        val videoSize = readVideoSizeForWatermarkExport(inputPath) ?: run {
            traceVideoSave("buildFullFrameVideoWatermarkFilter videoSize null input=$inputPath")
            return null
        }
        val outputSize = calculateVideoOutputSize(
            inputWidth = videoSize.first,
            inputHeight = videoSize.second,
            targetAspect = targetAspect
        )
        val outputWidth = outputSize.first.coerceAtLeast(2)
        val outputHeight = outputSize.second.coerceAtLeast(2)
        val filter =
            "[0:v]setsar=1," +
                "crop=" +
                "w='if(gt(iw/ih,$targetAspect),trunc(ih*$targetAspect/2)*2,trunc(iw/2)*2)'" +
                ":h='if(gt(iw/ih,$targetAspect),trunc(ih/2)*2,trunc(iw/$targetAspect/2)*2)'" +
                ":x='(iw-ow)/2':y='(ih-oh)/2'," +
                "setsar=1[base];" +
                "[1:v]scale=$outputWidth:$outputHeight:flags=lanczos[wm];" +
                "[base][wm]overlay=0:0:format=auto,setsar=1[v]"
        traceVideoSave(
            "buildFullFrameVideoWatermarkFilter inputSize=${videoSize.first}x${videoSize.second} " +
                "outputSize=${outputWidth}x${outputHeight}"
        )
        return filter
    }

    private fun generateFullVideoOverlayBitmap(): Bitmap? {
        val targetParent = binding.cameraPreviewContainer
        if (targetParent.width <= 0 || targetParent.height <= 0) {
            LogUtil.d(
                TAG,
                "generateFullVideoOverlayBitmap invalid parent size=${targetParent.width}x${targetParent.height}"
            )
            return null
        }
        val bitmap = Bitmap.createBitmap(
            targetParent.width,
            targetParent.height,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(bitmap)
        canvas.drawColor(android.graphics.Color.TRANSPARENT, android.graphics.PorterDuff.Mode.CLEAR)
        var hasContent = false

        if (binding.flWatermark.visibility == View.VISIBLE && binding.llWatermarkContent.visibility == View.VISIBLE) {
            hasContent = drawViewIntoVideoOverlayCanvas(
                canvas = canvas,
                targetParent = targetParent,
                sourceView = binding.llWatermarkContent
            ) || hasContent
        }

        val isMiniEnabled = MMKVUtils.getBoolean(DataUtils.RIGHT_LOGO, false)
        val hasMiniView = binding.rlMini.visibility == View.VISIBLE && binding.rlMini.childCount > 0
        if (isMiniEnabled && hasMiniView) {
            hasContent = drawViewIntoVideoOverlayCanvas(
                canvas = canvas,
                targetParent = targetParent,
                sourceView = binding.rlMini
            ) || hasContent
        }

        if (!hasContent) {
            bitmap.recycle()
            LogUtil.d(TAG, "generateFullVideoOverlayBitmap no visible watermark content")
            return null
        }
        LogUtil.d(
            TAG,
            "generateFullVideoOverlayBitmap success size=${bitmap.width}x${bitmap.height} miniEnabled=$isMiniEnabled hasMiniView=$hasMiniView"
        )
        return bitmap
    }

    private fun drawViewIntoVideoOverlayCanvas(
        canvas: Canvas,
        targetParent: View,
        sourceView: View
    ): Boolean {
        ensureOverlayViewReadyForExport(sourceView, targetParent)
        if (sourceView.width <= 0 || sourceView.height <= 0 || !sourceView.isShown) {
            LogUtil.d(
                TAG,
                "drawViewIntoVideoOverlayCanvas skip id=${sourceView.id} size=${sourceView.width}x${sourceView.height} shown=${sourceView.isShown}"
            )
            return false
        }
        val parentLocation = IntArray(2)
        val sourceLocation = IntArray(2)
        targetParent.getLocationOnScreen(parentLocation)
        sourceView.getLocationOnScreen(sourceLocation)
        val drawLeft = (sourceLocation[0] - parentLocation[0]).toFloat()
        val drawTop = (sourceLocation[1] - parentLocation[1]).toFloat()
        val alpha = (sourceView.alpha * 255f).roundToInt().coerceIn(0, 255)
        canvas.save()
        canvas.translate(drawLeft, drawTop)
        canvas.translate(sourceView.pivotX, sourceView.pivotY)
        canvas.scale(sourceView.scaleX, sourceView.scaleY)
        canvas.rotate(sourceView.rotation)
        canvas.translate(-sourceView.pivotX, -sourceView.pivotY)
        if (alpha in 1..254) {
            canvas.saveLayerAlpha(
                0f,
                0f,
                sourceView.width.toFloat(),
                sourceView.height.toFloat(),
                alpha
            )
            sourceView.draw(canvas)
            canvas.restore()
        } else {
            sourceView.draw(canvas)
        }
        canvas.restore()
        LogUtil.d(
            TAG,
            "drawViewIntoVideoOverlayCanvas id=${sourceView.id} draw=($drawLeft,$drawTop) size=${sourceView.width}x${sourceView.height} " +
                "scale=(${sourceView.scaleX},${sourceView.scaleY}) rotation=${sourceView.rotation} alpha=${sourceView.alpha}"
        )
        return true
    }

    private fun ensureOverlayViewReadyForExport(
        sourceView: View,
        targetParent: View
    ) {
        if (sourceView.width > 0 && sourceView.height > 0) {
            return
        }
        sourceView.measure(
            View.MeasureSpec.makeMeasureSpec(targetParent.width, View.MeasureSpec.AT_MOST),
            View.MeasureSpec.makeMeasureSpec(targetParent.height, View.MeasureSpec.AT_MOST)
        )
        sourceView.layout(0, 0, sourceView.measuredWidth, sourceView.measuredHeight)
    }

    private fun readVideoSizeForWatermarkExport(inputPath: String): Pair<Int, Int>? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(inputPath)
            val rawWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                ?.toIntOrNull()
                ?: return null
            val rawHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                ?.toIntOrNull()
                ?: return null
            val rotation =
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                    ?.toIntOrNull()
                    ?: 0
            val normalizedRotation = ((rotation % 360) + 360) % 360
            val result = if (normalizedRotation == 90 || normalizedRotation == 270) {
                rawHeight to rawWidth
            } else {
                rawWidth to rawHeight
            }
            traceVideoSave(
                "readVideoSizeForWatermarkExport raw=${rawWidth}x${rawHeight} rotation=$rotation display=${result.first}x${result.second}"
            )
            result
        } catch (e: Exception) {
            LogUtil.e(TAG, "readVideoSizeForWatermarkExport exception=${e.message}")
            traceVideoSave("readVideoSizeForWatermarkExport exception=${e.message}")
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun readVideoDurationMsForWatermarkExport(inputPath: String): Long? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(inputPath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull()
        } catch (e: Exception) {
            LogUtil.e(TAG, "readVideoDurationMsForWatermarkExport exception=${e.message}")
            traceVideoSave("readVideoDurationMsForWatermarkExport exception=${e.message}")
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 创建带水印视频输出文件
     */
    private fun createWatermarkedVideoOutputFile(): File? {
        val dir = getExternalFilesDir(Environment.DIRECTORY_MOVIES)
        if (dir == null) {
            LogUtil.e(TAG, "createWatermarkedVideoOutputFile dir is null")
            return null
        }
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val fileName = "Watermark_${System.currentTimeMillis()}_wm.mp4"
        val file = File(dir, fileName)
        LogUtil.d(TAG, "createWatermarkedVideoOutputFile path=${file.absolutePath}")
        return file
    }

    /**
     * 延时拍摄倒计时 runnable
     */
    private val timerCountDownRunnable = object : Runnable {
        override fun run() {
            timerRemainSeconds--
            LogUtil.d(
                TAG,
                "timerCountDownRunnable remain=$timerRemainSeconds target=$timerTargetMode"
            )
            if (timerRemainSeconds > 0) {
                updateTimerCountdownText()
                watermarkHandler.postDelayed(this, 1000L)
            } else {
                binding.tvTimerCountdown.visibility = View.GONE
                timerCounting = false
                when (timerTargetMode) {
                    EnumUtils.ShootMode.VIDEO -> {
                        LogUtil.d(TAG, "timerCountDownRunnable finished, startVideoRecording")
                        startVideoRecording()
                    }

                    EnumUtils.ShootMode.STITCH -> {
                        LogUtil.d(TAG, "timerCountDownRunnable finished, takePicture for stitch")
                        lastCaptureMode = EnumUtils.ShootMode.STITCH
                        takePicture()
                    }

                    else -> {
                        lastCaptureMode = EnumUtils.ShootMode.PHOTO
                        takePicture()
                    }
                }
            }
        }
    }

    /**
     * 更新倒计时在水印额外信息区域
     */
    private fun updateTimerCountdownText() {
        val text = timerRemainSeconds.toString()
        binding.tvTimerCountdown.text = text
        binding.tvTimerCountdown.visibility = View.VISIBLE
    }

    /**
     * 切换延时秒数 0 / 5 / 10 / 15 / 20
     */
    private fun switchTimerSeconds() {
        currentTimerSeconds = when (currentTimerSeconds) {
            0 -> 5
            5 -> 10
            10 -> 15
            15 -> 20
            20 -> 0
            else -> 0
        }
        updateTimerMenuUi()
        updatePhotoActionsIconsByRatio()
        LogUtil.d(
            TAG,
            "switchTimerSeconds currentTimerSeconds=$currentTimerSeconds"
        )
    }

    /**
     * 更新底部延时菜单（无延时显示图标，有延时显示徽标）
     */
    private fun updateTimerMenuUi() {
        if (currentMode == EnumUtils.ShootMode.STITCH && stitchShotCount > 0) {
            binding.ivPhotoTimer.visibility = View.VISIBLE
            binding.tvPhotoTimerBadge.visibility = View.GONE
            return
        }
        binding.tvPhotoTimerLabel.text = "延时"
        val showBadge = currentTimerSeconds > 0
        if (showBadge) {
            val badgeText = "${currentTimerSeconds}s"
            binding.tvPhotoTimerBadge.text = badgeText
            applyTimerBadgeSameAsIconSize()
            binding.ivPhotoTimer.visibility = View.GONE
            binding.tvPhotoTimerBadge.visibility = View.VISIBLE
            LogUtil.d(TAG, "updateTimerMenuUi showBadge=true badgeText=$badgeText")
        } else {
            binding.ivPhotoTimer.visibility = View.VISIBLE
            binding.tvPhotoTimerBadge.visibility = View.GONE
            restorePhotoTimerIconDefaultSize()
            LogUtil.d(TAG, "updateTimerMenuUi showBadge=false")
        }
    }

    /**
     * 打开系统相册选择图片
     */
    private fun openAlbumForWatermark() {
        try {
            pickAlbumImageLauncher.launch("image/*")
        } catch (e: Exception) {
            LogUtil.e(TAG, "openAlbumForWatermark exception=${e.message}")
            e.printStackTrace()
            Toast.makeText(this, "打开相册失败", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * 显示加载进度
     */
    override fun showLoading() {
        LogUtil.d(TAG, "showLoading")
    }

    /**
     * 初始化底部模式 Tab 样式
     */
    private fun initModeTabs() {
        updateModeUi()
        updateStitchAutoCount()
        updateStitchLayoutPatternSelection(EnumUtils.StitchLayoutPattern.SINGLE)
    }

    /**
     * 根据当前模式和权限状态更新 UI
     */
    private fun updateModeUi() {
        LogUtil.d(
            TAG,
            "updateModeUi mode=$currentMode hasCameraPermission=$hasCameraPermission isVideoRecording=$isVideoRecording stitchShotCount=$stitchShotCount"
        )
        if (binding.flashModeMenuContainer.visibility == View.VISIBLE && currentMode != EnumUtils.ShootMode.PHOTO) {
            binding.flashModeMenuContainer.visibility = View.GONE
        }
        val selectedColor = ContextCompat.getColor(this, android.R.color.black)
        val unselectedColor = ContextCompat.getColor(this, android.R.color.darker_gray)

        binding.tvModePhoto.setTextColor(if (currentMode == EnumUtils.ShootMode.PHOTO) selectedColor else unselectedColor)
        binding.tvModeVideo.setTextColor(if (currentMode == EnumUtils.ShootMode.VIDEO) selectedColor else unselectedColor)
        binding.tvModeStitch.setTextColor(if (currentMode == EnumUtils.ShootMode.STITCH) selectedColor else unselectedColor)
        binding.viewModePhotoIndicator.visibility =
            if (currentMode == EnumUtils.ShootMode.PHOTO) View.VISIBLE else View.INVISIBLE
        binding.viewModeVideoIndicator.visibility =
            if (currentMode == EnumUtils.ShootMode.VIDEO) View.VISIBLE else View.INVISIBLE
        binding.viewModeStitchIndicator.visibility =
            if (currentMode == EnumUtils.ShootMode.STITCH) View.VISIBLE else View.INVISIBLE
        LogUtil.d(
            TAG,
            "updateModeUi modeTabsIndicator mode=$currentMode photo=${binding.viewModePhotoIndicator.visibility} " +
                    "video=${binding.viewModeVideoIndicator.visibility} stitch=${binding.viewModeStitchIndicator.visibility}"
        )

        val showPhotoMenu =
            currentMode == EnumUtils.ShootMode.PHOTO ||
                    currentMode == EnumUtils.ShootMode.STITCH ||
                    (currentMode == EnumUtils.ShootMode.VIDEO && !isVideoRecording)
        val showVideoMenu = hasCameraPermission &&
                currentMode == EnumUtils.ShootMode.VIDEO && isVideoRecording

        binding.llPhotoActions.visibility = if (showPhotoMenu) View.VISIBLE else View.INVISIBLE
        binding.llVideoActions.visibility = if (showVideoMenu) View.VISIBLE else View.INVISIBLE
        val showStitchUi = hasCameraPermission && currentMode == EnumUtils.ShootMode.STITCH
        binding.llStitchStatus.visibility = if (showStitchUi) View.VISIBLE else View.INVISIBLE
        binding.ivMoban.visibility = if (showStitchUi) View.VISIBLE else View.GONE
        binding.llStitchPreview.visibility = if (showStitchUi) View.VISIBLE else View.GONE
        LogUtil.d(
            TAG,
            "updateModeUi bottomPanelVisibility showPhotoMenu=$showPhotoMenu showVideoMenu=$showVideoMenu showStitchUi=$showStitchUi"
        )

        if (currentMode == EnumUtils.ShootMode.STITCH) {
            updateStitchAlbumEntryUi()
            binding.ivPhotoTimer.setImageResource(getStitchCompleteIconRes())
            binding.tvPhotoTimerLabel.text = "完成"
            binding.tvPhotoTimerBadge.visibility = View.GONE
            updatePhotoActionsIconsByRatio()
            LogUtil.d(TAG, "updateModeUi configure bottom menu for STITCH mode")
        } else {
            binding.ivPhotoAlbum.setImageResource(R.drawable.icon_pz_xc)
            binding.tvPhotoAlbumLabel.text = "相册"
            binding.ivPhotoTimer.setImageResource(R.drawable.icon_pz_ys)
            restorePhotoTimerIconDefaultSize()
            binding.tvPhotoTimer.isEnabled = true
            binding.tvPhotoTimer.alpha = 1f
            updateTimerMenuUi()
            updatePhotoActionsIconsByRatio()
            updateAlbumPreviewThumbnail()
            LogUtil.d(
                TAG,
                "updateModeUi configure bottom menu for non-STITCH mode timer=$currentTimerSeconds ratio=$currentPreviewRatio"
            )
        }
        updateVideoActionsUiByRatio()
        ensureVideoActionsOrder()

        updateRatioSwitchIconUi()
        binding.llLocationEntry.bringToFront()
        binding.llLocationEntry.isEnabled = true
        binding.llLocationEntry.isClickable = true
        binding.llLocationEntry.isFocusable = true
        binding.ivLocationEntry.isEnabled = true
        binding.ivLocationEntry.isClickable = true
        binding.ivLocationEntry.isFocusable = true
        binding.tvLocationEntryLabel.isEnabled = true
        binding.tvLocationEntryLabel.isClickable = true
        binding.tvLocationEntryLabel.isFocusable = true

        // 视频模式与拍照模式一致，均支持比例切换（录制中由点击事件拦截）
        binding.tvRatio11.visibility = View.VISIBLE

        updateShutterState()
        updateStitchStatus()
        scheduleSyncFixedUiPositionsByFourThreeAnchor()
    }

    /**
     * 根据权限状态更新快门按钮状态
     */
    private fun updateShutterState() {
        binding.vShutter.isEnabled = hasCameraPermission
        binding.vShutter.alpha = if (hasCameraPermission) 1f else 0.4f
    }

    /**
     * 检查当前相机权限
     */
    private fun checkCameraPermission() {
        val granted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.CAMERA
        ) == PackageManager.PERMISSION_GRANTED
        LogUtil.d(TAG, "checkCameraPermission granted=$granted")
        hasCameraPermission = granted
        updateCameraPermissionUi()
        if (hasCameraPermission) {
            initCameraView()
        }
    }

    /**
     * 检查定位权限
     */
    private fun checkLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val granted = fineGranted || coarseGranted
        LogUtil.d(TAG, "checkLocationPermission granted=$granted")
        hasLocationPermission = granted
        return granted
    }

    /**
     * 根据相机权限结果更新预览区域和功能区展示
     */
    private fun updateCameraPermissionUi() {
        if (hasCameraPermission) {
            binding.cameraPermissionContainer.visibility = View.GONE
            binding.cameraPreviewContainer.visibility = View.VISIBLE
            binding.tvZoomRatio.visibility = View.VISIBLE
            binding.tvZoomRatio.text = formatZoomRatioText(currentZoom)
            binding.flZoomContainer.post { syncZoomIndicatorPositionWithValue() }
            updateFlashMenuUi()
        } else {
            binding.cameraPermissionContainer.visibility = View.VISIBLE
            binding.cameraPreviewContainer.visibility = View.GONE
            binding.tvZoomRatio.visibility = View.GONE
            binding.flashModeMenuContainer.visibility = View.GONE
        }
        val previewBgColor = if (hasCameraPermission) android.graphics.Color.WHITE else android.graphics.Color.BLACK
        binding.flPreviewContainer.setBackgroundColor(previewBgColor)
        LogUtil.d(
            TAG,
            "updateCameraPermissionUi hasCameraPermission=$hasCameraPermission set flPreviewContainer background=$previewBgColor"
        )
        updateModeUi()
        // 相机权限变化时同步刷新定位相关提示
        updateLocationUi()
    }

    /**
     * 根据定位权限更新提示与水印 UI
     */
    private fun updateLocationUi() {
        LogUtil.d(
            TAG,
            "updateLocationUi hasCameraPermission=$hasCameraPermission hasLocationPermission=$hasLocationPermission"
        )
        // 每次进入页面或权限变化时，主动同步系统定位权限状态，避免内存状态与真实权限不一致
        val granted = checkLocationPermission()
        hasLocationPermission = granted
        LogUtil.d(
            TAG,
            "updateLocationUi after checkLocationPermission granted=$granted hasLocationPermission=$hasLocationPermission"
        )
        if (!hasCameraPermission) {
            // 相机权限未开启时不展示定位引导，同时隐藏地点与天气
            binding.locationTipContainer.visibility = View.GONE
            binding.llDingwei.visibility = View.GONE
            watermarkLocationView?.visibility = View.GONE
            watermarkExtraView?.visibility = View.GONE
            return
        }
        binding.llDingwei.visibility = View.VISIBLE
        if (hasLocationPermission) {
            // 已开启定位权限：隐藏提示，展示地点，天气交由后续逻辑控制
            binding.locationTipContainer.visibility = View.GONE
            watermarkLocationView?.visibility = View.VISIBLE
            watermarkExtraView?.visibility = View.VISIBLE
            // 兜底：若本地无定位缓存且当前内存也没有定位结果，主动拉一次定位，避免出现“已授权但无位置信息”
            val cachedLocation = SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
            if (currentLocationInfo == null && cachedLocation == null) {
                LogUtil.d(TAG, "updateLocationUi trigger requestLocationOnce because no cached/current location")
                requestLocationOnce()
            }
        } else {
            // 未开启定位权限：展示引导，隐藏地点，天气继续展示默认城市/缓存文案
            binding.locationTipContainer.visibility = View.VISIBLE
            binding.tvLocationTip.text = "开启定位权限，水印可显示地点"
            binding.tvOpenLocation.visibility = View.VISIBLE
            binding.ivClose.visibility = View.VISIBLE
            watermarkLocationView?.visibility = View.GONE
            watermarkExtraView?.visibility = View.VISIBLE
        }
    }

    /**
     * 申请相机权限
     */
    private fun requestCameraPermission() {
        LogUtil.d(TAG, "requestCameraPermission")
        PermissionUtils.requestCameraPermission(this,{
            hasCameraPermission = true
            updateCameraPermissionUi()
            if (hasCameraPermission) {
                initCameraView()
            }
        })
    }

    /**
     * 申请定位权限
     */
    private fun requestLocationPermission() {
        if (checkLocationPermission()) {
            LogUtil.d(TAG, "requestLocationPermission already granted")
            requestLocationOnce()
            return
        }
        LogUtil.d(TAG, "requestLocationPermission launch")
        PermissionUtils.requestLocationPermission(this) { list, agree ->
            if (list.size >= 1 || agree) {
                hasLocationPermission = true
                LogUtil.d(
                    TAG,
                    "locationPermissionLauncher hasLocationPermission=$hasLocationPermission"
                )
                updateLocationUi()
                if (hasLocationPermission) {
                    requestLocationOnce()
                }
            }else{

            }
        }
    }

    /**
     * 初始化相机预览视图
     */
    private fun initCameraView() {
        if (cameraViewInitialized) {
            return
        }
        cameraViewInitialized = true
        binding.textureView.surfaceTextureListener = object : TextureView.SurfaceTextureListener {
            override fun onSurfaceTextureAvailable(
                surface: android.graphics.SurfaceTexture,
                width: Int,
                height: Int,
            ) {
                LogUtil.d(TAG, "onSurfaceTextureAvailable width=$width height=$height")
                textureViewWidth = width
                textureViewHeight = height
                val savedRes = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION)
                if (cameraDevice != null && lastAppliedResolution == savedRes) {
                    LogUtil.d(
                        TAG,
                        "onSurfaceTextureAvailable reuse opened camera and recreate preview session"
                    )
                    pendingPreviewSessionRecreate = false
                    createCameraPreviewSession()
                    return
                }
                openCamera()
            }

            override fun onSurfaceTextureSizeChanged(
                surface: android.graphics.SurfaceTexture,
                width: Int,
                height: Int,
            ) {
                LogUtil.d(TAG, "onSurfaceTextureSizeChanged width=$width height=$height")
                textureViewWidth = width
                textureViewHeight = height
                configureTransform(width, height)
            }

            override fun onSurfaceTextureDestroyed(surface: android.graphics.SurfaceTexture): Boolean {
                LogUtil.d(TAG, "onSurfaceTextureDestroyed")
                pendingPreviewSessionRecreate = true
                return true
            }

            override fun onSurfaceTextureUpdated(surface: android.graphics.SurfaceTexture) {
            }
        }
    }

    /**
     * 打开相机
     */
    private fun openCamera() {
        try {
            if (isOpeningCamera) {
                LogUtil.d(TAG, "openCamera skip because isOpeningCamera=true")
                return
            }
            isOpeningCamera = true

            // 如果相机已打开且分辨率未变，则无需重新打开
            val savedRes = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION)
            if (cameraDevice != null && lastAppliedResolution == savedRes) {
                LogUtil.d(TAG, "openCamera skip, already opened with same resolution")
                isOpeningCamera = false
                return
            }

            // 关闭现有会话和设备以便重新初始化
            cameraCaptureSession?.close()
            cameraCaptureSession = null
            cameraDevice?.close()
            cameraDevice = null

            cameraId = if (isFrontCamera) {
                cameraManager.cameraIdList.firstOrNull { id ->
                    cameraManager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
                } ?: cameraManager.cameraIdList[0]
            } else {
                cameraManager.cameraIdList.firstOrNull { id ->
                    cameraManager.getCameraCharacteristics(id)
                        .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_BACK
                } ?: cameraManager.cameraIdList[0]
            }

            val characteristics = cameraManager.getCameraCharacteristics(cameraId)
            sensorOrientation = characteristics.get(CameraCharacteristics.SENSOR_ORIENTATION) ?: 0
            hasFlashUnit = characteristics.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            cameraActiveArrayRect =
                characteristics.get(CameraCharacteristics.SENSOR_INFO_ACTIVE_ARRAY_SIZE)
            maxDigitalZoom =
                (characteristics.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM)
                    ?: 1f).toFloat()
            LogUtil.d(
                TAG,
                "openCamera maxDigitalZoom=$maxDigitalZoom activeArray=$cameraActiveArrayRect"
            )
            currentZoom = currentZoom.coerceIn(1f, getZoomUpperBound())
            binding.tvZoomRatio.text = formatZoomRatioText(currentZoom)
            binding.flZoomContainer.post { syncZoomIndicatorPositionWithValue() }

            val streamConfigurationMap =
                characteristics.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
            if (streamConfigurationMap == null) {
                LogUtil.e(TAG, "openCamera streamConfigurationMap is null")
                isOpeningCamera = false
                return
            }

            val jpegSizes = streamConfigurationMap.getOutputSizes(ImageFormat.JPEG)
            if (jpegSizes == null || jpegSizes.isEmpty()) {
                LogUtil.e(TAG, "openCamera jpegSizes is null or empty")
                isOpeningCamera = false
                return
            }
            val textureSizes =
                streamConfigurationMap.getOutputSizes(android.graphics.SurfaceTexture::class.java)
            if (textureSizes == null || textureSizes.isEmpty()) {
                LogUtil.e(TAG, "openCamera textureSizes is null or empty")
                isOpeningCamera = false
                return
            }

            // 解析设置的分辨率，如 "高清 (2560*1920)" -> 2560, 1920
            val resolutionStr = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION, "高清 (3024*4032)")
            lastAppliedResolution = resolutionStr

            var targetW = 3024
            var targetH = 4032
            try {
                val matchResult = Regex("\\((\\d+)\\*(\\d+)\\)").find(resolutionStr!!)
                if (matchResult != null) {
                    targetW = matchResult.groupValues[1].toInt()
                    targetH = matchResult.groupValues[2].toInt()
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "parse resolution error: ${e.message}")
            }

            // 寻找最匹配的分辨率
            val selectedPhotoSize = jpegSizes.minByOrNull {
                Math.abs(it.width - targetW) + Math.abs(it.height - targetH)
            } ?: jpegSizes[0]

            val selectedPreviewSize = chooseStablePreviewSize(
                candidates = textureSizes,
                preferVideo = currentMode == EnumUtils.ShootMode.VIDEO
            )

            previewSize = selectedPreviewSize
            LogUtil.d(
                TAG,
                "openCamera photoTarget=$targetW*$targetH photoSelected=${selectedPhotoSize.width}*${selectedPhotoSize.height} " +
                        "previewSelected=${selectedPreviewSize.width}*${selectedPreviewSize.height} mode=$currentMode"
            )

            binding.textureView.surfaceTexture?.setDefaultBufferSize(
                selectedPreviewSize.width,
                selectedPreviewSize.height
            )

            val currentViewWidth =
                if (textureViewWidth > 0) textureViewWidth else binding.textureView.width
            val currentViewHeight =
                if (textureViewHeight > 0) textureViewHeight else binding.textureView.height
            updateTransform(currentViewWidth, currentViewHeight)

            imageReader = ImageReader.newInstance(
                selectedPhotoSize.width,
                selectedPhotoSize.height,
                ImageFormat.JPEG,
                2
            )

            imageReader.setOnImageAvailableListener({ reader ->
                val image = reader.acquireLatestImage()
                saveImage(image)
            }, Handler(mainLooper))

            if (ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.CAMERA
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                LogUtil.d(TAG, "openCamera permission not granted")
                isOpeningCamera = false
                return
            }

            cameraManager.openCamera(cameraId, object : CameraDevice.StateCallback() {
                override fun onOpened(camera: CameraDevice) {
                    LogUtil.d(TAG, "onOpened camera")
                    isOpeningCamera = false
                    cameraDevice = camera
                    createCameraPreviewSession()
                }

                override fun onDisconnected(camera: CameraDevice) {
                    LogUtil.d(TAG, "onDisconnected camera")
                    isOpeningCamera = false
                    cameraReady = false
                    camera.close()
                    cameraDevice = null
                }

                override fun onError(camera: CameraDevice, error: Int) {
                    LogUtil.e(TAG, "onError camera error=$error")
                    isOpeningCamera = false
                    cameraReady = false
                    camera.close()
                    cameraDevice = null

                    val msg = when (error) {
                        CameraDevice.StateCallback.ERROR_MAX_CAMERAS_IN_USE -> "相机被占用，请稍后重试"
                        CameraDevice.StateCallback.ERROR_CAMERA_IN_USE -> "相机正在使用中，请稍后重试"
                        CameraDevice.StateCallback.ERROR_CAMERA_DISABLED -> "相机已被系统禁用"
                        CameraDevice.StateCallback.ERROR_CAMERA_DEVICE,
                        CameraDevice.StateCallback.ERROR_CAMERA_SERVICE -> "相机启动失败，请重试"
                        else -> "相机错误：$error"
                    }
                    runOnUiThread {
                        Toast.makeText(this@MainActivity, msg, Toast.LENGTH_SHORT).show()
                    }
                }
            }, null)
            cameraReady = true
        } catch (e: Exception) {
            isOpeningCamera = false
            LogUtil.e(TAG, "openCamera exception=${e.message}")
            e.printStackTrace()
        }
    }

    /**
     * 创建相机预览会话
     */
    private fun createCameraPreviewSession() {
        try {
            val camera = cameraDevice
            if (camera == null) {
                LogUtil.d(TAG, "createCameraPreviewSession skip, cameraDevice is null")
                pendingPreviewSessionRecreate = true
                return
            }
            val texture = binding.textureView.surfaceTexture
            if (!binding.textureView.isAvailable || texture == null) {
                LogUtil.d(
                    TAG,
                    "createCameraPreviewSession skip, texture unavailable isAvailable=${binding.textureView.isAvailable} texture=$texture"
                )
                pendingPreviewSessionRecreate = true
                return
            }
            pendingPreviewSessionRecreate = false
            val currentPreviewSize = previewSize
            if (currentPreviewSize != null) {
                texture.setDefaultBufferSize(currentPreviewSize.width, currentPreviewSize.height)
            }
            val surface = Surface(texture)

            previewRequestBuilder = camera.createCaptureRequest(
                CameraDevice.TEMPLATE_PREVIEW
            )
            val builder = previewRequestBuilder ?: return
            builder.addTarget(surface)

            camera.createCaptureSession(
                listOf(surface, imageReader.surface),
                object : CameraCaptureSession.StateCallback() {
                    override fun onConfigured(session: CameraCaptureSession) {
                        if (cameraDevice == null) return
                        cameraCaptureSession = session
                        try {
                            builder.set(
                                CaptureRequest.CONTROL_AF_MODE,
                                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                            )
                            builder.set(
                                CaptureRequest.CONTROL_AE_MODE,
                                CaptureRequest.CONTROL_AE_MODE_ON
                            )
                            applyFlashToRequestBuilder(
                                builder,
                                currentFlashMode,
                                forStillCapture = false
                            )
                            applyZoomToRequestBuilder(builder, currentZoom)

                            val previewRequest = builder.build()
                            activeRepeatingRequestBuilder = builder
                            cameraCaptureSession?.setRepeatingRequest(
                                previewRequest,
                                null,
                                null
                            )
                            // 预览会话配置完成后，确保比例和位置正确
                            runOnUiThread {
                                applyPreviewRatio()
                                if (pendingVideoRestartAfterCameraSwitch) {
                                    pendingVideoRestartAfterCameraSwitch = false
                                    binding.textureView.post {
                                        if (!isVideoRecording &&
                                            currentMode == EnumUtils.ShootMode.VIDEO &&
                                            !isVideoTransitioning
                                        ) {
                                            LogUtil.d(TAG, "createCameraPreviewSession restart video recording after camera switch")
                                            startVideoRecording()
                                        }
                                    }
                                }
                            }
                        } catch (e: CameraAccessException) {
                            LogUtil.e(
                                TAG,
                                "createCameraPreviewSession CameraAccessException=${e.message}"
                            )
                            e.printStackTrace()
                        }
                    }

                    override fun onConfigureFailed(session: CameraCaptureSession) {
                        Toast.makeText(this@MainActivity, "相机配置失败", Toast.LENGTH_SHORT).show()
                    }
                },
                null
            )
        } catch (e: CameraAccessException) {
            LogUtil.e(TAG, "createCameraPreviewSession exception=${e.message}")
            e.printStackTrace()
        }
    }

    /**
     * 切换闪光灯状态
     */
    private fun toggleFlash() {
        if (!hasCameraPermission) {
            return
        }
        if (isVideoTransitioning) {
            LogUtil.d(TAG, "toggleFlash ignored, video session transitioning")
            return
        }
        binding.flashModeMenuContainer.visibility =
            if (binding.flashModeMenuContainer.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        updateFlashMenuUi()
    }

    /**
     * 应用闪光灯模式
     */
    private fun applyFlashMode(mode: EnumUtils.FlashMode, fromUser: Boolean = false) {
        if (isVideoTransitioning) {
            LogUtil.d(TAG, "applyFlashMode ignored, video session transitioning mode=$mode")
            if (fromUser) {
                Toast.makeText(this, "相机切换中，请稍后", Toast.LENGTH_SHORT).show()
            }
            return
        }
        if (!hasFlashUnit) {
            Toast.makeText(this, "当前设备不支持闪光灯", Toast.LENGTH_SHORT).show()
            return
        }
        val session = cameraCaptureSession
        val builder = previewRequestBuilder
        if (session == null || builder == null) {
            Toast.makeText(this, "相机未初始化", Toast.LENGTH_SHORT).show()
            return
        }

        currentFlashMode = mode

        try {
            applyFlashToRequestBuilder(builder, currentFlashMode, forStillCapture = false)
            session.setRepeatingRequest(builder.build(), null, null)
            // 立即重下发一次，减少部分机型偶现“图标切了但闪光未切”的延迟感
            session.capture(builder.build(), null, null)
            updateFlashMenuUi()
            if (fromUser) {
                binding.flashModeMenuContainer.visibility = View.GONE
            }
            LogUtil.d(TAG, "toggleFlash success mode=$currentFlashMode")
        } catch (e: CameraAccessException) {
            LogUtil.e(TAG, "toggleFlash CameraAccessException=${e.message}")
            e.printStackTrace()
            Toast.makeText(this, "切换闪光灯失败", Toast.LENGTH_SHORT).show()
        } catch (e: IllegalStateException) {
            // 录像会话切换期间，旧 session 可能已关闭，避免崩溃。
            LogUtil.e(TAG, "toggleFlash IllegalStateException(session closed)=${e.message}")
            if (fromUser) {
                Toast.makeText(this, "相机切换中，请稍后", Toast.LENGTH_SHORT).show()
            }
        } catch (t: Throwable) {
            LogUtil.e(TAG, "toggleFlash unexpected err=${t.message}")
            if (fromUser) {
                Toast.makeText(this, "切换闪光灯失败", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun restoreCameraPreviewSafely(reason: String) {
        LogUtil.d(
            TAG,
            "restoreCameraPreviewSafely reason=$reason isAvailable=${binding.textureView.isAvailable} cameraDevice=$cameraDevice"
        )
        if (!hasCameraPermission) {
            pendingPreviewSessionRecreate = false
            return
        }
        if (!binding.textureView.isAvailable || binding.textureView.surfaceTexture == null) {
            pendingPreviewSessionRecreate = true
            LogUtil.d(TAG, "restoreCameraPreviewSafely wait for texture available reason=$reason")
            return
        }
        if (cameraDevice == null) {
            openCamera()
            return
        }
        createCameraPreviewSession()
    }

    /**
     * 将当前闪光模式应用到请求构建器
     * forStillCapture=true 时用于拍照请求，保证“自动/开启”真正参与一次拍照补光
     */
    private fun applyFlashToRequestBuilder(
        builder: CaptureRequest.Builder,
        mode: EnumUtils.FlashMode,
        forStillCapture: Boolean
    ) {
        when (mode) {
            EnumUtils.FlashMode.ON -> {
                if (forStillCapture) {
                    builder.set(
                        CaptureRequest.CONTROL_AE_MODE,
                        CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH
                    )
                    builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_SINGLE)
                } else {
                    // 预览/录像阶段立即点亮，避免“选择开启但看不到亮灯”
                    builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                    builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                }
                binding.ivFlash.setImageResource(R.drawable.icon_bpbp_sgd_kq)
            }

            EnumUtils.FlashMode.AUTO -> {
                if (forStillCapture) {
                    // 自动模式：仅在按下拍照时触发一次闪光，预览阶段保持不亮
                    builder.set(
                        CaptureRequest.CONTROL_AE_MODE,
                        CaptureRequest.CONTROL_AE_MODE_ON_ALWAYS_FLASH
                    )
                    builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_SINGLE)
                } else {
                    // 自动模式预览不亮
                    builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                    builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                }
                binding.ivFlash.setImageResource(R.drawable.icon_bpbp_sgd_zd)
            }

            EnumUtils.FlashMode.ALWAYS -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_TORCH)
                binding.ivFlash.setImageResource(R.drawable.tab2_icon_flash3)
            }

            EnumUtils.FlashMode.OFF -> {
                builder.set(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
                builder.set(CaptureRequest.FLASH_MODE, CaptureRequest.FLASH_MODE_OFF)
                binding.ivFlash.setImageResource(R.drawable.icon_bpbp_sgd_gb)
            }
        }
    }

    private fun updateFlashMenuUi() {
        val selectedColor = ContextCompat.getColor(this, R.color.color_333333)
        val normalColor = ContextCompat.getColor(this, R.color.color_666666)
        val highlightColor = ContextCompat.getColor(this, R.color.color_FF8C2A)
        binding.tvFlashOff.setTextColor(if (currentFlashMode == EnumUtils.FlashMode.OFF) selectedColor else normalColor)
        binding.tvFlashAuto.setTextColor(if (currentFlashMode == EnumUtils.FlashMode.AUTO) selectedColor else normalColor)
        binding.tvFlashOn.setTextColor(if (currentFlashMode == EnumUtils.FlashMode.ON) selectedColor else normalColor)
        binding.tvFlashAlways.setTextColor(if (currentFlashMode == EnumUtils.FlashMode.ALWAYS) highlightColor else normalColor)
    }

    /**
     * 拍照时白色闪屏效果（模拟快门闪光）
     */
    private fun playShutterFlash() {
        val flashView = binding.viewShutterFlash
        shutterFlashAnimator?.cancel()
        flashView.visibility = View.VISIBLE
        flashView.alpha = 0f

        val fadeIn = ObjectAnimator.ofFloat(flashView, View.ALPHA, 0f, 1f).apply {
            duration = 60L
        }
        val fadeOut = ObjectAnimator.ofFloat(flashView, View.ALPHA, 1f, 0f).apply {
            duration = 140L
        }
        shutterFlashAnimator = AnimatorSet().apply {
            playSequentially(fadeIn, fadeOut)
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    flashView.visibility = View.GONE
                }

                override fun onAnimationCancel(animation: Animator) {
                    flashView.visibility = View.GONE
                }
            })
            start()
        }
    }

    /**
     * 触发拍照
     */
    private fun takePicture() {
        var previewSurface: Surface? = null
        try {
            if (cameraDevice == null) return

            // 拍照声音
            val soundEnabled = MMKVUtils.getBoolean(DataUtils.PHOTO_SOUND, false)
            if (soundEnabled) {
                mediaActionSound.play(MediaActionSound.SHUTTER_CLICK)
                LogUtil.d(TAG, "takePicture play shutter sound")
            }

            if (lastCaptureMode != EnumUtils.ShootMode.STITCH) {
                replacePendingCapturedPreviewBitmap(captureCurrentPreviewBitmapExact())
            }

            runOnUiThread { playShutterFlash() }
            val captureRequestBuilder = cameraDevice?.createCaptureRequest(
                CameraDevice.TEMPLATE_STILL_CAPTURE
            )
            previewSurface = binding.textureView.surfaceTexture?.let { Surface(it) }
            previewSurface?.let { captureRequestBuilder?.addTarget(it) }
            captureRequestBuilder?.addTarget(imageReader.surface)

            val rotation = windowManager.defaultDisplay.rotation
            lastCapturePreviewRatio = currentPreviewRatio
            lastCaptureRotation = deviceOrientationDegrees
            val jpegOrientation = getStillCaptureJpegOrientation(rotation)
            lastCaptureJpegOrientation = jpegOrientation
            captureRequestBuilder?.set(
                CaptureRequest.JPEG_ORIENTATION,
                jpegOrientation
            )
            captureRequestBuilder?.set(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
            if (currentFlashMode == EnumUtils.FlashMode.AUTO) {
                captureRequestBuilder?.set(
                    CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER,
                    CaptureRequest.CONTROL_AE_PRECAPTURE_TRIGGER_START
                )
            }
            captureRequestBuilder?.let {
                applyFlashToRequestBuilder(
                    it,
                    currentFlashMode,
                    forStillCapture = true
                )
                applyZoomToRequestBuilder(it, currentZoom)
            }

            // 避免每次快门都强制 abort 导致主线程卡顿
            cameraCaptureSession?.stopRepeating()

            cameraCaptureSession?.capture(
                captureRequestBuilder!!.build(),
                object : CameraCaptureSession.CaptureCallback() {
                    override fun onCaptureCompleted(
                        session: CameraCaptureSession,
                        request: CaptureRequest,
                        result: android.hardware.camera2.TotalCaptureResult,
                    ) {
                        super.onCaptureCompleted(session, request, result)
                        LogUtil.d(TAG, "takePicture onCaptureCompleted mode=$lastCaptureMode")
                        // 直接恢复当前会话的预览流，避免重建会话带来的明显卡顿
                        try {
                            val previewBuilder = previewRequestBuilder
                            if (previewBuilder != null) {
                                session.setRepeatingRequest(previewBuilder.build(), null, null)
                            } else {
                                createCameraPreviewSession()
                            }
                        } catch (e: Exception) {
                            LogUtil.e(TAG, "takePicture resume preview failed, recreate session err=${e.message}")
                            createCameraPreviewSession()
                        }
                        // 预览恢复后，重新应用比例和位置，防止水印位置跳动
                        runOnUiThread { applyPreviewRatio() }
                        previewSurface?.release()
                        previewSurface = null
                    }
                },
                null
            )
        } catch (e: CameraAccessException) {
            LogUtil.e(TAG, "takePicture CameraAccessException=${e.message}")
            e.printStackTrace()
            previewSurface?.release()
            previewSurface = null
        }
    }

    /**
     * 保存图片并叠加水印
     */
    private fun saveImage(image: Image?) {
        if (image == null) return
        val burstModeEnabled = MMKVUtils.getBoolean(DataUtils.BURST_MODE, false)
        val captureWatermarkMode = currentWatermarkMode
        val captureWatermarkVisible = binding.flWatermark.visibility == View.VISIBLE
        val captureTime = currentWatermarkTimeStr
        val captureDate = currentWatermarkDateStr
        val captureLocation = currentWatermarkLocationStr
        val captureExtra = currentWatermarkExtraStr
        val captureRotation = lastCaptureRotation
        val capturePreviewRatio = lastCapturePreviewRatio
        val captureJpegOrientation = lastCaptureJpegOrientation
        val capturePreviewWidth =
            binding.cameraPreviewContainer.width.takeIf { it > 0 }
                ?: binding.textureView.width.takeIf { it > 0 }
                ?: 0
        val capturePreviewHeight =
            binding.cameraPreviewContainer.height.takeIf { it > 0 }
                ?: binding.textureView.height.takeIf { it > 0 }
                ?: 0
        Thread {
            try {
                val buffer = image.planes[0].buffer
                val bytes = ByteArray(buffer.remaining())
                buffer.get(bytes)

                val originalBitmap =
                    if (!burstModeEnabled && lastCaptureMode != EnumUtils.ShootMode.STITCH) {
                        consumePendingCapturedPreviewBitmap()
                    } else {
                        null
                    } ?: run {
                        val decodedBitmap =
                            android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                ?: throw IllegalStateException("decode bitmap null")
                        val normalizedBitmap = normalizeCapturedBitmapOrientation(decodedBitmap, bytes)
                        if (normalizedBitmap != decodedBitmap) {
                            try {
                                decodedBitmap.recycle()
                            } catch (_: Exception) {
                            }
                        }
                        val targetAspect = getTargetAspectRatio(capturePreviewRatio)
                        val croppedBitmap = cropBitmapCenterToAspect(normalizedBitmap, targetAspect)
                        if (croppedBitmap != normalizedBitmap) {
                            try {
                                normalizedBitmap.recycle()
                            } catch (_: Exception) {
                            }
                        }
                        croppedBitmap
                    }
                LogUtil.d(
                    TAG,
                    "saveImage bitmap width=${originalBitmap.width} height=${originalBitmap.height} " +
                        "ratio=$capturePreviewRatio targetAspect=${getTargetAspectRatio(capturePreviewRatio)} " +
                        "previewTarget=${capturePreviewWidth}x${capturePreviewHeight} " +
                        "jpegOrientation=$captureJpegOrientation mode=$lastCaptureMode burst=$burstModeEnabled"
                )

                // 非连拍：跳转预览页，用户点击保存时再写入相册
                if (!burstModeEnabled && lastCaptureMode != EnumUtils.ShootMode.STITCH) {
                    val cacheFileName = "Capture_${System.currentTimeMillis()}.jpg"
                    val cachePath =
                        ToolUtils.saveBitmapToCache(this@MainActivity, originalBitmap, cacheFileName)
                    LogUtil.d(TAG, "saveImage burst off, cachePath=$cachePath")
                    originalBitmap.recycle()

                    if (cachePath.isNullOrBlank()) {
                        runOnUiThread {
                            Toast.makeText(
                                this@MainActivity,
                                "保存预览图像失败",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                        return@Thread
                    }

                    runOnUiThread {
                        try {
                            startActivity(
                                Intent(
                                    this@MainActivity,
                                    CreameResultActivity::class.java
                                ).apply {
                                    putExtra(CreameResultActivity.EXTRA_IMAGE_PATH, cachePath)
                                    putExtra(
                                        CreameResultActivity.EXTRA_WATERMARK_MODE,
                                        captureWatermarkMode
                                    )
                                    putExtra(
                                        CreameResultActivity.EXTRA_WATERMARK_VISIBLE,
                                        captureWatermarkVisible
                                    )
                                    putExtra(CreameResultActivity.EXTRA_PREVIEW_TIME, captureTime)
                                    putExtra(CreameResultActivity.EXTRA_PREVIEW_DATE, captureDate)
                                    putExtra(
                                        CreameResultActivity.EXTRA_PREVIEW_LOCATION,
                                        captureLocation
                                    )
                                    putExtra(CreameResultActivity.EXTRA_PREVIEW_EXTRA, captureExtra)
                                    putExtra(
                                        CreameResultActivity.EXTRA_CAPTURE_ROTATION,
                                        captureRotation
                                    )
                                    putExtra(
                                        CreameResultActivity.EXTRA_PREVIEW_RATIO,
                                        capturePreviewRatio.name
                                    )
                                }
                            )
                        } catch (e: Exception) {
                            LogUtil.e(TAG, "start CreameResultActivity exception=${e.message}")
                            Toast.makeText(
                                this@MainActivity,
                                "打开预览失败",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    return@Thread
                }

                val shouldSaveOriginal = MMKVUtils.getBoolean(DataUtils.PRESERVE_BASE_IMAGE, false)
                val watermarkedBitmap = addViewsToPhoto(originalBitmap)
                if (lastCaptureMode == EnumUtils.ShootMode.STITCH) {
                    handleStitchCapturedBitmap(watermarkedBitmap)
                    if (watermarkedBitmap != originalBitmap) {
                        originalBitmap.recycle()
                    }
                } else {
                    if (shouldSaveOriginal) {
                        saveBitmapToGallery(originalBitmap)
                    }
                    if (!shouldSaveOriginal || watermarkedBitmap != originalBitmap) {
                        saveBitmapToGallery(watermarkedBitmap)
                    }
                    // 记录最近使用的水印
                    recordRecentWatermark()

                    // 释放位图资源
                    if (watermarkedBitmap != originalBitmap) {
                        watermarkedBitmap.recycle()
                    }
                    originalBitmap.recycle()

                    runOnUiThread {
                        Toast.makeText(this, "照片已保存", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "saveImage exception=${e.message}")
                e.printStackTrace()
                runOnUiThread {
                    Toast.makeText(this, "保存失败: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            } finally {
                try {
                    image.close()
                } catch (_: Exception) {
                }
            }
        }.start()
    }

    /**
     * 边拍边拼模式下收集已拍照片，并在达到数量后自动拼接保存
     */
    private val stitchCapturedBitmaps = mutableListOf<Bitmap>()
    private var stitchMaxCount: Int = 3
    private var stitchShotCount: Int = 0
    private val stitchIndicatorCells = mutableListOf<View>()

    private var currentStitchLayoutPattern: EnumUtils.StitchLayoutPattern =
        EnumUtils.StitchLayoutPattern.SINGLE

    private fun handleStitchCapturedBitmap(bitmap: Bitmap) {
        stitchCapturedBitmaps.add(bitmap)
        stitchShotCount = stitchCapturedBitmaps.size
        LogUtil.d(TAG, "handleStitchCapturedBitmap count=$stitchShotCount max=$stitchMaxCount")
        runOnUiThread {
            updateStitchStatus()
        }
        if (stitchShotCount >= stitchMaxCount) {
            LogUtil.d(
                TAG,
                "handleStitchCapturedBitmap reach max count=$stitchMaxCount start compose"
            )
            val result = composeStitchResultBitmap()
            if (result != null) {
                saveBitmapToGallery(result)
                // 记录最近使用的水印
                recordRecentWatermark()
                result.recycle()
                runOnUiThread {
                    Toast.makeText(this, "已合成并保存拼接照片", Toast.LENGTH_SHORT).show()
                }
            } else {
                runOnUiThread {
                    Toast.makeText(this, "拼接失败，请重试", Toast.LENGTH_SHORT).show()
                }
            }
            clearStitchBitmaps()
            runOnUiThread {
                updateStitchStatus()
            }
        }
    }

    /**
     * 将收集到的多张图片按竖向排列拼接成一张长图
     */
    private fun composeStitchResultBitmap(): Bitmap? {
        val count = stitchCapturedBitmaps.size
        if (count <= 0) {
            LogUtil.d(TAG, "composeStitchResultBitmap no bitmap")
            return null
        }
        val bitmaps = stitchCapturedBitmaps.toList()
        val cellWidth = bitmaps.minOfOrNull { it.width } ?: return null
        val cellHeight = bitmaps.minOfOrNull { it.height } ?: return null
        val columns = when (currentStitchLayoutPattern) {
            EnumUtils.StitchLayoutPattern.SINGLE -> 1
            EnumUtils.StitchLayoutPattern.DOUBLE -> 2
            EnumUtils.StitchLayoutPattern.TRIPLE -> 3
            EnumUtils.StitchLayoutPattern.QUAD -> 4
        }
        val rows = (count + columns - 1) / columns
        if (cellWidth <= 0 || cellHeight <= 0 || rows <= 0) {
            LogUtil.d(
                TAG,
                "composeStitchResultBitmap invalid size width=$cellWidth height=$cellHeight rows=$rows columns=$columns"
            )
            return null
        }
        val resultBitmap = Bitmap.createBitmap(
            cellWidth * columns,
            cellHeight * rows,
            Bitmap.Config.ARGB_8888
        )
        val canvas = Canvas(resultBitmap)
        bitmaps.forEachIndexed { index, bitmap ->
            val cropX = ((bitmap.width - cellWidth) / 2).coerceAtLeast(0)
            val cropY = ((bitmap.height - cellHeight) / 2).coerceAtLeast(0)
            val cropped = Bitmap.createBitmap(
                bitmap,
                cropX,
                cropY,
                cellWidth.coerceAtMost(bitmap.width - cropX),
                cellHeight.coerceAtMost(bitmap.height - cropY)
            )
            val row = index / columns
            val col = index % columns
            val left = (col * cellWidth).toFloat()
            val top = (row * cellHeight).toFloat()
            canvas.drawBitmap(cropped, left, top, null)
        }
        LogUtil.d(
            TAG,
            "composeStitchResultBitmap success cellWidth=$cellWidth cellHeight=$cellHeight count=$count columns=$columns rows=$rows"
        )
        return resultBitmap
    }

    /**
     * 清理边拍边拼缓存的位图，释放内存
     */
    private fun clearStitchBitmaps() {
        stitchCapturedBitmaps.forEach {
            try {
                if (!it.isRecycled) {
                    it.recycle()
                }
            } catch (_: Exception) {
            }
        }
        stitchCapturedBitmaps.clear()
        stitchShotCount = 0
        LogUtil.d(TAG, "clearStitchBitmaps done")
    }

    private fun updateStitchAutoCount() {
        val canMinus = stitchMaxCount > 2
        val canPlus = stitchMaxCount < 20
        LogUtil.d(TAG, "updateStitchAutoCount max=$stitchMaxCount")
    }

    private fun updateStitchStatus() {
        LogUtil.d(
            TAG,
            "updateStitchStatus count=$stitchShotCount max=$stitchMaxCount mode=$currentMode"
        )
        if (currentMode != EnumUtils.ShootMode.STITCH || !hasCameraPermission) {
            return
        }
        val statusTextColor = ContextCompat.getColor(this, R.color.color_333333)
        binding.tvStitchShotStatus.setTextColor(statusTextColor)
        LogUtil.d(
            TAG,
            "updateStitchStatus ratio=$currentPreviewRatio statusTextColor=$statusTextColor"
        )
        val hasShot = stitchShotCount > 0

        binding.tvStitchShotStatus.text = "已拍${stitchShotCount}张"

        binding.tvStitchExit.visibility = if (hasShot) View.VISIBLE else View.GONE

        updateStitchAlbumEntryUi()
        updateStitchAutoCount()
        updateStitchPreviewIndicator()
        updateStitchCompleteState()
    }

    /**
     * 更新边拍边拼完成按钮状态和文案
     */
    private fun updateStitchCompleteState() {
        if (currentMode != EnumUtils.ShootMode.STITCH) {
            return
        }
        val overlayBottom = currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16
        val labelTextColor = if (overlayBottom) {
            ContextCompat.getColor(this, android.R.color.white)
        } else {
            ContextCompat.getColor(this, R.color.color_333333)
        }
        if (stitchShotCount <= 0) {
            val timerRes = if (overlayBottom) R.drawable.icon_pz_white_ys else R.drawable.icon_pz_ys
            binding.ivPhotoTimer.setImageResource(timerRes)
            binding.tvPhotoTimerLabel.text = "延时"
            binding.tvPhotoTimerLabel.setTextColor(labelTextColor)
            binding.tvPhotoTimer.isEnabled = true
            binding.tvPhotoTimer.alpha = 1f
            updateTimerMenuUi()
            LogUtil.d(TAG, "updateStitchCompleteState use delay button before first shot")
            return
        }

        val enabled = stitchShotCount >= 2
        val label = if (enabled) "完成(${stitchShotCount}张)" else "完成"
        binding.ivPhotoTimer.setImageResource(getStitchCompleteIconRes())
        binding.tvPhotoTimerLabel.text = label
        binding.tvPhotoTimerLabel.setTextColor(labelTextColor)
        binding.tvPhotoTimer.isEnabled = enabled
        binding.tvPhotoTimer.alpha = if (enabled) 1f else 0.4f
        binding.tvPhotoTimerBadge.visibility = View.GONE
        LogUtil.d(
            TAG,
            "updateStitchCompleteState enabled=$enabled count=$stitchShotCount label=$label"
        )
    }

    private fun updateStitchLayoutPatternSelection(pattern: EnumUtils.StitchLayoutPattern) {
        currentStitchLayoutPattern = pattern
        val columns = when (pattern) {
            EnumUtils.StitchLayoutPattern.SINGLE -> 1
            EnumUtils.StitchLayoutPattern.DOUBLE -> 2
            EnumUtils.StitchLayoutPattern.TRIPLE -> 3
            EnumUtils.StitchLayoutPattern.QUAD -> 4
        }
        stitchMaxCount = 3 * columns
        updateStitchAutoCount()
        updateStitchStatus()
        updateStitchCompleteState()
    }

    private fun updateStitchPreviewIndicator() {
        LogUtil.d(
            TAG,
            "updateStitchPreviewIndicator count=$stitchShotCount max=$stitchMaxCount pattern=$currentStitchLayoutPattern"
        )
        if (currentMode != EnumUtils.ShootMode.STITCH || !hasCameraPermission) {
            return
        }
        val container = binding.llStitchPreview
        container.removeAllViews()
        stitchIndicatorCells.clear()

        val columns = when (currentStitchLayoutPattern) {
            EnumUtils.StitchLayoutPattern.SINGLE -> 1
            EnumUtils.StitchLayoutPattern.DOUBLE -> 2
            EnumUtils.StitchLayoutPattern.TRIPLE -> 3
            EnumUtils.StitchLayoutPattern.QUAD -> 4
        }
        val totalCells = stitchMaxCount
        if (totalCells <= 0 || columns <= 0) {
            LogUtil.d(
                TAG,
                "updateStitchPreviewIndicator skip, totalCells=$totalCells columns=$columns"
            )
            return
        }

        val rows = (totalCells + columns - 1) / columns
        val cellMargin = dpToPx(1)
        val baseWidthPx = dpToPx(20)
        val containerParams = container.layoutParams
        containerParams.width = baseWidthPx * columns
        container.layoutParams = containerParams

        val filledColor = android.graphics.Color.parseColor("#1CCC54")
        val emptyColor = android.graphics.Color.parseColor("#80DDEAF3")
        val filledCount = stitchShotCount.coerceAtMost(totalCells)

        var index = 0
        for (row in 0 until rows) {
            val rowLayout = android.widget.LinearLayout(this).apply {
                orientation = android.widget.LinearLayout.HORIZONTAL
                layoutParams = android.widget.LinearLayout.LayoutParams(
                    android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                    0,
                    1f
                )
            }
            val isLastRow = row == rows - 1
            if ((currentStitchLayoutPattern == EnumUtils.StitchLayoutPattern.DOUBLE ||
                        currentStitchLayoutPattern == EnumUtils.StitchLayoutPattern.TRIPLE ||
                        currentStitchLayoutPattern == EnumUtils.StitchLayoutPattern.QUAD) && isLastRow
            ) {
                val remaining = totalCells - index
                val realCellsInRow = remaining.coerceAtMost(columns)
                val placeholderCount = columns - realCellsInRow

                for (i in 0 until realCellsInRow) {
                    if (index >= totalCells) {
                        break
                    }
                    val cellParams = android.widget.LinearLayout.LayoutParams(
                        0,
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        1f
                    ).apply {
                        setMargins(cellMargin, cellMargin, cellMargin, cellMargin)
                    }
                    val filled = index < filledCount
                    val cell = View(this).apply {
                        layoutParams = cellParams
                        setBackgroundColor(if (filled) filledColor else emptyColor)
                    }
                    rowLayout.addView(cell)
                    stitchIndicatorCells.add(cell)
                    index++
                }

                for (i in 0 until placeholderCount) {
                    val placeholderParams = android.widget.LinearLayout.LayoutParams(
                        0,
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        1f
                    ).apply {
                        setMargins(cellMargin, cellMargin, cellMargin, cellMargin)
                    }
                    val placeholder = View(this).apply {
                        layoutParams = placeholderParams
                        setBackgroundColor(android.graphics.Color.TRANSPARENT)
                    }
                    rowLayout.addView(placeholder)
                }
            } else {
                for (col in 0 until columns) {
                    if (index >= totalCells) {
                        break
                    }
                    val cellParams = android.widget.LinearLayout.LayoutParams(
                        0,
                        android.widget.LinearLayout.LayoutParams.MATCH_PARENT,
                        1f
                    ).apply {
                        setMargins(cellMargin, cellMargin, cellMargin, cellMargin)
                    }
                    val filled = index < filledCount
                    val cell = View(this).apply {
                        layoutParams = cellParams
                        setBackgroundColor(if (filled) filledColor else emptyColor)
                    }
                    rowLayout.addView(cell)
                    stitchIndicatorCells.add(cell)
                    index++
                }
            }
            container.addView(rowLayout)
        }
    }

    private fun undoLastStitchShot() {
        if (stitchCapturedBitmaps.isEmpty()) {
            LogUtil.d(TAG, "undoLastStitchShot no bitmap")
            Toast.makeText(this, "没有可撤销的照片", Toast.LENGTH_SHORT).show()
            return
        }
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "撤销后将无法恢复，确定要撤销？",
                    cancelText = "撤销",
                    confirmText = "取消",
                    cancelTextColor = ContextCompat.getColor(this, R.color.color_333333),
                    confirmTextColor = ContextCompat.getColor(this, R.color.color_FFC13B),
                    onCancel = {
                        val last = stitchCapturedBitmaps.removeAt(stitchCapturedBitmaps.size - 1)
                        try {
                            if (!last.isRecycled) {
                                last.recycle()
                            }
                        } catch (_: Exception) {
                        }
                        stitchShotCount = stitchCapturedBitmaps.size
                        LogUtil.d(TAG, "undoLastStitchShot confirmed newCount=$stitchShotCount")
                        updateStitchStatus()
                    },
                    onConfirm = {
                        LogUtil.d(TAG, "undoLastStitchShot cancel")
                    }
                )
            )
            .show()
    }

    private fun completeStitchManually() {
        val count = stitchCapturedBitmaps.size
        LogUtil.d(TAG, "completeStitchManually count=$count")
        if (count < 2) {
            Toast.makeText(this, "至少需要2张照片才能合成", Toast.LENGTH_SHORT).show()
            return
        }
        val result = composeStitchResultBitmap()
        if (result != null) {
            val path = saveBitmapToGallery(result)
            result.recycle()
            LogUtil.d(TAG, "completeStitchManually save result path=$path")
            Toast.makeText(this, "已合成并保存拼接照片", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "拼接失败，请重试", Toast.LENGTH_SHORT).show()
        }
        clearStitchBitmaps()
        updateStitchStatus()
    }

    private fun showStitchExitConfirm() {
        LogUtil.d(TAG, "showStitchExitConfirm count=$stitchShotCount")
        if (stitchCapturedBitmaps.isEmpty()) {
            clearStitchBitmaps()
            updateStitchStatus()
            return
        }
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "退出连拍会丢弃刚才拍摄的照片",
                    cancelText = "确认退出",
                    confirmText = "取消",
                    cancelTextColor = ContextCompat.getColor(this, R.color.color_333333),
                    confirmTextColor = ContextCompat.getColor(this, R.color.color_FFC13B),
                    onCancel = {
                        LogUtil.d(TAG, "showStitchExitConfirm confirm clear")
                        clearStitchBitmaps()
                        updateStitchStatus()
                    },
                    onConfirm = {
                        LogUtil.d(TAG, "showStitchExitConfirm cancel")
                    }
                )
            )
            .show()
    }

    /**
     * 录制中切换界面前确认，避免误丢当前视频
     */
    private fun confirmExitUnsavedVideoIfNeeded(scene: String, onConfirmExit: () -> Unit) {
        if (!isVideoRecording) {
            onConfirmExit()
            return
        }
        LogUtil.d(TAG, "confirmExitUnsavedVideoIfNeeded scene=$scene show confirm")
        XPopup.Builder(this)
            .dismissOnTouchOutside(false)
            .isDestroyOnDismiss(true)
            .asCustom(
                WarmTipPopup(
                    context = this,
                    title = "温馨提示",
                    message = "视频未保存，退出不会保存当前视频\n是否确认退出？",
                    cancelText = "确认退出",
                    confirmText = "取消",
                    cancelTextColor = ContextCompat.getColor(this, R.color.color_333333),
                    confirmTextColor = ContextCompat.getColor(this, R.color.color_FFC13B),
                    onCancel = {
                        LogUtil.d(TAG, "confirmExitUnsavedVideoIfNeeded confirm scene=$scene")
                        stopVideoRecording(saveResult = false)
                        onConfirmExit()
                    },
                    onConfirm = {
                        LogUtil.d(TAG, "confirmExitUnsavedVideoIfNeeded cancel scene=$scene")
                    }
                )
            )
            .show()
    }

    /**
     * 将水印视图叠加到图片上
     */
    private fun addViewsToPhoto(originalBitmap: Bitmap): Bitmap {
        var resultBitmap = originalBitmap
        resultBitmap = applyMainWatermarkToBitmap(resultBitmap)
        resultBitmap = applyMiniWatermarkToBitmap(resultBitmap)
        return resultBitmap
    }

    private fun applyMainWatermarkToBitmap(
        originalBitmap: Bitmap,
        renderSupersampleFloor: Float = 1f
    ): Bitmap {
        if (binding.flWatermark.visibility != View.VISIBLE || binding.llWatermarkContent.visibility != View.VISIBLE) {
            LogUtil.d(TAG, "applyMainWatermarkToBitmap skip because flWatermark is gone")
            return originalBitmap
        }
        LogUtil.d(
            TAG,
            "applyMainWatermarkToBitmap flWatermarkWidth=${binding.flWatermark.width}"
        )
        val followRotation = !isWatermarkFixedDirection()
        val alignRightMain: Boolean
        val alignBottomMain: Boolean
        when (lastCaptureRotation) {
            0 -> {
                alignRightMain = false
                alignBottomMain = true
            }
            90 -> {
                alignRightMain = true
                alignBottomMain = true
            }
            180 -> {
                alignRightMain = true
                alignBottomMain = false
            }
            270 -> {
                alignRightMain = false
                alignBottomMain = false
            }
            else -> {
                alignRightMain = false
                alignBottomMain = true
            }
        }
        val finalAlignRightMain = if (followRotation) alignRightMain else false
        val finalAlignBottomMain = if (followRotation) alignBottomMain else true

        val normalizedDegrees =
            normalizeWatermarkDegrees(if (followRotation) lastCaptureRotation else 0)
        val (mainOffsetXdp, mainOffsetYdp) = getWatermarkOffsetDp(normalizedDegrees)
        val exportOffsetYdp = if (finalAlignBottomMain) -mainOffsetYdp else mainOffsetYdp
        val density = resources.displayMetrics.density
        val exportOffsetXpx = mainOffsetXdp * density
        val exportOffsetYpx = exportOffsetYdp * density
        val watermarkRotation = when (lastCaptureRotation) {
            90 -> -90f
            270 -> 90f
            else -> lastCaptureRotation.toFloat()
        }
        val mainContainerWidth =
            binding.flWatermark.width.takeIf { it > 0 }
                ?: binding.cameraPreviewContainer.width.takeIf { it > 0 }
                ?: originalBitmap.width

        LogUtil.d(
            TAG,
            "applyMainWatermarkToBitmap rotation=$lastCaptureRotation alignRight=$alignRightMain alignBottom=$alignBottomMain " +
                "watermarkRotation=$watermarkRotation offsetDp=($mainOffsetXdp,$mainOffsetYdp) exportOffsetYdp=$exportOffsetYdp " +
                "exportOffsetPx=($exportOffsetXpx,$exportOffsetYpx) mainContainerWidth=$mainContainerWidth"
        )
        return ToolUtils.addWatermarkToBitmap(
            originalBitmap = originalBitmap,
            watermarkView = binding.llWatermarkContent,
            containerWidth = mainContainerWidth,
            scaleFactor = currentWatermarkScaleForCapture,
            rotation = if (followRotation) watermarkRotation else 0f,
            alignRight = finalAlignRightMain,
            alignBottom = finalAlignBottomMain,
            offsetX = exportOffsetXpx,
            offsetY = exportOffsetYpx,
            renderSupersampleFloor = renderSupersampleFloor
        )
    }

    private fun applyMiniWatermarkToBitmap(
        originalBitmap: Bitmap,
        renderSupersampleFloor: Float = 1f
    ): Bitmap {
        val isMiniEnabled = MMKVUtils.getBoolean(DataUtils.RIGHT_LOGO, false)
        val hasMiniView = binding.rlMini.visibility == View.VISIBLE && binding.rlMini.childCount > 0
        if (!isMiniEnabled || !hasMiniView) {
            LogUtil.d(
                TAG,
                "applyMiniWatermarkToBitmap skip enabled=$isMiniEnabled hasMiniView=$hasMiniView"
            )
            return originalBitmap
        }
        val sizeProgress = MMKVUtils.getInt(DataUtils.MINI_SIZE_PROGRESS, 50)
        val density = resources.displayMetrics.density
        val offsetXdp = MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0)
        val offsetYdp = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
        val offsetXpx = (offsetXdp - 12) * density
        val offsetYpx = offsetYdp * density
        val fraction = sizeProgress / 100f
        val minScale = 0.8f
        val maxScale = 1.3f
        val miniScaleFactor = minScale + (maxScale - minScale) * fraction
        val miniContainerWidth =
            binding.root.width.takeIf { it > 0 }
                ?: binding.cameraPreviewContainer.width.takeIf { it > 0 }
                ?: originalBitmap.width
        LogUtil.d(
            TAG,
            "applyMiniWatermarkToBitmap enabled=$isMiniEnabled hasMiniView=$hasMiniView " +
                "sizeProgress=$sizeProgress miniScaleFactor=$miniScaleFactor miniContainerWidth=$miniContainerWidth " +
                "offsetDp=($offsetXdp,$offsetYdp) offsetPx=($offsetXpx,$offsetYpx)"
        )
        return ToolUtils.addWatermarkToBitmap(
            originalBitmap = originalBitmap,
            watermarkView = binding.rlMini,
            containerWidth = miniContainerWidth,
            scaleFactor = miniScaleFactor,
            alignRight = true,
            alignBottom = true,
            offsetX = offsetXpx,
            offsetY = offsetYpx,
            marginFraction = 0f,
            renderSupersampleFloor = renderSupersampleFloor
        )
    }

    /**
     * 保存图片到系统相册
     */
    private fun saveBitmapToGallery(bitmap: Bitmap): String? {
        val savedPath = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveToMediaStore(bitmap)
        } else {
            saveToExternalFiles(bitmap)
        }
        if (!savedPath.isNullOrBlank()) {
            notifyLatestAlbumThumbnail(savedPath)
        }
        return savedPath
    }

    private fun notifyLatestAlbumThumbnail(pathOrUri: String) {
        runOnUiThread {
            try {
                val targetUri = if (pathOrUri.startsWith("content://")) {
                    Uri.parse(pathOrUri)
                } else {
                    Uri.fromFile(File(pathOrUri))
                }
                // 真实图库缩略图统一固定为 28dp
                updatePhotoAlbumIconSize(isUndoState = true)
                applyAlbumThumbnailContainerStyle(isRealThumbnail = true)
                binding.ivPhotoAlbum.scaleType = ImageView.ScaleType.CENTER_CROP
                val mimeType = contentResolver.getType(targetUri).orEmpty()
                val isVideo = mimeType.startsWith("video/") ||
                        pathOrUri.lowercase(Locale.getDefault()).endsWith(".mp4")
                if (isVideo && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val thumb = contentResolver.loadThumbnail(targetUri, Size(240, 240), null)
                    binding.ivPhotoAlbum.setImageBitmap(thumb)
                } else {
                    binding.ivPhotoAlbum.setImageURI(targetUri)
                }
            } catch (e: Exception) {
                LogUtil.e(TAG, "notifyLatestAlbumThumbnail setImageURI exception=${e.message}")
            }
            // 媒体库索引在部分机型可能有延迟，延时再兜底刷新一次。
            binding.ivPhotoAlbum.postDelayed({
                updateAlbumPreviewThumbnail()
            }, 400L)
        }
    }

    private fun saveToMediaStore(bitmap: Bitmap): String? {
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "Watermark_${System.currentTimeMillis()}.jpg")
            put(MediaStore.MediaColumns.MIME_TYPE, "image/jpeg")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_PICTURES + "/WatermarkCamera"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }

        val resolver = contentResolver
        val collection = MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)

        return try {
            uri?.let {
                resolver.openOutputStream(it)?.use { outputStream ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
                }
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(uri, values, null, null)

                MediaScannerConnection.scanFile(
                    this,
                    arrayOf(uri.toString()),
                    arrayOf("image/jpeg")
                ) { path, _ ->
                    LogUtil.d(TAG, "图片已保存到: $path")
                }
                uri.toString()
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveToMediaStore exception=${e.message}")
            e.printStackTrace()
            null
        }
    }

    private fun saveToExternalFiles(bitmap: Bitmap): String? {
        val dir = getExternalFilesDir(Environment.DIRECTORY_PICTURES)
        if (dir == null) {
            LogUtil.e(TAG, "saveToExternalFiles dir is null")
            return null
        }
        if (!dir.exists()) {
            dir.mkdirs()
        }
        val fileName = "Watermark_${System.currentTimeMillis()}.jpg"
        val file = File(dir, fileName)
        return try {
            FileOutputStream(file).use { outputStream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, outputStream)
            }
            MediaScannerConnection.scanFile(
                this,
                arrayOf(file.absolutePath),
                arrayOf("image/jpeg"),
                null
            )
            file.absolutePath
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveToExternalFiles exception=${e.message}")
            e.printStackTrace()
            null
        }
    }

    private fun saveVideoToGallery(path: String): String? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            saveVideoToMediaStore(path)
        } else {
            try {
                MediaScannerConnection.scanFile(
                    this,
                    arrayOf(path),
                    arrayOf("video/mp4")
                ) { scannedPath, _ ->
                    LogUtil.d(TAG, "saveVideoToGallery legacy scannedPath=$scannedPath")
                }
                path
            } catch (e: Exception) {
                LogUtil.e(TAG, "saveVideoToGallery legacy exception=${e.message}")
                e.printStackTrace()
                null
            }
        }
    }

    private fun saveVideoToMediaStore(path: String): String? {
        val file = File(path)
        if (!file.exists()) {
            LogUtil.d(TAG, "saveVideoToMediaStore file not exist path=$path")
            traceVideoSave("saveVideoToMediaStore file not exist path=$path")
            return null
        }
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, "Watermark_${System.currentTimeMillis()}.mp4")
            put(MediaStore.MediaColumns.MIME_TYPE, "video/mp4")
            put(
                MediaStore.MediaColumns.RELATIVE_PATH,
                Environment.DIRECTORY_MOVIES + "/WatermarkCamera"
            )
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val resolver = contentResolver
        val collection = MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val uri = resolver.insert(collection, values)
        if (uri == null) {
            LogUtil.d(TAG, "saveVideoToMediaStore insert uri null")
            traceVideoSave("saveVideoToMediaStore insert uri null")
            return null
        }
        return try {
            resolver.openOutputStream(uri)?.use { outputStream ->
                FileInputStream(file).use { inputStream ->
                    val buffer = ByteArray(8 * 1024)
                    while (true) {
                        val len = inputStream.read(buffer)
                        if (len <= 0) break
                        outputStream.write(buffer, 0, len)
                    }
                }
            }
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
            LogUtil.d(TAG, "saveVideoToMediaStore success uri=$uri")
            traceVideoSave("saveVideoToMediaStore success uri=$uri")
            uri.toString()
        } catch (e: Exception) {
            LogUtil.e(TAG, "saveVideoToMediaStore exception=${e.message}")
            traceVideoSave("saveVideoToMediaStore exception=${e.message}")
            e.printStackTrace()
            null
        }
    }

    private fun traceVideoSave(message: String) {
        Log.e("LOGS-MainActivity", message)
    }

    /**
     * 根据预览尺寸更新 TextureView 变换
     */
    private fun configureTransform(viewWidth: Int, viewHeight: Int) {
        updateTransform(viewWidth, viewHeight)
    }

    private fun updateTransform(viewWidth: Int, viewHeight: Int) {
        val currentPreviewSize = previewSize ?: return
        if (viewWidth <= 0 || viewHeight <= 0) return

        val matrix = Matrix()

        // 预览尺寸通常是横向的 (e.g. 1440x1080 for 4:3)
        val pWidth = currentPreviewSize.width.toFloat()
        val pHeight = currentPreviewSize.height.toFloat()

        // 视图尺寸 (e.g. 1080x1080)
        val vWidth = viewWidth.toFloat()
        val vHeight = viewHeight.toFloat()

        // 在竖屏模式下，预览内容的宽高需要调换
        // 大多数 Android 设备传感器是横向的，竖屏显示时 buffer 实际上是旋转了 90 度的
        val rotatedPWidth = pHeight
        val rotatedPHeight = pWidth

        val previewAspectRatio = rotatedPWidth / rotatedPHeight
        val viewAspectRatio = vWidth / vHeight

        val scaleX: Float
        val scaleY: Float

        if (viewAspectRatio > previewAspectRatio) {
            // 视图比预览更宽（例如 1:1 视图 vs 3:4 预览）
            // 默认拉伸会造成纵向压扁感。我们需要放大高度来恢复比例并填满视图（Center Crop）
            scaleX = 1f
            scaleY = viewAspectRatio / previewAspectRatio
        } else {
            // 视图比预览更窄（例如 9:16 视图 vs 3:4 预览）
            // 默认拉伸会造成纵向拉伸感。我们需要放大宽度来恢复比例并填满视图（Center Crop）
            scaleX = previewAspectRatio / viewAspectRatio
            scaleY = 1f
        }

        matrix.setScale(scaleX, scaleY, vWidth / 2f, vHeight / 2f)

        // 保持原有的旋转逻辑（如果 fixedPreviewRotationDegrees 不为 0）
        if (fixedPreviewRotationDegrees != 0) {
            matrix.postRotate(fixedPreviewRotationDegrees.toFloat(), vWidth / 2f, vHeight / 2f)
        }

        binding.textureView.setTransform(matrix)
        LogUtil.d(
            TAG,
            "updateTransform view=${vWidth}x${vHeight} preview=${rotatedPWidth}x${rotatedPHeight} ratio(v/p)=($viewAspectRatio/$previewAspectRatio) scale=($scaleX,$scaleY)"
        )
    }

    /**
     * 记录最近使用的水印 ID
     */
    private fun recordRecentWatermark() {
        val mode = currentWatermarkMode
        if (mode <= 0) return

        val recentJson = MMKVUtils.getString(SpContent.RECENT_WATERMARKS)
        val recentList = if (recentJson.isNullOrBlank()) {
            mutableListOf<Int>()
        } else {
            try {
                GsonTools.fromJson(recentJson, Array<Int>::class.java).toMutableList()
            } catch (e: Exception) {
                mutableListOf()
            }
        }

        // 如果已存在，先移除再加到最前面
        recentList.remove(mode)
        recentList.add(0, mode)

        // 最多保留 10 个
        if (recentList.size > 10) {
            recentList.removeAt(recentList.size - 1)
        }

        val newJson = GsonTools.toJson(recentList)
        MMKVUtils.put(SpContent.RECENT_WATERMARKS, newJson)
        LogUtil.d(TAG, "recordRecentWatermark mode=$mode recentList=$newJson")
    }

    /**
     * 切换前后摄像头
     */
    private fun switchCamera() {
        if (isVideoTransitioning) {
            LogUtil.d(TAG, "switchCamera ignored because video transitioning")
            return
        }
        if (isVideoRecording) {
            handleVideoFlipDuringRecording()
            return
        }
        if (!hasCameraPermission) {
            Toast.makeText(this, "请先开启相机权限", Toast.LENGTH_SHORT).show()
            return
        }
        if (!binding.textureView.isAvailable) {
            Toast.makeText(this, "预览未准备好", Toast.LENGTH_SHORT).show()
            return
        }
        LogUtil.d(TAG, "switchCamera before isFrontCamera=$isFrontCamera pendingRestart=$pendingVideoRestartAfterCameraSwitch")
        isFrontCamera = !isFrontCamera
        try {
            cameraCaptureSession?.close()
            cameraCaptureSession = null
            cameraDevice?.close()
            cameraDevice = null
            cameraReady = false
        } catch (e: Exception) {
            LogUtil.e(TAG, "switchCamera close error=${e.message}")
            e.printStackTrace()
        }
        openCamera()
        LogUtil.d(TAG, "switchCamera after isFrontCamera=$isFrontCamera")
    }

    /**
     * 刷新水印显示文案
     */
    private fun applyCurrentWatermarkDateTimeToViews() {
        watermarkTimeView?.text = currentWatermarkTimeStr

        val date = currentWatermarkDateStr.trim()
        val week = currentWatermarkWeekStr.trim()
        if (watermarkWeekView != null) {
            watermarkDateView?.text = date
            watermarkWeekView?.text =
                if (week.isBlank()) "" else "${currentWatermarkWeekPrefix}${week}"
        } else {
            watermarkDateView?.text = WatermarkDateTimeUtils.formatDateWithWeek(date, week)
        }
    }

    private fun refreshWatermarkTexts() {
        val mode = currentWatermarkMode
        val useCustomTime = MMKVUtils.getBoolean("watermark_${mode}_use_custom_time", false)
        if (useCustomTime) {
            val entry = loadSimpleMarkEntryForMode(mode)
            val time = entry?.time?.takeIf { it.isNotBlank() }
            val date = entry?.data?.takeIf { it.isNotBlank() }
            if (time != null && date != null) {
                val normalized = WatermarkDateTimeUtils.normalizeDateAndWeekForMode(
                    mode = mode,
                    dateText = date,
                    weekText = entry?.week.orEmpty()
                )
                currentWatermarkTimeStr = time
                currentWatermarkDateStr = normalized.date
                currentWatermarkWeekStr = normalized.week
                applyCurrentWatermarkDateTimeToViews()
                LogUtil.d(
                    TAG,
                    "refreshWatermarkTexts use custom time mode=$mode time=$time date=${normalized.date} week=${normalized.week}"
                )
                return
            }
            LogUtil.d(TAG, "refreshWatermarkTexts customTime=true but entry empty mode=$mode entry=$entry")
        }

        val currentTimeMillis = System.currentTimeMillis()
        val now = java.util.Date(currentTimeMillis)
        val time = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault()).format(now)
        val date = WatermarkDateTimeUtils.formatDateForMode(mode, now, java.util.Locale.getDefault())
        val week = java.text.SimpleDateFormat("EEEE", java.util.Locale.getDefault()).format(now)
        currentWatermarkTimeStr = time
        currentWatermarkDateStr = date
        currentWatermarkWeekStr = week
        applyCurrentWatermarkDateTimeToViews()
    }

    /**
     * 根据水印模式选择对应布局
     */
    private fun getLayoutResIdForWatermarkMode(mode: Int): Int {
        val templateIndex = when {
            mode in 1..8 -> mode
            mode in 9..14 -> mode - 8
            mode in 15..20 -> mode - 14
            mode in 21..26 -> mode - 20
            else -> 1
        }
        return when {
            mode in 1..8 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_1
                    2 -> R.layout.layout_watermark_2
                    3 -> R.layout.layout_watermark_3
                    4 -> R.layout.layout_watermark_4
                    5 -> R.layout.layout_watermark_5
                    6 -> R.layout.layout_watermark_6
                    7 -> R.layout.layout_watermark_7
                    8 -> R.layout.layout_watermark_8
                    else -> R.layout.layout_watermark_1
                }
            }

            mode in 9..14 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_1_1
                    2 -> R.layout.layout_watermark_1_2
                    3 -> R.layout.layout_watermark_1_3
                    4 -> R.layout.layout_watermark_1_4
                    5 -> R.layout.layout_watermark_1_5
                    6 -> R.layout.layout_watermark_1_6
                    else -> R.layout.layout_watermark_1_1
                }
            }

            mode in 15..20 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_2_1
                    2 -> R.layout.layout_watermark_2_2
                    3 -> R.layout.layout_watermark_2_3
                    4 -> R.layout.layout_watermark_2_4
                    5 -> R.layout.layout_watermark_2_5
                    6 -> R.layout.layout_watermark_2_6
                    else -> R.layout.layout_watermark_2_1
                }
            }

            mode in 21..26 -> {
                when (templateIndex) {
                    1 -> R.layout.layout_watermark_3_1
                    2 -> R.layout.layout_watermark_3_2
                    3 -> R.layout.layout_watermark_3_3
                    4 -> R.layout.layout_watermark_3_4
                    5 -> R.layout.layout_watermark_3_5
                    6 -> R.layout.layout_watermark_3_6
                    else -> R.layout.layout_watermark_3_1
                }
            }

            else -> R.layout.layout_watermark_1
        }
    }

    /**
     * 根据水印模式更新主界面水印布局
     */
    private fun applyWatermarkLayoutForMode(mode: Int) {
        currentWatermarkMode = mode
        val layoutResId = getLayoutResIdForWatermarkMode(mode)
        LogUtil.d(TAG, "applyWatermarkLayoutForMode mode=$mode layoutResId=$layoutResId")
        val container = binding.llWatermarkContent
        container.removeAllViews()
        val view = layoutInflater.inflate(layoutResId, container, false)
        container.addView(view)
        ToolUtils.applyMainWatermarkOtherInfoAlignment(view, mode)
        applyOtherInfoLeftAlignForMode(view, mode)
        container.scaleX = 1f
        container.scaleY = 1f
        currentWatermarkScaleForCapture = 1f
        LogUtil.d(TAG, "applyWatermarkLayoutForMode reset scale for mode=$mode")

        watermarkTimeView = view.findViewById(R.id.tvPreviewTime)
        watermarkDateView = view.findViewById(R.id.tvPreviewDate)
        watermarkWeekView = view.findViewById(R.id.tvPreviewWeek)
        watermarkLocationView = view.findViewById(R.id.tvPreviewLocation)
        watermarkExtraView = view.findViewById(R.id.tvPreviewExtra)
        watermarkWeatherView = view.findViewById(R.id.tvPreviewWeather)

        currentWatermarkWeekPrefix = WatermarkDateTimeUtils.detectWeekPrefix(watermarkWeekView?.text)
        applyCurrentWatermarkDateTimeToViews()
        watermarkLocationView?.text = formatLocationTextForMode(mode, currentWatermarkLocationStr)
        watermarkExtraView?.text = currentWatermarkExtraStr

        // 先应用保存的水印配置（含天气），再刷新位置，保证切换水印后内容同步
        applySimpleMarkEntryToWatermarkLayout(mode, view)
        if (mode in 1..14) {
            applyCommonVisibilityConfigToWatermarkLayout(mode, view)
        }
        if (mode == 21 || mode == 22) {
            applyInspectEntryToWatermarkLayout(mode, view)
            applyPropertyVisibilityConfigToWatermarkLayout(mode, view)
        }
        if (mode == 23) {
            applyPropertyVisibilityConfigToWatermarkLayout(mode, view)
        }
        if (mode == 24 || mode == 25) {
            applyCheckEntryToWatermarkLayout(mode, view)
            applyCheckVisibilityConfigToWatermarkLayout(mode, view)
        }
        if (mode == 26) {
            applyMaintainVisibilityConfigToWatermarkLayout(mode, view)
        }
        if (mode in 15..20) {
            applyProjectEntryToWatermarkLayout(mode, view)
        }
        updatePreviewWatermarkPosition(deviceOrientationDegrees)
    }

    private fun applyOtherInfoLeftAlignForMode(root: View, mode: Int) {
        if (mode != 2 && mode != 9) {
            return
        }

        val other = root.findViewById<View?>(R.id.ll_other)
        if (other == null) {
            LogUtil.d(TAG, "applyOtherInfoLeftAlignForMode skip ll_other missing mode=$mode")
            return
        }

        val paddingStartPx = (10f * resources.displayMetrics.density).roundToInt()
        other.setPaddingRelative(paddingStartPx, other.paddingTop, other.paddingEnd, other.paddingBottom)

        val latLngView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkView = root.findViewById<TextView?>(R.id.tvPreviewRemark) ?: root.findViewById(R.id.tv_bz)

        latLngView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        altitudeView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }
        remarkView?.apply {
            gravity = Gravity.START or Gravity.CENTER_VERTICAL
            textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        }

        LogUtil.d(
            TAG,
            "applyOtherInfoLeftAlignForMode done mode=$mode paddingStart=$paddingStartPx " +
                "latLngView=${latLngView?.id} altitudeView=${altitudeView?.id} remarkView=${remarkView?.id}"
        )
    }

    private fun applyCommonVisibilityConfigToWatermarkLayout(mode: Int, root: View) {
        if (mode !in 1..14) {
            return
        }
        val prefix = "watermark_${mode}_"
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val defaultShowWeather = mode != 12 && mode != 13
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", true)

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val dateView = root.findViewById<TextView?>(R.id.tvPreviewDate)
        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)
        val timeRow = timeView?.parent as? View

        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
        val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)
        val weatherCarrier = weatherView ?: extraView

        if (showShootTime) {
            timeRow?.visibility = View.VISIBLE
            timeView?.visibility = View.VISIBLE
            dateView?.visibility = View.VISIBLE
            weekView?.visibility = View.VISIBLE
        } else {
            timeView?.visibility = View.GONE
            dateView?.visibility = View.GONE
            weekView?.visibility = View.GONE

            if (timeRow != null && timeRow != root) {
                val weatherInsideTimeRow =
                    weatherCarrier?.let { isDescendant(it, timeRow) } ?: false
                if (!weatherInsideTimeRow || !showWeather) {
                    timeRow.visibility = View.GONE
                } else {
                    timeRow.visibility = View.VISIBLE
                }
            }
        }

        if (showWeather) {
            weatherCarrier?.visibility = View.VISIBLE
        } else {
            weatherView?.visibility = View.GONE
            extraView?.visibility = View.GONE
        }

        val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
        val locationIconView = root.findViewById<View?>(R.id.ivPreviewLocationIcon)
        val locationRow = locationView?.parent as? View ?: locationIconView?.parent as? View
        if (showLocation) {
            locationRow?.visibility = View.VISIBLE
            locationIconView?.visibility = View.VISIBLE
            locationView?.visibility = View.VISIBLE
        } else {
            locationView?.visibility = View.GONE
            locationIconView?.visibility = View.GONE
            locationRow?.visibility = View.GONE
        }

        LogUtil.d(
            TAG,
            "applyCommonVisibilityConfigToWatermarkLayout mode=$mode time=$showShootTime weather=$showWeather location=$showLocation"
        )
    }

    private fun isDescendant(child: View, ancestor: View): Boolean {
        var parent = child.parent
        while (parent is View) {
            if (parent == ancestor) {
                return true
            }
            parent = parent.parent
        }
        return false
    }

    private fun normalizeLocationTextForDisplay(raw: String): String {
        val text = raw.trim()
        if (text.isBlank()) {
            return text
        }
        return when {
            text.startsWith("地点：") -> text
            text.startsWith("地点:") -> text.replaceFirst("地点:", "地点：")
            else -> "地点：$text"
        }
    }

    private fun stripLocationPrefix(text: String): String {
        val t = text.trim()
        if (t.isBlank()) {
            return t
        }
        val prefixCn = "\u5730\u70b9\uff1a" // 地点：
        val prefixEn = "\u5730\u70b9:" // 地点:
        return when {
            t.startsWith(prefixCn) -> t.removePrefix(prefixCn).trimStart()
            t.startsWith(prefixEn) -> t.removePrefix(prefixEn).trimStart()
            else -> t
        }
    }

    private fun formatLocationTextForMode(mode: Int, locationText: String): String {
        if (locationText.isBlank()) {
            return locationText
        }
        return if (mode in 1..14 || mode in 15..20) {
            stripLocationPrefix(locationText)
        } else {
            locationText
        }
    }

    private fun applyPropertyMode23ConfigToWatermarkLayout(root: View) {
        val mode = 23
        val prefix = "watermark_${mode}_"

        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", false)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", false)
        val showLatLng = MMKVUtils.getBoolean("${prefix}show_latlng", false)
        val showAltitude = MMKVUtils.getBoolean("${prefix}show_altitude", false)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", false)

        val titleValue = MMKVUtils.getString("${prefix}title_value").orEmpty()
        val repairPersonValue = MMKVUtils.getString("${prefix}repair_person").orEmpty()
        val repairProjectValue = MMKVUtils.getString("${prefix}repair_project").orEmpty()
        val propertyUnitValue = MMKVUtils.getString("${prefix}property_unit").orEmpty()

        val repairContentValue = MMKVUtils.getString("${prefix}repair_content").orEmpty()
        val repairLocationValue = MMKVUtils.getString("${prefix}repair_location").orEmpty()
        val communityNameValue = MMKVUtils.getString("${prefix}community_name").orEmpty()
        val buildingInfoValue = MMKVUtils.getString("${prefix}building_info").orEmpty()

        val enableRepairPerson = MMKVUtils.getBoolean("${prefix}enable_repair_person", true)
        val enableRepairProject = MMKVUtils.getBoolean("${prefix}enable_repair_project", true)
        val enablePropertyUnit = MMKVUtils.getBoolean("${prefix}enable_property_unit", true)
        val enableRepairContent = MMKVUtils.getBoolean("${prefix}enable_repair_content", false)
        val enableRepairLocation = MMKVUtils.getBoolean("${prefix}enable_repair_location", false)
        val enableCommunityName = MMKVUtils.getBoolean("${prefix}enable_community_name", false)
        val enableBuildingInfo = MMKVUtils.getBoolean("${prefix}enable_building_info", false)

        val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle)
        if (headerTitleView != null) {
            if (titleValue.isNotBlank()) {
                headerTitleView.text = titleValue
            }
            headerTitleView.visibility = if (showTitle) View.VISIBLE else View.GONE
        }

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val dateView = root.findViewById<TextView?>(R.id.tvPreviewDate)
        val weekView = root.findViewById<TextView?>(R.id.tvPreviewWeek)
        val timeRow = timeView?.parent as? View
        val timeRowGroup = timeRow as? ViewGroup
        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
        val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)
        val weatherCarrier = weatherView ?: extraView

        if (showShootTime) {
            timeRow?.visibility = View.VISIBLE
            timeView?.visibility = View.VISIBLE
            dateView?.visibility = View.VISIBLE
            weekView?.visibility = View.VISIBLE
            if (timeRowGroup != null && timeView != null) {
                val index = timeRowGroup.indexOfChild(timeView)
                if (index >= 0 && index + 1 < timeRowGroup.childCount) {
                    val maybeDivider = timeRowGroup.getChildAt(index + 1)
                    if (maybeDivider !is TextView && maybeDivider !is ViewGroup) {
                        maybeDivider.visibility = View.VISIBLE
                    }
                }
            }
        } else {
            timeView?.visibility = View.GONE
            dateView?.visibility = View.GONE
            weekView?.visibility = View.GONE
            if (timeRowGroup != null && timeView != null) {
                val index = timeRowGroup.indexOfChild(timeView)
                if (index >= 0 && index + 1 < timeRowGroup.childCount) {
                    val maybeDivider = timeRowGroup.getChildAt(index + 1)
                    if (maybeDivider !is TextView && maybeDivider !is ViewGroup) {
                        maybeDivider.visibility = View.GONE
                    }
                }
            }
            if (timeRow != null) {
                val weatherInsideTimeRow =
                    weatherCarrier != null && timeRowGroup != null && isDescendant(weatherCarrier, timeRowGroup)
                if (!weatherInsideTimeRow || !showWeather) {
                    timeRow.visibility = View.GONE
                } else {
                    timeRow.visibility = View.VISIBLE
                }
            }
        }

        root.findViewById<TextView?>(R.id.tvPreviewContent)?.apply {
            if (repairPersonValue.isNotBlank()) {
                text = "维修人：${repairPersonValue.trim()}"
            }
            visibility = if (enableRepairPerson) View.VISIBLE else View.GONE
        }

        (root.findViewById<TextView?>(R.id.tvPreviewXm)
            ?: root.findViewById(R.id.tvPreviewExtra)
            ?: root.findViewById(R.id.tvPreviewProblem))?.apply {
            if (repairProjectValue.isNotBlank()) {
                text = "维修内容：${repairProjectValue.trim()}"
            }
            visibility = if (enableRepairProject) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvFootTitle)?.apply {
            if (propertyUnitValue.isNotBlank()) {
                text = "物业单位：${propertyUnitValue.trim()}"
            }
            visibility = if (enablePropertyUnit) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewRepairContent)?.apply {
            if (repairContentValue.isNotBlank()) {
                text = "报修人：${repairContentValue.trim()}"
            }
            visibility = if (enableRepairContent) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewRepairLocation)?.apply {
            if (repairLocationValue.isNotBlank()) {
                text = "维修位置：${repairLocationValue.trim()}"
            }
            visibility = if (enableRepairLocation) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewCommunityName)?.apply {
            if (communityNameValue.isNotBlank()) {
                text = "小区名称：${communityNameValue.trim()}"
            }
            visibility = if (enableCommunityName) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewBuildingInfo)?.apply {
            if (buildingInfoValue.isNotBlank()) {
                text = "楼宇门窗：${buildingInfoValue.trim()}"
            }
            visibility = if (enableBuildingInfo) View.VISIBLE else View.GONE
        }

        // 天气/地点/经纬度/海拔/备注：按开关控制显隐，并优先使用编辑页保存的 value
        val weatherValue = MMKVUtils.getString("${prefix}weather_value").orEmpty()
        root.findViewById<TextView?>(R.id.tvPreviewWeather)?.apply {
            val raw = weatherValue.ifBlank { text?.toString().orEmpty() }
            val normalized = when {
                raw.isBlank() -> "天气：暂无"
                raw.startsWith("天气：") -> raw
                raw.startsWith("天气:") -> raw.replaceFirst("天气:", "天气：")
                else -> "天气：$raw"
            }
            text = normalized
            visibility = if (showWeather) View.VISIBLE else View.GONE
        }

        val locationValue = MMKVUtils.getString("${prefix}location_value").orEmpty()
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.apply {
            val raw = locationValue.ifBlank { text?.toString().orEmpty() }
            val normalized = when {
                raw.isBlank() -> raw
                raw.startsWith("地点：") -> raw
                raw.startsWith("地点:") -> raw.replaceFirst("地点:", "地点：")
                else -> "地点：$raw"
            }
            text = normalized
            visibility = if (showLocation) View.VISIBLE else View.GONE
        }

        val latLngValue = MMKVUtils.getString("${prefix}latlng_value").orEmpty()
        val altitudeValue = MMKVUtils.getString("${prefix}altitude_value").orEmpty()
        val remarkValue = MMKVUtils.getString("${prefix}remark_value").orEmpty()

        val latValue = latLngValue
            .removePrefix("经纬度：")
            .removePrefix("经纬度:")
            .trim()
            .takeIf { it.isNotBlank() }
        val altitudeDisplayValue = altitudeValue
            .removePrefix("海拔：")
            .removePrefix("海拔:")
            .trim()
            .let { ensureAltitudeWithMeter(it) }
            .takeIf { it.isNotBlank() }
        val remarkDisplayValue = remarkValue
            .removePrefix("备注：")
            .removePrefix("备注:")
            .trim()
            .takeIf { it.isNotBlank() && it != "点击添加" && it != "请输入备注" && it != "请输入内容" }

        // 兼容两套布局：
        // - 新版：ll_other/ll_jwd/ll_hb/ll_bz + tv_jw/tv_hb/tv_bz（值区）
        // - 旧版：tvPreviewLatLng/tvPreviewAltitude/tvPreviewRemark（整行）
        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)
        val hasContainerLayout =
            otherContainer != null || latLngContainer != null || altitudeContainer != null || remarkContainer != null

        val latLineView = root.findViewById<TextView?>(R.id.tvPreviewLatLng)
        val altitudeLineView = root.findViewById<TextView?>(R.id.tvPreviewAltitude)
        val remarkLineView = root.findViewById<TextView?>(R.id.tvPreviewRemark)

        if (hasContainerLayout) {
            if (latValue != null) {
                root.findViewById<TextView?>(R.id.tv_jw)?.text = latValue
            }
            if (altitudeDisplayValue != null) {
                root.findViewById<TextView?>(R.id.tv_hb)?.text = altitudeDisplayValue
            }
            if (remarkDisplayValue != null) {
                root.findViewById<TextView?>(R.id.tv_bz)?.text = remarkDisplayValue
            }

            latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
            altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
            remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

            val anyExtraVisible = showLatLng || showAltitude || showRemark
            otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

            // 容器版模板存在时，避免旧整行控件误显示导致重复
            latLineView?.visibility = View.GONE
            altitudeLineView?.visibility = View.GONE
            remarkLineView?.visibility = View.GONE
        } else {
            latLineView?.apply {
                if (latValue != null) {
                    text = "经纬度：$latValue"
                }
                visibility = if (showLatLng) View.VISIBLE else View.GONE
            }
            altitudeLineView?.apply {
                if (altitudeDisplayValue != null) {
                    text = "海拔：$altitudeDisplayValue"
                }
                visibility = if (showAltitude) View.VISIBLE else View.GONE
            }
            remarkLineView?.apply {
                if (remarkDisplayValue != null) {
                    text = "备注：$remarkDisplayValue"
                }
                visibility = if (showRemark) View.VISIBLE else View.GONE
            }
        }

        LogUtil.d(
            TAG,
            "applyPropertyMode23ConfigToWatermarkLayout title=$showTitle time=$showShootTime repairPerson=$enableRepairPerson repairProject=$enableRepairProject propertyUnit=$enablePropertyUnit " +
                    "weather=$showWeather location=$showLocation latLng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "repairContent=$enableRepairContent repairLocation=$enableRepairLocation communityName=$enableCommunityName buildingInfo=$enableBuildingInfo"
        )
    }

    private fun applyPropertyVisibilityConfigToWatermarkLayout(mode: Int, root: View) {
        if (mode == 23) {
            applyPropertyMode23ConfigToWatermarkLayout(root)
            return
        }
        if (mode != 21 && mode != 22) {
            return
        }
        val prefix = "watermark_${mode}_"
        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        // mode=21：初始条目不默认展示天气（仅在用户打开开关后展示）
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", false)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", mode == 22)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", mode == 22)

        val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle) ?: root.findViewById(R.id.tv_ti)
        headerTitleView?.visibility = if (mode == 22 || showTitle) View.VISIBLE else View.GONE

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val timeRow = timeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        } else {
            timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
        }

        // 注意：部分物业模板(tvPreviewWeather)是直接挂在“内容容器”下面，
        // 如果隐藏 parent 会把时间/地点等一起隐藏，只能隐藏 weatherView 自身。
        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: root.findViewById(R.id.tvPreviewExtra)
        weatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE

        val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
        locationView?.visibility = if (showLocation) View.VISIBLE else View.GONE

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)
        val remarkView = root.findViewById<TextView?>(R.id.tv_bz)

        if (mode == 22 && remarkView != null) {
            val remarkPrefixCn = "备注："
            val remarkPrefixEn = "备注:"
            val hasSeparateLabel = (remarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
            val raw = remarkView.text?.toString().orEmpty().trimStart()
            val shouldNormalize = raw.isNotBlank() && raw != "请输入备注" && raw != "点击添加"
            if (shouldNormalize) {
                remarkView.text = if (hasSeparateLabel) {
                    raw.removePrefix(remarkPrefixCn).removePrefix(remarkPrefixEn).trimStart()
                } else {
                    when {
                        raw.startsWith(remarkPrefixCn) -> raw
                        raw.startsWith(remarkPrefixEn) -> raw.replaceFirst(remarkPrefixEn, remarkPrefixCn)
                        else -> remarkPrefixCn + raw
                    }
                }
            }
        }

        if (remarkContainer != null) {
            remarkContainer.visibility = if (showRemark) View.VISIBLE else View.GONE
        } else if (remarkView != null) {
            remarkView.visibility = if (showRemark) View.VISIBLE else View.GONE
        }

        val anyExtraVisible =
            (latLngContainer?.visibility == View.VISIBLE) ||
                    (altitudeContainer?.visibility == View.VISIBLE) ||
                    (remarkContainer?.visibility == View.VISIBLE) ||
                    (remarkView?.visibility == View.VISIBLE)
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyPropertyVisibilityConfigToWatermarkLayout mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation remark=$showRemark"
        )
    }

    private fun applyCheckEntryToWatermarkLayout(mode: Int, root: View) {
        if (mode != 24 && mode != 25) {
            return
        }
        val prefix = "watermark_${mode}_"

        val titleText = MMKVUtils.getString("${prefix}project_title").orEmpty()
        val projectContentText = MMKVUtils.getString("${prefix}project_content").orEmpty()
        val projectAreaText = MMKVUtils.getString("${prefix}project_area").orEmpty()
        val leaderText = MMKVUtils.getString("${prefix}leader").orEmpty()

        val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle) ?: root.findViewById(R.id.tv_name)
        val projectContentView = root.findViewById<TextView?>(R.id.tvPreviewNo)
        val projectAreaView = root.findViewById<TextView?>(R.id.tvPreviewArea)
        val leaderView = root.findViewById<TextView?>(R.id.tvPreviewContent)

        if (mode == 24) {
            if (projectContentText.isNotBlank()) {
                headerTitleView?.text = projectContentText.trim()
            }
        } else {
            if (titleText.isNotBlank()) {
                headerTitleView?.text = titleText.trim()
            }
        }

        if (projectContentText.isNotBlank()) {
            projectContentView?.text = "检查项目： ${projectContentText.trim()}"
        }
        if (projectAreaText.isNotBlank()) {
            projectAreaView?.text = "检查区域： ${projectAreaText.trim()}"
        }
        if (leaderText.isNotBlank()) {
            leaderView?.text = "检查人： ${leaderText.trim()}"
        }

        LogUtil.d(
            TAG,
            "applyCheckEntryToWatermarkLayout mode=$mode title=$titleText content=$projectContentText area=$projectAreaText leader=$leaderText"
        )
    }

    private fun applyCheckVisibilityConfigToWatermarkLayout(mode: Int, root: View) {
        if (mode != 24 && mode != 25) {
            return
        }
        val prefix = "watermark_${mode}_"
        val defaultShowTitle = true
        val defaultShowShootTime = true
        val defaultShowWeather = false
        val defaultShowLocation = mode == 24

        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", defaultShowTitle)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", defaultShowShootTime)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", defaultShowLocation)
        val showLatLng = MMKVUtils.getBoolean("${prefix}show_latlng", false)
        val showAltitude = MMKVUtils.getBoolean("${prefix}show_altitude", false)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", false)
        val showProjectContent = MMKVUtils.getBoolean("${prefix}enable_project_content", false)
        val showProjectArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode == 25)
        val showLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

        val latLngValue = MMKVUtils.getString("${prefix}latlng_value").orEmpty()
        val altitudeValue = MMKVUtils.getString("${prefix}altitude_value").orEmpty()
        val remarkValue = MMKVUtils.getString("${prefix}remark_value").orEmpty()

        val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle) ?: root.findViewById(R.id.tv_name)
        val headerContainer = headerTitleView?.parent as? View ?: headerTitleView
        headerContainer?.visibility = if (showTitle) View.VISIBLE else View.GONE

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val timeRow = timeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        } else {
            timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewWeather)?.visibility =
            if (showWeather) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.visibility =
            if (showLocation) View.VISIBLE else View.GONE

        val projectContentView = root.findViewById<TextView?>(R.id.tvPreviewNo)
        projectContentView?.visibility =
            if (mode == 24) View.GONE else if (showProjectContent) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewArea)?.visibility =
            if (showProjectArea) View.VISIBLE else View.GONE
        root.findViewById<TextView?>(R.id.tvPreviewContent)?.visibility =
            if (showLeader) View.VISIBLE else View.GONE

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        // 兼容两套布局：
        // - ll_jwd/ll_hb/ll_bz + tv_jw/tv_hb/tv_bz（值区）
        // - tvPreviewLatLng/tvPreviewAltitude/tvPreviewRemark（整行）
        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)
        val latLineView = root.findViewById<TextView?>(R.id.tvPreviewLatLng)
        val altitudeLineView = root.findViewById<TextView?>(R.id.tvPreviewAltitude)
        val remarkLineView = root.findViewById<TextView?>(R.id.tvPreviewRemark)

        val latDisplay = latLngValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" }
            .orEmpty()
        val altitudeDisplay = altitudeValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" }
            .orEmpty()
            .let { ensureAltitudeWithMeter(it) }
        val remarkDisplay = remarkValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" && it != "请输入备注" }
            .orEmpty()

        val latPrefixCn = "\u7ecf\u7eac\u5ea6\uff1a"
        val latPrefixEn = "\u7ecf\u7eac\u5ea6:"
        val altitudePrefixCn = "\u6d77\u62d4\uff1a"
        val altitudePrefixEn = "\u6d77\u62d4:"
        val altitudePrefixSpacedCn = "\u6d77   \u62d4\uff1a"
        val altitudePrefixSpacedEn = "\u6d77   \u62d4:"
        val remarkPrefixCn = "\u5907\u6ce8\uff1a"
        val remarkPrefixEn = "\u5907\u6ce8:"
        val remarkPrefixSpacedCn = "\u5907   \u6ce8\uff1a"
        val remarkPrefixSpacedEn = "\u5907   \u6ce8:"

        val latTrimmed = latDisplay.trimStart()
        val altitudeTrimmed = altitudeDisplay.trimStart()
        val remarkTrimmed = remarkDisplay.trimStart()

        val latHasSeparateLabel = (latLngContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val altitudeHasSeparateLabel = (altitudeContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val remarkHasSeparateLabel = (remarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true

        if (latDisplay.isNotBlank()) {
            val latValueText = if (latHasSeparateLabel) {
                latTrimmed.removePrefix(latPrefixCn).removePrefix(latPrefixEn).trimStart()
            } else {
                if (latTrimmed.startsWith(latPrefixCn) || latTrimmed.startsWith(latPrefixEn)) latTrimmed else latPrefixCn + latTrimmed
            }
            latValueView?.text = latValueText
            latLineView?.text = "经纬度：$latDisplay"
        }
        if (altitudeDisplay.isNotBlank()) {
            val altitudeValueText = if (altitudeHasSeparateLabel) {
                altitudeTrimmed
                    .removePrefix(altitudePrefixCn)
                    .removePrefix(altitudePrefixEn)
                    .removePrefix(altitudePrefixSpacedCn)
                    .removePrefix(altitudePrefixSpacedEn)
                    .trimStart()
            } else {
                if (
                    altitudeTrimmed.startsWith(altitudePrefixCn) ||
                    altitudeTrimmed.startsWith(altitudePrefixEn) ||
                    altitudeTrimmed.startsWith(altitudePrefixSpacedCn) ||
                    altitudeTrimmed.startsWith(altitudePrefixSpacedEn)
                ) {
                    altitudeTrimmed
                } else {
                    altitudePrefixCn + altitudeTrimmed
                }
            }
            altitudeValueView?.text = altitudeValueText
            altitudeLineView?.text = "海拔：$altitudeDisplay"
        }
        if (remarkDisplay.isNotBlank()) {
            val remarkValueText = if (remarkHasSeparateLabel) {
                remarkTrimmed
                    .removePrefix(remarkPrefixCn)
                    .removePrefix(remarkPrefixEn)
                    .removePrefix(remarkPrefixSpacedCn)
                    .removePrefix(remarkPrefixSpacedEn)
                    .trimStart()
            } else {
                if (
                    remarkTrimmed.startsWith(remarkPrefixCn) ||
                    remarkTrimmed.startsWith(remarkPrefixEn) ||
                    remarkTrimmed.startsWith(remarkPrefixSpacedCn) ||
                    remarkTrimmed.startsWith(remarkPrefixSpacedEn)
                ) {
                    remarkTrimmed
                } else {
                    remarkPrefixCn + remarkTrimmed
                }
            }
            remarkValueView?.text = remarkValueText
            remarkLineView?.text = "备注：$remarkDisplay"
        }

        latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE
        latLineView?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeLineView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkLineView?.visibility = if (showRemark) View.VISIBLE else View.GONE
        val anyExtraVisible = showLatLng || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyCheckVisibilityConfigToWatermarkLayout mode=$mode title=$showTitle time=$showShootTime weather=$showWeather location=$showLocation content=$showProjectContent area=$showProjectArea leader=$showLeader latlng=$showLatLng altitude=$showAltitude remark=$showRemark"
        )
    }

    private fun applyMaintainVisibilityConfigToWatermarkLayout(mode: Int, root: View) {
        if (mode != 26) {
            return
        }
        val prefix = "watermark_${mode}_"

        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        // mode=26：默认只展示“检查项目/日期/检查人/地点”，天气默认不展示（与编辑页一致）
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", false)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", true)
        val showLatLng = MMKVUtils.getBoolean("${prefix}show_latlng", false)
        val showAltitude = MMKVUtils.getBoolean("${prefix}show_altitude", false)
        val showRemark = MMKVUtils.getBoolean("${prefix}show_remark", false)
        val showProjectContent = MMKVUtils.getBoolean("${prefix}enable_project_content", true)
        val showProjectArea = MMKVUtils.getBoolean("${prefix}enable_project_area", false)
        val showLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

        val timeView = root.findViewById<TextView?>(R.id.tvPreviewTime)
        val timeRow = timeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        } else {
            timeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewDate)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
            root.findViewById<TextView?>(R.id.tvPreviewWeek)?.visibility =
                if (showShootTime) View.VISIBLE else View.GONE
        }

        root.findViewById<TextView?>(R.id.tvPreviewLocation)?.visibility =
            if (showLocation) View.VISIBLE else View.GONE

        val projectContentText = MMKVUtils.getString("${prefix}project_content").orEmpty()
        val projectAreaText = MMKVUtils.getString("${prefix}project_area").orEmpty()
        val leaderText = MMKVUtils.getString("${prefix}leader").orEmpty()

        val weatherCustom = MMKVUtils.getBoolean("${prefix}weather_custom", false)
        val weatherValue = if (weatherCustom) MMKVUtils.getString("${prefix}weather_value").orEmpty().trim() else ""
        val latLngValue = MMKVUtils.getString("${prefix}latlng_value").orEmpty()
        val altitudeValue = MMKVUtils.getString("${prefix}altitude_value").orEmpty()
        val remarkValue = MMKVUtils.getString("${prefix}remark_value").orEmpty()

        val headerTitleView =
            root.findViewById<TextView?>(R.id.tv_name) ?: root.findViewById(R.id.tvHeaderTitle)
        if (projectContentText.isNotBlank()) {
            // mode=26：未编辑前保持模板默认文案（如“检查项目”），避免首屏变成“请输入内容”
            headerTitleView?.text = projectContentText
        }
        headerTitleView?.visibility = if (showProjectContent) View.VISIBLE else View.GONE

        val areaView = root.findViewById<TextView?>(R.id.tvPreviewExtra) ?: root.findViewById(R.id.tvPreviewArea)
        if (projectAreaText.isNotBlank()) {
            areaView?.text = "养护区域： ${projectAreaText.trim()}"
        }
        areaView?.visibility = if (showProjectArea) View.VISIBLE else View.GONE

        val leaderView =
            root.findViewById<TextView?>(R.id.tvPreviewLeader) ?: root.findViewById(R.id.tvPreviewContent)
        if (leaderText.isNotBlank()) {
            // mode=26：检查人（与编辑页一致）
            leaderView?.text = "检查人： ${leaderText.trim()}"
        }
        leaderView?.visibility = if (showLeader) View.VISIBLE else View.GONE

        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: root.findViewById(R.id.tvPreviewExtra)
        if (weatherView != null) {
            if (weatherValue.isNotBlank()) {
                val normalizedWeather = if (weatherValue.startsWith("天气：")) weatherValue else "天气： $weatherValue"
                weatherView.text = normalizedWeather
            }
            weatherView.visibility = if (showWeather) View.VISIBLE else View.GONE
        }

        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)

        val normalizedRemark = remarkValue
            .trim()
            .takeIf { it.isNotBlank() && it != "点击添加" && it != "请输入备注" }
            .orEmpty()

        val latDisplay = latLngValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" }
            .orEmpty()
        val altitudeDisplay = altitudeValue.trim()
            .takeIf { it.isNotBlank() && it != "请输入内容" && it != "点击添加" }
            .orEmpty()
            .let { ensureAltitudeWithMeter(it) }
        val remarkDisplay = normalizedRemark.trim()

        val latPrefixCn = "经纬度："
        val latPrefixEn = "经纬度:"
        val altitudePrefixCn = "海拔："
        val altitudePrefixEn = "海拔:"
        val altitudePrefixSpacedCn = "海   拔："
        val altitudePrefixSpacedEn = "海   拔:"
        val remarkPrefixCn = "备注："
        val remarkPrefixEn = "备注:"
        val remarkPrefixSpacedCn = "备   注："
        val remarkPrefixSpacedEn = "备   注:"

        val latHasSeparateLabel = (latLngContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val altitudeHasSeparateLabel = (altitudeContainer as? ViewGroup)?.childCount?.let { it > 1 } == true
        val remarkHasSeparateLabel = (remarkContainer as? ViewGroup)?.childCount?.let { it > 1 } == true

        if (latDisplay.isNotBlank()) {
            latValueView?.let {
                val raw = latDisplay.trimStart()
                it.text = if (latHasSeparateLabel) {
                    raw.removePrefix(latPrefixCn).removePrefix(latPrefixEn).trimStart()
                } else {
                    if (raw.startsWith(latPrefixCn) || raw.startsWith(latPrefixEn)) raw else "$latPrefixCn $raw"
                }
            }
        }
        if (altitudeDisplay.isNotBlank()) {
            altitudeValueView?.let {
                val raw = altitudeDisplay.trimStart()
                val stripped = raw
                    .removePrefix(altitudePrefixCn)
                    .removePrefix(altitudePrefixEn)
                    .removePrefix(altitudePrefixSpacedCn)
                    .removePrefix(altitudePrefixSpacedEn)
                    .trimStart()
                it.text = if (altitudeHasSeparateLabel) {
                    stripped
                } else {
                    if (
                        raw.startsWith(altitudePrefixCn) ||
                        raw.startsWith(altitudePrefixEn) ||
                        raw.startsWith(altitudePrefixSpacedCn) ||
                        raw.startsWith(altitudePrefixSpacedEn)
                    ) {
                        raw
                    } else {
                        "$altitudePrefixCn $raw"
                    }
                }
            }
        }
        if (remarkDisplay.isNotBlank()) {
            remarkValueView?.let {
                val raw = remarkDisplay.trimStart()
                val stripped = raw
                    .removePrefix(remarkPrefixCn)
                    .removePrefix(remarkPrefixEn)
                    .removePrefix(remarkPrefixSpacedCn)
                    .removePrefix(remarkPrefixSpacedEn)
                    .trimStart()
                it.text = if (remarkHasSeparateLabel) {
                    stripped
                } else {
                    if (
                        raw.startsWith(remarkPrefixCn) ||
                        raw.startsWith(remarkPrefixEn) ||
                        raw.startsWith(remarkPrefixSpacedCn) ||
                        raw.startsWith(remarkPrefixSpacedEn)
                    ) {
                        raw
                    } else {
                        "$remarkPrefixCn $raw"
                    }
                }
            }
        }

        latLngContainer?.visibility = if (showLatLng) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLatLng || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        LogUtil.d(
            TAG,
            "applyMaintainVisibilityConfigToWatermarkLayout mode=$mode time=$showShootTime location=$showLocation weather=$showWeather latlng=$showLatLng altitude=$showAltitude remark=$showRemark " +
                    "content=$showProjectContent area=$showProjectArea leader=$showLeader anyExtraVisible=$anyExtraVisible"
        )
    }

    private fun applyInspectEntryToWatermarkLayout(mode: Int, root: View) {
        val prefix = "watermark_${mode}_"
        val enableContent = MMKVUtils.getBoolean("${prefix}enable_project_content", mode == 21)
        val enableArea = MMKVUtils.getBoolean("${prefix}enable_project_area", mode == 21)
        val enableLeader = MMKVUtils.getBoolean("${prefix}enable_leader", true)

        if (mode == 22) {
            val titleView = root.findViewById<TextView?>(R.id.tv_ti) ?: root.findViewById(R.id.tvHeaderTitle)
            titleView?.visibility = View.VISIBLE
        }

        val contentText = MMKVUtils.getString("${prefix}project_content").orEmpty()
        val areaText = MMKVUtils.getString("${prefix}project_area").orEmpty()
        val leaderText = MMKVUtils.getString("${prefix}leader").orEmpty()

        val contentView = root.findViewById<TextView?>(R.id.tvPreviewContent)
        if (contentView != null) {
            if (contentText.isNotBlank()) {
                contentView.text = "巡检类型： $contentText"
            }
            contentView.visibility = if (enableContent) View.VISIBLE else View.GONE
        }

        val problemView = root.findViewById<TextView?>(R.id.tvPreviewProblem)
        if (problemView != null) {
            if (areaText.isNotBlank()) {
                problemView.text = "问题描述： $areaText"
            }
            problemView.visibility = if (enableArea) View.VISIBLE else View.GONE
        }

        val leaderView = root.findViewById<TextView?>(R.id.tvPreviewLeader)
        if (leaderView != null) {
            if (leaderText.isNotBlank()) {
                leaderView.text = if (mode == 22) leaderText else "巡检人： $leaderText"
            }
            leaderView.visibility = if (enableLeader) View.VISIBLE else View.GONE
        }

        LogUtil.d(
            TAG,
            "applyInspectEntryToWatermarkLayout mode=$mode enableContent=$enableContent enableArea=$enableArea enableLeader=$enableLeader"
        )
    }

    private fun applyProjectEntryToWatermarkLayout(mode: Int, root: View) {
        val prefix = "watermark_${mode}_"
        val showTitle = MMKVUtils.getBoolean("${prefix}show_title", true)
        val showShootTime = MMKVUtils.getBoolean("${prefix}show_shoot_time", true)
        val showWeather = MMKVUtils.getBoolean("${prefix}show_weather", true)
        val showLocation = MMKVUtils.getBoolean("${prefix}show_location", true)

        val titleText = MMKVUtils.getString("${prefix}title")?.takeIf { it.isNotBlank() }
        val headerTitleView = root.findViewById<TextView?>(R.id.tvHeaderTitle)
        if (headerTitleView != null) {
            if (titleText != null) {
                headerTitleView.text = titleText
            }
            headerTitleView.visibility = if (showTitle) View.VISIBLE else View.GONE
        }

        val timeRow = watermarkTimeView?.parent as? View
        if (timeRow != null) {
            timeRow.visibility = if (showShootTime) View.VISIBLE else View.GONE
        } else {
            watermarkTimeView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            watermarkDateView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
            watermarkWeekView?.visibility = if (showShootTime) View.VISIBLE else View.GONE
        }

        val weatherView =
            root.findViewById<TextView?>(R.id.tvPreviewWeather) ?: root.findViewById(R.id.tvPreviewExtra)
        val weatherRow = weatherView?.parent as? View
        if (weatherRow != null) {
            weatherRow.visibility = if (showWeather) View.VISIBLE else View.GONE
        } else {
            weatherView?.visibility = if (showWeather) View.VISIBLE else View.GONE
        }

        val locationView = root.findViewById<TextView?>(R.id.tvPreviewLocation)
        val locationRow = locationView?.parent as? View
        if (locationRow != null) {
            locationRow.visibility = if (showLocation) View.VISIBLE else View.GONE
        } else {
            locationView?.visibility = if (showLocation) View.VISIBLE else View.GONE
        }

        val enableContent = MMKVUtils.getBoolean("${prefix}enable_project_content", true)
        val enableArea = MMKVUtils.getBoolean("${prefix}enable_project_area", false)
        val enableLeader = MMKVUtils.getBoolean("${prefix}enable_leader", false)
        val enableSupervisor = MMKVUtils.getBoolean("${prefix}enable_supervisor", false)
        val enableBuildUnit = MMKVUtils.getBoolean("${prefix}enable_build_unit", false)
        val enableMonitorUnit = MMKVUtils.getBoolean("${prefix}enable_monitor_unit", false)
        val enableDesignUnit = MMKVUtils.getBoolean("${prefix}enable_design_unit", false)

        val contentView = root.findViewById<TextView?>(R.id.tvPreviewContent)
        contentView?.visibility = if (enableContent) View.VISIBLE else View.GONE

        val areaWqView = root.findViewById<TextView?>(R.id.tvPreviewWq)
        val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)
        val areaView = when {
            areaWqView != null -> areaWqView
            extraView != null && extraView.text?.startsWith("施工区域") == true -> extraView
            else -> null
        }
        areaView?.visibility = if (enableArea) View.VISIBLE else View.GONE

        val leaderView = root.findViewById<TextView?>(R.id.tvPreviewLeader)
        leaderView?.visibility = if (enableLeader) View.VISIBLE else View.GONE

        val supervisorView = root.findViewById<TextView?>(R.id.tvPreviewSupervisor)
        supervisorView?.visibility = if (enableSupervisor) View.VISIBLE else View.GONE

        val buildUnitView = root.findViewById<TextView?>(R.id.tvPreviewBuildUnit)
        buildUnitView?.visibility = if (enableBuildUnit) View.VISIBLE else View.GONE

        val monitorUnitView = root.findViewById<TextView?>(R.id.tvPreviewMonitorUnit)
        monitorUnitView?.visibility = if (enableMonitorUnit) View.VISIBLE else View.GONE

        val designUnitView = root.findViewById<TextView?>(R.id.tvPreviewDesignUnit)
        designUnitView?.visibility = if (enableDesignUnit) View.VISIBLE else View.GONE

        val gcJson = MMKVUtils.getString("gc_mark_entry_$mode")
        if (gcJson.isNullOrBlank()) {
            LogUtil.d(TAG, "applyProjectEntryToWatermarkLayout empty gc entry mode=$mode")
            return
        }

        try {
            val entry = GsonTools.fromJson(gcJson, GCMarkEntry::class.java) ?: run {
                LogUtil.d(TAG, "applyProjectEntryToWatermarkLayout parse null mode=$mode")
                return
            }

            if (entry.sgConten.isNotBlank()) {
                contentView?.text = "施工内容： ${entry.sgConten}"
            }
            if (entry.sgArea.isNotBlank()) {
                areaView?.text = "施工区域： ${entry.sgArea}"
            }
            if (entry.leader.isNotBlank()) {
                leaderView?.text = "施工负责人： ${entry.leader}"
            }
            if (entry.supervisor.isNotBlank()) {
                supervisorView?.text = "监理负责人： ${entry.supervisor}"
            }
            if (entry.buildUnit.isNotBlank()) {
                buildUnitView?.text = "建设单位： ${entry.buildUnit}"
            }
            if (entry.monitorUnit.isNotBlank()) {
                monitorUnitView?.text = "监理单位： ${entry.monitorUnit}"
            }
            if (entry.designUnit.isNotBlank()) {
                designUnitView?.text = "设计单位： ${entry.designUnit}"
            }

            LogUtil.d(TAG, "applyProjectEntryToWatermarkLayout mode=$mode entry=$entry")
        } catch (e: Exception) {
            LogUtil.e(TAG, "applyProjectEntryToWatermarkLayout exception=${e.message}")
            e.printStackTrace()
        }
    }

    private fun getSimpleMarkKeyForMode(mode: Int): String {
        // 不同水印id单独保存配置，避免互相覆盖
        return "simple_mark_entry_$mode"
    }

    private fun loadSimpleMarkEntryForMode(mode: Int): SimpleMarkRntry? {
        val key = getSimpleMarkKeyForMode(mode)
        val json = MMKVUtils.getString(key)
        if (json.isNullOrBlank()) {
            LogUtil.d(TAG, "loadSimpleMarkEntryForMode empty key=$key")
            return null
        }
        return try {
            val entry = GsonTools.fromJson(json, SimpleMarkRntry::class.java)
            if (entry == null) {
                LogUtil.d(TAG, "loadSimpleMarkEntryForMode parse null mode=$mode key=$key")
                return null
            }

            if (entry.id == mode) {
                LogUtil.d(TAG, "loadSimpleMarkEntryForMode success mode=$mode entry=$entry")
                return entry
            }

            // 仅对工程水印做兼容处理：旧版本可能用模板序号(1-6)存 id，且 week 为空
            val templateIndex = if (mode in 15..20) mode - 14 else null
            val isLegacyProjectEntry = templateIndex != null &&
                    entry.id == templateIndex &&
                    entry.week.isBlank()
            if (isLegacyProjectEntry) {
                val originId = entry.id
                entry.id = mode
                try {
                    MMKVUtils.put(key, GsonTools.toJson(entry))
                    LogUtil.d(TAG, "loadSimpleMarkEntryForMode normalize legacy id $originId -> $mode key=$key")
                } catch (e: Exception) {
                    LogUtil.e(TAG, "loadSimpleMarkEntryForMode normalize legacy exception=${e.message}")
                }
                return entry
            }

            // entry.id 与 mode 不一致，认为是脏数据（避免错误覆盖天气同步逻辑）
            LogUtil.d(TAG, "loadSimpleMarkEntryForMode ignore mismatched entryId=${entry.id} mode=$mode key=$key")
            null
        } catch (e: Exception) {
            LogUtil.e(TAG, "loadSimpleMarkEntryForMode exception=${e.message}")
            e.printStackTrace()
            null
        }
    }

    private fun applySimpleMarkEntryToWatermarkLayout(mode: Int, root: View) {
        val entry = loadSimpleMarkEntryForMode(mode)

        // 天气：优先使用该模式保存的 weather；没有则使用本地缓存或当前文案
        applyWeatherToWatermarkLayout(mode, root, entry)

        val prefix = "watermark_${mode}_"
        val otherContainer = root.findViewById<View?>(R.id.ll_other)
        val latLngContainer = root.findViewById<View?>(R.id.ll_jwd)
        val altitudeContainer = root.findViewById<View?>(R.id.ll_hb)
        val remarkContainer = root.findViewById<View?>(R.id.ll_bz)

        // 兼容两套布局：
        // - 旧版/部分模板：ll_jwd/ll_hb/ll_bz + tv_jw/tv_hb/tv_bz（值区）
        // - 部分物业模板：tvPreviewLatLng/tvPreviewAltitude/tvPreviewRemark（整行）
        val latValueView = root.findViewById<TextView?>(R.id.tv_jw)
        val altitudeValueView = root.findViewById<TextView?>(R.id.tv_hb)
        val remarkValueView = root.findViewById<TextView?>(R.id.tv_bz)

        val latLineView = root.findViewById<TextView?>(R.id.tvPreviewLatLng)
        val altitudeLineView = root.findViewById<TextView?>(R.id.tvPreviewAltitude)
        val remarkLineView = root.findViewById<TextView?>(R.id.tvPreviewRemark)

        val showLatToggle = MMKVUtils.getBoolean("${prefix}show_latlng", entry?.isLatShow ?: false)
        val showAltitudeToggle =
            MMKVUtils.getBoolean("${prefix}show_altitude", entry?.isShowElevation ?: false)
        val showRemarkToggle = MMKVUtils.getBoolean("${prefix}show_remark", entry?.isShowRemark ?: false)

        val showLat = showLatToggle
        val showAltitude = showAltitudeToggle
        val showRemark = showRemarkToggle

        val cachedLocationInfo = if (showLat || showAltitude) {
            currentLocationInfo ?: SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        } else {
            null
        }
        val cachedLatLngValue = cachedLocationInfo?.let {
            LocationHelper.formatLatLngText(it.latitude, it.longitude)
        }.orEmpty()
        val cachedAltitudeValue = cachedLocationInfo?.let { ensureAltitudeWithMeter("${it.altitude}") }.orEmpty()

        val latDisplayValue =
            entry?.lat?.takeIf { it.isNotBlank() } ?: cachedLatLngValue.takeIf { showLat && it.isNotBlank() }
        val altitudeDisplayValue =
            entry?.elevation?.takeIf { it.isNotBlank() }
                ?: cachedAltitudeValue.takeIf { showAltitude && it.isNotBlank() }

        if (!latDisplayValue.isNullOrBlank()) {
            latValueView?.text = latDisplayValue
            latLineView?.text = "经纬度：$latDisplayValue"
        } else if (latLineView != null && latLineView.text.isNullOrBlank()) {
            latLineView.text = "经纬度："
        }

        if (!altitudeDisplayValue.isNullOrBlank()) {
            val normalizedAltitude = ensureAltitudeWithMeter(altitudeDisplayValue)
            altitudeValueView?.text = normalizedAltitude
            altitudeLineView?.text = "海拔：$normalizedAltitude"
        } else if (altitudeLineView != null && altitudeLineView.text.isNullOrBlank()) {
            altitudeLineView.text = "海拔："
        }

        if (entry != null) {
            if (mode == 22 && remarkValueView != null) {
                val raw = entry.remark
                remarkValueView.text = if (raw.startsWith("备注：")) raw else "备注：$raw"
            } else if (entry.remark.isNotBlank()) {
                remarkValueView?.text = entry.remark
            }

            if (remarkLineView != null) {
                val raw = entry.remark
                val normalized = when {
                    raw.isBlank() -> "备注："
                    raw.startsWith("备注：") -> raw
                    raw.startsWith("备注:") -> raw.replaceFirst("备注:", "备注：")
                    else -> "备注：$raw"
                }
                remarkLineView.text = normalized
            }
        } else {
            // 没有 SimpleMarkEntry 时仍需要根据开关显示条目，文案使用布局默认值兜底
            if (remarkLineView != null && remarkLineView.text.isNullOrBlank()) {
                remarkLineView.text = "备注："
            }

            LogUtil.d(TAG, "applySimpleMarkEntryToWatermarkLayout no entry, only apply toggles mode=$mode")
        }

        latLngContainer?.visibility = if (showLat) View.VISIBLE else View.GONE
        altitudeContainer?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkContainer?.visibility = if (showRemark) View.VISIBLE else View.GONE

        // 整行版没有容器时，直接控制 TextView 显隐
        latLineView?.visibility = if (showLat) View.VISIBLE else View.GONE
        altitudeLineView?.visibility = if (showAltitude) View.VISIBLE else View.GONE
        remarkLineView?.visibility = if (showRemark) View.VISIBLE else View.GONE

        val anyExtraVisible = showLat || showAltitude || showRemark
        otherContainer?.visibility = if (anyExtraVisible) View.VISIBLE else View.GONE

        if (entry != null) {
            applyWatermarkStyleFromEntry(root, entry)
        }

        LogUtil.d(
            TAG,
            "applySimpleMarkEntryToWatermarkLayout mode=$mode showLat=$showLat showAltitude=$showAltitude showRemark=$showRemark weight=${entry?.weight} colorS=${entry?.colorS}"
        )
    }

    /**
     * 将天气文案同步到当前主界面水印布局。
     * - 模板包含 tvPreviewWeather 时优先写入该控件
     * - 否则在 tvPreviewExtra 未被“施工区域”等字段复用时写入 tvPreviewExtra
     */
    private fun applyWeatherToWatermarkLayout(mode: Int, root: View, entry: SimpleMarkRntry?) {
        val savedWeather = entry?.weather?.takeIf { it.isNotBlank() }
        val prefix = "watermark_${mode}_"
        val configWeatherCustom = MMKVUtils.getBoolean("${prefix}weather_custom", false)
        val configWeatherValue = MMKVUtils.getString("${prefix}weather_value").orEmpty().trim()
        val configWeather = if (configWeatherCustom && configWeatherValue.isNotBlank()) configWeatherValue else ""

        val cachedWeather = getCachedWeatherText()
        val weatherText = when {
            !savedWeather.isNullOrBlank() -> savedWeather
            configWeather.isNotBlank() -> configWeather
            cachedWeather.isNotBlank() -> cachedWeather
            currentWatermarkExtraStr.isNotBlank() -> currentWatermarkExtraStr
            else -> "暂无"
        }

        val weatherView = root.findViewById<TextView?>(R.id.tvPreviewWeather)
        if (weatherView != null) {
            val display =
                if (weatherText.startsWith("天气：")) weatherText else "天气： $weatherText"
            weatherView.text = display
            weatherView.visibility = View.VISIBLE
            currentWatermarkExtraStr = weatherText
            LogUtil.d(TAG, "applyWeatherToWatermarkLayout mode=$mode use tvPreviewWeather text=$display")
            return
        }

        val extraView = root.findViewById<TextView?>(R.id.tvPreviewExtra)
        val shouldApplyToExtra = when {
            extraView == null -> false
            extraView.text?.toString()?.startsWith("施工区域") == true -> false
            mode in 15..20 -> extraView.text?.toString()?.startsWith("施工区域") != true
            else -> true
        }
        if (shouldApplyToExtra) {
            extraView?.text = weatherText
            extraView?.visibility = View.VISIBLE
            currentWatermarkExtraStr = weatherText
            LogUtil.d(TAG, "applyWeatherToWatermarkLayout mode=$mode use tvPreviewExtra text=$weatherText")
        } else {
            LogUtil.d(TAG, "applyWeatherToWatermarkLayout mode=$mode skip apply weather to extra")
        }
    }

    private fun applyWeatherTextToCurrentWatermarkLayout(mode: Int, weatherText: String) {
        val root = binding.llWatermarkContent.getChildAt(0) ?: return
        val entry = loadSimpleMarkEntryForMode(mode)
        val overrideEntry = entry?.copy(weather = weatherText)
        applyWeatherToWatermarkLayout(mode, root, overrideEntry)
        applyPropertyVisibilityConfigToWatermarkLayout(mode, root)
        applyCheckVisibilityConfigToWatermarkLayout(mode, root)
        applyMaintainVisibilityConfigToWatermarkLayout(mode, root)
        if (watermarkWeatherView == null && watermarkExtraView == null) {
            LogUtil.d(TAG, "applyWeatherTextToCurrentWatermarkLayout no weather/extra view in current template mode=$mode")
        }
    }

    private fun refreshWeatherImmediatelyIfNeeded(mode: Int) {
        if (!isWeatherEnabledForMode(mode)) {
            return
        }

        val cached = getCachedWeatherText()
        if (cached.isNotBlank()) {
            currentWatermarkExtraStr = cached
            applyWeatherTextToCurrentWatermarkLayout(mode, cached)
        }

        val location = currentLocationInfo ?: SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (location != null) {
            pendingForceWeatherApplyMode = mode
            mainViewModel.getWeatherDayList(
                location.longitude.toString(),
                location.latitude.toString(),
                "15"
            )
            LogUtil.d(TAG, "refreshWeatherImmediatelyIfNeeded request weather mode=$mode")
        } else {
            LogUtil.d(TAG, "refreshWeatherImmediatelyIfNeeded skip request because location is null")
        }
    }

    private fun isWeatherEnabledForMode(mode: Int): Boolean {
        val prefix = "watermark_${mode}_"
        val defaultShowWeather = when {
            mode in 1..14 -> mode != 12 && mode != 13
            mode in 15..20 -> true
            mode == 21 || mode == 22 -> false
            mode == 23 -> false
            mode == 24 || mode == 25 -> false
            mode == 26 -> true
            else -> false
        }
        return MMKVUtils.getBoolean("${prefix}show_weather", defaultShowWeather)
    }

    private fun getCachedWeatherText(): String {
        val weatherJson = MMKVUtils.getString(SpContent.WEATHER_INFO)
        if (weatherJson.isNullOrBlank()) {
            return ""
        }
        return try {
            val info = GsonTools.fromJson(weatherJson, WeatherInfo::class.java)
            val builder = StringBuilder()
            if (info != null) {
                if (!info.weather.isNullOrBlank()) {
                    builder.append(info.weather)
                }
                if (!info.temperature.isNullOrBlank()) {
                    if (builder.isNotEmpty()) builder.append(" ")
                    builder.append(info.temperature)
                }
            }
            builder.toString()
        } catch (e: Exception) {
            LogUtil.e(TAG, "getCachedWeatherText parse WEATHER_INFO exception=${e.message}")
            ""
        }
    }
    private fun applyWatermarkStyleFromEntry(root: View, entry: SimpleMarkRntry) {
        val weightValue = entry.weight
        val colorValue = entry.colorS

        if (!weightValue.isNullOrBlank()) {
            try {
                val progress = weightValue.toInt()
                // 统一使用 ToolUtils 中的缩放方法，保持与预览弹窗一致的左下角缩放
                // MainActivity 明确使用“屏幕测量”模式，不使用 1080px 基准补偿
                ToolUtils.applyWatermarkScale(
                    view = binding.llWatermarkContent,
                    progress = progress,
                    useBottomLeftPivot = true,
                    useBenchmark = false,
                    logTag = TAG
                )
                // 更新捕获时使用的比例值
                val fraction = progress / 100f
                val minScale = 0.8f
                val maxScale = 1.3f
                currentWatermarkScaleForCapture = minScale + (maxScale - minScale) * fraction
                LogUtil.d(TAG, "applyWatermarkStyleFromEntry progress=$progress captureScale=$currentWatermarkScaleForCapture")
            } catch (e: Exception) {
                LogUtil.e(TAG, "applyWatermarkStyleFromEntry parse weight exception=${e.message}")
            }
        }

        if (!colorValue.isNullOrBlank()) {
            try {
                val color = colorValue.toInt()
                setTextColorForAllTextViews(root, color)
                LogUtil.d(TAG, "applyWatermarkStyleFromEntry color=$color")
            } catch (e: Exception) {
                LogUtil.e(TAG, "applyWatermarkStyleFromEntry parse colorS exception=${e.message}")
            }
        }
    }

    private fun setTextColorForAllTextViews(view: View?, color: Int) {
        if (view == null || color == 0) {
            return
        }
        if (view is TextView) {
            view.setTextColor(color)
            return
        }
        if (view is ViewGroup) {
            val childCount = view.childCount
            for (i in 0 until childCount) {
                setTextColorForAllTextViews(view.getChildAt(i), color)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        if (orientationListener != null) {
            orientationListener?.enable()
            LogUtil.d(TAG, "onResume enable orientationListener")
        }
        updatePreviewWatermarkPosition(deviceOrientationDegrees)

        // 网格线设置，直接和 cameraPreviewContainer 保持同一个容器，尺寸天然一致
        val gridLineEnabled = MMKVUtils.getBoolean("SETTING_GRID_LINE", false)
        binding.flGridLine.visibility = if (gridLineEnabled) View.VISIBLE else View.GONE
        LogUtil.d(
            TAG,
            "onResume gridLineEnabled=$gridLineEnabled previewSize=${binding.cameraPreviewContainer.width}x${binding.cameraPreviewContainer.height}"
        )

        if (hasCameraPermission && binding.textureView.isAvailable) {
            val savedRes = MMKVUtils.getString(DataUtils.PHOTO_RESOLUTION)
            if (cameraDevice == null || lastAppliedResolution != savedRes) {
                LogUtil.d(TAG, "onResume openCamera (res changed or camera null) savedRes=$savedRes")
                openCamera()
            } else if (pendingPreviewSessionRecreate) {
                LogUtil.d(TAG, "onResume restore pending preview session")
                restoreCameraPreviewSafely("on_resume_pending")
            }
        }
        watermarkHandler.removeCallbacks(watermarkUpdateRunnable)
        watermarkHandler.post(watermarkUpdateRunnable)
        if (currentWatermarkMode > 0) {
            LogUtil.d(TAG, "onResume reapplyWatermarkLayoutForMode mode=$currentWatermarkMode")
            applyWatermarkLayoutForMode(currentWatermarkMode)
        }
        initMiniWatermarkFromSettings()
        val savedLocation =
            SpUtil.getObject<LocationHelper.LocationInfo>(SpContent.LOCATION_ADDRESS)
        if (savedLocation != null && hasLocationPermission) {
            val addressText = LocationHelper.formatLocationAddress(savedLocation)
            val displayAddress = normalizeLocationTextForDisplay(addressText)
            binding.locationTipContainer.visibility = View.GONE
            currentWatermarkLocationStr = displayAddress
            watermarkLocationView?.text = formatLocationTextForMode(currentWatermarkMode, displayAddress)
            watermarkLocationView?.visibility = View.VISIBLE
            LogUtil.d(
                TAG,
                "onResume apply LOCATION_ADDRESS addressText=$displayAddress savedLocation=$savedLocation"
            )
            val root = binding.llWatermarkContent.getChildAt(0)
            if (root != null) {
                applyPropertyVisibilityConfigToWatermarkLayout(currentWatermarkMode, root)
                applyCheckVisibilityConfigToWatermarkLayout(currentWatermarkMode, root)
                applyMaintainVisibilityConfigToWatermarkLayout(currentWatermarkMode, root)
            }
        } else if (hasLocationPermission) {
            LogUtil.d(TAG, "onResume auto requestLocationOnce with permission because LOCATION_ADDRESS is null")
            requestLocationOnce()
        } else {
            watermarkLocationView?.visibility = View.GONE
            watermarkExtraView?.visibility = View.VISIBLE
        }
        // onResume 末尾再按实时权限统一收敛 UI，避免被缓存分支覆盖
        updateLocationUi()
        updateAlbumPreviewThumbnail()
    }

    /**
     * 根据设置初始化右下角mini水印
     */
    private data class MiniWatermarkSignature(
        val iconRes: Int,
        val placeholder: Boolean
    )

    private fun initMiniWatermarkFromSettings() {
        val isLogoEnabled = MMKVUtils.getBoolean(DataUtils.RIGHT_LOGO, false)
        val hasSelectedMiniStyle = MMKVUtils.getBoolean(DataUtils.MINI_STYLE_SELECTED, false)
        LogUtil.d(
            TAG,
            "initMiniWatermarkFromSettings isLogoEnabled=$isLogoEnabled hasSelectedMiniStyle=$hasSelectedMiniStyle"
        )
        val container = binding.rlMini
        container.clipChildren = false
        container.clipToPadding = false

        if (!isLogoEnabled || !hasSelectedMiniStyle) {
            val placeholderRes = R.drawable.tab2_icon_mini
            val signature = MiniWatermarkSignature(
                iconRes = placeholderRes,
                placeholder = true
            )
            val existingSignature = container.tag as? MiniWatermarkSignature
            val placeholderView =
                if (existingSignature == signature && container.childCount > 0) {
                    container.getChildAt(0) as? ImageView
                } else {
                    container.removeAllViews()
                    ImageView(this).apply {
                        layoutParams = FrameLayout.LayoutParams(
                            ViewGroup.LayoutParams.WRAP_CONTENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        )
                        scaleType = ImageView.ScaleType.FIT_CENTER
                        adjustViewBounds = true
                        setImageResource(placeholderRes)
                        background = null
                    }.also { imageView ->
                        container.addView(imageView)
                        container.tag = signature
                    }
                }
            placeholderView?.setImageResource(placeholderRes)
            container.visibility = View.VISIBLE
            container.background = null
            container.alpha = 1f
            container.scaleX = 1f
            container.scaleY = 1f
            applyMiniPositionOffset()
            scheduleSyncFixedUiPositionsByFourThreeAnchor()
            return
        }

        val styleIndex = MMKVUtils.getInt(DataUtils.MINI_STYLE_INDEX, 1)
        val iconRes = when (styleIndex) {
            1 -> R.drawable.icon_mini_zsxj
            2 -> R.drawable.icon_mini_ssps
            3 -> R.drawable.icon_mini_jrsy
            4 -> R.drawable.icon_mini_100zs
            else -> R.drawable.icon_mini_zsxj
        }
        LogUtil.d(TAG, "initMiniWatermarkFromSettings styleIndex=$styleIndex iconRes=$iconRes")

        val signature = MiniWatermarkSignature(
            iconRes = iconRes,
            placeholder = false
        )
        val existingSignature = container.tag as? MiniWatermarkSignature
        val existingRoot = if (container.childCount > 0) container.getChildAt(0) else null
        val existingValid =
            existingRoot != null &&
                    existingRoot.findViewById<View?>(R.id.ll_fw) != null &&
                    existingRoot.findViewById<View?>(R.id.tv_fw_title) != null &&
                    existingRoot.findViewById<View?>(R.id.tv_fw_code) != null

        val needRebuild = existingSignature != signature || !existingValid
        val rootView = if (needRebuild) {
            container.removeAllViews()

            val root = LinearLayout(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.END
                clipChildren = false
                clipToPadding = false
                background = null
            }

            val logoView = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dpToPx(50), dpToPx(40)).apply {
                    gravity = Gravity.END
                }
                // 保持 logo 原始比例：不拉伸控件尺寸，只让图片在固定区域内自适应
                scaleType = ImageView.ScaleType.FIT_CENTER
                setImageResource(iconRes)
                background = null
            }
            root.addView(logoView)

            val antiRow = LinearLayout(this).apply {
                id = R.id.ll_fw
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dpToPx(2)
                }
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                clipChildren = false
                clipToPadding = false
                background = null
            }

            val titleView = TextView(this).apply {
                id = R.id.tv_fw_title
                includeFontPadding = false
                textSize = 10f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.white))
                setShadowLayer(2f, 0f, 0f, android.graphics.Color.BLACK)
                background = null
            }

            val codeView = TextView(this).apply {
                id = R.id.tv_fw_code
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginStart = dpToPx(4)
                }
                includeFontPadding = false
                textSize = 9f
                setTextColor(ContextCompat.getColor(this@MainActivity, R.color.white))
                setShadowLayer(2f, 0f, 0f, android.graphics.Color.BLACK)
                background = null
            }

            antiRow.addView(titleView)
            antiRow.addView(codeView)
            root.addView(antiRow)

            container.addView(root)
            container.tag = signature
            root
        } else {
            existingRoot!!
        }

        applyMiniAntiFakeConfig(rootView)
        applyMiniAntiFakeOffset(rootView)
        container.visibility = View.VISIBLE
        container.background = null
        applyMiniSizeAndAlpha(container)
        applyMiniPositionOffset()
        scheduleSyncFixedUiPositionsByFourThreeAnchor()
    }

    private fun generateRandomMiniAntiFakeCode(): String {
        val result = MiniAntiFakeCodeHelper.generate()
        LogUtil.d(TAG, "generateRandomMiniAntiFakeCode result=$result")
        return result
    }

    /**
     * 应用mini水印的防伪配置
     */
    private fun applyMiniAntiFakeConfig(view: View) {
        val antiEnabled = MMKVUtils.getBoolean(DataUtils.MINI_ANTIFAKE_ENABLED, true)
        val rawTitle = MMKVUtils.getString(DataUtils.MINI_ANTIFAKE_TITLE)
        val rawCode = MMKVUtils.getString(DataUtils.MINI_ANTIFAKE_CODE)
        val title = if (rawTitle.isNullOrBlank()) "防伪" else rawTitle
        val code = if (rawCode.isNullOrBlank()) {
            val newCode = generateRandomMiniAntiFakeCode()
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, newCode)
            newCode
        } else {
            MiniAntiFakeCodeHelper.normalize(rawCode).ifBlank {
                generateRandomMiniAntiFakeCode()
            }.also {
                MMKVUtils.put(DataUtils.MINI_ANTIFAKE_CODE, it)
            }
        }
        val llFw = view.findViewById<LinearLayout?>(R.id.ll_fw)
        val tvTitle = view.findViewById<TextView?>(R.id.tv_fw_title)
        val tvCode = view.findViewById<TextView?>(R.id.tv_fw_code)
        LogUtil.d(
            TAG,
            "applyMiniAntiFakeConfig enabled=$antiEnabled title=$title code=$code hasLlFw=${llFw != null}"
        )
        if (llFw == null) {
            return
        }
        if (!antiEnabled) {
            llFw.visibility = View.GONE
            return
        }
        llFw.visibility = View.VISIBLE
        tvTitle?.text = title
        tvCode?.text = code
    }

    private fun applyMiniAntiFakeOffset(view: View) {
        val llFw = view.findViewById<LinearLayout?>(R.id.ll_fw) ?: return
        val rawOffsetX = MMKVUtils.getInt(DataUtils.MINI_ANTIFAKE_OFFSET_X, 0)
        val rawOffsetY = MMKVUtils.getInt(DataUtils.MINI_ANTIFAKE_OFFSET_Y, 0)
        val normalizedOffsetX = rawOffsetX.coerceIn(-MINI_ANTIFAKE_OFFSET_MAX_DP, MINI_ANTIFAKE_OFFSET_MAX_DP)
        val normalizedOffsetY = rawOffsetY.coerceIn(-MINI_ANTIFAKE_OFFSET_MAX_DP, MINI_ANTIFAKE_OFFSET_MAX_DP)
        if (normalizedOffsetX != rawOffsetX || normalizedOffsetY != rawOffsetY) {
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_OFFSET_X, normalizedOffsetX)
            MMKVUtils.put(DataUtils.MINI_ANTIFAKE_OFFSET_Y, normalizedOffsetY)
        }
        val density = resources.displayMetrics.density
        val translationX = normalizedOffsetX * density
        val translationY = -normalizedOffsetY * density
        llFw.translationX = translationX
        llFw.translationY = translationY
        LogUtil.d(
            TAG,
            "applyMiniAntiFakeOffset offsetDp=($normalizedOffsetX,$normalizedOffsetY) " +
                "translation=($translationX,$translationY)"
        )
    }

    /**
     * 应用mini水印的缩放和透明度
     */
    private fun applyMiniSizeAndAlpha(view: View) {
        val sizeProgress = MMKVUtils.getInt(DataUtils.MINI_SIZE_PROGRESS, 50)
        val alphaProgress = MMKVUtils.getInt(DataUtils.MINI_ALPHA_PROGRESS, 100)
        LogUtil.d(
            TAG,
            "applyMiniSizeAndAlpha sizeProgress=$sizeProgress alphaProgress=$alphaProgress"
        )
        ToolUtils.applyWatermarkScale(
            view = view,
            progress = sizeProgress,
            useBottomLeftPivot = false,
            useBenchmark = false,
            logTag = "${TAG}_MiniScale"
        )
        val alpha = (alphaProgress.coerceIn(0, 100)) / 100f
        applyMiniRenderAlpha(view, alpha)
    }

    private fun applyMiniRenderAlpha(view: View, alpha: Float) {
        val targetAlpha = alpha.coerceIn(0f, 1f)
        val imageAlpha = (255f * targetAlpha).roundToInt().coerceIn(0, 255)
        view.alpha = 1f

        val logoView = findFirstImageView(view)
        logoView?.imageAlpha = imageAlpha

        val titleView = view.findViewById<TextView?>(R.id.tv_fw_title)
        val codeView = view.findViewById<TextView?>(R.id.tv_fw_code)
        val textAlphaColor = android.graphics.Color.argb(imageAlpha, 255, 255, 255)
        val shadowAlphaColor = android.graphics.Color.argb(imageAlpha, 0, 0, 0)
        titleView?.alpha = 1f
        codeView?.alpha = 1f
        titleView?.setTextColor(textAlphaColor)
        codeView?.setTextColor(textAlphaColor)
        titleView?.setShadowLayer(2f, 0f, 0f, shadowAlphaColor)
        codeView?.setShadowLayer(2f, 0f, 0f, shadowAlphaColor)
    }

    private fun findFirstImageView(view: View?): ImageView? {
        when (view) {
            null -> return null
            is ImageView -> return view
            is ViewGroup -> {
                for (index in 0 until view.childCount) {
                    val found = findFirstImageView(view.getChildAt(index))
                    if (found != null) {
                        return found
                    }
                }
            }
        }
        return null
    }

    /**
     * 应用mini水印的位置偏移
     */
    private fun applyMiniPositionOffset() {
        val offsetY = MMKVUtils.getInt(DataUtils.MINI_OFFSET_Y, DataUtils.MINI_OFFSET_Y_DEFAULT_DP)
        val ratioExtraLiftDp =
            if (currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16) RATIO_9_16_MINI_UI_LIFT_DP else 0
        val density = resources.displayMetrics.density
        val translationY = (offsetY + ratioExtraLiftDp) * density
        // X 方向由 alignMiniLogoCenterXWithZoom() 统一计算，避免先重置后回拉造成闪动
        binding.rlMini.translationY = -translationY
        LogUtil.d(
            TAG,
            "applyMiniPositionOffset offsetY=$offsetY ratioExtraLiftDp=$ratioExtraLiftDp " +
                "translationY=${-translationY}"
        )
        alignMiniLogoCenterXWithZoom()
    }

    private fun readViewPositionInRoot(view: View): FixedUiAnchor? {
        val rootView = binding.root
        if (!rootView.isLaidOut || rootView.width <= 0 || rootView.height <= 0) return null
        if (view.visibility != View.VISIBLE || !view.isLaidOut || view.width <= 0 || view.height <= 0) return null
        val viewLocation = IntArray(2)
        val rootLocation = IntArray(2)
        view.getLocationInWindow(viewLocation)
        rootView.getLocationInWindow(rootLocation)
        return FixedUiAnchor(
            x = (viewLocation[0] - rootLocation[0]).toFloat(),
            y = (viewLocation[1] - rootLocation[1]).toFloat()
        )
    }

    private fun keepViewAtFourThreeAnchor(
        view: View,
        anchor: FixedUiAnchor?,
        tag: String
    ): FixedUiAnchor? {
        val currentPos = readViewPositionInRoot(view) ?: return anchor
        var targetAnchor = anchor
        if (targetAnchor != null) {
            val dx = targetAnchor.x - currentPos.x
            val dy = targetAnchor.y - currentPos.y
            if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
                view.translationX += dx
                view.translationY += dy
                LogUtil.d(
                    TAG,
                    "keepViewAtFourThreeAnchor adjust tag=$tag ratio=$currentPreviewRatio dx=$dx dy=$dy " +
                        "translation=(${view.translationX},${view.translationY})"
                )
            }
        } else if (currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_3_4) {
            targetAnchor = currentPos
        }
        clampViewInsideRoot(view, tag)

        if (currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_3_4) {
            val refreshedPos = readViewPositionInRoot(view) ?: return targetAnchor
            if (
                targetAnchor == null ||
                abs(targetAnchor.x - refreshedPos.x) > 0.5f ||
                abs(targetAnchor.y - refreshedPos.y) > 0.5f
            ) {
                LogUtil.d(
                    TAG,
                    "keepViewAtFourThreeAnchor capture tag=$tag anchor=(${refreshedPos.x},${refreshedPos.y})"
                )
            }
            targetAnchor = refreshedPos
        }
        return targetAnchor
    }

    private fun clampViewInsideRoot(view: View, tag: String) {
        val rootView = binding.root
        val pos = readViewPositionInRoot(view) ?: return
        val rootW = rootView.width.toFloat()
        val rootH = rootView.height.toFloat()
        if (rootW <= 0f || rootH <= 0f) return

        val margin = dpToPx(4).toFloat()
        val minX = margin
        val minY = margin
        val maxX = (rootW - view.width - margin).coerceAtLeast(minX)
        val maxY = (rootH - view.height - margin).coerceAtLeast(minY)
        val clampedX = pos.x.coerceIn(minX, maxX)
        val clampedY = pos.y.coerceIn(minY, maxY)
        val dx = clampedX - pos.x
        val dy = clampedY - pos.y
        if (abs(dx) > 0.5f || abs(dy) > 0.5f) {
            view.translationX += dx
            view.translationY += dy
            LogUtil.d(
                TAG,
                "clampViewInsideRoot adjust tag=$tag ratio=$currentPreviewRatio dx=$dx dy=$dy " +
                    "translation=(${view.translationX},${view.translationY})"
            )
        }
    }

    private fun applyViewVerticalOffsetRelativeToAnchor(
        view: View,
        anchor: FixedUiAnchor?,
        liftDp: Int,
        tag: String
    ) {
        val baseAnchor = anchor ?: return
        val currentPos = readViewPositionInRoot(view) ?: return
        val targetY = baseAnchor.y - dpToPx(liftDp).toFloat()
        val dy = targetY - currentPos.y
        if (abs(dy) > 0.5f) {
            view.translationY += dy
            LogUtil.d(
                TAG,
                "applyViewVerticalOffsetRelativeToAnchor tag=$tag ratio=$currentPreviewRatio liftDp=$liftDp dy=$dy " +
                    "translationY=${view.translationY}"
            )
        }
        clampViewInsideRoot(view, tag)
    }

    private fun applyRatioSpecificFixedUiOffsets() {
        val isRatio9x16 = currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16
        val zoomLiftDp = if (isRatio9x16) {
            RATIO_9_16_ZOOM_UI_LIFT_DP
        } else {
            RATIO_3_4_AND_1_1_ZOOM_UI_LIFT_DP
        }

        applyViewVerticalOffsetRelativeToAnchor(
            view = binding.flZoomContainer,
            anchor = zoomContainerAnchor4x3,
            liftDp = zoomLiftDp,
            tag = "zoom"
        )
        applyLocationEntryRatioOffset(isRatio9x16)
        alignViewCenterXWithZoom(binding.llLocationEntry, "location")
        alignMiniLogoCenterXWithZoom()
        alignMobanIconCenterXWithZoom()
    }

    private fun applyLocationEntryRatioOffset(isRatio9x16: Boolean) {
        if (locationEntryBaseTranslationX == null) {
            locationEntryBaseTranslationX = binding.llLocationEntry.translationX
        }
        if (locationEntryBaseTranslationY == null) {
            locationEntryBaseTranslationY = binding.llLocationEntry.translationY
        }
        val baseX = locationEntryBaseTranslationX ?: 0f
        val baseY = locationEntryBaseTranslationY ?: 0f
        val extraLiftPx =
            if (isRatio9x16) {
                dpToPx(RATIO_9_16_LOCATION_UI_LIFT_DP).toFloat()
            } else {
                dpToPx(RATIO_3_4_AND_1_1_LOCATION_UI_LIFT_DP).toFloat()
            }
        binding.llLocationEntry.translationX = baseX
        binding.llLocationEntry.translationY = baseY - extraLiftPx
        clampViewInsideRoot(binding.llLocationEntry, "location")
    }

    private fun getLocationEntryTouchRectForOverlayRedirect(): Rect? {
        val rect = Rect()
        return if (binding.llLocationEntry.getGlobalVisibleRect(rect)) rect else null
    }

    private fun alignViewCenterXWithZoom(view: View, tag: String) {
        val zoomPos = readViewPositionInRoot(binding.flZoomContainer) ?: return
        val viewPos = readViewPositionInRoot(view) ?: return
        if (binding.flZoomContainer.width <= 0 || view.width <= 0) return
        val zoomCenterX = zoomPos.x + binding.flZoomContainer.width / 2f
        val viewCenterX = viewPos.x + view.width / 2f
        val dx = zoomCenterX - viewCenterX
        if (abs(dx) > 0.5f) {
            view.translationX += dx
            LogUtil.d(
                TAG,
                "alignViewCenterXWithZoom adjust tag=$tag ratio=$currentPreviewRatio dx=$dx " +
                    "translationX=${view.translationX}"
            )
        }
        clampViewInsideRoot(view, tag)
    }

    private fun alignMiniLogoCenterXWithZoom() {
        val miniChild = binding.rlMini.getChildAt(0) ?: return
        val miniLogoView =
            if (miniChild is ViewGroup) {
                miniChild.getChildAt(0) ?: return
            } else {
                miniChild
            }
        val zoomPos = readViewPositionInRoot(binding.flZoomContainer) ?: return
        val logoPos = readViewPositionInRoot(miniLogoView) ?: return
        if (binding.flZoomContainer.width <= 0 || miniLogoView.width <= 0) return
        val zoomCenterX = zoomPos.x + binding.flZoomContainer.width / 2f
        val miniOffsetXPx =
            MMKVUtils.getInt(DataUtils.MINI_OFFSET_X, 0) * resources.displayMetrics.density
        val logoCenterX = logoPos.x + miniLogoView.width / 2f
        // 首次进入以当前默认位置作为基线，后续叠加用户左右偏移，避免初次被强制拉到中线
        if (miniLogoBaseCenterOffsetPx == null) {
            miniLogoBaseCenterOffsetPx = logoCenterX - zoomCenterX - miniOffsetXPx
        }
        val baseOffset = miniLogoBaseCenterOffsetPx ?: 0f
        val targetLogoCenterX = zoomCenterX + baseOffset + miniOffsetXPx
        val dx = targetLogoCenterX - logoCenterX
        if (abs(dx) > 0.5f) {
            binding.rlMini.translationX += dx
            LogUtil.d(
                TAG,
                "alignMiniLogoCenterXWithZoom adjust ratio=$currentPreviewRatio baseOffset=$baseOffset " +
                    "miniOffsetXPx=$miniOffsetXPx dx=$dx translationX=${binding.rlMini.translationX}"
            )
        }
        clampViewInsideRoot(binding.rlMini, "mini")
    }

    private fun alignMobanIconCenterXWithZoom() {
        val zoomPos = readViewPositionInRoot(binding.flZoomContainer) ?: return
        val iconPos = readViewPositionInRoot(binding.ivMobanIcon) ?: return
        if (binding.flZoomContainer.width <= 0 || binding.ivMobanIcon.width <= 0) return
        val zoomCenterX =
            zoomPos.x + binding.flZoomContainer.width / 2f + dpToPx(MOBAN_ICON_EXTRA_SHIFT_RIGHT_DP).toFloat()
        val iconCenterX = iconPos.x + binding.ivMobanIcon.width / 2f
        val dx = zoomCenterX - iconCenterX
        if (abs(dx) > 0.5f) {
            binding.ivMoban.translationX += dx
            LogUtil.d(
                TAG,
                "alignMobanIconCenterXWithZoom adjust ratio=$currentPreviewRatio dx=$dx " +
                    "translationX=${binding.ivMoban.translationX}"
            )
        }
        clampViewInsideRoot(binding.ivMoban, "moban")
    }

    private fun syncFixedUiPositionsByFourThreeAnchor() {
        zoomContainerAnchor4x3 =
            keepViewAtFourThreeAnchor(binding.flZoomContainer, zoomContainerAnchor4x3, "zoom")
        stitchLayoutAnchor4x3 =
            keepViewAtFourThreeAnchor(binding.ivMoban, stitchLayoutAnchor4x3, "moban")
        // 定位与 mini 不再走锚点回拉，避免 1:1/4:3 下被拉出可视区域
        locationEntryAnchor4x3 = null
        miniWatermarkAnchor4x3 = null
        applyRatioSpecificFixedUiOffsets()
    }

    private fun scheduleSyncFixedUiPositionsByFourThreeAnchor() {
        binding.root.post {
            syncFixedUiPositionsByFourThreeAnchor()
        }
    }

    override fun onPause() {
        super.onPause()
        LogUtil.d(TAG, "onPause close camera")
        cancelTimerCountDown(reason = "onPause")
        modeTabBlurJob?.cancel()
        hidePreviewBlurOverlay()
        if (orientationListener != null) {
            orientationListener?.disable()
            LogUtil.d(TAG, "onPause disable orientationListener")
        }
        if (isVideoRecording) {
            LogUtil.d(TAG, "onPause stopVideoRecording because activity paused")
            stopVideoRecording()
        }
        if (stitchCapturedBitmaps.isNotEmpty()) {
            LogUtil.d(TAG, "onPause clearStitchBitmaps because activity paused")
            clearStitchBitmaps()
        }
        watermarkHandler.removeCallbacks(watermarkUpdateRunnable)
        cameraCaptureSession?.close()
        cameraCaptureSession = null
        cameraDevice?.close()
        cameraDevice = null
        cameraReady = false
    }

    override fun onDestroy() {
        super.onDestroy()
        mediaActionSound.release()
        LogUtil.d(TAG, "onDestroy release mediaActionSound")
    }

    private fun isWatermarkFixedDirection(): Boolean {
        val orientation = MMKVUtils.getString(DataUtils.WATERMARK_DIRECTION).orEmpty()
        return orientation.contains("固定") || orientation.contains("锁定")
    }

    private fun normalizeWatermarkDegrees(degrees: Int): Int {
        return when (degrees) {
            0, 90, 180, 270 -> degrees
            else -> 0
        }
    }

    private fun getWatermarkOffsetKeyX(degrees: Int): String {
        return when (degrees) {
            90 -> DataUtils.WATERMARK_OFFSET_X_90
            180 -> DataUtils.WATERMARK_OFFSET_X_180
            270 -> DataUtils.WATERMARK_OFFSET_X_270
            else -> DataUtils.WATERMARK_OFFSET_X_0
        }
    }

    private fun getWatermarkOffsetKeyY(degrees: Int): String {
        return when (degrees) {
            90 -> DataUtils.WATERMARK_OFFSET_Y_90
            180 -> DataUtils.WATERMARK_OFFSET_Y_180
            270 -> DataUtils.WATERMARK_OFFSET_Y_270
            else -> DataUtils.WATERMARK_OFFSET_Y_0
        }
    }

    private fun getWatermarkOffsetDp(degrees: Int): Pair<Int, Int> {
        val normalized = normalizeWatermarkDegrees(degrees)
        val x = MMKVUtils.getInt(getWatermarkOffsetKeyX(normalized), 0)
        val y = MMKVUtils.getInt(getWatermarkOffsetKeyY(normalized), 0)
        return x to y
    }

    private fun saveWatermarkOffsetDp(degrees: Int, offsetXdp: Int, offsetYdp: Int) {
        val normalized = normalizeWatermarkDegrees(degrees)
        MMKVUtils.put(getWatermarkOffsetKeyX(normalized), offsetXdp)
        MMKVUtils.put(getWatermarkOffsetKeyY(normalized), offsetYdp)
    }

    private fun updatePreviewWatermarkPosition(orientationDegrees: Int) {
        val watermarkView = binding.llWatermarkContent
        val lp = watermarkView.layoutParams as FrameLayout.LayoutParams

        // 使用固定的 TOP|START，配合 Translation 手动定位，避免 Gravity 与 Rotation 叠加产生偏移
        if (lp.gravity != (Gravity.TOP or Gravity.START)) {
            lp.gravity = Gravity.TOP or Gravity.START
            lp.setMargins(0, 0, 0, 0)
            watermarkView.layoutParams = lp
        }

        val followRotation = !isWatermarkFixedDirection()
        val degreesForLayout = if (followRotation) orientationDegrees else 0
        val normalizedDegrees = normalizeWatermarkDegrees(degreesForLayout)

        val rotation = if (followRotation) {
            when (normalizedDegrees) {
                90 -> -90f
                180 -> 180f
                270 -> 90f
                else -> 0f
            }
        } else {
            0f
        }

        val alignLeft = normalizedDegrees == 0 || normalizedDegrees == 270
        val alignTop = normalizedDegrees == 180 || normalizedDegrees == 270

        watermarkView.post {
            val parent = binding.flWatermark
            val parentWidth = parent.width.toFloat()
            val parentHeight = parent.height.toFloat()
            val viewWidth = watermarkView.width.toFloat()
            val viewHeight = watermarkView.height.toFloat()

            if (parentWidth <= 0f || parentHeight <= 0f || viewWidth <= 0f || viewHeight <= 0f) {
                LogUtil.d(TAG, "updatePreviewWatermarkPosition skip: invalid size")
                return@post
            }

            val density = resources.displayMetrics.density
            val margin = watermarkMarginDp * density
            val adjustDp = watermarkAdjustDp[normalizedDegrees] ?: watermarkAdjustDp[0] ?: PointF(0f, 0f)
            val adjustX = adjustDp.x * density
            val adjustY = adjustDp.y * density

            val scaleX = watermarkView.scaleX
            val scaleY = watermarkView.scaleY
            val pivotX = watermarkView.pivotX
            val pivotY = watermarkView.pivotY

            val bounds = calculateTransformedBounds(
                width = viewWidth,
                height = viewHeight,
                scaleX = scaleX,
                scaleY = scaleY,
                rotationDegrees = rotation,
                pivotX = pivotX,
                pivotY = pivotY
            )

            // 当水印尺寸接近/超过父容器时，固定 margin 可能导致可移动范围为空，从而触发 coerceIn 的异常。
            // 这里动态收缩 margin（最小到 0），在能容纳的情况下保证 min<=max；否则走兜底定位避免崩溃。
            val boundsWidth = bounds.right - bounds.left
            val boundsHeight = bounds.bottom - bounds.top
            val effectiveMarginX = margin.coerceAtMost(((parentWidth - boundsWidth) / 2f).coerceAtLeast(0f))
            val effectiveMarginY = margin.coerceAtMost(((parentHeight - boundsHeight) / 2f).coerceAtLeast(0f))

            val desiredLeft = effectiveMarginX
            val desiredRight = parentWidth - effectiveMarginX
            val desiredTop = effectiveMarginY
            val desiredBottom = parentHeight - effectiveMarginY

            val minTransX = desiredLeft - bounds.left + adjustX
            val maxTransX = desiredRight - bounds.right + adjustX
            val minTransY = desiredTop - bounds.top + adjustY
            val maxTransY = desiredBottom - bounds.bottom + adjustY

            val baseTransX = if (alignLeft) minTransX else maxTransX
            val baseTransY = if (alignTop) minTransY else maxTransY
            val (offsetXdp, offsetYdp) = getWatermarkOffsetDp(normalizedDegrees)
            val offsetXpx = offsetXdp * density
            val offsetYpx = offsetYdp * density

            val rawTransX = baseTransX + offsetXpx
            val rawTransY = baseTransY + offsetYpx

            val finalTransX = if (minTransX <= maxTransX) {
                rawTransX.coerceIn(minTransX, maxTransX)
            } else {
                LogUtil.e(
                    TAG,
                    "updatePreviewWatermarkPosition empty rangeX=($minTransX,$maxTransX) " +
                            "boundsW=$boundsWidth parentW=$parentWidth marginX=$effectiveMarginX rawX=$rawTransX"
                )
                baseTransX
            }
            val finalTransY = if (minTransY <= maxTransY) {
                rawTransY.coerceIn(minTransY, maxTransY)
            } else {
                LogUtil.e(
                    TAG,
                    "updatePreviewWatermarkPosition empty rangeY=($minTransY,$maxTransY) " +
                            "boundsH=$boundsHeight parentH=$parentHeight marginY=$effectiveMarginY rawY=$rawTransY"
                )
                baseTransY
            }

            watermarkView.rotation = rotation
            watermarkView.translationX = finalTransX
            watermarkView.translationY = finalTransY

            LogUtil.d(
                TAG,
                "updatePreviewWatermarkPosition [BoundsFit] degrees=$normalizedDegrees rotation=$rotation " +
                        "pivot=($pivotX,$pivotY) scale=($scaleX,$scaleY) " +
                        "base=($baseTransX,$baseTransY) offsetDp=($offsetXdp,$offsetYdp) trans=($finalTransX,$finalTransY) " +
                        "rangeX=($minTransX,$maxTransX) rangeY=($minTransY,$maxTransY) " +
                        "margin=($effectiveMarginX,$effectiveMarginY) adjust=($adjustX,$adjustY) view=(${viewWidth.toInt()}x${viewHeight.toInt()}) " +
                        "parent=(${parentWidth.toInt()}x${parentHeight.toInt()})"
            )
        }
    }

    private fun calculateTransformedBounds(
        width: Float,
        height: Float,
        scaleX: Float,
        scaleY: Float,
        rotationDegrees: Float,
        pivotX: Float,
        pivotY: Float
    ): RectF {
        val rad = Math.toRadians(rotationDegrees.toDouble())
        val cosValue = cos(rad).toFloat()
        val sinValue = sin(rad).toFloat()

        val points = floatArrayOf(
            0f, 0f,
            width, 0f,
            width, height,
            0f, height
        )

        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY

        var i = 0
        while (i < points.size) {
            var x = (points[i] - pivotX) * scaleX
            var y = (points[i + 1] - pivotY) * scaleY

            val rotatedX = x * cosValue - y * sinValue
            val rotatedY = x * sinValue + y * cosValue

            x = rotatedX + pivotX
            y = rotatedY + pivotY

            minX = min(minX, x)
            maxX = max(maxX, x)
            minY = min(minY, y)
            maxY = max(maxY, y)
            i += 2
        }

        return RectF(minX, minY, maxX, maxY)
    }

    /**
     * 预览比例切换
     */
    private fun switchPreviewRatio() {
        currentPreviewRatio = when (currentPreviewRatio) {
            EnumUtils.PreviewRatio.RATIO_3_4 -> EnumUtils.PreviewRatio.RATIO_9_16
            EnumUtils.PreviewRatio.RATIO_9_16 -> EnumUtils.PreviewRatio.RATIO_1_1
            EnumUtils.PreviewRatio.RATIO_1_1 -> EnumUtils.PreviewRatio.RATIO_3_4
        }
        // 比例切换时清理临时遮挡层，避免预览被盖住
        binding.flashModeMenuContainer.visibility = View.GONE
        binding.ivFocusIndicator.visibility = View.GONE
        hidePreviewBlurOverlay()
        if (currentMode != EnumUtils.ShootMode.STITCH) {
            binding.llStitchPreview.visibility = View.GONE
        }
        LogUtil.d(TAG, "switchPreviewRatio currentPreviewRatio=$currentPreviewRatio")
        updateRatioSwitchIconUi()
        applyPreviewRatio()
    }

    private fun updateRatioSwitchIconUi() {
        when (currentPreviewRatio) {
            EnumUtils.PreviewRatio.RATIO_1_1 -> {
                binding.tvRatio11.background = ContextCompat.getDrawable(this, R.drawable.bg_ratio_1_1)
                binding.tvRatio11.text = "1:1"
            }
            EnumUtils.PreviewRatio.RATIO_3_4 -> {
                binding.tvRatio11.background = ContextCompat.getDrawable(this, R.drawable.bg_ratio_4_3)
                binding.tvRatio11.text = "4:3"
            }
            EnumUtils.PreviewRatio.RATIO_9_16 -> {
                binding.tvRatio11.background = ContextCompat.getDrawable(this, R.drawable.bg_ratio_16_9)
                binding.tvRatio11.text = "16:9"
            }
        }
    }

    /**
     * 根据比例调整预览区域宽高
     */
    private fun applyPreviewRatio() {
        val containerWidth = binding.flPreviewContainer.width
        val containerHeight = binding.flPreviewContainer.height
        if (containerWidth <= 0 || containerHeight <= 0) {
            binding.flPreviewContainer.post { applyPreviewRatio() }
            return
        }
        val bottomPanelHeight = binding.bottomPanel.height
        if (currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_3_4 && bottomPanelHeight <= 0) {
            binding.flPreviewContainer.post { applyPreviewRatio() }
            return
        }
        val modeTabsHeight = binding.llModeTabs.height
        if (currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16 && modeTabsHeight <= 0) {
            binding.flPreviewContainer.post { applyPreviewRatio() }
            return
        }
        val (ratioStr, verticalBias, bottomColor) = when (currentPreviewRatio) {
            EnumUtils.PreviewRatio.RATIO_1_1 -> Triple("H,1:1", 0.5f, android.graphics.Color.WHITE)
            EnumUtils.PreviewRatio.RATIO_3_4 -> Triple("H,3:4", 0f, android.graphics.Color.WHITE)
            EnumUtils.PreviewRatio.RATIO_9_16 -> Triple(
                "H,9:16",
                0f,
                android.graphics.Color.TRANSPARENT
            )
        }
        val ratioVerticalBias = if (currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_1_1) {
            val upwardShiftPx = dpToPx(50).toFloat()
            val movableRangePx = (containerHeight - containerWidth).toFloat()
            if (movableRangePx > 0f) {
                (verticalBias - (upwardShiftPx / movableRangePx)).coerceIn(0f, 1f)
            } else {
                verticalBias
            }
        } else {
            verticalBias
        }
        val bottomMargin = when (currentPreviewRatio) {
            EnumUtils.PreviewRatio.RATIO_3_4 -> bottomPanelHeight
            EnumUtils.PreviewRatio.RATIO_9_16 -> modeTabsHeight
            else -> 0
        }
        val params = binding.cameraPreviewContainer.layoutParams as androidx.constraintlayout.widget.ConstraintLayout.LayoutParams
        params.width = 0
        params.height = 0
        params.startToStart = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        params.endToEnd = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        params.topToTop = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        params.bottomToBottom = androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID
        params.dimensionRatio = ratioStr
        params.verticalBias = ratioVerticalBias
        params.bottomMargin = bottomMargin
        binding.cameraPreviewContainer.layoutParams = params
        binding.cameraPreviewContainer.requestLayout()

        currentBottomPanelColor = bottomColor
        binding.bottomPanel.setBackgroundColor(bottomColor)
        syncNavigationBarColor(bottomColor)
        updatePhotoActionsIconsByRatio()
        updateStitchStatus()

        LogUtil.d(
            TAG,
                "applyPreviewRatio ratio=$currentPreviewRatio container=($containerWidth,$containerHeight) " +
                        "dimensionRatio=$ratioStr verticalBias=$verticalBias appliedVerticalBias=$ratioVerticalBias bottomMargin=$bottomMargin " +
                        "bottomPanelHeight=$bottomPanelHeight modeTabsHeight=$modeTabsHeight bottomColor=$bottomColor"
        )
        binding.textureView.post {
            val w = binding.textureView.width
            val h = binding.textureView.height
            LogUtil.d(TAG, "applyPreviewRatio post updateTransform textureView=${w}x${h}")
            updateTransform(w, h)
        }
        updateZoomModeUiByRatio()
        applyMiniPositionOffset()
        scheduleSyncFixedUiPositionsByFourThreeAnchor()

        // 切换预览比例后，重新按照当前设备方向刷新大水印的初始位置
        binding.llWatermarkContent.post {
            LogUtil.d(
                TAG,
                "applyPreviewRatio call updatePreviewWatermarkPosition after ratio change degrees=$deviceOrientationDegrees"
            )
            updatePreviewWatermarkPosition(deviceOrientationDegrees)
        }
    }

    private fun updatePhotoActionsIconsByRatio() {
        val overlayBottom = currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16
        val textColor = if (overlayBottom) {
            ContextCompat.getColor(this, android.R.color.white)
        } else {
            ContextCompat.getColor(this, R.color.color_333333)
        }
        val dividerVisibility = if (overlayBottom) View.GONE else View.VISIBLE
        val badgeBgColor =
            if (overlayBottom) android.graphics.Color.parseColor("#CCFFFFFF") else android.graphics.Color.parseColor(
                "#FFF2F2F2"
            )
        val badgeTextColor = ContextCompat.getColor(this, R.color.color_333333)

        val flipRes = if (overlayBottom) R.drawable.icon_pz_white_fz else R.drawable.icon_pz_fz
        val watermarkRes = if (overlayBottom) R.drawable.icon_pz_white_sy else R.drawable.icon_pz_sy

        binding.ivPhotoFlip.setImageResource(flipRes)
        binding.ivPhotoWatermark.setImageResource(watermarkRes)
        binding.tvPhotoAlbumLabel.setTextColor(textColor)
        binding.tvPhotoWatermarkLabel.setTextColor(textColor)
        binding.tvPhotoFlipLabel.setTextColor(textColor)
//        binding.bottomTopDivider.visibility = dividerVisibility
        binding.tvPhotoTimerBadge.setTextColor(badgeTextColor)

        if (currentMode == EnumUtils.ShootMode.STITCH) {
            val hasShot = stitchShotCount > 0
            updateStitchAlbumEntryUi()
            updateStitchCompleteState()

            LogUtil.d(
                TAG,
                "updatePhotoActionsIconsByRatio(STITCH) ratio=$currentPreviewRatio overlayBottom=$overlayBottom " +
                        "hasShot=$hasShot textColor=$textColor dividerVisibility=$dividerVisibility " +
                        "badgeBgColor=$badgeBgColor badgeTextColor=$badgeTextColor"
            )
            return
        }

        val timerRes = if (overlayBottom) R.drawable.icon_pz_white_ys else R.drawable.icon_pz_ys
        binding.ivPhotoTimer.setImageResource(timerRes)
        restorePhotoTimerIconDefaultSize()
        binding.tvPhotoTimerLabel.setTextColor(textColor)
        updateTimerMenuUi()

        LogUtil.d(
            TAG,
            "updatePhotoActionsIconsByRatio ratio=$currentPreviewRatio overlayBottom=$overlayBottom " +
                    "flipRes=$flipRes watermarkRes=$watermarkRes timerRes=$timerRes textColor=$textColor dividerVisibility=$dividerVisibility " +
                    "badgeBgColor=$badgeBgColor badgeTextColor=$badgeTextColor"
        )

    }
    private fun updateVideoActionsUiByRatio() {
        val overlayBottom = currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16
        val textColor = if (overlayBottom) {
            ContextCompat.getColor(this, android.R.color.white)
        } else {
            ContextCompat.getColor(this, R.color.color_333333)
        }
        val flipRes = if (overlayBottom) R.drawable.icon_pz_white_fz else R.drawable.icon_pz_fz

        binding.ivVideoFlip.setImageResource(flipRes)
        binding.tvVideoFlipLabel.setTextColor(textColor)
        binding.tvVideoPauseLabel.setTextColor(textColor)
        binding.llVideoFlip.bringToFront()

        LogUtil.d(
            TAG,
            "updateVideoActionsUiByRatio ratio=$currentPreviewRatio overlayBottom=$overlayBottom flipRes=$flipRes textColor=$textColor"
        )
    }

    private fun ensureVideoActionsOrder() {
        val container = binding.llVideoActions
        val flip = binding.llVideoFlip
        val record = binding.llVideoRecord
        val pause = binding.llVideoPause
        if (container.childCount != 3 ||
            container.getChildAt(0) !== flip ||
            container.getChildAt(1) !== record ||
            container.getChildAt(2) !== pause
        ) {
            container.removeAllViews()
            container.addView(flip)
            container.addView(record)
            container.addView(pause)
        }
        container.layoutDirection = View.LAYOUT_DIRECTION_LTR
    }

    private fun getStitchUndoIconRes(): Int {
        val overlayBottom = currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16
        return if (overlayBottom) R.drawable.icon_camera_white_cx else R.drawable.icon_camera_cx
    }

    private fun getStitchCompleteIconRes(): Int {
        return if (stitchShotCount >= 2) R.drawable.tab2_icon_ok else R.drawable.icon_bpbp_wc
    }

    private fun ensureAltitudeWithMeter(value: String): String {
        val raw = value.trim()
        if (raw.isBlank()) return raw
        if (raw == "暂无") return raw
        return AltitudeDisplayUtils.formatDisplay(raw, emptyFallback = raw)
    }

    private fun ensurePhotoTimerIconSize26dp() {
        ensurePhotoTimerIconDefaultSizeCaptured()
        val target = dpToPx(28)
        val lp = binding.ivPhotoTimer.layoutParams
        if (lp.width != target || lp.height != target) {
            lp.width = target
            lp.height = target
            binding.ivPhotoTimer.layoutParams = lp
        }
        binding.ivPhotoTimer.scaleType = ImageView.ScaleType.FIT_XY
        binding.ivPhotoTimer.adjustViewBounds = false
        binding.ivPhotoTimer.scaleX = 1f
        binding.ivPhotoTimer.scaleY = 1f
        binding.ivPhotoTimer.setPadding(0, 0, 0, 0)
    }

    private fun restorePhotoTimerIconDefaultSize() {
        ensurePhotoTimerIconDefaultSizeCaptured()
        val targetWidth = defaultPhotoTimerIconWidth ?: ViewGroup.LayoutParams.WRAP_CONTENT
        val targetHeight = defaultPhotoTimerIconHeight ?: ViewGroup.LayoutParams.WRAP_CONTENT
        val lp = binding.ivPhotoTimer.layoutParams
        if (lp.width != targetWidth || lp.height != targetHeight) {
            lp.width = targetWidth
            lp.height = targetHeight
            binding.ivPhotoTimer.layoutParams = lp
        }
        binding.ivPhotoTimer.scaleType = ImageView.ScaleType.FIT_CENTER
        binding.ivPhotoTimer.adjustViewBounds = false
        binding.ivPhotoTimer.scaleX = 1f
        binding.ivPhotoTimer.scaleY = 1f
        binding.ivPhotoTimer.setPadding(0, 0, 0, 0)
    }

    private fun ensurePhotoTimerIconDefaultSizeCaptured() {
        if (defaultPhotoTimerIconWidth != null && defaultPhotoTimerIconHeight != null) return
        val lp = binding.ivPhotoTimer.layoutParams
        defaultPhotoTimerIconWidth = lp.width
        defaultPhotoTimerIconHeight = lp.height
    }

    private fun getPhotoTimerIconRenderSizePx(): Int {
        val w = binding.ivPhotoTimer.width
        if (w > 0) return w
        val mw = binding.ivPhotoTimer.measuredWidth
        if (mw > 0) return mw
        val drawableW = binding.ivPhotoTimer.drawable?.intrinsicWidth ?: 0
        if (drawableW > 0) return drawableW
        val dw = defaultPhotoTimerIconWidth ?: 0
        if (dw > 0) return dw
        val dh = defaultPhotoTimerIconHeight ?: 0
        if (dh > 0) return dh
        return dpToPx(28)
    }

    private fun applyTimerBadgeSameAsIconSize() {
        val target = dpToPx(timerSwitchLegacySizeDp)
        val lp = binding.tvPhotoTimerBadge.layoutParams
        if (lp.width != target || lp.height != target) {
            lp.width = target
            lp.height = target
            binding.tvPhotoTimerBadge.layoutParams = lp
        }
        (binding.tvPhotoTimerBadge.layoutParams as? FrameLayout.LayoutParams)?.let { fl ->
            if (fl.topMargin != 0 || fl.bottomMargin != 0) {
                fl.topMargin = 0
                fl.bottomMargin = 0
                binding.tvPhotoTimerBadge.layoutParams = fl
            }
        }
        binding.tvPhotoTimerBadge.setPadding(0, 0, 0, 0)
    }

    private fun updateStitchAlbumEntryUi() {
        val hasShot = stitchShotCount > 0
        if (hasShot) {
            updatePhotoAlbumIconSize(isUndoState = true)
            applyAlbumThumbnailContainerStyle(isRealThumbnail = false)
            binding.ivPhotoAlbum.scaleType = ImageView.ScaleType.CENTER_INSIDE
            binding.ivPhotoAlbum.setImageResource(getStitchUndoIconRes())
        } else {
            updateAlbumPreviewThumbnail()
        }
        binding.tvPhotoAlbumLabel.text = if (hasShot) "撤销" else "相册"
        LogUtil.d(TAG, "updateStitchAlbumEntryUi hasShot=$hasShot")
    }

    private fun updatePhotoAlbumIconSize(isUndoState: Boolean) {
        val targetSize = dpToPx(if (isUndoState) 28 else 32)
        val lp = binding.ivPhotoAlbum.layoutParams
        if (lp.width != targetSize || lp.height != targetSize) {
            lp.width = targetSize
            lp.height = targetSize
            binding.ivPhotoAlbum.layoutParams = lp
        }
    }

    private fun applyAlbumThumbnailContainerStyle(isRealThumbnail: Boolean) {
        if (isRealThumbnail) {
            binding.ivPhotoAlbum.setBackgroundResource(R.drawable.bg_album_thumb_cut_corner)
            binding.ivPhotoAlbum.clipToOutline = true
        } else {
            binding.ivPhotoAlbum.background = null
            binding.ivPhotoAlbum.clipToOutline = false
        }
    }

    /**
     * 快捷变焦切换 1x / 2x / 10x
     */
    private fun switchQuickZoomLevel() {
        val quickLevels = floatArrayOf(1f, 2f, 10f)
        val index =
            quickLevels.indexOfFirst { abs(it - currentZoom) < 0.1f }.takeIf { it >= 0 } ?: 0
        val nextIndex = (index + 1) % quickLevels.size
        val target = quickLevels[nextIndex].coerceAtMost(getZoomUpperBound())
        LogUtil.d(TAG, "switchQuickZoomLevel currentZoom=$currentZoom target=$target")
        applyZoom(target)
    }

    private fun getZoomUpperBound(): Float {
        val sensorMaxZoom = if (maxDigitalZoom <= 1f) 1f else maxDigitalZoom
        return min(10f, sensorMaxZoom)
    }

    private fun formatZoomRatioText(zoom: Float): String {
        val roundedInt = zoom.roundToInt().toFloat()
        return if (abs(zoom - roundedInt) < 0.05f) {
            "${roundedInt.toInt()}x"
        } else {
            String.format(Locale.getDefault(), "%.1fx", zoom)
        }
    }

    private fun ensureZoomSliderTravelReady() {
        // 优先按刻度点中心计算行程，保证图标中心与最上/最下刻度严格对齐
        val tickContainer = binding.llZoomTickDots
        if (tickContainer.height > 0 && tickContainer.childCount > 0) {
            val firstTick = tickContainer.getChildAt(0)
            val lastTick = tickContainer.getChildAt(tickContainer.childCount - 1)
            val firstCenterY = firstTick.y + firstTick.height / 2f
            val lastCenterY = lastTick.y + lastTick.height / 2f
            val centerY = tickContainer.height / 2f
            val upTravel = (centerY - firstCenterY).coerceAtLeast(0f)
            val downTravel = (lastCenterY - centerY).coerceAtLeast(0f)
            val tickTravel = min(upTravel, downTravel)
            if (tickTravel > 0f) {
                zoomSliderTravelDistance = tickTravel
                return
            }
        }

        val trackHalf = binding.viewZoomTrack.height.toFloat() / 2f
        if (trackHalf > 0f) {
            // 最低/最高点与刻度线端点对齐，不越出可视范围
            zoomSliderTravelDistance = trackHalf
            return
        }
        val containerHeight = binding.flZoomContainer.height.toFloat()
        val buttonHeight = binding.tvZoomRatio.height.toFloat()
        if (containerHeight <= 0f || buttonHeight <= 0f) return
        zoomSliderTravelDistance = ((containerHeight - buttonHeight) / 2f).coerceAtLeast(0f)
    }

    private fun setZoomGuideVisibility(visible: Boolean) {
        val state = if (visible) View.VISIBLE else View.INVISIBLE
        binding.viewZoomTrack.visibility = state
        binding.llZoomTickDots.visibility = state
    }

    private fun syncZoomIndicatorPositionWithValue() {
        ensureZoomSliderTravelReady()
        val travel = zoomSliderTravelDistance
        if (travel <= 0f) return
        val maxZoomValue = getZoomUpperBound()
        val progress =
            if (maxZoomValue <= 1f) 0f else ((currentZoom - 1f) / (maxZoomValue - 1f)).coerceIn(0f, 1f)
        val targetTranslation = travel - progress * 2f * travel
        binding.tvZoomRatio.translationY = targetTranslation
    }

    /**
     * 应用变焦到预览
     */
    private fun applyZoom(zoomFactor: Float) {
        val session = cameraCaptureSession
        val builder = activeRepeatingRequestBuilder ?: previewRequestBuilder
        val activeRect = cameraActiveArrayRect
        if (session == null || builder == null || activeRect == null) {
            LogUtil.d(
                TAG,
                "applyZoom skip session=$session builder=$builder activeRect=$activeRect"
            )
            return
        }
        val maxZoomValue = getZoomUpperBound()
        val newZoom = zoomFactor.coerceIn(1f, maxZoomValue)
        val centerX = activeRect.centerX()
        val centerY = activeRect.centerY()
        val deltaX = (0.5f * activeRect.width() / newZoom).toInt()
        val deltaY = (0.5f * activeRect.height() / newZoom).toInt()
        val zoomRect = Rect(
            centerX - deltaX,
            centerY - deltaY,
            centerX + deltaX,
            centerY + deltaY
        )
        try {
            applyZoomToRequestBuilder(builder, newZoom)
            session.setRepeatingRequest(builder.build(), null, null)
            currentZoom = newZoom
            val zoomText = formatZoomRatioText(currentZoom)
            binding.tvZoomRatio.text = zoomText
            if (!isZoomButtonLongPressActive) {
                binding.tvZoomRatio.animate().cancel()
                binding.tvZoomRatio.scaleX = 1.12f
                binding.tvZoomRatio.scaleY = 1.12f
                binding.tvZoomRatio.alpha = 0.92f
                binding.tvZoomRatio.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(120L)
                    .start()
            }
            if (!isZoomButtonLongPressActive) {
                syncZoomIndicatorPositionWithValue()
            }
            updateZoomUi()
            LogUtil.d(TAG, "applyZoom success zoom=$currentZoom rect=$zoomRect text=$zoomText")
        } catch (e: CameraAccessException) {
            LogUtil.e(TAG, "applyZoom CameraAccessException=${e.message}")
            e.printStackTrace()
        }
    }

    private fun applyZoomToRequestBuilder(builder: CaptureRequest.Builder, zoomFactor: Float) {
        val activeRect = cameraActiveArrayRect ?: return
        val maxZoomValue = getZoomUpperBound()
        val targetZoom = zoomFactor.coerceIn(1f, maxZoomValue)
        val centerX = activeRect.centerX()
        val centerY = activeRect.centerY()
        val deltaX = (0.5f * activeRect.width() / targetZoom).toInt()
        val deltaY = (0.5f * activeRect.height() / targetZoom).toInt()
        val zoomRect = Rect(
            centerX - deltaX,
            centerY - deltaY,
            centerX + deltaX,
            centerY + deltaY
        )
        builder.set(CaptureRequest.SCALER_CROP_REGION, zoomRect)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                builder.set(CaptureRequest.CONTROL_ZOOM_RATIO, targetZoom)
            } catch (_: Exception) {
            }
        }
    }

    /**
     * 根据当前变焦倍数更新右侧 UI 显示
     */
    private fun updateZoomUi() {
        val zoom = currentZoom
        val near1x = kotlin.math.abs(zoom - 1f) < 0.1f
        val near2x = kotlin.math.abs(zoom - 2f) < 0.1f
        val near10x = kotlin.math.abs(zoom - 10f) < 0.5f

        val highlightColor = android.graphics.Color.parseColor("#FFFFFFFF")
        val normalColor = android.graphics.Color.parseColor("#80FFFFFF")

        binding.tvZoom1x.setTextColor(if (near1x) highlightColor else normalColor)
        binding.tvZoom2x.setTextColor(if (near2x) highlightColor else normalColor)
        binding.tvZoom10x.setTextColor(if (near10x) highlightColor else normalColor)
    }

    /**
     * 根据预览比例切换变焦控件的展示形态
     * 3:4 / 1:1 显示完整滑杆（持续调焦）
     * 9:16 仅显示 1X 按钮（快捷调焦）
     */
    private fun updateZoomModeUiByRatio() {
        val isQuickMode = currentPreviewRatio == EnumUtils.PreviewRatio.RATIO_9_16
        val sliderVisibility = if (isQuickMode) View.GONE else View.VISIBLE

//        binding.viewZoomTrack.visibility = sliderVisibility
//        binding.tvZoom10x.visibility = sliderVisibility
//        binding.tvZoom2x.visibility = sliderVisibility
//        binding.tvZoom1x.visibility = sliderVisibility
        LogUtil.d(
            TAG,
            "updateZoomModeUiByRatio ratio=$currentPreviewRatio isQuickMode=$isQuickMode"
        )
    }

    /**
     * 左下角相册入口显示系统图库第一张图片（有权限且有数据时）
     */
    private fun updateAlbumPreviewThumbnail() {
        if (currentMode == EnumUtils.ShootMode.STITCH && stitchShotCount > 0) {
            return
        }
        val hasReadPermission = PermissionUtils.isGrantedPermission(
            this,
            PermissionUtils.PermissionType.READ_MEDIA_IMAGES
        )
        if (!hasReadPermission) {
            updatePhotoAlbumIconSize(isUndoState = false)
            applyAlbumThumbnailContainerStyle(isRealThumbnail = false)
            binding.ivPhotoAlbum.scaleType = ImageView.ScaleType.CENTER
            binding.ivPhotoAlbum.setImageResource(R.drawable.icon_pz_xc)
            return
        }
        val latestMediaUri = queryLatestGalleryMediaUri() ?: queryLatestGalleryImageUri()
        if (latestMediaUri == null) {
            updatePhotoAlbumIconSize(isUndoState = false)
            applyAlbumThumbnailContainerStyle(isRealThumbnail = false)
            binding.ivPhotoAlbum.scaleType = ImageView.ScaleType.CENTER
            binding.ivPhotoAlbum.setImageResource(R.drawable.icon_pz_xc)
            return
        }
        // 真实图库缩略图统一固定为 28dp
        updatePhotoAlbumIconSize(isUndoState = true)
        applyAlbumThumbnailContainerStyle(isRealThumbnail = true)
        binding.ivPhotoAlbum.scaleType = ImageView.ScaleType.CENTER_CROP
        try {
            val type = contentResolver.getType(latestMediaUri).orEmpty()
            if (type.startsWith("video/") && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val thumb = contentResolver.loadThumbnail(latestMediaUri, Size(240, 240), null)
                binding.ivPhotoAlbum.setImageBitmap(thumb)
            } else {
                binding.ivPhotoAlbum.setImageURI(latestMediaUri)
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "updateAlbumPreviewThumbnail set latest uri exception=${e.message}")
            binding.ivPhotoAlbum.setImageURI(latestMediaUri)
        }
    }

    /**
     * 查询系统图库最新一条媒体（图片或视频）Uri
     */
    private fun queryLatestGalleryMediaUri(): Uri? {
        return try {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Files.getContentUri("external")
            }
            val projection = arrayOf(
                MediaStore.Files.FileColumns._ID,
                MediaStore.Files.FileColumns.MEDIA_TYPE
            )
            val selection =
                "${MediaStore.Files.FileColumns.MEDIA_TYPE}=? OR ${MediaStore.Files.FileColumns.MEDIA_TYPE}=?"
            val selectionArgs = arrayOf(
                MediaStore.Files.FileColumns.MEDIA_TYPE_IMAGE.toString(),
                MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO.toString()
            )
            val sortOrder = "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
            contentResolver.query(collection, projection, selection, selectionArgs, sortOrder)
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) {
                        return null
                    }
                    val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                    val mediaTypeColumn =
                        cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MEDIA_TYPE)
                    val id = cursor.getLong(idColumn)
                    val mediaType = cursor.getInt(mediaTypeColumn)
                    val baseUri = when (mediaType) {
                        MediaStore.Files.FileColumns.MEDIA_TYPE_VIDEO -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                            } else {
                                MediaStore.Video.Media.EXTERNAL_CONTENT_URI
                            }
                        }

                        else -> {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
                            } else {
                                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                            }
                        }
                    }
                    Uri.withAppendedPath(baseUri, id.toString())
                }
        } catch (e: Exception) {
            LogUtil.e(TAG, "queryLatestGalleryMediaUri exception=${e.message}")
            null
        }
    }

    /**
     * 查询系统图库最新一张图片 Uri
     */
    private fun queryLatestGalleryImageUri(): Uri? {
        return try {
            val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
            } else {
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            }
            val projection = arrayOf(MediaStore.Images.Media._ID)
            val sortOrder = "${MediaStore.Images.Media.DATE_ADDED} DESC"
            contentResolver.query(collection, projection, null, null, sortOrder)?.use { cursor ->
                if (!cursor.moveToFirst()) {
                    return null
                }
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val id = cursor.getLong(idColumn)
                Uri.withAppendedPath(collection, id.toString())
            }
        } catch (e: Exception) {
            LogUtil.e(TAG, "queryLatestGalleryImageUri exception=${e.message}")
            null
        }
    }

    /**
     * 计算双指间距离
     */
    private fun distanceBetweenFingers(event: MotionEvent): Float {
        if (event.pointerCount < 2) return 0f
        val dx = event.getX(0) - event.getX(1)
        val dy = event.getY(0) - event.getY(1)
        return sqrt(dx * dx + dy * dy)
    }

    //**********************定位相关开始*******************************//
    /**
     * 单次请求定位信息
     */
    private fun requestLocationOnce() {
        // 每次请求前同步一次系统权限，避免内存状态过期导致误跳过
        if (!checkLocationPermission()) {
            LogUtil.d(TAG, "requestLocationOnce skip, no permission")
            return
        }
        LogUtil.d(TAG, "requestLocationOnce use AMap LocationHelper")
        // 使用高德 LocationHelper 主动请求单次定位（含地址与海拔）
        LocationHelper.getInstance(this).startSingleLocationInfo { info ->
            if (info == null) {
                val err = LocationHelper.getLastErrorMessage()
                LogUtil.d(TAG, "requestLocationOnce AMap location info null err=$err")
                if (err.isNotBlank()) {
                    Toast.makeText(this, "定位失败：$err", Toast.LENGTH_SHORT).show()
                }
                return@startSingleLocationInfo
            }
            LogUtil.d(
                TAG,
                "requestLocationOnce AMap success lat=${info.latitude} lon=${info.longitude} altitude=${info.altitude}"
            )
            onLocationUpdated(info)
        }
    }

    /**
     * 定位结果处理，更新水印与提示
     */
    private fun onLocationUpdated(info: LocationHelper.LocationInfo) {
        // 保存最近一次高德定位结果
        currentLocationInfo = info

        // 使用统一的地点文案生成规则
        val addressText = LocationHelper.formatLocationAddress(info)
        val displayAddress = normalizeLocationTextForDisplay(addressText)

        // 构造经纬度文案，供水印编辑页默认展示
        val latLngText = "纬度:${info.latitude}, 经度:${info.longitude}"

        // 海拔用于后续编辑页默认值与可选展示，不作为“天气字段”复用，避免覆盖天气显示
        val altitude = try {
            LogUtil.e("测试: ${xxList.joinToString("\n")}")
            xxList.firstOrNull { it.city.contains(info.city.toString()) }?.elevation ?: 0.0f

        } catch (e: Exception) {
            e.printStackTrace()
            0.0f
        }
        val altitudeText = "海拔${altitude.toInt()}"
        currentLocationInfo!!.altitude = altitude.toDouble()

        // 将最新的定位地址、经纬度和海拔文案持久化，供水印编辑页使用
        SpUtil.putObject(SpContent.LOCATION_ADDRESS,currentLocationInfo)
        LogUtil.d(TAG, "onLocationUpdated save latlng latLngText=$latLngText")

        // 保存文案
        currentWatermarkLocationStr = displayAddress

        // 相机预览水印布局同步更新地点文案（天气由天气接口或编辑页配置决定）
        watermarkLocationView?.text = formatLocationTextForMode(currentWatermarkMode, displayAddress)
        watermarkLocationView?.visibility = View.VISIBLE
        val root = binding.llWatermarkContent.getChildAt(0)
        if (root != null) {
            applyPropertyVisibilityConfigToWatermarkLayout(currentWatermarkMode, root)
            applyCheckVisibilityConfigToWatermarkLayout(currentWatermarkMode, root)
            applyMaintainVisibilityConfigToWatermarkLayout(currentWatermarkMode, root)
        }

        // 成功获取定位后隐藏“开启定位”提示
        binding.locationTipContainer.visibility = View.GONE
        LogUtil.d(TAG, "onLocationUpdated address=$displayAddress altitude=${info.altitude}")
        mainViewModel.getWeatherDayList(
            info.longitude.toString(),
            info.latitude.toString(),
            "15"
        )
    }

    val xxList by lazy {
        try {
            GsonTools.fromJsonList(readElevationJsonFromAssets(), ElevtionBean::class.java)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList<ElevtionBean>()
        }
    }

    private fun readElevationJsonFromAssets(): String {
        return assets.open("city_elevation.json")
            .bufferedReader()
            .use { it.readText() }
    }
    //**********************定位相关结束*******************************//
}

