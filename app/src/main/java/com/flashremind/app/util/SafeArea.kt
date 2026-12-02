package com.flashremind.app.util

import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach

/**
 * Keeps screen content out of the status bar, navigation bar and display cutout.
 *
 * The initial padding is estimated from system resources so there is no visible
 * overlap on the very first frame; the inset listener then replaces it with the
 * exact values reported by the window.
 */
object SafeArea {

    fun apply(
        view: View,
        baseLeftDp: Float = 0f,
        baseTopDp: Float = 0f,
        baseRightDp: Float = 0f,
        baseBottomDp: Float = 0f,
        applyHorizontal: Boolean = true,
        applyTop: Boolean = true,
        applyBottom: Boolean = true,
        includeIme: Boolean = false
    ) {
        val density = view.resources.displayMetrics.density
        fun dp(value: Float): Int = (value * density).toInt()

        val baseLeft = dp(baseLeftDp)
        val baseTop = dp(baseTopDp)
        val baseRight = dp(baseRightDp)
        val baseBottom = dp(baseBottomDp)

        val res = view.resources
        val statusBarId = res.getIdentifier("status_bar_height", "dimen", "android")
        val navBarId = res.getIdentifier("navigation_bar_height", "dimen", "android")
        val initialTop =
            if (applyTop && statusBarId > 0) res.getDimensionPixelSize(statusBarId) else 0
        val initialBottom =
            if (applyBottom && navBarId > 0) res.getDimensionPixelSize(navBarId) else 0

        view.setPadding(
            baseLeft,
            baseTop + initialTop,
            baseRight,
            baseBottom + initialBottom
        )

        ViewCompat.setOnApplyWindowInsetsListener(view) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val cutout = insets.getInsets(WindowInsetsCompat.Type.displayCutout())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())

            val left = if (applyHorizontal) maxOf(bars.left, cutout.left) else 0
            val right = if (applyHorizontal) maxOf(bars.right, cutout.right) else 0
            val top = if (applyTop) maxOf(bars.top, cutout.top) else 0

            var bottom = if (applyBottom) maxOf(bars.bottom, cutout.bottom) else 0
            if (includeIme) bottom = maxOf(bottom, ime.bottom)

            v.setPadding(
                baseLeft + left,
                baseTop + top,
                baseRight + right,
                baseBottom + bottom
            )
            insets
        }

        view.doOnAttach { ViewCompat.requestApplyInsets(it) }
    }
}
