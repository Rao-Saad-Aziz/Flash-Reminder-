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
import android.provider.Settings
import android.view.View
import android.widget.Button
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class MainActivity : android.app.Activity() {

    private lateinit var db: ReminderDbHelper
    private lateinit var adapter: ReminderAdapter
    private lateinit var recyclerView: RecyclerView
    private lateinit var emptyState: View
    private lateinit var permissionBanner: View
    private lateinit var permissionDesc: TextView
    private lateinit var grantBtn: Button

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            loadReminders()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        db = ReminderDbHelper.getInstance(this)
        recyclerView = findViewById(R.id.reminders_recycler)
        emptyState = findViewById(R.id.empty_state)
        permissionBanner = findViewById(R.id.permission_banner)
        permissionDesc = findViewById(R.id.permission_banner_desc)
        grantBtn = findViewById(R.id.btn_grant_permission)

        findViewById<View>(R.id.btn_add_reminder_card).setOnClickListener {
            startActivity(Intent(this, AddEditReminderActivity::class.java))
        }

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
            onDelete = { reminder -> confirmDelete(reminder) }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter
    }

    override fun onResume() {
        super.onResume()
        updatePermissionBanner()
        loadReminders()
        ContextCompat.registerReceiver(
            this,
            refreshReceiver,
            IntentFilter(ReminderAlertService.ACTION_REMINDER_FIRED),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
    }

    override fun onPause() {
        try {
            unregisterReceiver(refreshReceiver)
        } catch (_: Exception) {
        }
        super.onPause()
    }

    private fun loadReminders() {
        val now = System.currentTimeMillis()
        val list = db.getAllReminders()
        adapter.submitReminders(list, now)
        if (list.isEmpty()) {
            emptyState.visibility = View.VISIBLE
            recyclerView.visibility = View.GONE
        } else {
            emptyState.visibility = View.GONE
            recyclerView.visibility = View.VISIBLE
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
            Toast.makeText(this, "Reminder ON: ${reminder.formattedDateTime()}", Toast.LENGTH_SHORT).show()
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

    private fun updatePermissionBanner() {
        val missingOverlay = Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)
        val missingNotif = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        val missingAlarm = !ReminderScheduler.canScheduleExactAlarms(this)

        when {
            missingOverlay -> {
                permissionBanner.visibility = View.VISIBLE
                permissionDesc.setText(R.string.permission_overlay_desc)
                grantBtn.setOnClickListener {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                        startActivity(
                            Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:$packageName")
                            )
                        )
                    }
                }
            }
            missingNotif -> {
                permissionBanner.visibility = View.VISIBLE
                permissionDesc.setText(R.string.permission_notif_desc)
                grantBtn.setOnClickListener {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), REQ_NOTIF)
                    }
                }
            }
            missingAlarm -> {
                permissionBanner.visibility = View.VISIBLE
                permissionDesc.setText(R.string.permission_alarm_desc)
                grantBtn.setOnClickListener {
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
            else -> {
                permissionBanner.visibility = View.GONE
            }
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        updatePermissionBanner()
    }

    companion object {
        private const val REQ_NOTIF = 401
    }
}
