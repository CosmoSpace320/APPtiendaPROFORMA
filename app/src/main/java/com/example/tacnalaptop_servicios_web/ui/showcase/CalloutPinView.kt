package com.example.tacnalaptop_servicios_web.ui.showcase

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import kotlin.math.ceil

class CalloutPinView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {
    private val density = resources.displayMetrics.density
    private val pillHeight = 32f * density
    private val horizontalPadding = 12f * density
    private val lineLength = 14f * density
    private val dotRadius = 3f * density
    private val pillRect = RectF()
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        alpha = 235
        style = Paint.Style.FILL
    }
    private val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.STROKE
        strokeWidth = density * 1.5f
    }
    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = density
    }
    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(15, 23, 42)
        textSize = TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            11f,
            resources.displayMetrics
        )
        typeface = android.graphics.Typeface.create(
            "sans-serif-medium",
            android.graphics.Typeface.NORMAL
        )
    }
    private var label: String = ""
    private var accentColor: Int = Color.rgb(2, 132, 199)
    var entranceDelayMs: Long = 0L
    private var entranceStarted = false

    init {
        isClickable = false
        isFocusable = false
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription = label
        updateAccent()
    }

    fun setLabel(value: String) {
        label = value
        contentDescription = value
        requestLayout()
        invalidate()
    }

    fun setAccentColor(value: Int) {
        accentColor = value
        updateAccent()
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val textWidth = textPaint.measureText(label)
        val desiredWidth = ceil(textWidth + horizontalPadding * 2).toInt()
        val desiredHeight = ceil(pillHeight + lineLength + dotRadius * 2).toInt()
        setMeasuredDimension(
            resolveSize(desiredWidth, widthMeasureSpec),
            resolveSize(desiredHeight, heightMeasureSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        pillRect.set(0f, 0f, width.toFloat(), pillHeight)
        canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, fillPaint)
        canvas.drawRoundRect(pillRect, pillHeight / 2f, pillHeight / 2f, borderPaint)
        val centerX = width * 0.5f
        val dotY = height - dotRadius
        canvas.drawLine(centerX, pillHeight, centerX, dotY - dotRadius, linePaint)
        canvas.drawCircle(centerX, dotY, dotRadius, dotPaint)
        val metrics = textPaint.fontMetrics
        val baseline = (pillHeight - metrics.ascent - metrics.descent) * 0.5f
        canvas.drawText(label, horizontalPadding, baseline, textPaint)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (entranceStarted) return
        entranceStarted = true
        if (!context.animationsEnabled()) {
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
            return
        }
        alpha = 0f
        scaleX = 0.95f
        scaleY = 0.95f
        animate()
            .alpha(1f)
            .scaleX(1f)
            .scaleY(1f)
            .setStartDelay(entranceDelayMs)
            .setDuration(Motion.ENTER_MS)
            .setInterpolator(Motion.EaseOut)
            .start()
    }

    override fun onDetachedFromWindow() {
        animate().cancel()
        super.onDetachedFromWindow()
    }

    private fun updateAccent() {
        linePaint.color = Color.argb(102, Color.red(accentColor), Color.green(accentColor), Color.blue(accentColor))
        dotPaint.color = accentColor
    }
}

fun FrameLayout.addCalloutPin(
    label: String,
    accentColor: Int,
    gravity: Int,
    startMarginDp: Int = 0,
    topMarginDp: Int = 0,
    endMarginDp: Int = 0,
    bottomMarginDp: Int = 0,
    delayMs: Long = 0L
) {
    val density = resources.displayMetrics.density
    val pin = CalloutPinView(context).apply {
        setLabel(label)
        setAccentColor(accentColor)
        entranceDelayMs = delayMs
    }
    addView(
        pin,
        FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.WRAP_CONTENT,
            FrameLayout.LayoutParams.WRAP_CONTENT,
            gravity
        ).apply {
            marginStart = (startMarginDp * density).toInt()
            topMargin = (topMarginDp * density).toInt()
            marginEnd = (endMarginDp * density).toInt()
            bottomMargin = (bottomMarginDp * density).toInt()
        }
    )
}
