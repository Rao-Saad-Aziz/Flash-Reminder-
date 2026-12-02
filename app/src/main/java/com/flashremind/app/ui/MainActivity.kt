package com.flashremind.app.ui

import android.Manifest
import android.app.AlertDialog
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.flashremind.app.R
import com.flashremind.app.alarm.ReminderScheduler
import com.flashremind.app.alert.ReminderAlertActivity
import com.flashremind.app.alert.ReminderAlertService
import com.flashremind.app.data.Reminder
import com.flashremind.app.data.ReminderDbHelper
import com.flashremind.app.util.EdgeToEdge
import com.flashremind.app.util.SafeArea
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : android.app.Activity() {

    private lateinit var db: ReminderDbHelper
    private lateinit var adapter: ReminderAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var appbarDate: TextView

    private val mainHandler = Handler(Looper.getMainLooper())
    private val tickRunnable = object : Runnable {
        override fun run() {
            adapter.tick(System.currentTimeMillis())
            mainHandler.postDelayed(this, 1_000L)
        }
    }

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            loadReminders()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeToEdge.setup(this, darkStatusBar = false, darkNavigationBar = true)
        setContentView(R.layout.activity_main)

        SafeArea.apply(
            findViewById(R.id.app_bar),
            baseLeftDp = 20f,
            baseTopDp = 12f,
            baseRightDp = 20f,
            baseBottomDp = 12f,
            applyBottom = false
        )
        SafeArea.apply(
            findViewById(R.id.reminders_recycler),
            baseBottomDp = 24f,
            applyTop = false
        )

        db = ReminderDbHelper.getInstance(this)
        recyclerView = findViewById(R.id.reminders_recycler)
        appbarDate = findViewById(R.id.appbar_date)

        adapter = ReminderAdapter(
            onToggle = { reminder, turnOn -> handleToggle(reminder, turnOn) },
            onClick = { reminder ->
                val intent = Intent(this, AddEditReminderActivity::class.java).apply {
                    putExtra(AddEditReminderActivity.EXTRA_REMINDER_ID, reminder.id)
                }
                startActivity(intent)
            },
            onTest = { reminder ->
                startActivity(
                    ReminderAlertActivity.createPreviewIntent(
                        context = this,
                        title = reminder.title,
                        color = reminder.colorHex,
                        timeText = reminder.formattedTime(),
                        soundType = reminder.soundType,
                        soundUri = reminder.soundUri,
                        vibrate = reminder.vibrate
                    )
                )
            },
            onDelete = { reminder -> confirmDelete(reminder) },
            onAdd = {
                startActivity(Intent(this, AddEditReminderActivity::class.java))
            },
            onGrantPermission = { kind -> handlePermissionAction(kind) }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        updateAppbarDate()
        loadReminders()
        ContextCompat.registerReceiver(
            this,
            refreshReceiver,
            IntentFilter(ReminderAlertService.ACTION_REMINDER_FIRED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        mainHandler.removeCallbacks(tickRunnable)
        mainHandler.post(tickRunnable)
    }

    override fun onPause() {
        mainHandler.removeCallbacks(tickRunnable)
        try {
            unregisterReceiver(refreshReceiver)
        } catch (_: Exception) {
        }
        super.onPause()
    }

    private fun updateAppbarDate() {
        appbarDate.text = SimpleDateFormat("EEE dd", Locale.getDefault())
            .format(Date())
            .uppercase(Locale.getDefault())
    }

    private fun loadReminders() {
        val now = System.currentTimeMillis()
        val list = db.getAllReminders()
        adapter.submitReminders(list, buildHomeState(list, now))
    }

    private fun buildHomeState(reminders: List<Reminder>, now: Long): HomeState {
        val upcoming = reminders
            .filter { it.isUpcoming(now) }
            .sortedBy { it.triggerAtMillis }
        val nextUp = upcoming.firstOrNull()
        val historyCount = reminders.size - upcoming.size

        val hour = Calendar.getInstance().apply { timeInMillis = now }
            .get(Calendar.HOUR_OF_DAY)
        val greeting = when {
            hour < 12 -> "Good morning"
            hour < 17 -> "Good afternoon"
            hour < 22 -> "Good evening"
            else -> "Good night"
        }
        val dateLine = SimpleDateFormat("EEEE, d MMMM", Locale.getDefault())
            .format(Date(now))
            .uppercase(Locale.getDefault())

        val subtitle = when {
            nextUp != null -> {
                val noun = if (upcoming.size == 1) "reminder" else "reminders"
                "${upcoming.size} $noun queued. Your next flash will appear on top of any app."
            }
            reminders.isNotEmpty() -> "You’re all caught up. Your reminder history is saved below."
            else -> "Your day is clear. Add your first reminder to get started."
        }

        return HomeState(
            greeting = greeting,
            dateLine = dateLine,
            subtitle = subtitle,
            activeCount = upcoming.size,
            historyCount = historyCount,
            nextUp = nextUp,
            permission = buildPermissionBanner(),
            nowMillis = now
        )
    }

    private fun buildPermissionBanner(): PermissionBanner? {
        val missingOverlay =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)
        val missingNotification =
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
        val missingExactAlarm = !ReminderScheduler.canScheduleExactAlarms(this)

        return when {
            missingOverlay -> PermissionBanner(
                PermissionKind.OVERLAY,
                getString(R.string.perm_overlay_title),
                getString(R.string.permission_overlay_desc)
            )
            missingNotification -> PermissionBanner(
                PermissionKind.NOTIFICATIONS,
                getString(R.string.perm_notif_title),
                getString(R.string.permission_notif_desc)
            )
            missingExactAlarm -> PermissionBanner(
                PermissionKind.EXACT_ALARM,
                getString(R.string.perm_alarm_title),
                getString(R.string.permission_alarm_desc)
            )
            else -> null
        }
    }

    private fun handlePermissionAction(kind: PermissionKind) {
        when (kind) {
            PermissionKind.OVERLAY -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                }
            }
            PermissionKind.NOTIFICATIONS -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    requestPermissions(
                        arrayOf(Manifest.permission.POST_NOTIFICATIONS),
                        REQ_NOTIFICATION
                    )
                }
            }
            PermissionKind.EXACT_ALARM -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    startActivity(
                        Intent(
                            Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                            Uri.parse("package:$packageName")
                        )
                    )
                }
            }
        }
    }

    private fun handleToggle(reminder: Reminder, turnOn: Boolean) {
        if (!turnOn) {
            ReminderScheduler.cancel(this, reminder.id)
            db.setReminderEnabled(reminder.id, false)
            loadReminders()
            Toast.makeText(this, "Reminder turned OFF", Toast.LENGTH_SHORT).show()
            return
        }

        val now = System.currentTimeMillis()
        if (reminder.triggerAtMillis > now) {
            db.setReminderEnabled(reminder.id, true)
            ReminderScheduler.schedule(this, reminder.copy(isEnabled = true))
            loadReminders()
            Toast.makeText(
                this,
                "Reminder ON: ${reminder.formattedDateTime()}",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        // History item whose time already passed: offer 1-tap reschedule options
        val nextAt = reminder.nextOccurrenceMillis(now)
        val nextText = SimpleDateFormat("EEE, hh:mm a", Locale.getDefault()).format(Date(nextAt))

        AlertDialog.Builder(this)
            .setTitle("Turn On \"${reminder.title}\"?")
            .setMessage("Previous time passed. Choose when to remind again:")
            .setPositiveButton("Next ($nextText)") { _, _ ->
                val updated = reminder.copy(triggerAtMillis = nextAt, isEnabled = true)
                db.updateReminder(updated)
                ReminderScheduler.schedule(this, updated)
                loadReminders()
                Toast.makeText(this, "Scheduled for $nextText", Toast.LENGTH_SHORT).show()
            }
            .setNeutralButton("In 15 min") { _, _ ->
                val in15 = System.currentTimeMillis() + 15 * 60_000L
                val cal = Calendar.getInstance().apply { timeInMillis = in15 }
                val updated = reminder.copy(
                    triggerAtMillis = in15,
                    hour = cal.get(Calendar.HOUR_OF_DAY),
                    minute = cal.get(Calendar.MINUTE),
                    isEnabled = true
                )
                db.updateReminder(updated)
                ReminderScheduler.schedule(this, updated)
                loadReminders()
                Toast.makeText(this, "Scheduled in 15 minutes", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Pick Date/Time") { _, _ ->
                loadReminders()
                val intent = Intent(this, AddEditReminderActivity::class.java).apply {
                    putExtra(AddEditReminderActivity.EXTRA_REMINDER_ID, reminder.id)
                }
                startActivity(intent)
            }
            .setOnCancelListener { loadReminders() }
            .show()
    }

    private fun confirmDelete(reminder: Reminder) {
        AlertDialog.Builder(this)
            .setTitle("Delete Reminder?")
            .setMessage("Remove \"${reminder.title}\" from your list?")
            .setPositiveButton("Delete") { _, _ ->
                ReminderScheduler.cancel(this, reminder.id)
                db.deleteReminder(reminder.id)
                loadReminders()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        loadReminders()
    }

    override fun onDestroy() {
        mainHandler.removeCallbacks(tickRunnable)
        super.onDestroy()
    }

    companion object {
        private const val REQ_NOTIFICATION = 401
    }
}
