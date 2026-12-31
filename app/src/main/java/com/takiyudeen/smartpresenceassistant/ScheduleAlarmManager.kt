package com.takiyudeen.smartpresenceassistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.util.Calendar

object ScheduleAlarmManager {
    fun armNext(context: Context) {
        val now = Calendar.getInstance()
        val candidates = mutableListOf<Pair<Long, String>>()
        PresenceLocalStore.schedules(context).filter { it.enabled }.forEach { s ->
            for (offset in 0..7) {
                val c = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, offset)
                    set(Calendar.HOUR_OF_DAY, s.startHour); set(Calendar.MINUTE, s.startMinute)
                    set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val day = c.get(Calendar.DAY_OF_WEEK)
                if (day in s.days && c.timeInMillis > now.timeInMillis) candidates += c.timeInMillis to s.mode
            }
        }
        val next = candidates.minByOrNull { it.first } ?: return
        val intent = Intent(context, PresenceAlarmReceiver::class.java).putExtra("mode", next.second)
        val pi = PendingIntent.getBroadcast(context, 1001, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val am = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (android.os.Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.first, pi)
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next.first, pi)
        }
    }
}
