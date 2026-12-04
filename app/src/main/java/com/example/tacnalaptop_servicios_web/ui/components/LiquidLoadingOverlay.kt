package com.example.tacnalaptop_servicios_web.ui.components

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ValueAnimator
import android.app.Activity
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Shader
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.View
import android.view.ViewGroup
import android.view.animation.AccelerateInterpolator
import android.view.animation.AccelerateDecelerateInterpolator
import androidx.appcompat.app.AppCompatActivity
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class LiquidLoadingOverlay private constructor(
    context: Activity,
    private val message: String
) : View(context), View.OnClickListener {
    enum class Mode {
        FILL_IN,
        LOADING_LOOP,
        SPLASH_OUT,
        COVERED
    }

    private val density = resources.displayMetrics.density
    private val handler = Handler(Looper.getMainLooper())
    private val rearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xCC0D1B2A.toInt()
        style = Paint.Style.FILL
    }
    private val liquidPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF38BDF8.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 2f * density
        strokeCap = Paint.Cap.ROUND
    }
    private val bubblePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x707DD3F2
        style = Paint.Style.FILL
    }
    private val bubbleEdgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x507DD3F2
        style = Paint.Style.STROKE
        strokeWidth = density
    }
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE6F7FF.toInt()
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            18f,
            resources.displayMetrics
        )
        textAlign = Paint.Align.CENTER
        typeface = android.graphics.Typeface.create(
            "sans-serif-medium",
            android.graphics.Typeface.NORMAL
        )
    }
    private val progressTrackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0x5038BDF8
        style = Paint.Style.FILL
    }
    private val progressPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF7DD3FC.toInt()
        style = Paint.Style.FILL
    }
    private val clearPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.CLEAR)
        style = Paint.Style.FILL
    }
    private val frontPath = Path()
    private val rearPath = Path()
    private val satellitePath = Path()
    private var liquidGradient: LinearGradient? = null
    private var animator: ValueAnimator? = null
    private var mode = Mode.FILL_IN
    private var progress = 0f
    private var phase = 0f
    private var autoDismiss = true
    private var minimumDurationReached = false
    private var contentReady = false
    private var dismissalStarted = false

    private val minimumDurationRunnable = Runnable {
        minimumDurationReached = true
        if (autoDismiss || contentReady) splashOut()
    }
    private val fallbackRunnable = Runnable { splashOut() }

    init {
        setLayerType(LAYER_TYPE_HARDWARE, null)
        setOnClickListener(this)
        isClickable = true
        isFocusable = true
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = message
    }

    override fun onClick(view: View) = Unit

    fun markContentReady() {
        if (autoDismiss || dismissalStarted) return
        contentReady = true
        if (minimumDurationReached) splashOut()
    }

    fun splashOut() {
        if (dismissalStarted) return
        dismissalStarted = true
        handler.removeCallbacks(minimumDurationRunnable)
        handler.removeCallbacks(fallbackRunnable)
        stopAnimator()
        mode = Mode.SPLASH_OUT
        progress = 0f
        if (!context.animationsEnabled()) {
            progress = 1f
            invalidate()
            removeFromParent()
            return
        }

        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = SPLASH_OUT_DURATION_MS
            interpolator = AccelerateInterpolator(1.2f)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        this@LiquidLoadingOverlay.animator = null
                        removeFromParent()
                    }
                }
            })
            start()
        }
    }

    internal fun fillIn(onCovered: () -> Unit) {
        beginFill(onCovered)
    }

    internal fun removeFromParent() {
        (parent as? ViewGroup)?.removeView(this)
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        super.onSizeChanged(width, height, oldWidth, oldHeight)
        if (width > 0 && height > 0) {
            liquidGradient = LinearGradient(
                0f,
                0f,
                0f,
                height.toFloat(),
                intArrayOf(0xFF0D1B2A.toInt(), 0xFF0284C7.toInt()),
                floatArrayOf(0f, 1f),
                Shader.TileMode.CLAMP
            )
            liquidPaint.shader = liquidGradient
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val viewWidth = width.toFloat()
        val viewHeight = height.toFloat()
        if (viewWidth <= 0f || viewHeight <= 0f) return

        when (mode) {
            Mode.FILL_IN -> drawFill(canvas, viewWidth, viewHeight, progress)
            Mode.COVERED -> drawLoadingSurface(canvas, viewWidth, viewHeight, phase, false)
            Mode.LOADING_LOOP -> drawLoadingSurface(canvas, viewWidth, viewHeight, phase, true)
            Mode.SPLASH_OUT -> {
                drawLoadingSurface(canvas, viewWidth, viewHeight, phase, true)
                drawSplashCutout(canvas, viewWidth, viewHeight, progress)
            }
        }
    }

    override fun onDetachedFromWindow() {
        handler.removeCallbacks(minimumDurationRunnable)
        handler.removeCallbacks(fallbackRunnable)
        stopAnimator()
        super.onDetachedFromWindow()
    }

    private fun drawFill(canvas: Canvas, viewWidth: Float, viewHeight: Float, fraction: Float) {
        val amplitude = 24f * density
        val level = viewHeight * (1f - fraction)
        val wavePhase = fraction * 0.7f
        buildWavePath(
            frontPath,
            viewWidth,
            viewHeight,
            level,
            amplitude,
            wavePhase,
            1.25f
        )
        canvas.drawPath(frontPath, liquidPaint)
        drawSideDrops(canvas, viewWidth, viewHeight, level, amplitude, fraction, wavePhase)
        drawBubbles(canvas, viewWidth, viewHeight, fraction, true)
        if (fraction >= 1f) drawLoadingSurface(canvas, viewWidth, viewHeight, phase, false)
    }

    private fun drawLoadingSurface(
        canvas: Canvas,
        viewWidth: Float,
        viewHeight: Float,
        animationPhase: Float,
        drawMessage: Boolean
    ) {
        canvas.drawColor(BASE_COLOR)
        val radians = animationPhase * (2f * PI.toFloat())
        val frontLevel = viewHeight * 0.2f + sin(radians) * 8f * density
        val rearLevel = frontLevel - 22f * density
        buildWavePath(
            rearPath,
            viewWidth,
            viewHeight,
            rearLevel,
            13f * density,
            radians + 0.9f,
            1.05f
        )
        canvas.drawPath(rearPath, rearPaint)
        buildWavePath(
            frontPath,
            viewWidth,
            viewHeight,
            frontLevel,
            17f * density,
            radians,
            1.35f
        )
        canvas.drawPath(frontPath, liquidPaint)
        canvas.drawPath(frontPath, edgePaint)
        drawBubbles(canvas, viewWidth, viewHeight, animationPhase, false)
        if (drawMessage) drawLoadingMessage(canvas, viewWidth, viewHeight, animationPhase)
    }

    private fun drawLoadingMessage(
        canvas: Canvas,
        viewWidth: Float,
        viewHeight: Float,
        animationPhase: Float
    ) {
        val centerY = viewHeight * 0.54f
        canvas.drawText(message, viewWidth / 2f, centerY, textPaint)

        val trackWidth = minOf(viewWidth * 0.48f, 176f * density)
        val trackHeight = 3f * density
        val left = (viewWidth - trackWidth) / 2f
        val top = centerY + 27f * density
        val radius = trackHeight / 2f
        canvas.drawRoundRect(
            left,
            top,
            left + trackWidth,
            top + trackHeight,
            radius,
            radius,
            progressTrackPaint
        )

        val segmentWidth = trackWidth * 0.24f
        val cycle = (0.5f + 0.5f * sin(animationPhase * 2f * PI.toFloat()))
        val segmentLeft = left + (trackWidth - segmentWidth) * cycle
        progressPaint.alpha = (150 + 90 * (0.5f + 0.5f * sin(animationPhase * 4f * PI.toFloat())))
            .toInt()
            .coerceIn(0, 255)
        canvas.drawRoundRect(
            segmentLeft,
            top,
            segmentLeft + segmentWidth,
            top + trackHeight,
            radius,
            radius,
            progressPaint
        )
    }

    private fun drawSideDrops(
        canvas: Canvas,
        viewWidth: Float,
        viewHeight: Float,
        level: Float,
        amplitude: Float,
        fraction: Float,
        wavePhase: Float
    ) {
        if (fraction >= 1f) return
        val dropRadius = (4f + 5f * fraction) * density
        val leftY = waveY(0.08f * viewWidth, viewWidth, level, amplitude, wavePhase, 1.25f)
        val rightY = waveY(0.92f * viewWidth, viewWidth, level, amplitude, wavePhase, 1.25f)
        canvas.drawCircle(0.08f * viewWidth, leftY - dropRadius * 0.65f, dropRadius, liquidPaint)
        canvas.drawCircle(0.92f * viewWidth, rightY - dropRadius * 0.65f, dropRadius, liquidPaint)
    }

    private fun drawBubbles(
        canvas: Canvas,
        viewWidth: Float,
        viewHeight: Float,
        animationPhase: Float,
        filling: Boolean
    ) {
        val saved = canvas.save()
        canvas.clipPath(frontPath)
        val normalizedPhase = animationPhase - kotlin.math.floor(animationPhase)
        for (index in BUBBLE_X.indices) {
            val travel = (normalizedPhase + index * 0.137f) % 1f
            val x = BUBBLE_X[index] * viewWidth +
                sin((normalizedPhase + index) * 2f * PI.toFloat()) * 4f * density
            val y = viewHeight * (1f - travel)
            if (filling && y < viewHeight * (1f - progress)) continue
            val radius = BUBBLE_SIZE[index] * density
            bubblePaint.alpha = 25 + (BUBBLE_ALPHA[index] * (0.6f + travel * 0.4f)).toInt()
            bubbleEdgePaint.alpha = bubblePaint.alpha
            canvas.drawCircle(x, y, radius, bubblePaint)
            canvas.drawCircle(x, y, radius, bubbleEdgePaint)
        }
        canvas.restoreToCount(saved)
    }

    private fun drawSplashCutout(
        canvas: Canvas,
        viewWidth: Float,
        viewHeight: Float,
        fraction: Float
    ) {
        val centerX = viewWidth / 2f
        val centerY = viewHeight * 0.52f
        val maxRadius = sqrt(viewWidth * viewWidth + viewHeight * viewHeight)
        val radius = maxRadius * fraction
        frontPath.reset()
        frontPath.addCircle(centerX, centerY, radius, Path.Direction.CW)
        canvas.drawPath(frontPath, clearPaint)

        for (index in 0 until SPLASH_DROP_COUNT) {
            val angle = (2f * PI.toFloat() * index / SPLASH_DROP_COUNT) - PI.toFloat() / 2f
            val distance = radius * (0.78f + (index % 3) * 0.12f)
            val dropX = centerX + cos(angle) * distance
            val dropY = centerY + sin(angle) * distance
            val dropLength = (radius * (0.12f + (index % 4) * 0.025f)).coerceAtLeast(1f)
            val dropWidth = dropLength * 0.62f
            canvas.save()
            canvas.translate(dropX, dropY)
            canvas.rotate(angle * 180f / PI.toFloat())
            canvas.scale(dropWidth, dropLength)
            satellitePath.reset()
            satellitePath.moveTo(0f, -1.15f)
            satellitePath.cubicTo(1.1f, -0.75f, 0.8f, 0.55f, 0f, 1f)
            satellitePath.cubicTo(-0.8f, 0.55f, -1.1f, -0.75f, 0f, -1.15f)
            satellitePath.close()
            canvas.drawPath(satellitePath, clearPaint)
            canvas.restore()
        }
    }

    private fun buildWavePath(
        path: Path,
        viewWidth: Float,
        viewHeight: Float,
        level: Float,
        amplitude: Float,
        wavePhase: Float,
        frequency: Float
    ) {
        path.reset()
        path.moveTo(0f, waveY(0f, viewWidth, level, amplitude, wavePhase, frequency))
        val step = (18f * density).coerceAtLeast(8f)
        var x = step
        while (x < viewWidth) {
            path.lineTo(x, waveY(x, viewWidth, level, amplitude, wavePhase, frequency))
            x += step
        }
        path.lineTo(viewWidth, waveY(viewWidth, viewWidth, level, amplitude, wavePhase, frequency))
        path.lineTo(viewWidth, viewHeight)
        path.lineTo(0f, viewHeight)
        path.close()
    }

    private fun waveY(
        x: Float,
        viewWidth: Float,
        level: Float,
        amplitude: Float,
        wavePhase: Float,
        frequency: Float
    ): Float {
        val normalizedX = x / viewWidth
        val primary = sin(normalizedX * 2f * PI.toFloat() * frequency + wavePhase)
        val secondary = sin(normalizedX * 2f * PI.toFloat() * frequency * 2.2f + wavePhase * 1.7f)
        return level + primary * amplitude * 0.72f + secondary * amplitude * 0.28f
    }

    private fun beginFill(onCovered: () -> Unit) {
        mode = Mode.FILL_IN
        progress = 0f
        if (!context.animationsEnabled()) {
            progress = 1f
            mode = Mode.COVERED
            invalidate()
            onCovered()
            return
        }
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = FILL_IN_DURATION_MS
            interpolator = Motion.EaseOut
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            addListener(object : AnimatorListenerAdapter() {
                private var cancelled = false

                override fun onAnimationCancel(animation: Animator) {
                    cancelled = true
                }

                override fun onAnimationEnd(animation: Animator) {
                    if (!cancelled) {
                        this@LiquidLoadingOverlay.animator = null
                        progress = 1f
                        mode = Mode.COVERED
                        invalidate()
                        onCovered()
                    }
                }
            })
            start()
        }
    }

    private fun beginLoading(minDurationMs: Long, dismissAutomatically: Boolean) {
        mode = Mode.LOADING_LOOP
        autoDismiss = dismissAutomatically
        contentReady = false
        minimumDurationReached = false
        dismissalStarted = false
        startLoadingLoop()

        val effectiveMinimum = if (context.animationsEnabled()) {
            minDurationMs.coerceAtLeast(0L)
        } else {
            0L
        }
        if (autoDismiss) {
            handler.postDelayed(minimumDurationRunnable, effectiveMinimum)
        } else {
            handler.postDelayed(minimumDurationRunnable, effectiveMinimum)
            handler.postDelayed(fallbackRunnable, MAX_MANUAL_WAIT_MS)
        }
    }

    private fun startLoadingLoop() {
        stopAnimator()
        if (!context.animationsEnabled()) {
            phase = 0f
            invalidate()
            return
        }
        animator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = LOOP_DURATION_MS
            repeatCount = ValueAnimator.INFINITE
            interpolator = AccelerateDecelerateInterpolator()
            addUpdateListener {
                phase = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }

    private fun stopAnimator() {
        animator?.cancel()
        animator = null
    }

    companion object {
        const val EXTRA_LIQUID_TRANSITION = "com.example.tacnalaptop.EXTRA_LIQUID_TRANSITION"
        internal const val EXTRA_LIQUID_MESSAGE = "com.example.tacnalaptop.EXTRA_LIQUID_MESSAGE"
        internal const val EXTRA_LIQUID_MIN_DURATION =
            "com.example.tacnalaptop.EXTRA_LIQUID_MIN_DURATION"
        internal const val EXTRA_LIQUID_WAIT_FOR_MANUAL_READY =
            "com.example.tacnalaptop.EXTRA_LIQUID_WAIT_FOR_MANUAL_READY"

        private const val BASE_COLOR = 0xFF070B14.toInt()
        private const val FILL_IN_DURATION_MS = 380L
        private const val LOOP_DURATION_MS = 2_600L
        private const val SPLASH_OUT_DURATION_MS = 550L
        private const val MAX_MANUAL_WAIT_MS = 6_500L
        private const val SPLASH_DROP_COUNT = 10
        private val BUBBLE_X = floatArrayOf(0.13f, 0.27f, 0.41f, 0.56f, 0.68f, 0.82f, 0.91f)
        private val BUBBLE_SIZE = floatArrayOf(2.2f, 3.1f, 1.8f, 2.7f, 3.6f, 2.1f, 2.9f)
        private val BUBBLE_ALPHA = intArrayOf(45, 70, 38, 58, 76, 48, 62)

        fun attachToEnteringActivity(
            activity: Activity,
            message: String,
            minDurationMs: Long,
            autoDismiss: Boolean = true
        ): LiquidLoadingOverlay? {
            if (!activity.intent.getBooleanExtra(EXTRA_LIQUID_TRANSITION, false)) return null
            val overlayMessage =
                activity.intent.getStringExtra(EXTRA_LIQUID_MESSAGE) ?: message
            val minimumDuration = activity.intent.getLongExtra(
                EXTRA_LIQUID_MIN_DURATION,
                minDurationMs
            ).coerceAtLeast(0L)
            val waitForManualReady = activity.intent.getBooleanExtra(
                EXTRA_LIQUID_WAIT_FOR_MANUAL_READY,
                false
            )
            val root = checkNotNull(activity.findViewById<ViewGroup>(android.R.id.content)) {
                "Activity content root is unavailable for LiquidLoadingOverlay."
            }
            val overlay = LiquidLoadingOverlay(activity, overlayMessage)
            root.addView(
                overlay,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            overlay.beginLoading(minimumDuration, autoDismiss && !waitForManualReady)
            return overlay
        }

        internal fun attachForNavigation(
            activity: AppCompatActivity,
            message: String
        ): LiquidLoadingOverlay {
            val root = checkNotNull(activity.findViewById<ViewGroup>(android.R.id.content)) {
                "Activity content root is unavailable for LiquidLoadingOverlay."
            }
            return LiquidLoadingOverlay(activity, message).also { overlay ->
                root.addView(
                    overlay,
                    ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }
    }
}
