package com.takiyudeen.smartpresenceassistant

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat

/** Local one-shot reminders. Android battery controls may delay delivery. */
object TaskReminderManager {
    private const val CHANNEL_ID = "task_reminders"
    private const val ACTION = "com.takiyudeen.smartpresenceassistant.TASK_REMINDER"
    private const val PREFS = "task_reminder_schedule"
    private const val SCHEDULED_IDS = "scheduled_task_ids"

    /**
     * Reconciles the complete task list against AlarmManager. This also removes
     * alarms for tasks that were deleted, completed, or no longer have a future reminder.
     */
    fun sync(context: Context, tasks: List<SmartTask>) {
        val appContext = context.applicationContext
        val alarms = appContext.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val now = System.currentTimeMillis()
        val scheduled = mutableSetOf<String>()

        tasks.forEach { task ->
            val due = task.dueLabel.toLongOrNull()
            val offsets = task.reminder.split(";").mapNotNull { value ->
                if (value.trim().equals("At task time", ignoreCase = true)) 0L
                else Regex("([0-9]+) minutes before").find(value)?.groupValues?.get(1)?.toLongOrNull()
            }.distinct()

            if (!task.completed && due != null && due > now) {
                val futureOffsets = offsets.filter { due - it * 60_000L > now }
                // If every selected reminder window has passed but the deadline is
                // still ahead, issue one catch-up reminder rather than losing it.
                val stages = if (offsets.isNotEmpty() && futureOffsets.isEmpty()) listOf(-1L) else futureOffsets
                stages.forEach { offset ->
                    val key = "${task.id}#${offset}"
                    val trigger = if (offset < 0L) now + 1_000L else (due - offset * 60_000L).coerceAtLeast(now + 1_000L)
                    val intent = Intent(appContext, TaskReminderReceiver::class.java).apply {
                        action = ACTION
                        putExtra("task_id", task.id)
                        putExtra("task_title", task.title)
                        putExtra("task_category", task.category)
                        putExtra("task_stage", offset.toString())
                    }
                    val pending = PendingIntent.getBroadcast(
                        appContext,
                        key.hashCode(),
                        intent,
                        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                    )
                    alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
                    scheduled.add(key)
                }
            }
        }

        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previouslyScheduled = prefs.getStringSet(SCHEDULED_IDS, emptySet()).orEmpty()
        (previouslyScheduled - scheduled).forEach { removedKey ->
            val cancelIntent = Intent(appContext, TaskReminderReceiver::class.java).apply { action = ACTION }
            val pending = PendingIntent.getBroadcast(
                appContext,
                removedKey.hashCode(),
                cancelIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarms.cancel(pending)
                pending.cancel()
            }
            // Cancel alarms created by the previous single-reminder implementation.
            if (!removedKey.contains("#")) {
                val legacyIntent = Intent(appContext, TaskReminderReceiver::class.java).apply { action = ACTION }
                val legacy = PendingIntent.getBroadcast(
                    appContext,
                    removedKey.hashCode(),
                    legacyIntent,
                    PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
                )
                if (legacy != null) {
                    alarms.cancel(legacy)
                    legacy.cancel()
                }
            }
        }
        prefs.edit().putStringSet(SCHEDULED_IDS, scheduled).apply()
    }

    internal fun show(context: Context, title: String, category: String, notificationId: Int) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Task reminders", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val open = PendingIntent.getActivity(
            context,
            7201,
            Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_OPEN_TASKS, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val categoryLower = category.lowercase()
        val suggestedMode = when {
            listOf("study", "revision", "exam", "assignment", "class").any { categoryLower.contains(it) } -> "Study"
            listOf("meeting", "shift", "work").any { categoryLower.contains(it) } -> "Meeting"
            else -> null
        }
        val message = if (suggestedMode == null) title else "$title · Consider switching to $suggestedMode mode."
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Task reminder")
            .setContentText(message)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(notificationId, notification)
    }
}

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.takiyudeen.smartpresenceassistant.TASK_REMINDER") {
            TaskReminderManager.show(
                context,
                intent.getStringExtra("task_title") ?: "You have a task coming up.",
                intent.getStringExtra("task_category").orEmpty(),
                (intent.getStringExtra("task_id").orEmpty() + ":" + intent.getStringExtra("task_stage").orEmpty()).hashCode()
            )
        }
    }
}
