package com.example.tacnalaptop_servicios_web.ui.showcase

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import kotlin.math.PI
import kotlin.math.sin

class ThreeDotsLoaderView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val paints = arrayOf(
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE },
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = CYAN },
        Paint(Paint.ANTI_ALIAS_FLAG).apply { color = BLUE }
    )
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = LOOP_DURATION_MS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }
    private var phase = 0f
    private val baseRadius = 5f * resources.displayMetrics.density
    private val gap = 16f * resources.displayMetrics.density

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val centerX = width * 0.5f
        val centerY = height * 0.5f
        val animationsEnabled = context.animationsEnabled()
        for (index in paints.indices) {
            val localPhase = (phase + index / 3f) % 1f
            val pulse = if (animationsEnabled) {
                (sin(localPhase * 2f * PI.toFloat()) + 1f) * 0.5f
            } else {
                0.5f
            }
            val radius = baseRadius * (0.82f + pulse * 0.18f)
            paints[index].alpha = (180 + pulse * 75).toInt()
            canvas.drawCircle(
                centerX + (index - 1) * gap,
                centerY,
                radius,
                paints[index]
            )
        }
    }

    fun showLoading() {
        visibility = VISIBLE
        if (context.animationsEnabled() && !animator.isStarted) animator.start()
        invalidate()
    }

    fun hideLoading() {
        stopAnimation()
        visibility = GONE
    }

    fun pauseAnimation() = stopAnimation()

    fun resumeAnimation() {
        if (visibility == VISIBLE) showLoading()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (visibility == VISIBLE) showLoading()
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }

    private fun stopAnimation() {
        if (animator.isStarted) animator.cancel()
    }

    companion object {
        private const val LOOP_DURATION_MS = 1_050L
        private const val BLUE = 0xFF1D63FF.toInt()
        private const val CYAN = 0xFF38BDF8.toInt()
    }
}
