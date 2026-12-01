package com.flashremind.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import androidx.core.content.ContextCompat
import com.flashremind.app.alert.ReminderAlertService
import com.flashremind.app.data.ReminderDbHelper

class ReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra(ReminderScheduler.EXTRA_REMINDER_ID, -1L)
        if (reminderId <= 0L) return

        val pm = context.getSystemService(Context.POWER_SERVICE) as PowerManager
        val wakeLock = pm.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "FlashRemind::AlarmWakeLock"
        )
        wakeLock.acquire(10_000L)

        try {
            val db = ReminderDbHelper.getInstance(context)
            val reminder = db.getReminder(reminderId) ?: return
            db.markTriggered(reminderId, System.currentTimeMillis())

            val serviceIntent = Intent(context, ReminderAlertService::class.java).apply {
                action = ReminderAlertService.ACTION_START_ALERT
                putExtra(ReminderAlertService.EXTRA_REMINDER_ID, reminder.id)
                putExtra(ReminderAlertService.EXTRA_TITLE, reminder.title)
                putExtra(ReminderAlertService.EXTRA_COLOR, reminder.colorHex)
                putExtra(ReminderAlertService.EXTRA_SOUND_TYPE, reminder.soundType)
                putExtra(ReminderAlertService.EXTRA_SOUND_URI, reminder.soundUri)
                putExtra(ReminderAlertService.EXTRA_SOUND_LABEL, reminder.soundLabel)
                putExtra(ReminderAlertService.EXTRA_VIBRATE, reminder.vibrate)
                putExtra(ReminderAlertService.EXTRA_TIME_TEXT, reminder.formattedTime())
            }
            ContextCompat.startForegroundService(context, serviceIntent)
        } finally {
            if (wakeLock.isHeld) {
                wakeLock.release()
            }
        }
    }
}
