package com.takiyudeen.smartpresenceassistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object DailyProductivityManager {
    private const val PREF = "daily_productivity"
    private const val CHECKIN_DATE = "checkin_date"
    private const val REMINDER_ENABLED = "morning_reminder_enabled"
    private const val REMINDER_HOUR = "morning_reminder_hour"
    private const val REMINDER_MINUTE = "morning_reminder_minute"
    private const val FOCUS_END = "focus_end_at"
    private const val FOCUS_PREVIOUS = "focus_previous_mode"
    private const val FOCUS_MODE = "focus_mode"
    private const val FOCUS_MINUTES = "focus_minutes"
    private const val FOCUS_SOUND_ENABLED = "focus_sound_enabled"
    private const val FOCUS_TASK_ID = "focus_task_id"
    private const val FOCUS_TASK_TITLE = "focus_task_title"
    private const val FOCUS_COUNT_DATE = "focus_count_date"
    private const val FOCUS_COUNT = "focus_count"

    private fun prefs(context: Context) = AccountScopedPreferences.get(context, PREF)

    fun todayKey(): String = SimpleDateFormat("yyyyMMdd", Locale.US).format(Date())

    fun hasCheckedInToday(context: Context): Boolean =
        prefs(context).getString(CHECKIN_DATE, null) == todayKey()

    fun saveCheckIn(context: Context) {
        prefs(context).edit().putString(CHECKIN_DATE, todayKey()).apply()
    }

    fun reminderEnabled(context: Context): Boolean =
        prefs(context).getBoolean(REMINDER_ENABLED, false)

    fun reminderHour(context: Context): Int = prefs(context).getInt(REMINDER_HOUR, 7)
    fun reminderMinute(context: Context): Int = prefs(context).getInt(REMINDER_MINUTE, 0)

    fun setMorningReminder(context: Context, enabled: Boolean, hour: Int, minute: Int) {
        prefs(context).edit()
            .putBoolean(REMINDER_ENABLED, enabled)
            .putInt(REMINDER_HOUR, hour)
            .putInt(REMINDER_MINUTE, minute)
            .apply()
        if (enabled) scheduleMorningReminder(context) else cancelMorningReminder(context)
    }

    fun scheduleMorningReminder(context: Context) {
        if (!reminderEnabled(context)) return
        val calendar = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, reminderHour(context))
            set(Calendar.MINUTE, reminderMinute(context))
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= System.currentTimeMillis()) add(Calendar.DAY_OF_YEAR, 1)
        }
        val intent = Intent(context, DailyProductivityReceiver::class.java).setAction(ACTION_MORNING)
        val pending = PendingIntent.getBroadcast(context, REQUEST_MORNING, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, calendar.timeInMillis, pending)
    }

    fun cancelMorningReminder(context: Context) {
        val intent = Intent(context, DailyProductivityReceiver::class.java).setAction(ACTION_MORNING)
        val pending = PendingIntent.getBroadcast(context, REQUEST_MORNING, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
    }

    fun focusSessionsToday(context: Context): Int {
        val p = prefs(context)
        return if (p.getString(FOCUS_COUNT_DATE, null) == todayKey()) p.getInt(FOCUS_COUNT, 0) else 0
    }

    fun startFocus(context: Context, minutes: Int, focusMode: String, previousMode: String, taskId: String? = null, taskTitle: String? = null, seconds: Int = minutes * 60, resumed: Boolean = false) {
        val count = focusSessionsToday(context)
        prefs(context).edit().putString(FOCUS_COUNT_DATE, todayKey()).putInt(FOCUS_COUNT, if (resumed) count else count + 1).apply()
        val endAt = System.currentTimeMillis() + seconds * 1000L
        prefs(context).edit()
            .putLong(FOCUS_END, endAt)
            .putString(FOCUS_PREVIOUS, previousMode)
             .putString(FOCUS_MODE, focusMode)
            .putInt(FOCUS_MINUTES, minutes)
            .putString(FOCUS_TASK_ID, taskId)
            .putString(FOCUS_TASK_TITLE, taskTitle)
            .apply()
        val intent = Intent(context, DailyProductivityReceiver::class.java).setAction(ACTION_FOCUS_END)
        val pending = PendingIntent.getBroadcast(context, REQUEST_FOCUS, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
    }

    fun stopFocus(context: Context) {
        val intent = Intent(context, DailyProductivityReceiver::class.java).setAction(ACTION_FOCUS_END)
        val pending = PendingIntent.getBroadcast(context, REQUEST_FOCUS, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
        prefs(context).edit().remove(FOCUS_END).remove(FOCUS_PREVIOUS)
            .remove(FOCUS_MODE).remove(FOCUS_MINUTES).remove(FOCUS_TASK_ID).remove(FOCUS_TASK_TITLE).apply()
    }

    fun cancelScheduledAlarms(context: Context) {
        cancelMorningReminder(context)
        stopFocus(context)
    }

    fun focusEndAt(context: Context): Long = prefs(context).getLong(FOCUS_END, 0L)
    fun previousMode(context: Context): String = prefs(context).getString(FOCUS_PREVIOUS, "Available") ?: "Available"
    fun focusMode(context: Context): String = prefs(context).getString(FOCUS_MODE, "Study") ?: "Study"
    fun focusMinutes(context: Context): Int = prefs(context).getInt(FOCUS_MINUTES, 25)
    fun focusTaskTitle(context: Context): String? = prefs(context).getString(FOCUS_TASK_TITLE, null)
    fun focusTaskId(context: Context): String? = prefs(context).getString(FOCUS_TASK_ID, null)

    fun focusSoundEnabled(context: Context): Boolean = prefs(context).getBoolean(FOCUS_SOUND_ENABLED, false)

    fun setFocusSoundEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(FOCUS_SOUND_ENABLED, enabled).apply()
    }

    fun finishFocus(context: Context) {
        val endAt = focusEndAt(context)
        if (endAt == 0L || endAt > System.currentTimeMillis()) return
        val previous = previousMode(context)
        val minutes = focusMinutes(context)
        val taskTitle = focusTaskTitle(context)
        stopFocus(context)
        if (focusSoundEnabled(context)) FocusTimerSound.playCompletion()
        CallAssistantStore.setActiveMode(context, previous)
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { AvailabilityRepository.saveAvailability(previous, "", null) }
        }
        PresenceNotifications.show(context, "Focus session complete", "Your previous presence has been restored.", openActivityReport = false)
        PresenceLocalStore.addHistory(context, "Focus session completed", "$minutes-minute session · restored $previous" + (taskTitle?.let { " · Task: $it" } ?: ""))
    }

    fun reschedule(context: Context) {
        scheduleMorningReminder(context)
        val endAt = focusEndAt(context)
        if (endAt > 0L) {
            if (endAt <= System.currentTimeMillis()) finishFocus(context)
            else {
                val intent = Intent(context, DailyProductivityReceiver::class.java).setAction(ACTION_FOCUS_END)
                val pending = PendingIntent.getBroadcast(context, REQUEST_FOCUS, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
                (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager)
                    .setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, endAt, pending)
            }
        }
    }

    const val ACTION_MORNING = "com.takiyudeen.smartpresenceassistant.MORNING_REMINDER"
    const val ACTION_FOCUS_END = "com.takiyudeen.smartpresenceassistant.FOCUS_END"
    private const val REQUEST_MORNING = 7301
    private const val REQUEST_FOCUS = 7302
}

class DailyProductivityReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            DailyProductivityManager.ACTION_MORNING -> {
                if (DailyProductivityManager.reminderEnabled(context)) {
                    if (!DailyProductivityManager.hasCheckedInToday(context)) {
                        PresenceNotifications.show(context, "Daily availability check-in", "Take a moment to confirm your presence for today.", openActivityReport = false)
                    }
                    DailyProductivityManager.scheduleMorningReminder(context)
                }
            }
            DailyProductivityManager.ACTION_FOCUS_END -> DailyProductivityManager.finishFocus(context)
        }
    }
}
