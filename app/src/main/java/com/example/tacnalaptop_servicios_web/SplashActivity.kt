package com.example.tacnalaptop_servicios_web

import android.animation.Animator
import android.animation.AnimatorListenerAdapter
import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.core.view.doOnPreDraw
import com.example.tacnalaptop_servicios_web.ui.applySplashSystemBars
import com.example.tacnalaptop_servicios_web.ui.components.LiquidNavigator
import com.example.tacnalaptop_servicios_web.ui.motion.LiquidWaveView
import com.example.tacnalaptop_servicios_web.ui.motion.Motion
import com.example.tacnalaptop_servicios_web.ui.motion.animationsEnabled
import com.example.tacnalaptop_servicios_web.ui.motion.dp

class SplashActivity : AppCompatActivity() {
    private var logoSequence: AnimatorSet? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        applySplashSystemBars()

        val markT = findViewById<ImageView>(R.id.ivSplashT)
        val arrow = findViewById<ImageView>(R.id.ivSplashArrow)
        val glow = findViewById<ImageView>(R.id.ivSplashArrowGlow)
        val wordmark = findViewById<View>(R.id.layoutSplashWordmark)
        val tagline = findViewById<TextView>(R.id.tvSplashTagline)
        val wave = findViewById<LiquidWaveView>(R.id.liquidWave)

        if (!animationsEnabled()) {
            markT.alpha = 1f
            arrow.alpha = 1f
            glow.alpha = 0f
            wordmark.alpha = 1f
            tagline.alpha = 1f
            wave.drainTo(::openDestination)
            return
        }

        markT.alpha = 0f
        markT.scaleX = 0.92f
        markT.scaleY = 0.92f
        arrow.alpha = 0f
        arrow.translationX = -28.dp
        arrow.translationY = 28.dp
        glow.alpha = 0f
        glow.translationX = -28.dp
        glow.translationY = 28.dp
        wordmark.alpha = 0f
        tagline.alpha = 0f

        val tEntrance = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(markT, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(markT, View.SCALE_X, 0.92f, 1f),
                ObjectAnimator.ofFloat(markT, View.SCALE_Y, 0.92f, 1f)
            )
            duration = 180L
            interpolator = Motion.EaseOut
        }
        val arrowSweep = AnimatorSet().apply {
            playTogether(
                ObjectAnimator.ofFloat(arrow, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(arrow, View.TRANSLATION_X, -28.dp, 0f),
                ObjectAnimator.ofFloat(arrow, View.TRANSLATION_Y, 28.dp, 0f),
                ObjectAnimator.ofFloat(glow, View.ALPHA, 0f, 0.65f, 0f),
                ObjectAnimator.ofFloat(glow, View.TRANSLATION_X, -28.dp, 0f),
                ObjectAnimator.ofFloat(glow, View.TRANSLATION_Y, 28.dp, 0f),
                ObjectAnimator.ofFloat(wordmark, View.ALPHA, 0f, 1f),
                ObjectAnimator.ofFloat(tagline, View.ALPHA, 0f, 1f)
            )
            duration = 220L
            interpolator = Motion.EaseOut
        }

        findViewById<View>(R.id.splashRoot).doOnPreDraw {
            if (isFinishing || logoSequence != null) return@doOnPreDraw
            logoSequence = AnimatorSet().apply {
                playSequentially(tEntrance, arrowSweep)
                addListener(object : AnimatorListenerAdapter() {
                    private var cancelled = false

                    override fun onAnimationCancel(animation: Animator) {
                        cancelled = true
                    }

                    override fun onAnimationEnd(animation: Animator) {
                        if (!cancelled && !isFinishing) wave.drainTo(::openDestination)
                    }
                })
                start()
            }
        }
    }

    private fun openDestination() {
        val destination = if (SessionManager(this).isFirstRun()) {
            WelcomeFirstRunActivity::class.java
        } else {
            ProductActivity::class.java
        }
        if (destination == ProductActivity::class.java) {
            LiquidNavigator.navigate(
                this,
                Intent(this, destination),
                getString(R.string.liquid_loading_catalog),
                minDurationMs = 1_400L,
                waitForManualReady = true,
                finishSource = true
            )
        } else {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                overrideActivityTransition(OVERRIDE_TRANSITION_OPEN, 0, 0)
            }
            startActivity(Intent(this, destination))
            finish()
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                disableLegacyTransition()
            }
        }
    }

    override fun onDestroy() {
        logoSequence?.cancel()
        logoSequence = null
        super.onDestroy()
    }

    @Suppress("DEPRECATION")
    private fun disableLegacyTransition() {
        overridePendingTransition(0, 0)
    }
}
