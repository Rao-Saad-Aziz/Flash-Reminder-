package com.flashremind.app.ui

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import com.flashremind.app.R
import com.flashremind.app.alarm.ReminderScheduler
import com.flashremind.app.alert.ReminderAlertActivity
import com.flashremind.app.audio.BeepPlayer
import com.flashremind.app.data.Reminder
import com.flashremind.app.data.ReminderDbHelper
import com.flashremind.app.util.EdgeToEdge
import com.flashremind.app.util.SafeArea
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AddEditReminderActivity : Activity() {

    private lateinit var db: ReminderDbHelper
    private lateinit var previewPlayer: BeepPlayer

    private lateinit var nameInput: EditText
    private lateinit var timeText: TextView
    private lateinit var dateText: TextView
    private lateinit var soundText: TextView
    private lateinit var vibrateSwitch: Switch
    private lateinit var colorRow1: LinearLayout
    private lateinit var colorRow2: LinearLayout
    private lateinit var previewTitle: TextView
    private lateinit var previewTime: TextView
    private lateinit var previewDot: View
    private lateinit var previewAccent: View

    private var editingReminderId: Long = -1L
    private var selectedCal: Calendar = Calendar.getInstance().apply {
        add(Calendar.MINUTE, 10)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }
    private var selectedColor: Int = Reminder.FLASH_COLORS.first().colorHex
    private var selectedSoundType: String = Reminder.SOUND_TYPE_BUILTIN
    private var selectedSoundUri: String = Reminder.DEFAULT_SOUND_KEY
    private var selectedSoundLabel: String = "Classic Beep"
    private var isPreviewPlaying = false

    private val colorSwatches = mutableListOf<Pair<Int, TextView>>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        EdgeToEdge.setup(this, darkStatusBar = false, darkNavigationBar = true)
        setContentView(R.layout.activity_add_edit_reminder)

        SafeArea.apply(
            findViewById(R.id.form_top_bar),
            baseLeftDp = 10f,
            baseTopDp = 12f,
            baseRightDp = 18f,
            baseBottomDp = 12f,
            applyBottom = false
        )
        SafeArea.apply(
            findViewById(R.id.save_bar),
            baseLeftDp = 16f,
            baseTopDp = 14f,
            baseRightDp = 16f,
            baseBottomDp = 16f,
            applyTop = false,
            includeIme = true
        )

        db = ReminderDbHelper.getInstance(this)
        previewPlayer = BeepPlayer(this)

        nameInput = findViewById(R.id.input_reminder_name)
        timeText = findViewById(R.id.text_selected_time)
        dateText = findViewById(R.id.text_selected_date)
        soundText = findViewById(R.id.text_selected_sound)
        vibrateSwitch = findViewById(R.id.switch_vibrate)
        colorRow1 = findViewById(R.id.color_row_1)
        colorRow2 = findViewById(R.id.color_row_2)
        previewTitle = findViewById(R.id.form_preview_title)
        previewTime = findViewById(R.id.form_preview_time)
        previewDot = findViewById(R.id.form_preview_dot)
        previewAccent = findViewById(R.id.form_preview_accent)

        findViewById<ImageButton>(R.id.btn_back).setOnClickListener { finish() }

        editingReminderId = intent.getLongExtra(EXTRA_REMINDER_ID, -1L)
        if (editingReminderId > 0L) {
            db.getReminder(editingReminderId)?.let { existing ->
                findViewById<TextView>(R.id.form_screen_title).setText(R.string.edit_reminder)
                nameInput.setText(existing.title)
                selectedColor = existing.colorHex
                selectedSoundType = existing.soundType
                selectedSoundUri = existing.soundUri
                selectedSoundLabel = existing.soundLabel
                vibrateSwitch.isChecked = existing.vibrate

                val now = System.currentTimeMillis()
                selectedCal.timeInMillis = if (existing.triggerAtMillis > now) {
                    existing.triggerAtMillis
                } else {
                    existing.nextOccurrenceMillis(now)
                }
            }
        }

        previewTitle.text = nameInput.text.toString().trim()
            .ifEmpty { getString(R.string.preview_default_title) }
        nameInput.doAfterTextChanged { editable ->
            previewTitle.text = editable?.toString()?.trim()
                .orEmpty()
                .ifEmpty { getString(R.string.preview_default_title) }
        }

        setupQuickChips()
        setupPickers()
        buildColorPalette()
        setupSoundControls()

        findViewById<TextView>(R.id.btn_preview_flash).setOnClickListener {
            stopSoundPreview()
            startActivity(
                ReminderAlertActivity.createPreviewIntent(
                    context = this,
                    title = nameInput.text.toString().trim(),
                    color = selectedColor,
                    timeText = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(selectedCal.time)
                )
            )
        }

        findViewById<Button>(R.id.btn_save_reminder).setOnClickListener { saveReminder() }

        refreshDateTimeViews()
        soundText.text = selectedSoundLabel
    }

    private fun setupQuickChips() {
        findViewById<TextView>(R.id.chip_10m).setOnClickListener {
            selectedCal = Calendar.getInstance().apply {
                add(Calendar.MINUTE, 10)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            refreshDateTimeViews()
        }

        findViewById<TextView>(R.id.chip_today).setOnClickListener {
            val today = Calendar.getInstance()
            selectedCal.set(Calendar.YEAR, today.get(Calendar.YEAR))
            selectedCal.set(Calendar.MONTH, today.get(Calendar.MONTH))
            selectedCal.set(Calendar.DAY_OF_MONTH, today.get(Calendar.DAY_OF_MONTH))
            refreshDateTimeViews()
        }

        findViewById<TextView>(R.id.chip_tomorrow).setOnClickListener {
            val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
            selectedCal.set(Calendar.YEAR, tomorrow.get(Calendar.YEAR))
            selectedCal.set(Calendar.MONTH, tomorrow.get(Calendar.MONTH))
            selectedCal.set(Calendar.DAY_OF_MONTH, tomorrow.get(Calendar.DAY_OF_MONTH))
            refreshDateTimeViews()
        }
    }

    private fun setupPickers() {
        findViewById<View>(R.id.btn_pick_time).setOnClickListener {
            TimePickerDialog(
                this,
                { _, hourOfDay, minute ->
                    selectedCal.set(Calendar.HOUR_OF_DAY, hourOfDay)
                    selectedCal.set(Calendar.MINUTE, minute)
                    selectedCal.set(Calendar.SECOND, 0)
                    selectedCal.set(Calendar.MILLISECOND, 0)
                    refreshDateTimeViews()
                },
                selectedCal.get(Calendar.HOUR_OF_DAY),
                selectedCal.get(Calendar.MINUTE),
                false
            ).show()
        }

        findViewById<View>(R.id.btn_pick_date).setOnClickListener {
            val dlg = DatePickerDialog(
                this,
                { _, year, month, dayOfMonth ->
                    selectedCal.set(Calendar.YEAR, year)
                    selectedCal.set(Calendar.MONTH, month)
                    selectedCal.set(Calendar.DAY_OF_MONTH, dayOfMonth)
                    refreshDateTimeViews()
                },
                selectedCal.get(Calendar.YEAR),
                selectedCal.get(Calendar.MONTH),
                selectedCal.get(Calendar.DAY_OF_MONTH)
            )
            dlg.datePicker.minDate = System.currentTimeMillis() - 60_000L
            dlg.show()
        }
    }

    private fun buildColorPalette() {
        colorRow1.removeAllViews()
        colorRow2.removeAllViews()
        colorSwatches.clear()

        val density = resources.displayMetrics.density
        val sizePx = (44 * density).toInt()
        val marginPx = (8 * density).toInt()

        Reminder.FLASH_COLORS.forEachIndexed { index, option ->
            val swatch = TextView(this).apply {
                layoutParams = LinearLayout.LayoutParams(sizePx, sizePx).apply {
                    setMargins(marginPx, 0, marginPx, 0)
                }
                gravity = Gravity.CENTER
                textColorCompat(Color.WHITE)
                textSize = 18f
                setTypeface(null, Typeface.BOLD)
                contentDescription = option.name
                setOnClickListener {
                    selectedColor = option.colorHex
                    updateColorSelection()
                }
            }
            colorSwatches.add(option.colorHex to swatch)
            if (index < 4) {
                colorRow1.addView(swatch)
            } else {
                colorRow2.addView(swatch)
            }
        }
        updateColorSelection()
    }

    private fun TextView.textColorCompat(color: Int) {
        setTextColor(color)
    }

    private fun updateColorSelection() {
        val density = resources.displayMetrics.density
        val strokeSelected = (3 * density).toInt()
        colorSwatches.forEach { (color, view) ->
            val isSelected = color == selectedColor
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                if (isSelected) {
                    setStroke(strokeSelected, Color.parseColor("#2563EB"))
                }
            }
            view.background = bg
            view.text = if (isSelected) "✓" else ""
        }

        previewDot.backgroundTintList = ColorStateList.valueOf(selectedColor)
        previewAccent.backgroundTintList = ColorStateList.valueOf(selectedColor)
    }

    private fun setupSoundControls() {
        findViewById<ImageButton>(R.id.btn_preview_sound).setOnClickListener {
            if (isPreviewPlaying) {
                stopSoundPreview()
            } else {
                isPreviewPlaying = true
                previewPlayer.start(selectedSoundType, selectedSoundUri, loop = false, vibrate = false)
            }
        }

        findViewById<TextView>(R.id.btn_choose_sound).setOnClickListener {
            openSoundPickerDialog()
        }
    }

    private fun openSoundPickerDialog() {
        stopSoundPreview()
        val builtIns = Reminder.BUILTIN_BEEPS
        val labels = builtIns.map { "${it.name} — ${it.description}" }.toMutableList()
        labels.add("Phone System Sounds (Alarm / Notification)...")
        labels.add("Choose Audio File from Phone (MP3 / WAV)...")

        var tempType = selectedSoundType
        var tempUri = selectedSoundUri
        var tempLabel = selectedSoundLabel
        val checkedIdx = builtIns.indexOfFirst {
            selectedSoundType == Reminder.SOUND_TYPE_BUILTIN && it.key == selectedSoundUri
        }

        AlertDialog.Builder(this)
            .setTitle("Select Beep / Sound")
            .setSingleChoiceItems(labels.toTypedArray(), checkedIdx) { dialog, which ->
                when {
                    which < builtIns.size -> {
                        val chosen = builtIns[which]
                        tempType = Reminder.SOUND_TYPE_BUILTIN
                        tempUri = chosen.key
                        tempLabel = chosen.name
                        previewPlayer.start(tempType, tempUri, loop = false, vibrate = false)
                    }
                    which == builtIns.size -> {
                        stopSoundPreview()
                        dialog.dismiss()
                        launchSystemRingtonePicker()
                    }
                    else -> {
                        stopSoundPreview()
                        dialog.dismiss()
                        launchAudioFilePicker()
                    }
                }
            }
            .setPositiveButton("Use Sound") { _, _ ->
                stopSoundPreview()
                selectedSoundType = tempType
                selectedSoundUri = tempUri
                selectedSoundLabel = tempLabel
                soundText.text = selectedSoundLabel
            }
            .setNegativeButton("Cancel") { _, _ ->
                stopSoundPreview()
            }
            .setOnDismissListener { stopSoundPreview() }
            .show()
    }

    private fun launchSystemRingtonePicker() {
        val intent = Intent(RingtoneManager.ACTION_RINGTONE_PICKER).apply {
            putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALL)
            putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Reminder Beep / Tone")
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
            putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, true)
            if (selectedSoundType == Reminder.SOUND_TYPE_SYSTEM) {
                putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(selectedSoundUri))
            }
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQ_SYSTEM_RINGTONE)
    }

    private fun launchAudioFilePicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "audio/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQ_AUDIO_FILE)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return

        when (requestCode) {
            REQ_SYSTEM_RINGTONE -> {
                val uri: Uri? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI)
                }
                if (uri != null) {
                    val ringtone = RingtoneManager.getRingtone(this, uri)
                    selectedSoundType = Reminder.SOUND_TYPE_SYSTEM
                    selectedSoundUri = uri.toString()
                    selectedSoundLabel = ringtone?.getTitle(this) ?: "System Sound"
                    soundText.text = selectedSoundLabel
                }
            }
            REQ_AUDIO_FILE -> {
                val uri = data.data ?: return
                try {
                    contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                } catch (_: Exception) {
                }
                selectedSoundType = Reminder.SOUND_TYPE_CUSTOM
                selectedSoundUri = uri.toString()
                selectedSoundLabel = resolveDisplayName(uri)
                soundText.text = selectedSoundLabel
            }
        }
    }

    private fun resolveDisplayName(uri: Uri): String {
        contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) {
                    return cursor.getString(idx) ?: "Custom Audio"
                }
            }
        }
        return uri.lastPathSegment ?: "Custom Audio"
    }

    private fun refreshDateTimeViews() {
        timeText.text = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(selectedCal.time)

        val today = Calendar.getInstance()
        val tomorrow = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, 1) }
        dateText.text = when {
            isSameDay(selectedCal, today) -> "Today"
            isSameDay(selectedCal, tomorrow) -> "Tomorrow"
            else -> SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(selectedCal.time)
        }
        previewTime.text = "${dateText.text} • ${timeText.text}"
    }

    private fun saveReminder() {
        val title = nameInput.text.toString().trim()
        if (title.isEmpty()) {
            nameInput.error = "Please enter a reminder name"
            nameInput.requestFocus()
            return
        }

        val now = System.currentTimeMillis()
        if (selectedCal.timeInMillis <= now) {
            AlertDialog.Builder(this)
                .setTitle("Time has already passed")
                .setMessage("Schedule this reminder for tomorrow at ${timeText.text}?")
                .setPositiveButton("Yes, Tomorrow") { _, _ ->
                    selectedCal.add(Calendar.DAY_OF_YEAR, 1)
                    refreshDateTimeViews()
                    commitSave(title)
                }
                .setNegativeButton("Change Time", null)
                .show()
            return
        }

        commitSave(title)
    }

    private fun commitSave(title: String) {
        val reminder = Reminder(
            id = if (editingReminderId > 0L) editingReminderId else 0L,
            title = title,
            triggerAtMillis = selectedCal.timeInMillis,
            hour = selectedCal.get(Calendar.HOUR_OF_DAY),
            minute = selectedCal.get(Calendar.MINUTE),
            colorHex = selectedColor,
            soundType = selectedSoundType,
            soundUri = selectedSoundUri,
            soundLabel = selectedSoundLabel,
            isEnabled = true,
            vibrate = vibrateSwitch.isChecked
        )

        val savedId = if (editingReminderId > 0L) {
            db.updateReminder(reminder)
            editingReminderId
        } else {
            db.insertReminder(reminder)
        }

        val scheduled = reminder.copy(id = savedId)
        ReminderScheduler.schedule(this, scheduled)
        Toast.makeText(this, "Reminder set for ${scheduled.formattedDateTime()}", Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun stopSoundPreview() {
        isPreviewPlaying = false
        previewPlayer.stop()
    }

    override fun onPause() {
        stopSoundPreview()
        super.onPause()
    }

    override fun onDestroy() {
        stopSoundPreview()
        super.onDestroy()
    }

    private fun isSameDay(a: Calendar, b: Calendar): Boolean {
        return a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
            a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    }

    companion object {
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        private const val REQ_SYSTEM_RINGTONE = 501
        private const val REQ_AUDIO_FILE = 502
    }
}
