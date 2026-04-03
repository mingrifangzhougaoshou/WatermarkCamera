package com.hzyyg.syxjzddk.view

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import kotlin.math.cos
import kotlin.math.sin

/**
 * iOS 风格“菊花”加载动画（12 段渐隐旋转）
 */
class DaisyLoadingView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF6E6E6E.toInt()
        strokeCap = Paint.Cap.ROUND
        style = Paint.Style.STROKE
    }

    private val segmentCount = 12
    private var phase = 0f

    private val animator: ValueAnimator = ValueAnimator.ofFloat(0f, segmentCount.toFloat()).apply {
        // 更接近系统“菊花”节奏：不突兀、连续旋转
        duration = 800L
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (!animator.isStarted) {
            animator.start()
        }
    }

    override fun onDetachedFromWindow() {
        if (animator.isRunning) {
            animator.cancel()
        }
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val radius = minOf(width, height) / 2f

        // 线段略短、略细，更像 iOS 式菊花
        val innerR = radius * 0.45f
        val outerR = radius * 0.82f
        paint.strokeWidth = radius * 0.12f

        val head = phase.toInt() % segmentCount
        for (i in 0 until segmentCount) {
            val index = (head + i) % segmentCount
            val angleDeg = index * 360f / segmentCount - 90f
            val rad = Math.toRadians(angleDeg.toDouble())

            // 头部最亮，尾部衰减更明显
            val alphaFactor = 1f - (i / (segmentCount - 1f)) * 0.90f
            paint.alpha = (255f * alphaFactor).toInt().coerceIn(18, 255)

            val sx = cx + (cos(rad) * innerR).toFloat()
            val sy = cy + (sin(rad) * innerR).toFloat()
            val ex = cx + (cos(rad) * outerR).toFloat()
            val ey = cy + (sin(rad) * outerR).toFloat()
            canvas.drawLine(sx, sy, ex, ey, paint)
        }
    }
}
