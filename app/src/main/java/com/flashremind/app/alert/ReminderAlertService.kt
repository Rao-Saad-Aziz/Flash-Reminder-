package com.flashremind.app.alert

import android.animation.ValueAnimator
import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.flashremind.app.R
import com.flashremind.app.alarm.ReminderScheduler
import com.flashremind.app.audio.BeepPlayer
import com.flashremind.app.data.Reminder
import com.flashremind.app.data.ReminderDbHelper
import com.flashremind.app.util.SafeArea
import java.util.Calendar

class ReminderAlertService : Service() {

    private val handler = Handler(Looper.getMainLooper())
    private var beepPlayer: BeepPlayer? = null
    private var overlayView: View? = null
    private var flashAnimator: ValueAnimator? = null
    private var currentReminderId: Long = -1L

    private val autoTimeoutRunnable = Runnable {
        stopAlertAndFinish()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        beepPlayer = BeepPlayer(this)
        ensureNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_DISMISS -> {
                stopAlertAndFinish()
                return START_NOT_STICKY
            }
            ACTION_SNOOZE -> {
                snoozeCurrentReminder()
                stopAlertAndFinish()
                return START_NOT_STICKY
            }
            ACTION_START_ALERT -> {
                val reminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
                val title = intent.getStringExtra(EXTRA_TITLE) ?: getString(R.string.alert_badge)
                val color = intent.getIntExtra(EXTRA_COLOR, Color.RED)
                val soundType = intent.getStringExtra(EXTRA_SOUND_TYPE) ?: Reminder.SOUND_TYPE_BUILTIN
                val soundUri = intent.getStringExtra(EXTRA_SOUND_URI) ?: Reminder.DEFAULT_SOUND_KEY
                val vibrate = intent.getBooleanExtra(EXTRA_VIBRATE, true)
                val timeText = intent.getStringExtra(EXTRA_TIME_TEXT) ?: ""

                currentReminderId = reminderId

                val notification = buildAlarmNotification(reminderId, title, color, timeText)
                val fgType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                } else {
                    0
                }
                ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgType)

                // Notify Home screen to move reminder into history
                sendBroadcast(Intent(ACTION_REMINDER_FIRED).setPackage(packageName))

                // Start looping sound & vibration
                beepPlayer?.start(soundType, soundUri, loop = true, vibrate = vibrate)

                // Show on top of every app via System Overlay if permitted
                val canOverlay = Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(this)
                if (canOverlay) {
                    showOverlay(title, timeText, color)
                }

                // Also open full-screen lock-screen Activity if screen is locked/off or overlay permission missing
                val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                val screenOff = !pm.isInteractive
                if (!canOverlay || km.isKeyguardLocked || screenOff) {
                    val activityIntent = buildAlertActivityIntent(reminderId, title, color, timeText)
                    try {
                        startActivity(activityIntent)
                    } catch (_: Exception) {
                    }
                }

