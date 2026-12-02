package com.example.tacnalaptop_servicios_web.ui

import android.app.Activity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.tacnalaptop_servicios_web.R

fun Activity.applyBrandSystemBars() {
    WindowCompat.setDecorFitsSystemWindows(window, true)
    @Suppress("DEPRECATION")
    window.statusBarColor = getColor(R.color.brand_obsidian)
    @Suppress("DEPRECATION")
    window.navigationBarColor = getColor(R.color.brand_obsidian)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        isAppearanceLightStatusBars = true
        isAppearanceLightNavigationBars = true
    }
}

fun Activity.applySplashSystemBars() {
    WindowCompat.setDecorFitsSystemWindows(window, true)
    @Suppress("DEPRECATION")
    window.statusBarColor = getColor(R.color.brand_splash)
    @Suppress("DEPRECATION")
    window.navigationBarColor = getColor(R.color.brand_splash)
    WindowInsetsControllerCompat(window, window.decorView).apply {
        isAppearanceLightStatusBars = false
        isAppearanceLightNavigationBars = false
    }
}
