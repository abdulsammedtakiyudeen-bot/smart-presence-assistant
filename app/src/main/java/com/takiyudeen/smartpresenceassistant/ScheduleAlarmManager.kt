package com.takiyudeen.smartpresenceassistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

/**
 * One alarm drives the whole weekly schedule engine. At every boundary we
 * recalculate the winning schedule, which also handles overlaps and endings.
 */
object ScheduleAlarmManager {
    private const val PREFS = "schedule_engine"
    private const val BASELINE = "baseline_mode"
    private const val ACTIVE_ID = "active_schedule_id"
    private const val REQUEST_CODE = 1001

    private data class Occurrence(val start: Long, val end: Long, val schedule: PresenceSchedule)\n\n    private fun prefs(context: Context) = AccountScopedPreferences.get(context, PREFS)

    fun rescheduleAll(context: Context) = reconcile(context)

    fun armNext(context: Context) = reconcile(context)

    fun cancelForSignOut(context: Context) {\n        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE,\n            Intent(context, PresenceAlarmReceiver::class.java).setAction("com.takiyudeen.smartpresenceassistant.SCHEDULE_RECONCILE"),\n            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)\n        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)\n        prefs(context).edit().remove(BASELINE).remove(ACTIVE_ID).apply()\n    }\n\n    fun reconcile(context: Context) {
        val now = System.currentTimeMillis()
        val schedules = PresenceLocalStore.schedules(context).filter { it.enabled && it.days.isNotEmpty() }
        val occurrences = mutableListOf<Occurrence>()

        // Include recent start dates so overnight schedules remain active after midnight.
        for (offset in -7..14) {
            val day = Calendar.getInstance().apply {
                timeInMillis = now
                set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                add(Calendar.DAY_OF_YEAR, offset)
            }
            val weekday = day.get(Calendar.DAY_OF_WEEK)
            schedules.filter { weekday in it.days }.forEach { schedule ->
                val start = (day.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, schedule.startHour)
                    set(Calendar.MINUTE, schedule.startMinute)
                }.timeInMillis
                val startMinutes = schedule.startHour * 60 + schedule.startMinute
                val endMinutes = schedule.endHour * 60 + schedule.endMinute
                val endDayOffset = if (endMinutes <= startMinutes) 1 else 0
                val end = (day.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, endDayOffset)
                    set(Calendar.HOUR_OF_DAY, schedule.endHour)
                    set(Calendar.MINUTE, schedule.endMinute)
                }.timeInMillis
                occurrences += Occurrence(start, end, schedule)
            }
        }

        val active = occurrences.filter { it.start <= now && now < it.end }
            .maxByOrNull { it.start }
        val prefs = prefs(context)
        val previousActive = prefs.getLong(ACTIVE_ID, 0L)
        val currentActive = active?.schedule?.id ?: 0L

        if (previousActive == 0L && currentActive != 0L) {
            prefs.edit().putString(BASELINE, CallAssistantStore.activeMode(context)).apply()
        }

        val targetMode = when {
            active != null -> active.schedule.mode
            previousActive != 0L -> prefs.getString(BASELINE, "Available") ?: "Available"
            else -> null
        }

        if (targetMode != null && targetMode != CallAssistantStore.activeMode(context)) {
            CallAssistantStore.setActiveMode(context, targetMode)
            PresenceLocalStore.addHistory(
                context,
                if (active == null) "Schedule ended" else "Scheduled presence",
                if (active == null) "Restored $targetMode after scheduled availability." else "Active schedule: ${active.schedule.title} · $targetMode"
            )
            PresenceNotifications.show(
                context,
                if (active == null) "Schedule finished" else "Presence updated",
                if (active == null) "Your previous presence has been restored to $targetMode." else "Your status is now $targetMode."
            )
        }

        prefs.edit().putLong(ACTIVE_ID, currentActive).apply()
        if (active == null && previousActive != 0L) prefs.edit().remove(BASELINE).apply()

        val nextBoundary = occurrences.flatMap { listOf(it.start, it.end) }
            .filter { it > now }.minOrNull()
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val pending = PendingIntent.getBroadcast(
            context, REQUEST_CODE,
            Intent(context, PresenceAlarmReceiver::class.java).setAction("com.takiyudeen.smartpresenceassistant.SCHEDULE_RECONCILE"),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarm.cancel(pending)
        if (nextBoundary != null) {
            if (android.os.Build.VERSION.SDK_INT < 31 || alarm.canScheduleExactAlarms()) {
                alarm.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextBoundary, pending)
            } else {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, nextBoundary, pending)
            }
        }
    }
}
