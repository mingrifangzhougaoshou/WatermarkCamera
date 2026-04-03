package com.hzyyg.syxjzddk.utils

import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLExt
import android.opengl.EGLSurface
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLUtils
import android.opengl.Matrix
import android.os.Handler
import android.os.HandlerThread
import android.view.Surface
import com.dream.baselib.utils.LogUtil
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlin.math.min

class GlVideoWatermarkRecorder(
    private val inputWidth: Int,
    private val inputHeight: Int,
    private val outputWidth: Int,
    private val outputHeight: Int,
    private val rotationDegrees: Int,
    watermarkBitmap: Bitmap?,
    watermarkScale: Float,
    private val watermarkMarginRatio: Float = 0.05f,
    private val watermarkAlignRight: Boolean = false,
    private val watermarkAlignBottom: Boolean = true,
    private val watermarkOffsetX: Float = 0f,
    private val watermarkOffsetY: Float = 0f,
    private val containerWidth: Int = 0,
    private val containerHeight: Int = 0,
) {
    private val watermarkScale = watermarkScale.coerceAtLeast(0.1f)
    private var watermarkBitmap: Bitmap? = watermarkBitmap

    private var handlerThread: HandlerThread? = null
    private var handler: Handler? = null

    private var eglDisplay: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var eglContext: EGLContext = EGL14.EGL_NO_CONTEXT
    private var eglSurface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var eglConfig: EGLConfig? = null

    private var cameraTexId: Int = 0
    private var cameraSurfaceTexture: SurfaceTexture? = null

    private var watermarkTexId: Int = 0
    private var watermarkVertexBuffer: FloatBuffer? = null

    private var oesProgram: Int = 0
    private var oesPosLoc: Int = 0
    private var oesTexLoc: Int = 0
    private var oesTexMatrixLoc: Int = 0
    private var oesSamplerLoc: Int = 0

    private var tex2dProgram: Int = 0
    private var tex2dPosLoc: Int = 0
    private var tex2dTexLoc: Int = 0
    private var tex2dSamplerLoc: Int = 0

    private val fullRectVertexBuffer = createFloatBuffer(
        floatArrayOf(
            -1f, -1f,
            1f, -1f,
            -1f, 1f,
            1f, 1f
        )
    )

    private val fullRectTexBuffer = createFloatBuffer(
        floatArrayOf(
            // OES 相机纹理坐标配合 SurfaceTexture.getTransformMatrix() 使用。
            // 如果这里再做一次上下翻转，会导致最终视频画面倒置，而水印（2D 纹理）仍是正常的。
            0f, 0f,
            1f, 0f,
            0f, 1f,
            1f, 1f
        )
    )

    private val watermarkTexBuffer = createFloatBuffer(
        floatArrayOf(
            0f, 1f,
            1f, 1f,
            0f, 0f,
            1f, 0f
        )
    )

    private val stMatrix = FloatArray(16)
    private val rotateMatrix = FloatArray(16)
    private val cropMatrix = FloatArray(16)
    private val texMatrix = FloatArray(16)
    private val tmpMatrix = FloatArray(16)

    @Volatile
    private var cropMatrixSwapAxes: Boolean? = null

    private val renderScheduled = AtomicBoolean(false)
    private val recordingStarted = AtomicBoolean(false)

    @Volatile
    private var paused: Boolean = false

    @Volatile
    private var released: Boolean = false

    var cameraInputSurface: Surface? = null
        private set

    fun init(encoderSurface: Surface, timeoutMs: Long = 1500L): Surface {
        if (released) throw IllegalStateException("GlVideoWatermarkRecorder already released")
        if (handlerThread != null) throw IllegalStateException("GlVideoWatermarkRecorder already initialized")

        Matrix.setIdentityM(rotateMatrix, 0)
        Matrix.translateM(rotateMatrix, 0, 0.5f, 0.5f, 0f)
        Matrix.rotateM(rotateMatrix, 0, rotationDegrees.toFloat(), 0f, 0f, 1f)
        Matrix.translateM(rotateMatrix, 0, -0.5f, -0.5f, 0f)

        Matrix.setIdentityM(cropMatrix, 0)

        val initError = AtomicReference<Throwable?>(null)
        val latch = CountDownLatch(1)

        handlerThread = HandlerThread("GlVideoWatermarkRecorder").also { it.start() }
        handler = Handler(handlerThread!!.looper)

        handler?.post {
            try {
                setupEgl(encoderSurface)
                setupGl()
                setupCameraSurfaceTexture()
            } catch (t: Throwable) {
                initError.set(t)
            } finally {
                latch.countDown()
            }
        }

        if (!latch.await(timeoutMs, TimeUnit.MILLISECONDS)) {
            release()
            throw IllegalStateException("GlVideoWatermarkRecorder init timeout ${timeoutMs}ms")
        }

        initError.get()?.let { error ->
            release()
            throw IllegalStateException("GlVideoWatermarkRecorder init failed: ${error.message}", error)
        }

        return cameraInputSurface ?: throw IllegalStateException("cameraInputSurface is null after init")
    }

    fun startRecording() {
        recordingStarted.set(true)
    }

    fun stopRecording() {
        recordingStarted.set(false)
    }

    fun setPaused(paused: Boolean) {
        this.paused = paused
    }

    fun release(timeoutMs: Long = 800L) {
        if (released) return
        released = true
        recordingStarted.set(false)

        val latch = CountDownLatch(1)
        handler?.post {
            try {
                releaseGl()
            } catch (t: Throwable) {
                LogUtil.e(TAG, "release exception=${t.message}")
            } finally {
                latch.countDown()
            }
        }
        latch.await(timeoutMs, TimeUnit.MILLISECONDS)

        handlerThread?.quitSafely()
        handlerThread = null
        handler = null
    }

    private fun setupEgl(surface: Surface) {
        eglDisplay = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        if (eglDisplay == EGL14.EGL_NO_DISPLAY) {
            throw IllegalStateException("eglGetDisplay failed")
        }
        val version = IntArray(2)
        if (!EGL14.eglInitialize(eglDisplay, version, 0, version, 1)) {
            eglDisplay = EGL14.EGL_NO_DISPLAY
            throw IllegalStateException("eglInitialize failed")
        }

        val attribList = intArrayOf(
            EGL14.EGL_RED_SIZE, 8,
            EGL14.EGL_GREEN_SIZE, 8,
            EGL14.EGL_BLUE_SIZE, 8,
            EGL14.EGL_ALPHA_SIZE, 8,
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT,
            EGL14.EGL_NONE
        )
        val configs = arrayOfNulls<EGLConfig>(1)
        val numConfigs = IntArray(1)
        if (!EGL14.eglChooseConfig(
                eglDisplay,
                attribList,
                0,
                configs,
                0,
                configs.size,
                numConfigs,
                0
            )
        ) {
            throw IllegalStateException("eglChooseConfig failed")
        }
        val config = configs[0] ?: throw IllegalStateException("eglChooseConfig returned null config")
        eglConfig = config

        val contextAttribs = intArrayOf(
            EGL14.EGL_CONTEXT_CLIENT_VERSION, 2,
            EGL14.EGL_NONE
        )
        eglContext =
            EGL14.eglCreateContext(eglDisplay, config, EGL14.EGL_NO_CONTEXT, contextAttribs, 0)
        if (eglContext == EGL14.EGL_NO_CONTEXT) {
            throw IllegalStateException("eglCreateContext failed")
        }

        val surfaceAttribs = intArrayOf(EGL14.EGL_NONE)
        eglSurface = EGL14.eglCreateWindowSurface(eglDisplay, config, surface, surfaceAttribs, 0)
        if (eglSurface == EGL14.EGL_NO_SURFACE) {
            throw IllegalStateException("eglCreateWindowSurface failed")
        }

        if (!EGL14.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
            throw IllegalStateException("eglMakeCurrent failed")
        }

        GLES20.glViewport(0, 0, outputWidth, outputHeight)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
    }

    private fun setupGl() {
        oesProgram = createProgram(VERTEX_OES, FRAGMENT_OES)
        oesPosLoc = GLES20.glGetAttribLocation(oesProgram, "aPosition")
        oesTexLoc = GLES20.glGetAttribLocation(oesProgram, "aTexCoord")
        oesTexMatrixLoc = GLES20.glGetUniformLocation(oesProgram, "uTexMatrix")
        oesSamplerLoc = GLES20.glGetUniformLocation(oesProgram, "sTexture")

        tex2dProgram = createProgram(VERTEX_2D, FRAGMENT_2D)
        tex2dPosLoc = GLES20.glGetAttribLocation(tex2dProgram, "aPosition")
        tex2dTexLoc = GLES20.glGetAttribLocation(tex2dProgram, "aTexCoord")
        tex2dSamplerLoc = GLES20.glGetUniformLocation(tex2dProgram, "sTexture")

        LogUtil.d(
            TAG,
            "setupGl camera crop(input=${inputWidth}x${inputHeight} output=${outputWidth}x${outputHeight}) by matrix"
        )

        val wmBmp = watermarkBitmap
        if (wmBmp != null && !wmBmp.isRecycled) {
            watermarkTexId = create2dTexture(wmBmp)
            watermarkVertexBuffer = createWatermarkVertexBuffer(wmBmp.width, wmBmp.height, watermarkScale)
            LogUtil.d(
                TAG,
                "setupGl watermark size=${wmBmp.width}x${wmBmp.height} scale=$watermarkScale " +
                        "alignRight=$watermarkAlignRight alignBottom=$watermarkAlignBottom " +
                        "offset=($watermarkOffsetX,$watermarkOffsetY) container=($containerWidth,$containerHeight) " +
                        "output=${outputWidth}x${outputHeight}"
            )
            try {
                wmBmp.recycle()
            } catch (_: Exception) {
            }
            watermarkBitmap = null
        } else {
            watermarkBitmap = null
        }
    }

    private fun setupCameraSurfaceTexture() {
        cameraTexId = createOesTexture()
        cameraSurfaceTexture = SurfaceTexture(cameraTexId).apply {
            setDefaultBufferSize(inputWidth, inputHeight)
            setOnFrameAvailableListener({
                requestRender()
            }, handler)
        }
        cameraInputSurface = Surface(cameraSurfaceTexture)
        LogUtil.d(
            TAG,
            "setupCameraSurfaceTexture input=${inputWidth}x${inputHeight} output=${outputWidth}x${outputHeight}"
        )
    }

    private fun requestRender() {
        if (released) return
        if (renderScheduled.compareAndSet(false, true)) {
            handler?.post {
                renderScheduled.set(false)
                drawFrameSafely()
            }
        }
    }

    private fun drawFrameSafely() {
        try {
            drawFrame()
        } catch (t: Throwable) {
            LogUtil.e(TAG, "drawFrame exception=${t.message}")
        }
    }

    private fun drawFrame() {
        val surfaceTexture = cameraSurfaceTexture ?: return
        surfaceTexture.updateTexImage()

        if (!recordingStarted.get() || paused) {
            return
        }

        val timestampNs = surfaceTexture.timestamp
        surfaceTexture.getTransformMatrix(stMatrix)
        Matrix.multiplyMM(tmpMatrix, 0, stMatrix, 0, rotateMatrix, 0)
        updateCameraCropMatrixIfNeeded(tmpMatrix)
        // 裁剪应当作用在“屏幕空间/标准化纹理坐标”上，再交给 SurfaceTexture 的 transformMatrix 做旋转/翻转等映射。
        // 如果把裁剪矩阵放在左边（crop * stMatrix），在 90/270 旋转时会出现裁剪轴不一致，导致 1:1/9:16 拉伸。
        Matrix.multiplyMM(texMatrix, 0, tmpMatrix, 0, cropMatrix, 0)

        GLES20.glViewport(0, 0, outputWidth, outputHeight)
        GLES20.glClearColor(0f, 0f, 0f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT)

        drawCamera(texMatrix)
        drawWatermark()

        EGLExt.eglPresentationTimeANDROID(eglDisplay, eglSurface, timestampNs)
        EGL14.eglSwapBuffers(eglDisplay, eglSurface)
    }

    private fun drawCamera(texMatrix: FloatArray) {
        GLES20.glUseProgram(oesProgram)

        fullRectVertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(oesPosLoc)
        GLES20.glVertexAttribPointer(oesPosLoc, 2, GLES20.GL_FLOAT, false, 0, fullRectVertexBuffer)

        fullRectTexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(oesTexLoc)
        GLES20.glVertexAttribPointer(oesTexLoc, 2, GLES20.GL_FLOAT, false, 0, fullRectTexBuffer)

        GLES20.glUniformMatrix4fv(oesTexMatrixLoc, 1, false, texMatrix, 0)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, cameraTexId)
        GLES20.glUniform1i(oesSamplerLoc, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
        GLES20.glDisableVertexAttribArray(oesPosLoc)
        GLES20.glDisableVertexAttribArray(oesTexLoc)
    }

    private fun updateCameraCropMatrixIfNeeded(transformMatrix: FloatArray) {
        val inW = inputWidth.coerceAtLeast(1)
        val inH = inputHeight.coerceAtLeast(1)
        val outW = outputWidth.coerceAtLeast(1)
        val outH = outputHeight.coerceAtLeast(1)

        val outputAspect = outW.toFloat() / outH.toFloat()
        if (!outputAspect.isFinite() || outputAspect <= 0f) return

        // SurfaceTexture.getTransformMatrix() 可能包含 90/270 的旋转（交换 uv 轴）
        // 如果按未旋转的 inputAspect 计算裁剪，会导致导出视频被横向/纵向拉伸。
        val swapAxes = isUvAxisSwapped(transformMatrix)
        if (cropMatrixSwapAxes == swapAxes) return
        cropMatrixSwapAxes = swapAxes

        val effectiveInputAspect = if (swapAxes) {
            inH.toFloat() / inW.toFloat()
        } else {
            inW.toFloat() / inH.toFloat()
        }

        val scaleX: Float
        val scaleY: Float
        val transX: Float
        val transY: Float
        if (effectiveInputAspect > outputAspect) {
            // 输入更宽：裁剪左右
            val span = (outputAspect / effectiveInputAspect).coerceIn(0f, 1f)
            scaleX = span
            scaleY = 1f
            transX = ((1f - span) / 2f).coerceIn(0f, 1f)
            transY = 0f
        } else {
            // 输入更高：裁剪上下
            val span = (effectiveInputAspect / outputAspect).coerceIn(0f, 1f)
            scaleX = 1f
            scaleY = span
            transX = 0f
            transY = ((1f - span) / 2f).coerceIn(0f, 1f)
        }

        Matrix.setIdentityM(cropMatrix, 0)
        Matrix.translateM(cropMatrix, 0, transX, transY, 0f)
        Matrix.scaleM(cropMatrix, 0, scaleX, scaleY, 1f)
        LogUtil.d(
            TAG,
            "updateCameraCropMatrix swapAxes=$swapAxes input=${inW}x${inH} output=${outW}x${outH} " +
                    "inputAspect=$effectiveInputAspect outputAspect=$outputAspect " +
                    "scale=($scaleX,$scaleY) trans=($transX,$transY)"
        )
    }

    private fun isUvAxisSwapped(matrix: FloatArray): Boolean {
        // 4x4 矩阵为列主序：m00=0, m01=4, m10=1, m11=5
        val m00 = matrix.getOrNull(0) ?: return false
        val m01 = matrix.getOrNull(4) ?: return false
        val m10 = matrix.getOrNull(1) ?: return false
        val m11 = matrix.getOrNull(5) ?: return false
        val diag = kotlin.math.abs(m00) + kotlin.math.abs(m11)
        val off = kotlin.math.abs(m01) + kotlin.math.abs(m10)
        return off > diag + 1e-3f
    }

    private fun drawWatermark() {
        val texId = watermarkTexId
        val vertexBuffer = watermarkVertexBuffer
        if (texId == 0 || vertexBuffer == null) return

        GLES20.glUseProgram(tex2dProgram)

        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_ONE, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        vertexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(tex2dPosLoc)
        GLES20.glVertexAttribPointer(tex2dPosLoc, 2, GLES20.GL_FLOAT, false, 0, vertexBuffer)

        watermarkTexBuffer.position(0)
        GLES20.glEnableVertexAttribArray(tex2dTexLoc)
        GLES20.glVertexAttribPointer(tex2dTexLoc, 2, GLES20.GL_FLOAT, false, 0, watermarkTexBuffer)

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(tex2dSamplerLoc, 0)

        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)

        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        GLES20.glDisableVertexAttribArray(tex2dPosLoc)
        GLES20.glDisableVertexAttribArray(tex2dTexLoc)
        GLES20.glDisable(GLES20.GL_BLEND)
    }

    private fun releaseGl() {
        try {
            cameraSurfaceTexture?.setOnFrameAvailableListener(null)
        } catch (_: Exception) {
        }

        try {
            cameraInputSurface?.release()
        } catch (_: Exception) {
        }
        cameraInputSurface = null

        try {
            cameraSurfaceTexture?.release()
        } catch (_: Exception) {
        }
        cameraSurfaceTexture = null

        if (cameraTexId != 0) {
            try {
                GLES20.glDeleteTextures(1, intArrayOf(cameraTexId), 0)
            } catch (_: Exception) {
            }
            cameraTexId = 0
        }

        if (watermarkTexId != 0) {
            try {
                GLES20.glDeleteTextures(1, intArrayOf(watermarkTexId), 0)
            } catch (_: Exception) {
            }
            watermarkTexId = 0
        }

        if (oesProgram != 0) {
            try {
                GLES20.glDeleteProgram(oesProgram)
            } catch (_: Exception) {
            }
            oesProgram = 0
        }

        if (tex2dProgram != 0) {
            try {
                GLES20.glDeleteProgram(tex2dProgram)
            } catch (_: Exception) {
            }
            tex2dProgram = 0
        }

        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            try {
                EGL14.eglMakeCurrent(
                    eglDisplay,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_SURFACE,
                    EGL14.EGL_NO_CONTEXT
                )
            } catch (_: Exception) {
            }
        }

        if (eglSurface != EGL14.EGL_NO_SURFACE) {
            try {
                EGL14.eglDestroySurface(eglDisplay, eglSurface)
            } catch (_: Exception) {
            }
            eglSurface = EGL14.EGL_NO_SURFACE
        }

        if (eglContext != EGL14.EGL_NO_CONTEXT) {
            try {
                EGL14.eglDestroyContext(eglDisplay, eglContext)
            } catch (_: Exception) {
            }
            eglContext = EGL14.EGL_NO_CONTEXT
        }

        if (eglDisplay != EGL14.EGL_NO_DISPLAY) {
            try {
                EGL14.eglReleaseThread()
                EGL14.eglTerminate(eglDisplay)
            } catch (_: Exception) {
            }
            eglDisplay = EGL14.EGL_NO_DISPLAY
        }
        eglConfig = null
    }

    private fun createOesTexture(): Int {
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, tex[0])
        GLES20.glTexParameterf(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MIN_FILTER,
            GLES20.GL_LINEAR.toFloat()
        )
        GLES20.glTexParameterf(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_MAG_FILTER,
            GLES20.GL_LINEAR.toFloat()
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_S,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glTexParameteri(
            GLES11Ext.GL_TEXTURE_EXTERNAL_OES,
            GLES20.GL_TEXTURE_WRAP_T,
            GLES20.GL_CLAMP_TO_EDGE
        )
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, 0)
        return tex[0]
    }

    private fun create2dTexture(bitmap: Bitmap): Int {
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, 0)
        return tex[0]
    }

    private fun createWatermarkVertexBuffer(
        wmWidthPx: Int,
        wmHeightPx: Int,
        scale: Float
    ): FloatBuffer {
        val marginX = (outputWidth * watermarkMarginRatio).coerceAtLeast(0f)
        val marginY = (outputHeight * watermarkMarginRatio).coerceAtLeast(0f)
        val maxW = (outputWidth - 2f * marginX).coerceAtLeast(1f)
        val maxH = (outputHeight - 2f * marginY).coerceAtLeast(1f)

        // 对齐拍照导出 ToolUtils.addWatermarkToBitmap 的缩放口径：
        // scale = (输出宽度 / 预览容器宽度) * 用户设置系数
        val referenceWidth = containerWidth.coerceAtLeast(1).toFloat()
        val mappedScale = (outputWidth.toFloat() / referenceWidth) * scale
        val scaledW = wmWidthPx * mappedScale
        val scaledH = wmHeightPx * mappedScale

        val fitScale = min(1f, min(maxW / scaledW, maxH / scaledH))
        val finalW = scaledW * fitScale
        val finalH = scaledH * fitScale

        val refW = containerWidth.coerceAtLeast(1)
        val refH = containerHeight.coerceAtLeast(1)
        // offset 来自 UI：先按 dp->px，再按 UI 容器尺寸映射到输出尺寸
        val offsetScaleX = outputWidth.toFloat() / refW.toFloat()
        val offsetScaleY = outputHeight.toFloat() / refH.toFloat()
        val dx = watermarkOffsetX * offsetScaleX
        val dy = watermarkOffsetY * offsetScaleY

        val maxLeft = (outputWidth.toFloat() - finalW).coerceAtLeast(0f)
        val maxBottom = (outputHeight.toFloat() - finalH).coerceAtLeast(0f)

        val rawLeftPx = if (watermarkAlignRight) {
            outputWidth.toFloat() - finalW - marginX + dx
        } else {
            marginX + dx
        }
        // bottom 基准：bottomPx = marginY + dy；top 基准：bottomPx = outputH - H - marginY - dy（与拍照导出对齐）
        val rawBottomPx = if (watermarkAlignBottom) {
            marginY + dy
        } else {
            outputHeight.toFloat() - finalH - marginY - dy
        }
        val leftPx = rawLeftPx.coerceIn(0f, maxLeft)
        val bottomPx = rawBottomPx.coerceIn(0f, maxBottom)
        val rightPx = (leftPx + finalW).coerceAtMost(outputWidth.toFloat())
        val topPx = (bottomPx + finalH).coerceAtMost(outputHeight.toFloat())

        val left = leftPx / outputWidth * 2f - 1f
        val right = rightPx / outputWidth * 2f - 1f
        val bottom = bottomPx / outputHeight * 2f - 1f
        val top = topPx / outputHeight * 2f - 1f

        return createFloatBuffer(
            floatArrayOf(
                left, bottom,
                right, bottom,
                left, top,
                right, top
            )
        )
    }

    private fun createProgram(vertexSource: String, fragmentSource: String): Int {
        val vertexShader = compileShader(GLES20.GL_VERTEX_SHADER, vertexSource)
        val fragmentShader = compileShader(GLES20.GL_FRAGMENT_SHADER, fragmentSource)
        val program = GLES20.glCreateProgram()
        if (program == 0) {
            throw IllegalStateException("glCreateProgram failed")
        }
        GLES20.glAttachShader(program, vertexShader)
        GLES20.glAttachShader(program, fragmentShader)
        GLES20.glLinkProgram(program)

        val linkStatus = IntArray(1)
        GLES20.glGetProgramiv(program, GLES20.GL_LINK_STATUS, linkStatus, 0)
        if (linkStatus[0] != GLES20.GL_TRUE) {
            val info = GLES20.glGetProgramInfoLog(program)
            GLES20.glDeleteProgram(program)
            throw IllegalStateException("glLinkProgram failed: $info")
        }

        GLES20.glDeleteShader(vertexShader)
        GLES20.glDeleteShader(fragmentShader)
        return program
    }

    private fun compileShader(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        if (shader == 0) {
            throw IllegalStateException("glCreateShader failed type=$type")
        }
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val compiled = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, compiled, 0)
        if (compiled[0] == 0) {
            val info = GLES20.glGetShaderInfoLog(shader)
            GLES20.glDeleteShader(shader)
            throw IllegalStateException("glCompileShader failed: $info")
        }
        return shader
    }

    private fun createFloatBuffer(coords: FloatArray): FloatBuffer {
        val bb = ByteBuffer.allocateDirect(coords.size * 4)
        bb.order(ByteOrder.nativeOrder())
        val fb = bb.asFloatBuffer()
        fb.put(coords)
        fb.position(0)
        return fb
    }

    companion object {
        private const val TAG = "GlVideoWatermarkRecorder"

        private const val VERTEX_OES = """
            attribute vec4 aPosition;
            attribute vec4 aTexCoord;
            uniform mat4 uTexMatrix;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = (uTexMatrix * aTexCoord).xy;
            }
        """

        private const val FRAGMENT_OES = """
            #extension GL_OES_EGL_image_external : require
            precision mediump float;
            uniform samplerExternalOES sTexture;
            varying vec2 vTexCoord;
            void main() {
                gl_FragColor = texture2D(sTexture, vTexCoord);
            }
        """

        private const val VERTEX_2D = """
            attribute vec4 aPosition;
            attribute vec2 aTexCoord;
            varying vec2 vTexCoord;
            void main() {
                gl_Position = aPosition;
                vTexCoord = aTexCoord;
            }
        """

        private const val FRAGMENT_2D = """
            precision mediump float;
            uniform sampler2D sTexture;
            varying vec2 vTexCoord;
            void main() {
                gl_FragColor = texture2D(sTexture, vTexCoord);
            }
        """
    }
}
