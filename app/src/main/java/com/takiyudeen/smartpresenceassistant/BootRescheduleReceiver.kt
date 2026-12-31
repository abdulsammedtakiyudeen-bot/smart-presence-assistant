
package com.takiyudeen.smartpresenceassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_TIME_CHANGED ||
            intent.action == Intent.ACTION_TIMEZONE_CHANGED) {
            try {
                ScheduleAlarmManager.rescheduleAll(context)
                DailyProductivityManager.reschedule(context)
                AvailabilityReturnManager.reschedule(context)
                TaskReminderManager.sync(context, SmartTaskStore.load(context))

                Log.d(
                    "BootRescheduleReceiver",
                    "Presence and task reminders restored successfully."
                )
            } catch (exception: Exception) {
                Log.e(
                    "BootRescheduleReceiver",
                    "Failed to restore presence schedules.",
                    exception
                )
            }
        }
    }
}
