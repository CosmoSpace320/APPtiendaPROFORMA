package com.example.tacnalaptop_servicios_web.ui.showcase

import android.animation.ValueAnimator
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.drawable.ColorDrawable
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup
import android.view.animation.LinearInterpolator
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import com.example.tacnalaptop_servicios_web.R
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

class AmbientGlassBackdropView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x1494A3B8
        strokeWidth = 1.dp
    }
    private val blueOrbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val cyanOrbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val indigoOrbPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val animator = ValueAnimator.ofFloat(0f, 1f).apply {
        duration = ORBIT_DURATION_MS
        repeatCount = ValueAnimator.INFINITE
        interpolator = LinearInterpolator()
        addUpdateListener {
            phase = it.animatedValue as Float
            invalidate()
        }
    }
    private val lifecycleOwner = context.findLifecycleOwner()
    private val lifecycleObserver = LifecycleEventObserver { _, event ->
        when (event) {
            Lifecycle.Event.ON_RESUME -> startMotion()
            Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> stopMotion()
            Lifecycle.Event.ON_DESTROY -> stopMotion()
            else -> Unit
        }
    }
    private var phase = 0f
    private var orbRadius = 0f
    private var gridStep = 0f

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO
        lifecycleOwner?.lifecycle?.addObserver(lifecycleObserver)
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        orbRadius = max(width, height) * 0.48f
        gridStep = 28.dp
        blueOrbPaint.shader = radialShader(0x331D63FF)
        cyanOrbPaint.shader = radialShader(0x2E0284C7)
        indigoOrbPaint.shader = radialShader(0x286366F1)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawColor(BACKGROUND_COLOR)
        drawGrid(canvas)
        drawOrb(canvas, blueOrbPaint, 0.24f, 0.2f, 0.11f, 0f)
        drawOrb(canvas, cyanOrbPaint, 0.76f, 0.4f, 0.1f, 0.34f)
        drawOrb(canvas, indigoOrbPaint, 0.48f, 0.84f, 0.12f, 0.68f)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (lifecycleOwner == null || lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            startMotion()
        }
    }

    override fun onDetachedFromWindow() {
        stopMotion()
        lifecycleOwner?.lifecycle?.removeObserver(lifecycleObserver)
        super.onDetachedFromWindow()
    }

    private fun drawGrid(canvas: Canvas) {
        if (gridStep <= 0f) return
        var x = 0f
        while (x <= width) {
            canvas.drawLine(x, 0f, x, height.toFloat(), gridPaint)
            x += gridStep
        }
        var y = 0f
        while (y <= height) {
            canvas.drawLine(0f, y, width.toFloat(), y, gridPaint)
            y += gridStep
        }
    }

    private fun drawOrb(
        canvas: Canvas,
        paint: Paint,
        baseX: Float,
        baseY: Float,
        travel: Float,
        phaseOffset: Float
    ) {
        val angle = (phase + phaseOffset) * (2f * PI.toFloat())
        val centerX = width * (baseX + cos(angle) * travel)
        val centerY = height * (baseY + sin(angle) * travel)
        canvas.save()
        canvas.translate(centerX, centerY)
        canvas.drawCircle(0f, 0f, orbRadius, paint)
        canvas.restore()
    }

    private fun radialShader(centerColor: Int): Shader = RadialGradient(
        0f,
        0f,
        orbRadius.coerceAtLeast(1f),
        intArrayOf(centerColor, 0x00F1F5FB),
        floatArrayOf(0f, 1f),
        Shader.TileMode.CLAMP
    )

    private fun startMotion() {
        if (visibility != VISIBLE || !context.animationsEnabled() || animator.isStarted) return
        animator.start()
    }

    private fun stopMotion() {
        if (animator.isStarted) animator.cancel()
    }

    companion object {
        private const val BACKGROUND_COLOR = 0xFFF1F5FB.toInt()
        private const val ORBIT_DURATION_MS = 22_000L
    }
}

fun Activity.installAmbientGlassBackdrop() {
    val content = findViewById<ViewGroup>(android.R.id.content) ?: return
    if (content.childCount == 0) return
    content.setBackgroundColor(content.context.getColor(R.color.bg_canvas_base))
    content.getChildAt(0).background = ColorDrawable(Color.TRANSPARENT)
    content.addView(
        AmbientGlassBackdropView(this),
        0,
        ViewGroup.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.MATCH_PARENT
        )
    )
}

private fun Context.findLifecycleOwner(): LifecycleOwner? {
    var current: Context = this
    while (current is ContextWrapper) {
        if (current is LifecycleOwner) return current
        current = current.baseContext
    }
    return current as? LifecycleOwner
}

private val Int.dp: Float
    get() = this * android.content.res.Resources.getSystem().displayMetrics.density
