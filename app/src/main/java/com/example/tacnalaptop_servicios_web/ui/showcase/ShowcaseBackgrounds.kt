package com.example.tacnalaptop_servicios_web.ui.showcase

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.View

fun View.applyBottomMistFade() {
    background = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
            Color.parseColor("#00F1F5FB"),
            Color.parseColor("#8CF1F5FB"),
            Color.parseColor("#E6F1F5FB"),
            Color.parseColor("#FFF1F5FB")
        )
    )
}

fun View.applyTopMistFade() {
    background = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM,
        intArrayOf(
            Color.parseColor("#FFF1F5FB"),
            Color.parseColor("#00F1F5FB")
        )
    )
}
