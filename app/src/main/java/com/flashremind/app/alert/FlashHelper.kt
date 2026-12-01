package com.flashremind.app.alert

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.view.View

object FlashHelper {

    fun startColorFlash(targetView: View, baseColor: Int): ValueAnimator {
        val darkColor = blendWithBlack(baseColor, 0.78f)
        return ValueAnimator.ofObject(ArgbEvaluator(), baseColor, darkColor).apply {
            duration = 360L
            repeatMode = ValueAnimator.REVERSE
            repeatCount = ValueAnimator.INFINITE
            addUpdateListener { anim ->
                targetView.setBackgroundColor(anim.animatedValue as Int)
            }
            start()
        }
    }

    fun blendWithBlack(color: Int, factor: Float): Int {
        val r = (((color shr 16) and 0xFF) * (1f - factor)).toInt().coerceIn(0, 255)
        val g = (((color shr 8) and 0xFF) * (1f - factor)).toInt().coerceIn(0, 255)
        val b = ((color and 0xFF) * (1f - factor)).toInt().coerceIn(0, 255)
        return (0xFF shl 24) or (r shl 16) or (g shl 8) or b
    }
}
