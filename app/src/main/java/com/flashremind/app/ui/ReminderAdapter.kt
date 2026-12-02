package com.flashremind.app.ui

import android.animation.ValueAnimator
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageButton
import android.widget.Switch
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.flashremind.app.R
import com.flashremind.app.data.Reminder
import com.flashremind.app.util.TimeText

enum class PermissionKind { OVERLAY, NOTIFICATIONS, EXACT_ALARM }

data class PermissionBanner(
    val kind: PermissionKind,
    val title: String,
    val message: String
)

data class HomeState(
    val greeting: String,
    val dateLine: String,
    val subtitle: String,
    val activeCount: Int,
    val historyCount: Int,
    val nextUp: Reminder?,
    val permission: PermissionBanner?,
    val nowMillis: Long
)

sealed class ReminderListItem {
    data class HomeHeader(val state: HomeState) : ReminderListItem()
    data class Header(
        val title: String,
        val count: Int,
        val upcoming: Boolean
    ) : ReminderListItem()

    data class Entry(val reminder: Reminder, val isUpcoming: Boolean) : ReminderListItem()
    object Empty : ReminderListItem()
}

class ReminderAdapter(
    private val onToggle: (Reminder, Boolean) -> Unit,
    private val onClick: (Reminder) -> Unit,
    private val onTest: (Reminder) -> Unit,
    private val onDelete: (Reminder) -> Unit,
    private val onAdd: () -> Unit,
    private val onGrantPermission: (PermissionKind) -> Unit
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = mutableListOf<ReminderListItem>()
    private var headerHolder: HomeHeaderVH? = null
    private val entryHolders = mutableSetOf<EntryVH>()

    fun submitReminders(allReminders: List<Reminder>, state: HomeState) {
        headerHolder?.release()
        headerHolder = null
        entryHolders.forEach { it.release() }
        entryHolders.clear()
        items.clear()

        items.add(ReminderListItem.HomeHeader(state))

        val upcoming = allReminders
            .filter { it.isUpcoming(state.nowMillis) }
            .sortedBy { it.triggerAtMillis }
        val history = allReminders
            .filter { !it.isUpcoming(state.nowMillis) }
            .sortedByDescending {
                maxOf(it.lastTriggeredMillis, it.triggerAtMillis, it.createdAtMillis)
            }

        if (upcoming.isNotEmpty()) {
            items.add(ReminderListItem.Header("Upcoming", upcoming.size, true))
            upcoming.forEach { items.add(ReminderListItem.Entry(it, isUpcoming = true)) }
        }
        if (history.isNotEmpty()) {
            items.add(ReminderListItem.Header("History", history.size, false))
            history.forEach { items.add(ReminderListItem.Entry(it, isUpcoming = false)) }
        }
        if (allReminders.isEmpty()) {
            items.add(ReminderListItem.Empty)
        }

        notifyDataSetChanged()
    }

    /** Updates visible countdown chips without rebinding the whole list. */
    fun tick(nowMillis: Long) {
        headerHolder?.updateCountdown(nowMillis)
        entryHolders.forEach { it.updateCountdown(nowMillis) }
    }

    override fun getItemViewType(position: Int): Int {
        return when (items[position]) {
            is ReminderListItem.HomeHeader -> TYPE_HOME
            is ReminderListItem.Header -> TYPE_HEADER
            is ReminderListItem.Entry -> TYPE_ENTRY
            is ReminderListItem.Empty -> TYPE_EMPTY
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return when (viewType) {
            TYPE_HOME -> HomeHeaderVH(
                inflater.inflate(R.layout.item_home_header, parent, false)
            )
            TYPE_HEADER -> HeaderVH(
                inflater.inflate(R.layout.item_section_header, parent, false)
            )
            TYPE_ENTRY -> EntryVH(
                inflater.inflate(R.layout.item_reminder, parent, false)
            )
            else -> EmptyVH(
                inflater.inflate(R.layout.item_empty_state, parent, false)
            )
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (val item = items[position]) {
            is ReminderListItem.HomeHeader -> {
                val homeHolder = holder as HomeHeaderVH
                headerHolder = homeHolder
                homeHolder.bind(item.state)
            }
            is ReminderListItem.Header -> (holder as HeaderVH).bind(item)
            is ReminderListItem.Entry -> {
                val entryHolder = holder as EntryVH
                entryHolders.add(entryHolder)
                entryHolder.bind(item)
            }
            is ReminderListItem.Empty -> Unit
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        when (holder) {
            is HomeHeaderVH -> {
                if (headerHolder === holder) headerHolder = null
                holder.release()
            }
            is EntryVH -> {
                entryHolders.remove(holder)
                holder.release()
            }
        }
        super.onViewRecycled(holder)
    }

    override fun getItemCount(): Int = items.size

    private inner class HomeHeaderVH(view: View) : RecyclerView.ViewHolder(view) {
        private val dateText: TextView = view.findViewById(R.id.home_date)
        private val greetingText: TextView = view.findViewById(R.id.home_greeting)
        private val subtitleText: TextView = view.findViewById(R.id.home_subtitle)
        private val statActive: TextView = view.findViewById(R.id.home_stat_active)
        private val statHistory: TextView = view.findViewById(R.id.home_stat_history)
        private val nextCard: View = view.findViewById(R.id.next_up_card)
        private val noNextCard: View = view.findViewById(R.id.no_next_up_card)
        private val nextDot: View = view.findViewById(R.id.home_next_dot)
        private val nextCountdown: TextView = view.findViewById(R.id.home_next_countdown)
        private val nextTitle: TextView = view.findViewById(R.id.home_next_title)
        private val nextTime: TextView = view.findViewById(R.id.home_next_time)
        private val addButton: View = view.findViewById(R.id.btn_add_reminder_card)
        private val permissionBanner: View = view.findViewById(R.id.permission_banner)
        private val permissionTitle: TextView = view.findViewById(R.id.permission_banner_title)
        private val permissionDescription: TextView = view.findViewById(R.id.permission_banner_desc)
        private val grantButton: Button = view.findViewById(R.id.btn_grant_permission)

        private var state: HomeState? = null
        private var pulseAnimator: ValueAnimator? = null

        fun bind(homeState: HomeState) {
            state = homeState

            dateText.text = homeState.dateLine
            greetingText.text = homeState.greeting
            subtitleText.text = homeState.subtitle
            statActive.text = "● ${homeState.activeCount} active"
            statHistory.text = "● ${homeState.historyCount} history"

            val next = homeState.nextUp
            if (next != null) {
                nextCard.visibility = View.VISIBLE
                noNextCard.visibility = View.GONE
                nextTitle.text = next.title
                nextTime.text = "${next.formattedDate()} • ${next.formattedTime()}"
                nextDot.background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(next.colorHex)
                }
                nextCard.setOnClickListener { onClick(next) }
                updateCountdown(homeState.nowMillis)
                startPulse()
            } else {
                nextCard.visibility = View.GONE
                noNextCard.visibility = View.VISIBLE
                noNextCard.setOnClickListener { onAdd() }
                stopPulse()
            }

            addButton.setOnClickListener { onAdd() }

            val permission = homeState.permission
            if (permission == null) {
                permissionBanner.visibility = View.GONE
            } else {
                permissionBanner.visibility = View.VISIBLE
                permissionTitle.text = permission.title
                permissionDescription.text = permission.message
                grantButton.setOnClickListener { onGrantPermission(permission.kind) }
            }
        }

        fun updateCountdown(nowMillis: Long) {
            val next = state?.nextUp ?: return
            nextCountdown.text = TimeText.countdown(next.triggerAtMillis, nowMillis)
        }

        private fun startPulse() {
            if (pulseAnimator != null) return
            pulseAnimator = ValueAnimator.ofFloat(1f, 0.3f, 1f).apply {
                duration = 1500L
                repeatCount = ValueAnimator.INFINITE
                addUpdateListener { animation ->
                    val value = animation.animatedValue as Float
                    nextDot.alpha = value
                    val scale = 0.78f + (0.22f * value)
                    nextDot.scaleX = scale
                    nextDot.scaleY = scale
                }
                start()
            }
        }

        private fun stopPulse() {
            pulseAnimator?.cancel()
            pulseAnimator = null
            nextDot.alpha = 1f
            nextDot.scaleX = 1f
            nextDot.scaleY = 1f
        }

        fun release() {
            state = null
            stopPulse()
        }
    }

    private class HeaderVH(view: View) : RecyclerView.ViewHolder(view) {
        private val bar: View = view.findViewById(R.id.section_header_bar)
        private val titleView: TextView = view.findViewById(R.id.section_header_title)
        private val countView: TextView = view.findViewById(R.id.section_header_count)

        fun bind(header: ReminderListItem.Header) {
            val ctx = itemView.context
            titleView.text = header.title
            countView.text = header.count.toString()

            val accent = if (header.upcoming) R.color.accent_blue else R.color.text_tertiary
            val chipBg =
                if (header.upcoming) R.color.accent_blue_soft else R.color.surface_muted
            bar.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, accent))
            countView.setTextColor(ContextCompat.getColor(ctx, accent))
            countView.backgroundTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, chipBg))
        }
    }

    private inner class EntryVH(view: View) : RecyclerView.ViewHolder(view) {
        private val colorPill: View = view.findViewById(R.id.item_color_dot)
        private val titleText: TextView = view.findViewById(R.id.item_title)
        private val dateTimeText: TextView = view.findViewById(R.id.item_datetime)
        private val soundText: TextView = view.findViewById(R.id.item_sound)
        private val countdownText: TextView = view.findViewById(R.id.item_countdown)
        private val testBtn: ImageButton = view.findViewById(R.id.btn_test_reminder)
        private val deleteBtn: ImageButton = view.findViewById(R.id.btn_delete_reminder)
        private val switchView: Switch = view.findViewById(R.id.switch_reminder)

        private var current: ReminderListItem.Entry? = null

        fun bind(entry: ReminderListItem.Entry) {
            current = entry
            val reminder = entry.reminder
            val ctx = itemView.context

            itemView.alpha = if (entry.isUpcoming) 1f else 0.82f
            (colorPill.background?.mutate() as? GradientDrawable)?.setColor(reminder.colorHex)
            titleText.text = reminder.title
            dateTimeText.text = if (entry.isUpcoming) {
                reminder.formattedDateTime()
            } else {
                "Previously set • ${reminder.formattedDateTime()}"
            }
            dateTimeText.setTextColor(
                ContextCompat.getColor(
                    ctx,
                    if (entry.isUpcoming) R.color.accent_blue else R.color.text_secondary
                )
            )
            soundText.text = "Beep · ${reminder.soundLabel}"

            val chipTextColor =
                ContextCompat.getColor(
                    ctx,
                    if (entry.isUpcoming) R.color.accent_blue else R.color.text_tertiary
                )
            val chipBgColor =
                ContextCompat.getColor(
                    ctx,
                    if (entry.isUpcoming) R.color.accent_blue_soft else R.color.surface_muted
                )
            countdownText.setTextColor(chipTextColor)
            countdownText.backgroundTintList = ColorStateList.valueOf(chipBgColor)

            testBtn.imageTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.accent_blue))
            deleteBtn.imageTintList =
                ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.danger_red))

            switchView.setOnCheckedChangeListener(null)
            switchView.isChecked = entry.isUpcoming
            switchView.setOnCheckedChangeListener { _, isChecked ->
                onToggle(reminder, isChecked)
            }

            itemView.setOnClickListener { onClick(reminder) }
            testBtn.setOnClickListener { onTest(reminder) }
            deleteBtn.setOnClickListener { onDelete(reminder) }

            updateCountdown(System.currentTimeMillis())
        }

        fun updateCountdown(nowMillis: Long) {
            val entry = current ?: return
            val reminder = entry.reminder
            countdownText.text = if (entry.isUpcoming) {
                TimeText.countdown(reminder.triggerAtMillis, nowMillis)
            } else {
                val reference = maxOf(reminder.lastTriggeredMillis, reminder.triggerAtMillis)
                TimeText.timeAgo(reference, nowMillis)
            }
        }

        fun release() {
            current = null
        }
    }

    private class EmptyVH(view: View) : RecyclerView.ViewHolder(view)

    companion object {
        private const val TYPE_HOME = 0
        private const val TYPE_HEADER = 1
        private const val TYPE_ENTRY = 2
        private const val TYPE_EMPTY = 3
    }
}
