package com.example.tacnalaptop_servicios_web.ui.network

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.ObjectAnimator
import android.view.View
import android.widget.TextView
import com.example.tacnalaptop_servicios_web.R
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.dp
import com.example.tacnalaptop_servicios_web.ui.motion.enter

class NetworkStatusBannerController(private val view: TextView) {
    private var dismissAnimator: ObjectAnimator? = null

    fun showDisconnected() {
        show(view.context.getString(R.string.network_offline_message), R.drawable.bg_network_offline)
    }

    fun showRestored() {
        show(view.context.getString(R.string.network_restored_message), R.drawable.bg_network_restored)
        val animator = ObjectAnimator.ofFloat(view, View.ALPHA, 1f, 0f).apply {
            startDelay = 2_000L
            duration = Motion.EXIT_MS
            interpolator = Motion.EaseOut
            addListener(object : AnimatorListenerAdapter() {
                override fun onAnimationEnd(animation: Animator) {
                    if (dismissAnimator === animation) {
                        view.visibility = View.GONE
                        view.alpha = 1f
                        dismissAnimator = null
                    }
                }
            })
        }
        dismissAnimator = animator
        animator.start()
    }

    fun hideImmediately() {
        dismissAnimator?.cancel()
        dismissAnimator = null
        view.animate().cancel()
        view.visibility = View.GONE
        view.alpha = 1f
        view.scaleX = 1f
        view.scaleY = 1f
        view.translationY = 0f
    }

    private fun show(message: String, background: Int) {
        dismissAnimator?.cancel()
        dismissAnimator = null
        view.animate().cancel()
        view.text = message
        view.setBackgroundResource(background)
        if (view.visibility != View.VISIBLE) {
            view.enter(rise = 4.dp)
        } else {
            view.alpha = 1f
            view.scaleX = 1f
            view.scaleY = 1f
            view.translationY = 0f
        }
    }
}
