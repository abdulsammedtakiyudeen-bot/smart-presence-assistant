package com.takiyudeen.smartpresenceassistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class PresenceAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val mode = intent.getStringExtra("mode") ?: "Available"
        PresenceLocalStore.addHistory(context, "Scheduled presence", "Schedule switched to $mode")
        PresenceNotifications.show(context, "Presence updated", "Your status is now $mode.")
    }
}
class BootRescheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Schedules are stored locally. The app re-arms alarms when the user opens Schedule.
    }
}
object PresenceNotifications {
    fun show(context: Context, title: String, message: String) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as android.app.NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(android.app.NotificationChannel("presence", "Presence updates", android.app.NotificationManager.IMPORTANCE_DEFAULT))
        }
        val n = if (Build.VERSION.SDK_INT >= 26)
            android.app.Notification.Builder(context, "presence")
        else android.app.Notification.Builder(context)
        manager.notify((System.currentTimeMillis() % Int.MAX_VALUE).toInt(),
            n.setSmallIcon(android.R.drawable.ic_dialog_info).setContentTitle(title).setContentText(message).build())
    }
}
