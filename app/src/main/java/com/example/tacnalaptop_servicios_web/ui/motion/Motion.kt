package com.example.tacnalaptop_servicios_web.ui.motion

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.Resources
import android.provider.Settings
import android.view.MotionEvent
import android.view.View
import android.view.animation.Interpolator
import android.view.animation.PathInterpolator

val Int.dp: Float
    get() = this * Resources.getSystem().displayMetrics.density

object Motion {
    val EaseOut: Interpolator = PathInterpolator(0.23f, 1f, 0.32f, 1f)
    val EaseInOut: Interpolator = PathInterpolator(0.77f, 0f, 0.175f, 1f)
    val EaseSheet: Interpolator = PathInterpolator(0.32f, 0.72f, 0f, 1f)

    const val PRESS_SCALE = 0.97f
    const val PRESS_IN_MS = 100L
    const val PRESS_OUT_MS = 150L
    const val SMALL_MS = 180L
    const val ENTER_MS = 250L
    const val EXIT_MS = 180L
    const val SHEET_MS = 320L

    val STAGGER_MS = longArrayOf(0, 50, 90, 120, 145, 165)
}

fun Context.animationsEnabled(): Boolean =
    Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

@SuppressLint("ClickableViewAccessibility")
fun View.pressScale(pressed: Float = Motion.PRESS_SCALE) {
    setOnTouchListener { view, event ->
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                if (view.context.animationsEnabled()) {
                    view.animate()
                        .scaleX(pressed)
                        .scaleY(pressed)
                        .setDuration(Motion.PRESS_IN_MS)
                        .setInterpolator(Motion.EaseOut)
                        .start()
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (view.context.animationsEnabled()) {
                    view.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(Motion.PRESS_OUT_MS)
                        .setInterpolator(Motion.EaseOut)
                        .start()
                } else {
                    view.scaleX = 1f
                    view.scaleY = 1f
                }
            }
        }
        false
    }
}
