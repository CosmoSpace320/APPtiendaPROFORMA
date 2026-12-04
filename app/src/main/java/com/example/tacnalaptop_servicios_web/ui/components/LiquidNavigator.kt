package com.example.tacnalaptop_servicios_web.ui.components

import android.content.Intent
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

object LiquidNavigator {
    fun navigate(
        activity: AppCompatActivity,
        intent: Intent,
        message: String,
        minDurationMs: Long,
        waitForManualReady: Boolean = false,
        finishSource: Boolean = false
    ) {
        val destinationIntent = intent
            .putExtra(LiquidLoadingOverlay.EXTRA_LIQUID_TRANSITION, true)
            .putExtra(LiquidLoadingOverlay.EXTRA_LIQUID_MESSAGE, message)
            .putExtra(LiquidLoadingOverlay.EXTRA_LIQUID_MIN_DURATION, minDurationMs)
            .putExtra(
                LiquidLoadingOverlay.EXTRA_LIQUID_WAIT_FOR_MANUAL_READY,
                waitForManualReady
            )
        val overlay = LiquidLoadingOverlay.attachForNavigation(activity, message)
        activity.lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStop(owner: LifecycleOwner) {
                owner.lifecycle.removeObserver(this)
                overlay.removeFromParent()
            }
        })
        overlay.fillIn {
            activity.startActivity(destinationIntent)
            @Suppress("DEPRECATION")
            activity.overridePendingTransition(0, 0)
            if (finishSource) activity.finish()
        }
    }
}