                // Auto-stop after 2 minutes to save battery if unattended
                handler.removeCallbacks(autoTimeoutRunnable)
                handler.postDelayed(autoTimeoutRunnable, AUTO_TIMEOUT_MS)
            }
        }
        return START_NOT_STICKY
    }

    private fun showOverlay(title: String, timeText: String, color: Int) {
        removeOverlay()

        val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        val themedContext = ContextThemeWrapper(this, R.style.AlertTheme)
        val view = LayoutInflater.from(themedContext).inflate(R.layout.layout_alert_overlay, null)

        SafeArea.apply(
            view.findViewById(R.id.alert_flash_root),
            baseLeftDp = 20f,
            baseTopDp = 20f,
            baseRightDp = 20f,
            baseBottomDp = 20f
        )

        val root = view.findViewById<View>(R.id.alert_flash_root)
        val badgeText = view.findViewById<TextView>(R.id.alert_badge_text)
        val titleText = view.findViewById<TextView>(R.id.alert_title_text)
        val timeView = view.findViewById<TextView>(R.id.alert_time_text)
        val bellIcon = view.findViewById<ImageView>(R.id.alert_bell_icon)
        val dismissBtn = view.findViewById<Button>(R.id.btn_dismiss_alert)
        val snoozeBtn = view.findViewById<Button>(R.id.btn_snooze_alert)

        titleText.text = title
        timeView.text = timeText
        badgeText.setTextColor(color)
        (bellIcon.background as? GradientDrawable)?.setColor(color)

        dismissBtn.setOnClickListener { stopAlertAndFinish() }
        snoozeBtn.setOnClickListener {
            snoozeCurrentReminder()
            stopAlertAndFinish()
        }

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        @Suppress("DEPRECATION")
        val flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
            WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
            WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            windowType,
            flags,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.CENTER
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }

        try {
            windowManager.addView(view, params)
            overlayView = view
            flashAnimator = FlashHelper.startColorFlash(root, color)
        } catch (_: Exception) {
            overlayView = null
        }
    }

    private fun removeOverlay() {
        flashAnimator?.cancel()
        flashAnimator = null
        overlayView?.let { view ->
            try {
                val windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
                windowManager.removeView(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
    }

    private fun snoozeCurrentReminder() {
        if (currentReminderId <= 0L) return
        val db = ReminderDbHelper.getInstance(this)
        val existing = db.getReminder(currentReminderId) ?: return
        val snoozeAt = System.currentTimeMillis() + 5 * 60_000L
        val cal = Calendar.getInstance().apply { timeInMillis = snoozeAt }
        val updated = existing.copy(
            triggerAtMillis = snoozeAt,
            hour = cal.get(Calendar.HOUR_OF_DAY),
            minute = cal.get(Calendar.MINUTE),
            isEnabled = true
        )
        db.updateReminder(updated)
        ReminderScheduler.schedule(this, updated)
        sendBroadcast(Intent(ACTION_REMINDER_FIRED).setPackage(packageName))
    }

    private fun stopAlertAndFinish() {
        handler.removeCallbacks(autoTimeoutRunnable)
        beepPlayer?.stop()
        removeOverlay()
        sendBroadcast(Intent(ACTION_CLOSE_ALERT_UI).setPackage(packageName))
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        handler.removeCallbacks(autoTimeoutRunnable)
        beepPlayer?.stop()
        beepPlayer = null
        removeOverlay()
        super.onDestroy()
    }

    private fun buildAlertActivityIntent(
        reminderId: Long,
        title: String,
        color: Int,
        timeText: String
    ): Intent {
        return Intent(this, ReminderAlertActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_REMINDER_ID, reminderId)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_COLOR, color)
            putExtra(EXTRA_TIME_TEXT, timeText)
        }
    }

    private fun buildAlarmNotification(
        reminderId: Long,
        title: String,
        color: Int,
        timeText: String
    ): Notification {
        val fullScreenIntent = PendingIntent.getActivity(
            this,
            1001,
            buildAlertActivityIntent(reminderId, title, color, timeText),
            pendingFlags()
        )

        val dismissIntent = PendingIntent.getService(
            this,
            1002,
            Intent(this, ReminderAlertService::class.java).apply { action = ACTION_DISMISS },
            pendingFlags()
        )

        val snoozeIntent = PendingIntent.getService(
            this,
            1003,
            Intent(this, ReminderAlertService::class.java).apply { action = ACTION_SNOOZE },
            pendingFlags()
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_bell)
            .setContentTitle(title)
            .setContentText(if (timeText.isNotEmpty()) "Reminder • $timeText" else "Reminder active")
            .setColor(color)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setFullScreenIntent(fullScreenIntent, true)
            .addAction(0, getString(R.string.dismiss_btn), dismissIntent)
            .addAction(0, getString(R.string.snooze_btn), snoozeIntent)
            .build()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val existing = nm.getNotificationChannel(CHANNEL_ID)
            if (existing == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    getString(R.string.notif_channel_name),
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = getString(R.string.notif_channel_desc)
                    setSound(null, null) // Sound handled by BeepPlayer on USAGE_ALARM
                    enableVibration(false)
                    lockscreenVisibility = Notification.VISIBILITY_PUBLIC
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    private fun pendingFlags(): Int {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        } else {
            PendingIntent.FLAG_UPDATE_CURRENT
        }
    }

    companion object {
        const val ACTION_START_ALERT = "com.flashremind.app.ACTION_START_ALERT"
        const val ACTION_DISMISS = "com.flashremind.app.ACTION_DISMISS"
        const val ACTION_SNOOZE = "com.flashremind.app.ACTION_SNOOZE"
        const val ACTION_CLOSE_ALERT_UI = "com.flashremind.app.ACTION_CLOSE_ALERT_UI"
        const val ACTION_REMINDER_FIRED = "com.flashremind.app.ACTION_REMINDER_FIRED"

        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_COLOR = "extra_color"
        const val EXTRA_SOUND_TYPE = "extra_sound_type"
        const val EXTRA_SOUND_URI = "extra_sound_uri"
        const val EXTRA_SOUND_LABEL = "extra_sound_label"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_TIME_TEXT = "extra_time_text"

        private const val CHANNEL_ID = "flash_remind_alarm_v1"
        private const val NOTIFICATION_ID = 7701
        private const val AUTO_TIMEOUT_MS = 120_000L
    }
}
