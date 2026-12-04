package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnPreDraw
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.components.LiquidNavigator
import com.example.tacnalaptop_servicios_web.ui.motion.Haptic
import com.example.tacnalaptop_servicios_web.ui.motion.LiquidWaveView
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.HeroAnimationView
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop

class WelcomeFirstRunActivity : AppCompatActivity() {
    private lateinit var scene: HeroAnimationView
    private var isActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_welcome_first_run)
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        findViewById<LiquidWaveView>(R.id.welcomeLiquidWave).showBottomStrip()

        scene = findViewById(R.id.tiltedHardwareScene)
        scene.setAnimationAssets(
            R.drawable.anim_welcome_hero,
            R.raw.anim_welcome_hero,
            R.drawable.model_flota_hardware
        )

        val loginButton = findViewById<View>(R.id.btnWelcomeLogin)
        val exploreButton = findViewById<View>(R.id.btnWelcomeExplore)
        loginButton.pressScale()
        exploreButton.pressScale()

        loginButton.setOnClickListener {
            loginButton.haptic(Haptic.LIGHT)
            SessionManager(this).completeFirstRun()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }
        exploreButton.setOnClickListener {
            exploreButton.haptic(Haptic.LIGHT)
            SessionManager(this).completeFirstRun()
            LiquidNavigator.navigate(
                this,
                Intent(this, ProductActivity::class.java),
                getString(R.string.liquid_loading_catalog),
                minDurationMs = 1_400L,
                waitForManualReady = true,
                finishSource = true
            )
        }
    }
    override fun onResume() {
        super.onResume()
        isActive = true
        if (::scene.isInitialized) {
            scene.onResume()
            scene.doOnPreDraw {
                if (isActive) scene.onResume()
            }
        }
    }

    override fun onPause() {
        isActive = false
        if (::scene.isInitialized) scene.onPause()
        super.onPause()
    }

}
