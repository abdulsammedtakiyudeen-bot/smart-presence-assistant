
package com.takiyudeen.smartpresenceassistant

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log

class BootRescheduleReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (
            intent.action == Intent.ACTION_BOOT_COMPLETED ||
            intent.action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            try {
                ScheduleAlarmManager(context).rescheduleAll()
                Log.d(
                    "BootRescheduleReceiver",
                    "Presence schedules restored."
                )
            } catch (exception: Exception) {
                Log.e(
                    "BootRescheduleReceiver",
                    "Could not restore presence schedules.",
                    exception
                )
            }
        }
    }
}
