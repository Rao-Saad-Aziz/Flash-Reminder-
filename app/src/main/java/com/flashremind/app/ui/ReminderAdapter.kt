package com.flashremind.app.ui

import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.Switch
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.flashremind.app.R
import com.flashremind.app.data.Reminder

sealed class ReminderListItem {
    data class Header(val title: String) : ReminderListItem()
    data class Entry(val reminder: Reminder, val isUpcoming: Boolean) : ReminderListItem()
}

class ReminderAdapter(
    private val onToggle: (Reminder, Boolean) -> Unit,
    private val onClick: (Reminder) -> Unit,
    private val onTest: (Reminder) -> Unit,
    private val onDelete: (Reminder) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<ReminderListItem>()

    fun submitReminders(allReminders: List<Reminder>, nowMillis: Long = System.currentTimeMillis()) {
        items.clear()
        val upcoming = allReminders
            .filter { it.isUpcoming(nowMillis) }
            .sortedBy { it.triggerAtMillis }
        val history = allReminders
            .filter { !it.isUpcoming(nowMillis) }
            .sortedByDescending { maxOf(it.lastTriggeredMillis, it.triggerAtMillis, it.createdAtMillis) }

        if (upcoming.isNotEmpty()) {
            items.add(ReminderListItem.Header("Upcoming (${upcoming.size})"))
            upcoming.forEach { items.add(ReminderListItem.Entry(it, isUpcoming = true)) }
        }
        if (history.isNotEmpty()) {
            items.add(ReminderListItem.Header("Previously Set / History (${history.size})"))
            history.forEach { items.add(ReminderListItem.Entry(it, isUpcoming = false)) }
        }
        notifyDataSetChanged()
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is ReminderListItem.Header -> TYPE_HEADER
            is ReminderListItem.Entry -> TYPE_ENTRY
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_HEADER) {
            val view = inflater.inflate(R.layout.item_section_header, parent, false)
            HeaderVH(view)
        } else {
            val view = inflater.inflate(R.layout.item_reminder, parent, false)
            EntryVH(view)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is ReminderListItem.Header -> (holder as HeaderVH).bind(item)
            is ReminderListItem.Entry -> (holder as EntryVH).bind(item)
        }
    }

    override fun getItemCount(): Int = items.size

    private class HeaderVH(view: View) : RecyclerView.ViewHolder(view) {
        private val titleView: TextView = view.findViewById(R.id.section_header_title)
        fun bind(header: ReminderListItem.Header) {
            titleView.text = header.title
        }
    }

    private inner class EntryVH(view: View) : RecyclerView.ViewHolder(view) {
        private val colorPill: View = view.findViewById(R.id.item_color_dot)
        private val titleText: TextView = view.findViewById(R.id.item_title)
        private val dateTimeText: TextView = view.findViewById(R.id.item_datetime)
        private val soundText: TextView = view.findViewById(R.id.item_sound)
        private val testBtn: ImageButton = view.findViewById(R.id.btn_test_reminder)
        private val deleteBtn: ImageButton = view.findViewById(R.id.btn_delete_reminder)
        private val switchView: Switch = view.findViewById(R.id.switch_reminder)

        fun bind(entry: ReminderListItem.Entry) {
            val reminder = entry.reminder
            val ctx = itemView.context

            (colorPill.background.mutate() as? GradientDrawable)?.setColor(reminder.colorHex)
            titleText.text = reminder.title
            titleText.alpha = if (entry.isUpcoming) 1.0f else 0.78f

            dateTimeText.text = if (entry.isUpcoming) {
                reminder.formattedDateTime()
            } else {
                "Previous: ${reminder.formattedDateTime()}"
            }
            dateTimeText.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (entry.isUpcoming) R.color.accent_blue else R.color.text_secondary
                )
            )
            soundText.text = "Beep: ${reminder.soundLabel}"

            switchView.setOnCheckedChangeListener(null)
            switchView.isChecked = entry.isUpcoming
            switchView.setOnCheckedChangeListener { _, isChecked ->
                onToggle(reminder, isChecked)
            }

            itemView.setOnClickListener { onClick(reminder) }
            testBtn.setOnClickListener { onTest(reminder) }
            deleteBtn.setOnClickListener { onDelete(reminder) }
        }
    }

    companion object {
        private const val TYPE_HEADER = 0
        private const val TYPE_ENTRY = 1
    }
}
