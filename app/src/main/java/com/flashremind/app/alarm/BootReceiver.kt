package com.flashremind.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.flashremind.app.data.ReminderDbHelper

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED
        ) {
            val db = ReminderDbHelper.getInstance(context)
            val now = System.currentTimeMillis()
            val pending = db.getEnabledFutureReminders(now)
            for (reminder in pending) {
                ReminderScheduler.schedule(context, reminder)
            }
        }
    }
}
