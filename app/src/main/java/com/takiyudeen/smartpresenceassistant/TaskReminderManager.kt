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

    fun sync(context: Context, tasks: List<SmartTask>) {
        val alarms = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        tasks.forEach { task ->
            val due = task.dueLabel.toLongOrNull()
            val minutes = Regex("([0-9]+) minutes before").find(task.reminder)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
            val trigger = due?.minus(minutes * 60_000L)
            val intent = Intent(context, TaskReminderReceiver::class.java).apply {
                action = ACTION
                putExtra("task_id", task.id)
                putExtra("task_title", task.title)
            }
            val pending = PendingIntent.getBroadcast(context, task.id.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            if (task.completed || trigger == null || trigger <= System.currentTimeMillis()) {
                alarms.cancel(pending)
                pending.cancel()
            } else {
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
            }
        }
    }

    internal fun show(context: Context, title: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL_ID, "Task reminders", NotificationManager.IMPORTANCE_DEFAULT))
        }
        val open = PendingIntent.getActivity(context, 7201, Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle("Task reminder")
            .setContentText(title)
            .setContentIntent(open)
            .setAutoCancel(true)
            .build()
        manager.notify(title.hashCode(), notification)
    }
}

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == "com.takiyudeen.smartpresenceassistant.TASK_REMINDER") {
            TaskReminderManager.show(context, intent.getStringExtra("task_title") ?: "You have a task coming up.")
        }
    }
}