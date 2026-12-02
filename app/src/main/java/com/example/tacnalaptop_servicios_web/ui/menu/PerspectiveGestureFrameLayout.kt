package com.example.tacnalaptop_servicios_web.ui.menu

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.ViewConfiguration
import android.widget.FrameLayout
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import kotlin.math.abs

class PerspectiveGestureFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : FrameLayout(context, attrs, defStyleAttr) {
    var isMenuOpen: () -> Boolean = { false }
    var onMenuDragStart: (() -> Unit)? = null
    var onMenuDrag: ((Float) -> Unit)? = null
    var onMenuRelease: ((Float) -> Unit)? = null

    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    private var startX = 0f
    private var startY = 0f
    private var menuWasOpen = false
    private var gestureCandidate = false
    private var dragging = false
    private var velocityTracker: VelocityTracker? = null
    private var lastTrackedEventTime = Long.MIN_VALUE

    override fun onInterceptTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                resetGesture()
                startX = event.x
                startY = event.y
                menuWasOpen = isMenuOpen()
                gestureCandidate = menuWasOpen || startX <= 36.dp
                if (gestureCandidate) {
                    velocityTracker = VelocityTracker.obtain()
                    track(event)
                }
            }

            MotionEvent.ACTION_MOVE -> {
                if (!gestureCandidate || dragging) return false
                track(event)
                val dx = event.x - startX
                val dy = event.y - startY
                val isHorizontal = abs(dx) > touchSlop && abs(dx) > abs(dy)
                val opensFromEdge = menuWasOpen || (startX <= 36.dp && dx > touchSlop)
                if (isHorizontal && opensFromEdge) {
                    dragging = true
                    onMenuDragStart?.invoke()
                    return true
                }
            }

            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (!dragging) resetGesture()
            }
        }
        return false
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (!dragging) return super.onTouchEvent(event)

        when (event.actionMasked) {
            MotionEvent.ACTION_MOVE -> {
                track(event)
                onMenuDrag?.invoke(event.x - startX)
            }

            MotionEvent.ACTION_UP -> {
                track(event)
                velocityTracker?.computeCurrentVelocity(1000)
                onMenuRelease?.invoke(velocityTracker?.xVelocity ?: 0f)
                resetGesture()
            }

            MotionEvent.ACTION_CANCEL -> {
                onMenuRelease?.invoke(0f)
                resetGesture()
            }
        }
        return true
    }

    override fun requestDisallowInterceptTouchEvent(disallowIntercept: Boolean) {
        if (gestureCandidate && !dragging) {
            super.requestDisallowInterceptTouchEvent(false)
        } else {
            super.requestDisallowInterceptTouchEvent(disallowIntercept)
        }
    }

    private fun track(event: MotionEvent) {
        if (lastTrackedEventTime == event.eventTime) return
        velocityTracker?.addMovement(event)
        lastTrackedEventTime = event.eventTime
    }

    private fun resetGesture() {
        velocityTracker?.recycle()
        velocityTracker = null
        lastTrackedEventTime = Long.MIN_VALUE
        gestureCandidate = false
        dragging = false
    }
}
