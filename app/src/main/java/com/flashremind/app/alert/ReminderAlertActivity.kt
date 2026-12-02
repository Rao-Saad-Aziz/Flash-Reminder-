package com.flashremind.app.alert

import android.animation.ValueAnimator
import android.app.Activity
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.core.content.ContextCompat
import com.flashremind.app.R
import com.flashremind.app.audio.BeepPlayer
import com.flashremind.app.data.Reminder
import com.flashremind.app.util.EdgeToEdge
import com.flashremind.app.util.SafeArea

class ReminderAlertActivity : Activity() {

    private var flashAnimator: ValueAnimator? = null
    private var previewBeepPlayer: BeepPlayer? = null
    private var isPreviewOnly = false

    private val closeReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            finish()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeToEdge.setup(this, darkStatusBar = false, darkNavigationBar = false)
        enableLockScreenWake()
        setContentView(R.layout.layout_alert_overlay)

        SafeArea.apply(
            findViewById(R.id.alert_flash_root),
            baseLeftDp = 20f,
            baseTopDp = 20f,
            baseRightDp = 20f,
            baseBottomDp = 20f
        )

        isPreviewOnly = intent.getBooleanExtra(EXTRA_PREVIEW_ONLY, false)
        val title = intent.getStringExtra(ReminderAlertService.EXTRA_TITLE) ?: getString(R.string.alert_badge)
        val color = intent.getIntExtra(ReminderAlertService.EXTRA_COLOR, Color.RED)
        val timeText = intent.getStringExtra(ReminderAlertService.EXTRA_TIME_TEXT) ?: ""

        val root = findViewById<View>(R.id.alert_flash_root)
        val badgeText = findViewById<TextView>(R.id.alert_badge_text)
        val titleView = findViewById<TextView>(R.id.alert_title_text)
        val timeView = findViewById<TextView>(R.id.alert_time_text)
        val bellIcon = findViewById<ImageView>(R.id.alert_bell_icon)
        val dismissBtn = findViewById<Button>(R.id.btn_dismiss_alert)
        val snoozeBtn = findViewById<Button>(R.id.btn_snooze_alert)

        badgeText.text = if (isPreviewOnly) "PREVIEW FLASH" else getString(R.string.alert_badge)
        badgeText.setTextColor(color)
        titleView.text = title
        timeView.text = timeText
        (bellIcon.background as? GradientDrawable)?.setColor(color)

        flashAnimator = FlashHelper.startColorFlash(root, color)

        if (isPreviewOnly) {
            snoozeBtn.visibility = View.GONE
            dismissBtn.text = "CLOSE PREVIEW"
            val soundType = intent.getStringExtra(ReminderAlertService.EXTRA_SOUND_TYPE)
            val soundUri = intent.getStringExtra(ReminderAlertService.EXTRA_SOUND_URI)
            val vibrate = intent.getBooleanExtra(ReminderAlertService.EXTRA_VIBRATE, false)
            if (soundType != null && soundUri != null) {
                previewBeepPlayer = BeepPlayer(this).apply {
                    start(soundType, soundUri, loop = true, vibrate = vibrate)
                }
            }
            dismissBtn.setOnClickListener { finish() }
        } else {
            dismissBtn.setOnClickListener {
                startService(
                    Intent(this, ReminderAlertService::class.java).apply {
                        action = ReminderAlertService.ACTION_DISMISS
                    }
                )
                finish()
            }
            snoozeBtn.setOnClickListener {
                startService(
                    Intent(this, ReminderAlertService::class.java).apply {
                        action = ReminderAlertService.ACTION_SNOOZE
                    }
                )
                finish()
            }
        }

        ContextCompat.registerReceiver(
            this,
            closeReceiver,
            IntentFilter(ReminderAlertService.ACTION_CLOSE_ALERT_UI),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    private fun enableLockScreenWake() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
            val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            km.requestDismissKeyguard(this, null)
        }
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
    }

    override fun onDestroy() {
        flashAnimator?.cancel()
        flashAnimator = null
        previewBeepPlayer?.stop()
        previewBeepPlayer = null
        try {
            unregisterReceiver(closeReceiver)
        } catch (_: Exception) {
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_PREVIEW_ONLY = "extra_preview_only"

        fun createPreviewIntent(
            context: Context,
            title: String,
            color: Int,
            timeText: String,
            soundType: String? = null,
            soundUri: String? = null,
            vibrate: Boolean = false
        ): Intent {
            return Intent(context, ReminderAlertActivity::class.java).apply {
                putExtra(EXTRA_PREVIEW_ONLY, true)
                putExtra(ReminderAlertService.EXTRA_TITLE, title.ifBlank { "Sample Reminder" })
                putExtra(ReminderAlertService.EXTRA_COLOR, color)
                putExtra(ReminderAlertService.EXTRA_TIME_TEXT, timeText)
                if (soundType != null && soundUri != null) {
                    putExtra(ReminderAlertService.EXTRA_SOUND_TYPE, soundType)
                    putExtra(ReminderAlertService.EXTRA_SOUND_URI, soundUri)
                    putExtra(ReminderAlertService.EXTRA_VIBRATE, vibrate)
                }
            }
        }
    }
}
