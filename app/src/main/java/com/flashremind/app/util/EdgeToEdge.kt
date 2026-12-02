package com.flashremind.app.util

import android.app.Activity
import android.graphics.Color
import android.os.Build
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat

object EdgeToEdge {

    /**
     * Draws edge-to-edge and lets [SafeArea] protect the actual content.
     *
     * @param darkStatusBar true for dark status-bar icons on a light background.
     * @param darkNavigationBar true for dark navigation-bar icons on a light background.
     */
    fun setup(activity: Activity, darkStatusBar: Boolean, darkNavigationBar: Boolean) {
        val window = activity.window
        WindowCompat.setDecorFitsSystemWindows(window, false)

        @Suppress("DEPRECATION")
        window.statusBarColor = Color.TRANSPARENT

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.TRANSPARENT
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                @Suppress("DEPRECATION")
                window.isNavigationBarContrastEnforced = false
            }
        } else {
            // Light navigation-bar icons are not available before API 26.
            @Suppress("DEPRECATION")
            window.navigationBarColor = Color.parseColor("#0B1020")
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.isAppearanceLightStatusBars = darkStatusBar
        controller.isAppearanceLightNavigationBars = darkNavigationBar
    }
}
