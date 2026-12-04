package com.example.tacnalaptop_servicios_web.ui.showcase

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AttributeSet
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import kotlin.math.ceil
import android.graphics.Rect
import android.util.LruCache
import com.android.volley.toolbox.ImageRequest
import com.android.volley.toolbox.Volley
import com.android.volley.DefaultRetryPolicy

data class ShowcasePin(
    val slot: String,
    val label: String,
    val x: Float,
    val y: Float,
    val imageUrl: String?,
    val fallbackRes: Int
)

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
    private var showcasePins = emptyList<ShowcasePin>()
    private val queue = Volley.newRequestQueue(context.applicationContext)
    private val bitmapCache = LruCache<String, Bitmap>(24)
    private val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(217, 13, 17, 23)
        style = Paint.Style.FILL
    }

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

    fun setShowcasePins(pins: List<ShowcasePin>) {
        showcasePins = pins
        pins.forEach { pin ->
            val url = pin.imageUrl?.trim().orEmpty()
            if (url.isBlank() || bitmapCache[url] != null) return@forEach
            queue.add(
                object : ImageRequest(
                    url,
                    { bitmap ->
                        bitmapCache.put(url, bitmap)
                        invalidate()
                    },
                    160,
                    160,
                    ImageView.ScaleType.FIT_CENTER,
                    Bitmap.Config.ARGB_8888,
                    null
                ) {
                    init {
                        retryPolicy = DefaultRetryPolicy(
                            2500,
                            1,
                            DefaultRetryPolicy.DEFAULT_BACKOFF_MULT
                        )
                    }
                }
            )
        }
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
        if (showcasePins.isNotEmpty()) {
            drawShowcasePins(canvas)
            return
        }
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

    private fun drawShowcasePins(canvas: Canvas) {
        val cardWidth = 132f * density
        val cardHeight = 56f * density
        val edgeMargin = 10f * density
        val lineColor = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(217, 248, 250, 252)
            style = Paint.Style.STROKE
            strokeWidth = 1.5f * density
        }
        val dotHalo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(90, 248, 250, 252)
            style = Paint.Style.FILL
        }
        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            style = Paint.Style.FILL
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(248, 250, 252)
            textSize = 10f * density
            typeface = android.graphics.Typeface.create("sans-serif-medium", android.graphics.Typeface.NORMAL)
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(217, 248, 250, 252)
            style = Paint.Style.STROKE
            strokeWidth = density
        }
        val slotCount = showcasePins.size.coerceAtLeast(1)
        showcasePins.forEachIndexed { index, pin ->
            val px = pin.x.coerceIn(0f, 1f) * width
            val py = pin.y.coerceIn(0f, 1f) * height
            val onLeft = index % 2 == 0
            val row = index / 2
            val rowsPerSide = (slotCount + 1) / 2
            val cardY = edgeMargin + row * ((height - cardHeight - edgeMargin * 2) /
                rowsPerSide.coerceAtLeast(1)).coerceAtLeast(cardHeight * 0.15f)
                .coerceIn(edgeMargin, (height - cardHeight - edgeMargin).coerceAtLeast(edgeMargin))
            val cardX = if (onLeft) edgeMargin else width - cardWidth - edgeMargin
            val cardCenterY = cardY + cardHeight * 0.5f

            canvas.drawCircle(px, py, 7f * density, dotHalo)
            canvas.drawCircle(px, py, 3.5f * density, dotPaint)
            canvas.drawLine(px, py, if (onLeft) cardX + cardWidth else cardX, cardCenterY, lineColor)

            val cardRect = RectF(cardX, cardY, cardX + cardWidth, cardY + cardHeight)
            canvas.drawRoundRect(cardRect, 12f * density, 12f * density, cardPaint)
            canvas.drawRoundRect(cardRect, 12f * density, 12f * density, borderPaint)

            val photoSize = 44f * density
            val photoRect = RectF(
                cardX + 6f * density,
                cardY + 6f * density,
                cardX + 6f * density + photoSize,
                cardY + 6f * density + photoSize
            )
            val bitmap = pin.imageUrl?.let { bitmapCache[it.trim()] } ?: BitmapFactory.decodeResource(
                resources,
                pin.fallbackRes
            )
            if (bitmap != null) {
                val source = Rect(0, 0, bitmap.width, bitmap.height)
                canvas.drawBitmap(bitmap, source, photoRect, Paint(Paint.FILTER_BITMAP_FLAG))
            } else {
                canvas.drawRoundRect(photoRect, 8f * density, 8f * density, fillPaint)
            }
            val textX = photoRect.right + 6f * density
            val maxWidth = cardX + cardWidth - textX - 6f * density
            val label = pin.label
            val clipped = if (labelPaint.measureText(label) <= maxWidth) label else {
                var end = label.length
                while (end > 1 && labelPaint.measureText(label.substring(0, end) + "…") > maxWidth) end--
                label.substring(0, end) + "…"
            }
            canvas.drawText(
                clipped,
                textX,
                cardY + cardHeight * 0.58f,
                labelPaint
            )
        }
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
