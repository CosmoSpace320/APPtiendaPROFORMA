package com.example.tacnalaptop_servicios_web.ui.showcase

import android.graphics.Canvas
import android.graphics.Movie
import android.graphics.drawable.AnimatedImageDrawable
import android.graphics.ImageDecoder
import android.os.Build
import android.os.SystemClock
import android.util.AttributeSet
import android.util.Log
import android.view.View
import java.io.IOException
import androidx.appcompat.widget.AppCompatImageView
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled

class HeroAnimationView @JvmOverloads constructor(
    context: android.content.Context,
    attrs: AttributeSet? = null
) : AppCompatImageView(context, attrs) {
    private var webpResource = 0
    private var gifResource = 0
    private var staticResource = 0
    private var animatedDrawable: AnimatedImageDrawable? = null
    private var movie: Movie? = null
    private var movieStartTime = 0L
    private var lifecycleResumed = true
    private var animationsAllowed = context.animationsEnabled()
    private var contentLoaded = false

    init {
        scaleType = ScaleType.FIT_CENTER
    }

    fun setAnimationAssets(webp: Int, gif: Int, still: Int) {
        webpResource = webp
        gifResource = gif
        staticResource = still
        if (hasConfiguredAssets() && isShown && lifecycleResumed) loadContent()
    }

    fun onResume() {
        lifecycleResumed = true
        if (hasConfiguredAssets() && isShown && !contentLoaded) loadContent()
        else startAnimationIfReady()
    }

    fun onPause() {
        lifecycleResumed = false
        stopAnimation()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (hasConfiguredAssets() && lifecycleResumed && !contentLoaded) loadContent()
        else startAnimationIfReady()
    }

    override fun onVisibilityChanged(changedView: View, visibility: Int) {
        super.onVisibilityChanged(changedView, visibility)
        if (isShown && lifecycleResumed) {
            if (hasConfiguredAssets() && !contentLoaded) loadContent()
            else startAnimationIfReady()
        } else {
            stopAnimation()
        }
    }

    override fun onDetachedFromWindow() {
        stopAnimation()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val activeMovie = movie
        if (activeMovie == null) {
            super.onDraw(canvas)
            return
        }
        val frameDuration = activeMovie.duration().takeIf { it > 0 } ?: 1000
        val elapsed = (SystemClock.uptimeMillis() - movieStartTime).coerceAtLeast(0)
        activeMovie.setTime((elapsed % frameDuration).toInt())
        val scale = minOf(width.toFloat() / activeMovie.width(), height.toFloat() / activeMovie.height())
        val drawWidth = activeMovie.width() * scale
        val drawHeight = activeMovie.height() * scale
        canvas.save()
        canvas.translate((width - drawWidth) / 2f, (height - drawHeight) / 2f)
        canvas.scale(scale, scale)
        activeMovie.draw(canvas, 0f, 0f)
        canvas.restore()
        if (lifecycleResumed && isAttachedToWindow && isShown) postInvalidateOnAnimation()
    }

    private fun loadContent() {
        stopAnimation()
        if (staticResource == 0) return
        animationsAllowed = context.animationsEnabled()
        if (!animationsAllowed) {
            setImageResource(staticResource)
            contentLoaded = true
            return
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P && webpResource != 0) {
            try {
                val drawable = ImageDecoder.decodeDrawable(
                    ImageDecoder.createSource(resources, webpResource)
                )
                if (drawable is AnimatedImageDrawable) {
                    drawable.repeatCount = AnimatedImageDrawable.REPEAT_INFINITE
                    animatedDrawable = drawable
                    setImageDrawable(drawable)
                    contentLoaded = true
                    startAnimationIfReady()
                    return
                }
            } catch (error: IOException) {
                Log.w(TAG, "Animated WebP unavailable; trying GIF fallback", error)
            }
        }

        if (gifResource != 0) {
            try {
                movie = resources.openRawResource(gifResource).use { Movie.decodeStream(it) }
            } catch (error: IOException) {
                Log.w(TAG, "Animated GIF unavailable; using static fallback", error)
            }
        }
        if (movie == null) {
            setImageResource(staticResource)
        } else {
            setImageDrawable(null)
        }
        contentLoaded = true
        startAnimationIfReady()
    }

    private fun startAnimationIfReady() {
        if (!animationsAllowed || !lifecycleResumed || !isAttachedToWindow || !isShown) return
        animatedDrawable?.let { drawable ->
            if (!drawable.isRunning) drawable.start()
        }
        if (movie != null) {
            movieStartTime = SystemClock.uptimeMillis()
            invalidate()
        }
    }

    private fun stopAnimation() {
        animatedDrawable?.let { drawable ->
            if (drawable.isRunning) drawable.stop()
        }
        animatedDrawable = null
        movie = null
        setImageDrawable(null)
        contentLoaded = false
    }

    private fun hasConfiguredAssets(): Boolean =
        staticResource != 0 && (webpResource != 0 || gifResource != 0)

    private companion object {
        const val TAG = "HeroAnimationView"
    }
}
