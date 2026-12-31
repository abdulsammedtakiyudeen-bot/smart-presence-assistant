
package com.takiyudeen.smartpresenceassistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object ScheduleAlarmManager {

    fun rescheduleAll(context: Context) {
        armNext(context)
    }

    fun armNext(context: Context) {
        val now = Calendar.getInstance()
        val candidates = mutableListOf<Pair<Long, String>>()

        PresenceLocalStore.schedules(context)
            .filter { it.enabled }
            .forEach { schedule ->

                for (offset in 0..7) {
                    val calendar = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_YEAR, offset)
                        set(Calendar.HOUR_OF_DAY, schedule.startHour)
                        set(Calendar.MINUTE, schedule.startMinute)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }

                    val day = calendar.get(Calendar.DAY_OF_WEEK)

                    if (
                        day in schedule.days &&
                        calendar.timeInMillis > now.timeInMillis
                    ) {
                        candidates.add(
                            calendar.timeInMillis to schedule.mode
                        )
                    }
                }
            }

        val next = candidates.minByOrNull { it.first } ?: return

        val intent = Intent(
            context,
            PresenceAlarmReceiver::class.java
        ).putExtra("mode", next.second)

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            1001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or
                PendingIntent.FLAG_IMMUTABLE
        )

        val alarmManager =
            context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

        if (
            android.os.Build.VERSION.SDK_INT < 31 ||
            alarmManager.canScheduleExactAlarms()
        ) {
            alarmManager.setExactAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                next.first,
                pendingIntent
            )
        } else {
            alarmManager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                next.first,
                pendingIntent
            )
        }
    }
}
