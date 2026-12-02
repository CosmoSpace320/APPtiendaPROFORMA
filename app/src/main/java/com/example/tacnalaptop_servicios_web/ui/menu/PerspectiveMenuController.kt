package com.example.tacnalaptop_servicios_web.ui.menu

import android.view.View
import androidx.dynamicanimation.animation.FloatValueHolder
import androidx.dynamicanimation.animation.SpringAnimation
import androidx.dynamicanimation.animation.SpringForce
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import com.google.android.material.card.MaterialCardView

class PerspectiveMenuController(
    private val content: MaterialCardView,
    private val menuContainer: View,
    private val scrim: View,
    openShiftPx: Float
) {
    private var openShiftPx = openShiftPx
    private val holder = FloatValueHolder(0f)
    private val animation = SpringAnimation(holder).apply {
        setSpring(
            SpringForce(0f)
                .setStiffness(SpringForce.STIFFNESS_MEDIUM)
                .setDampingRatio(1f)
        )
        setMinimumVisibleChange(0.1f)
        addUpdateListener { _, value, _ -> render(value / 100f) }
    }
    private var dragStartProgress = 0f

    var progress: Float = 0f
        private set

    val isOpen: Boolean
        get() = progress > 0.5f

    init {
        content.strokeColor = content.context.getColor(
            com.example.tacnalaptop_servicios_web.R.color.glass_border_white
        )
        menuContainer.visibility = View.INVISIBLE
        menuContainer.alpha = 0f
        scrim.setOnClickListener { close() }
    }

    fun updateOpenShiftPx(value: Float) {
        if (value > 0f && value.isFinite()) openShiftPx = value
    }

    fun toggle() {
        settle(open = !isOpen, velocityPxPerSec = 0f)
    }

    fun open() {
        settle(open = true, velocityPxPerSec = 0f)
    }

    fun close() {
        settle(open = false, velocityPxPerSec = 0f)
    }

    fun closeImmediate() {
        animation.cancel()
        holder.value = 0f
        content.scaleX = 1f
        content.scaleY = 1f
        content.translationX = 0f
        content.radius = 0f
        content.strokeWidth = 0
        progress = 0f
        menuContainer.alpha = 0f
        menuContainer.visibility = View.INVISIBLE
        scrim.alpha = 0f
        scrim.visibility = View.GONE
    }

    fun onDragStart() {
        animation.cancel()
        dragStartProgress = progress
    }

    fun onDrag(dxPx: Float) {
        render(rubberBand(dragStartProgress + dxPx / openShiftPx))
    }

    fun onRelease(velocityPxPerSec: Float) {
        val flickThreshold = 800.dp
        val open = when {
            velocityPxPerSec > flickThreshold -> true
            velocityPxPerSec < -flickThreshold -> false
            else -> progress > 0.5f
        }
        settle(open, velocityPxPerSec)
    }

    private fun settle(open: Boolean, velocityPxPerSec: Float) {
        val target = if (open) 100f else 0f
        if (!content.context.animationsEnabled()) {
            animation.cancel()
            holder.value = target
            render(target / 100f)
            return
        }
        holder.value = progress * 100f
        animation.spring.setDampingRatio(if (velocityPxPerSec != 0f) 0.8f else 1f)
        animation.setStartVelocity(velocityPxPerSec / openShiftPx * 100f)
        animation.animateToFinalPosition(target)
    }

    private fun rubberBand(value: Float): Float = when {
        value < 0f -> value * 0.2f
        value > 1f -> 1f + (value - 1f) * 0.2f
        else -> value
    }

    private fun render(value: Float) {
        progress = value
        val boundedProgress = value.coerceIn(0f, 1f)
        val scale = 1f - 0.16f * boundedProgress
        content.scaleX = scale
        content.scaleY = scale
        content.translationX = openShiftPx * value
        content.radius = 28.dp * boundedProgress
        val isVisible = value > 0.001f
        menuContainer.visibility = if (isVisible) View.VISIBLE else View.INVISIBLE
        menuContainer.alpha = if (isVisible) boundedProgress else 0f
        val desiredStrokeWidth = if (isVisible) 1.dp.toInt() else 0
        if (content.strokeWidth != desiredStrokeWidth) {
            content.strokeWidth = desiredStrokeWidth
        }
        scrim.alpha = boundedProgress
        scrim.visibility = if (value > 0.01f) View.VISIBLE else View.GONE
    }
}
