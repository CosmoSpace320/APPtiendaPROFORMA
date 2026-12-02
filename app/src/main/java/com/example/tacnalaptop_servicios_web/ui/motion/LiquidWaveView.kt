package com.example.tacnalaptop_servicios_web.ui.motion

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import androidx.recyclerview.widget.RecyclerView

class LiquidWaveView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val rearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x400284C7
        style = Paint.Style.FILL
    }
    private val frontPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFFFFFFF.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2.dp
        strokeCap = Paint.Cap.ROUND
    }
    private val rearPath = Path()
    private val frontPath = Path()
    private val edgePath = Path()
    private val stripPx = 22.dp
    private val maxAmpPx = 28.dp
    private val phaseOffsetPx = 12.dp
    private var frontGradient: LinearGradient? = null
    private var animator: ValueAnimator? = null
    private var bottomRiseFraction = 0f

    var drain = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    fun showBottomStrip() {
        animator?.cancel()
        drain = 1f
        bottomRiseFraction = 0f
        invalidate()
    }

    fun setBottomRiseFraction(fraction: Float) {
        animator?.cancel()
        bottomRiseFraction = fraction.coerceIn(0f, 1f)
        invalidate()
    }

    fun currentBottomRiseFraction(): Float = bottomRiseFraction

    fun animateBottomRiseToFraction(target: Float) {
        animator?.cancel()
        val destination = target.coerceIn(0f, 1f)
        if (!context.animationsEnabled() || bottomRiseFraction == destination) {
            bottomRiseFraction = destination
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(bottomRiseFraction, destination).apply {
            duration = 320L
            interpolator = Motion.EaseOut
            addUpdateListener {
                bottomRiseFraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun animateBottomRiseToRest() {
        animator?.cancel()
        if (!context.animationsEnabled() || bottomRiseFraction <= 0f) {
            bottomRiseFraction = 0f
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(bottomRiseFraction, 0f).apply {
            duration = 180L
            interpolator = Motion.EaseOut
            addUpdateListener {
                bottomRiseFraction = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    fun drainTo(onEnd: () -> Unit = {}) {
        animator?.cancel()
        if (!context.animationsEnabled()) {
            drain = 1f
            onEnd()
            return
        }
        animator = ValueAnimator.ofFloat(drain, 1f).apply {
            duration = 750L
            interpolator = Motion.EaseInOut
            addUpdateListener { drain = it.animatedValue as Float }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) onEnd()
                }
            })
            start()
        }
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (width > 0 && height > 0) {
            frontGradient = LinearGradient(
                0f,
                (height - stripPx - maxAmpPx).coerceAtLeast(0f),
                0f,
                height.toFloat(),
                intArrayOf(
                    0xFF0284C7.toInt(),
                    0xFF1D63FF.toInt(),
                    0xFFF1F5FB.toInt()
                ),
                floatArrayOf(0f, 0.48f, 1f),
                Shader.TileMode.CLAMP
            )
            frontPaint.shader = frontGradient
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        val baseLevel = -maxAmpPx + (viewHeight - stripPx + maxAmpPx) * drain
        val level = baseLevel - (viewHeight - stripPx).coerceAtLeast(0f) * bottomRiseFraction
        val amplitude = maxAmpPx + (stripPx * 0.4f - maxAmpPx) * drain
        val phase = phaseOffsetPx * (1f - drain)
        val rearLevel = level - phase * 0.45f

        rearPath.reset()
        rearPath.moveTo(-phase, rearLevel)
        rearPath.cubicTo(
            viewWidth * 0.22f - phase,
            rearLevel - amplitude * 0.55f,
            viewWidth * 0.7f - phase,
            rearLevel + amplitude * 0.8f,
            viewWidth - phase,
            rearLevel + phase * 0.25f
        )
        rearPath.lineTo(viewWidth, viewHeight)
        rearPath.lineTo(0f, viewHeight)
        rearPath.close()
        canvas.drawPath(rearPath, rearPaint)

        frontPath.reset()
        frontPath.moveTo(0f, level)
        frontPath.cubicTo(
            viewWidth * 0.25f,
            level - amplitude,
            viewWidth * 0.75f,
            level + amplitude,
            viewWidth,
            level
        )
        frontPath.lineTo(viewWidth, viewHeight)
        frontPath.lineTo(0f, viewHeight)
        frontPath.close()
        canvas.drawPath(frontPath, frontPaint)

        edgePath.reset()
        edgePath.moveTo(0f, level)
        edgePath.cubicTo(
            viewWidth * 0.25f,
            level - amplitude,
            viewWidth * 0.75f,
            level + amplitude,
            viewWidth,
            level
        )
        canvas.drawPath(edgePath, edgePaint)
    }

    override fun onDetachedFromWindow() {
        animator?.cancel()
        super.onDetachedFromWindow()
    }
}

fun RecyclerView.attachBottomWaveOverscroll(wave: LiquidWaveView) {
    val context = context
    edgeEffectFactory = object : RecyclerView.EdgeEffectFactory() {
        override fun createEdgeEffect(view: RecyclerView, direction: Int): android.widget.EdgeEffect {
            if (direction != RecyclerView.EdgeEffectFactory.DIRECTION_BOTTOM) {
                return super.createEdgeEffect(view, direction)
            }
            return object : android.widget.EdgeEffect(context) {
                private var rise = 0f

                override fun onPull(deltaDistance: Float) {
                    rise = wave.currentBottomRiseFraction()
                    rise = (rise + deltaDistance * 1.8f).coerceIn(0f, 1f)
                    wave.setBottomRiseFraction(rise)
                }

                override fun onPull(deltaDistance: Float, displacement: Float) {
                    onPull(deltaDistance)
                }

                override fun onRelease() {
                    wave.animateBottomRiseToRest()
                    rise = 0f
                }

                override fun onAbsorb(velocity: Int) {
                    if (!context.animationsEnabled()) {
                        rise = 0f
                        wave.setBottomRiseFraction(0f)
                        return
                    }
                    rise = (velocity / 12000f).coerceIn(0.12f, 0.6f)
                    wave.setBottomRiseFraction(rise)
                    wave.animateBottomRiseToRest()
                    rise = 0f
                }

                override fun draw(canvas: Canvas): Boolean = false
            }
        }
    }
}
