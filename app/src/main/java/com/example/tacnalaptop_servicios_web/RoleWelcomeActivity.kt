package com.example.tacnalaptop_servicios_web

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnPreDraw
import com.example.tacnalaptop_servicios_web.ui.applyBrandSystemBars
import com.example.tacnalaptop_servicios_web.ui.components.LiquidLoadingOverlay
import com.example.tacnalaptop_servicios_web.ui.components.LiquidNavigator
import com.example.tacnalaptop_servicios_web.ui.motion.Haptic
import com.example.tacnalaptop_servicios_web.ui.motion.LiquidWaveView
import com.example.tacnalaptop_servicios_web.ui.motion.enter
import com.example.tacnalaptop_servicios_web.ui.motion.haptic
import com.example.tacnalaptop_servicios_web.ui.motion.pressScale
import com.example.tacnalaptop_servicios_web.ui.showcase.HeroAnimationView
import com.example.tacnalaptop_servicios_web.ui.showcase.installAmbientGlassBackdrop

class RoleWelcomeActivity : AppCompatActivity() {
    private lateinit var sessionManager: SessionManager
    private lateinit var scene: HeroAnimationView
    private var isActive = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        sessionManager = SessionManager(this)
        if (!sessionManager.isLoggedIn() ||
            (!sessionManager.isAdmin() && !sessionManager.isCustomer())
        ) {
            finish()
            return
        }

        setContentView(R.layout.activity_role_welcome)
        LiquidLoadingOverlay.attachToEnteringActivity(
            this,
            getString(R.string.liquid_loading_login),
            minDurationMs = 1_500L
        )
        installAmbientGlassBackdrop()
        applyBrandSystemBars()
        findViewById<LiquidWaveView>(R.id.roleWelcomeLiquidWave).showBottomStrip()

        val isAdmin = sessionManager.isAdmin()
        val message = findViewById<TextView>(R.id.tvRoleWelcomeMessage)
        val subtitle = findViewById<TextView>(R.id.tvRoleWelcomeSubtitle)
        val continueButton = findViewById<View>(R.id.btnRoleWelcomeContinue)
        val accent = if (isAdmin) R.color.admin_emerald else R.color.brand_cyan

        message.text = if (isAdmin) {
            getString(R.string.welcome_admin_message)
        } else {
            getString(
                R.string.welcome_user_message,
                sessionManager.getUsername()?.takeIf { it.isNotBlank() } ?: "cliente"
            )
        }
        message.setTextColor(getColor(accent))
        subtitle.text = if (isAdmin) {
            "Administra el catálogo de TACNALAPTOP"
        } else {
            "Explora el catálogo en tiempo real y arma tu PC ideal"
        }
        continueButton.backgroundTintList = ColorStateList.valueOf(getColor(accent))
        (continueButton as? com.google.android.material.button.MaterialButton)?.setText(
            if (isAdmin) R.string.welcome_enter_panel else R.string.welcome_continue_catalog
        )
        continueButton.pressScale()
        message.enter()

        scene = findViewById(R.id.tiltedHardwareScene)
        if (isAdmin) {
            scene.setAnimationAssets(
                R.drawable.anim_bienvenida_admin,
                R.raw.anim_bienvenida_admin,
                R.drawable.model_consola_admin
            )
        } else {
            scene.setAnimationAssets(
                R.drawable.anim_bienvenida_cliente,
                R.raw.anim_bienvenida_cliente,
                R.drawable.model_flota_hardware
            )
        }

        continueButton.setOnClickListener {
            continueButton.haptic(Haptic.LIGHT)
            val destination = if (isAdmin) {
                AdminPanelActivity::class.java
            } else {
                ProductActivity::class.java
            }
            val intent = Intent(this, destination).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
            if (isAdmin) {
                startActivity(intent)
                finish()
            } else {
                LiquidNavigator.navigate(
                    this,
                    intent,
                    getString(R.string.liquid_loading_catalog),
                    minDurationMs = 1_400L,
                    waitForManualReady = true,
                    finishSource = true
                )
            }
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
