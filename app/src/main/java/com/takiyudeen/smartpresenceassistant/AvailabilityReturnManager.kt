package com.takiyudeen.smartpresenceassistant

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

object AvailabilityReturnManager {
    private const val PREFS = "availability_return"
    private const val KEY_RETURN_AT = "return_at_ms"
    private const val REQUEST_CODE = 8401
    const val ACTION_RETURN = "com.takiyudeen.smartpresenceassistant.AVAILABILITY_RETURN"\n\n    private fun prefs(context: Context) = AccountScopedPreferences.get(context, PREF)\n\n    fun cancelForSignOut(context: Context) {\n        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE,\n            Intent(context, AvailabilityReturnReceiver::class.java).setAction(ACTION_RETURN),\n            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)\n        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)\n        prefs(context).edit().remove(KEY_RETURN_AT).apply()\n    }

    fun schedule(context: Context, returnAt: String?) {
        val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val intent = Intent(context, AvailabilityReturnReceiver::class.java).setAction(ACTION_RETURN)
        val pending = PendingIntent.getBroadcast(context, REQUEST_CODE, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        if (returnAt.isNullOrBlank()) {
            alarm.cancel(pending)
            prefs(context).edit().remove(KEY_RETURN_AT).apply()
            return
        }
        val timestamp = runCatching { Instant.parse(returnAt).toEpochMilli() }.getOrNull()
        if (timestamp == null || timestamp <= System.currentTimeMillis()) {
            alarm.cancel(pending)
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove(KEY_RETURN_AT).apply()
            return
        }
        prefs(context).edit().putLong(KEY_RETURN_AT, timestamp).apply()
        alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, timestamp, pending)
    }

    fun reschedule(context: Context) {
        val timestamp = prefs(context).getLong(KEY_RETURN_AT, 0L)
        if (timestamp <= 0L) return
        if (timestamp <= System.currentTimeMillis()) {
            complete(context)
        } else {
            schedule(context, Instant.ofEpochMilli(timestamp).toString())
        }
    }

    fun complete(context: Context) {
        val prefs = prefs(context)
        val timestamp = prefs.getLong(KEY_RETURN_AT, 0L)
        if (timestamp == 0L || timestamp > System.currentTimeMillis()) return
        prefs.edit().remove(KEY_RETURN_AT).apply()
        CallAssistantStore.setActiveMode(context, "Available")
        PresenceLocalStore.addHistory(context, "Automatic availability return", "Return time reached. Presence restored to Available.")
        PresenceNotifications.show(context, "You're available again", "Your scheduled availability period has ended.")
        CoroutineScope(Dispatchers.IO).launch {
            runCatching { AvailabilityRepository.saveAvailability("Available", "", null) }
        }
    }
}

class AvailabilityReturnReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == AvailabilityReturnManager.ACTION_RETURN) {
            AvailabilityReturnManager.complete(context)
        }
    }
}
