package com.example.strukpintar.ui

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding

/**
 * targetSdk 35+ memaksa tampilan edge-to-edge, jadi konten harus diberi padding
 * sebesar status bar / navigation bar agar tidak tertutup.
 */
fun View.applySystemBarPadding() {
    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        val bars = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        v.updatePadding(bars.left, bars.top, bars.right, bars.bottom)
        insets
    }
}
