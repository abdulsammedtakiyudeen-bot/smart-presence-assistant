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
            val minutes = Regex("([0-9]+) minutes before").find(task.reminder)
                ?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val trigger = due?.minus(minutes * 60_000L)
            val intent = Intent(appContext, TaskReminderReceiver::class.java).apply {
                action = ACTION
                putExtra("task_id", task.id)
                putExtra("task_title", task.title)
                putExtra("task_category", task.category)
            }
            val requestCode = task.id.hashCode()
            val pending = PendingIntent.getBroadcast(
                appContext,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            if (!task.completed && due != null && due > now && trigger != null) {
                // If the preferred reminder window has passed, alert now
                // rather than silently losing the reminder before a future deadline.
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger.coerceAtLeast(now + 1_000L), pending)
                scheduled.add(task.id)
            } else {
                alarms.cancel(pending)
                pending.cancel()
            }
        }

        val prefs = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val previouslyScheduled = prefs.getStringSet(SCHEDULED_IDS, emptySet()).orEmpty()
        (previouslyScheduled - scheduled).forEach { removedId ->
            val cancelIntent = Intent(appContext, TaskReminderReceiver::class.java).apply {
                action = ACTION
                putExtra("task_id", removedId)
            }
            val pending = PendingIntent.getBroadcast(
                appContext,
                removedId.hashCode(),
                cancelIntent,
                PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
            )
            if (pending != null) {
                alarms.cancel(pending)
                pending.cancel()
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
                intent.getStringExtra("task_id")?.hashCode() ?: System.currentTimeMillis().toInt()
            )
        }
    }
}
