package com.example.tacnalaptop_servicios_web.ui.motion

import android.animation.Animator
import android.animation.ObjectAnimator
import android.animation.PropertyValuesHolder
import android.animation.ValueAnimator
import android.os.Build
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.animation.LinearInterpolator
import android.view.animation.OvershootInterpolator
import android.widget.TextView
import androidx.core.view.children
import androidx.core.view.doOnPreDraw
import androidx.recyclerview.widget.RecyclerView
import com.example.tacnalaptop_servicios_web.R
import java.util.Locale

fun View.enter(delayMs: Long = 0L, rise: Float = 8.dp) {
    visibility = View.VISIBLE
    if (!context.animationsEnabled()) {
        alpha = 1f
        scaleX = 1f
        scaleY = 1f
        translationY = 0f
        return
    }
    animate().cancel()
    alpha = 0f
    scaleX = 0.95f
    scaleY = 0.95f
    translationY = rise
    animate()
        .alpha(1f)
        .scaleX(1f)
        .scaleY(1f)
        .translationY(0f)
        .setStartDelay(delayMs)
        .setDuration(Motion.ENTER_MS)
        .setInterpolator(Motion.EaseOut)
        .start()
}

fun View.exit(onEnd: () -> Unit = {}) {
    if (!context.animationsEnabled()) {
        visibility = View.GONE
        onEnd()
        return
    }
    animate().cancel()
    animate()
        .alpha(0f)
        .scaleX(0.97f)
        .scaleY(0.97f)
        .setStartDelay(0)
        .setDuration(Motion.EXIT_MS)
        .setInterpolator(Motion.EaseOut)
        .withEndAction {
            visibility = View.GONE
            alpha = 1f
            scaleX = 1f
            scaleY = 1f
            translationY = 0f
            onEnd()
        }
        .start()
}

enum class Haptic {
    TICK,
    LIGHT,
    SUCCESS,
    ERROR
}

fun View.haptic(kind: Haptic) {
    val constant = when (kind) {
        Haptic.TICK -> HapticFeedbackConstants.CLOCK_TICK
        Haptic.LIGHT -> HapticFeedbackConstants.VIRTUAL_KEY
        Haptic.SUCCESS ->
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.CONFIRM
            else HapticFeedbackConstants.VIRTUAL_KEY
        Haptic.ERROR ->
            if (Build.VERSION.SDK_INT >= 30) HapticFeedbackConstants.REJECT
            else HapticFeedbackConstants.LONG_PRESS
    }
    performHapticFeedback(constant)
}

fun View.startTiltedScene(travelPx: Float = 24.dp): ObjectAnimator? {
    if (!context.animationsEnabled()) {
        rotationX = 0f
        rotationY = 0f
        translationY = 0f
        return null
    }
    cameraDistance = 10000f * resources.displayMetrics.density
    rotationX = 28f
    rotationY = -14f
    return ObjectAnimator.ofFloat(this, View.TRANSLATION_Y, 0f, travelPx).apply {
        duration = 6000L
        repeatCount = ValueAnimator.INFINITE
        repeatMode = ValueAnimator.REVERSE
        interpolator = LinearInterpolator()
        start()
    }
}

fun RecyclerView.animateFirstItems() {
    if (!context.animationsEnabled()) return
    doOnPreDraw {
        children.take(Motion.STAGGER_MS.size).forEachIndexed { index, child ->
            child.enter(delayMs = Motion.STAGGER_MS[index])
        }
    }
}

fun View.startPulse() {
    if (!context.animationsEnabled()) return
    stopPulse()
    ObjectAnimator.ofPropertyValuesHolder(
        this,
        PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.6f),
        PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.6f),
        PropertyValuesHolder.ofFloat(View.ALPHA, 0.5f, 0f)
    ).apply {
        duration = 1400L
        repeatCount = ValueAnimator.INFINITE
        interpolator = Motion.EaseOut
        start()
        setTag(R.id.pulse_animator, this)
    }
}

fun View.stopPulse() {
    (getTag(R.id.pulse_animator) as? ObjectAnimator)?.cancel()
    setTag(R.id.pulse_animator, null)
    alpha = 1f
    scaleX = 1f
    scaleY = 1f
}

fun View.pop() {
    if (!context.animationsEnabled()) return
    animate().cancel()
    scaleX = 0.8f
    scaleY = 0.8f
    animate()
        .scaleX(1f)
        .scaleY(1f)
        .setDuration(200L)
        .setInterpolator(OvershootInterpolator(1.1f))
        .start()
}

fun formatPrice(value: Double): String =
    "S/ " + String.format(Locale.US, "%,.2f", value)

fun TextView.animatePrice(from: Double, to: Double, durationMs: Long = 250L) {
    (getTag(R.id.price_animator) as? Animator)?.cancel()
    if (!context.animationsEnabled() || from == to) {
        text = formatPrice(to)
        return
    }
    val animator = ValueAnimator.ofFloat(from.toFloat(), to.toFloat()).apply {
        duration = durationMs
        interpolator = Motion.EaseOut
        addUpdateListener { text = formatPrice((it.animatedValue as Float).toDouble()) }
        addListener(object : android.animation.AnimatorListenerAdapter() {
            override fun onAnimationEnd(animation: Animator) {
                text = formatPrice(to)
            }
        })
    }
    setTag(R.id.price_animator, animator)
    animator.start()
}
