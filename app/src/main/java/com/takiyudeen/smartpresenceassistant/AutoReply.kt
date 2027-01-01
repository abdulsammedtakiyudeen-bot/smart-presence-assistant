package com.takiyudeen.smartpresenceassistant

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager

/**
 * Sends a user-configured follow-up only after the app rejects an incoming call.
 * The caller must hold SEND_SMS permission and have opted in.
 */
object AutoReply {
    private const val PREFS = "call_auto_reply"
    private const val COOLDOWN_MS = 60L * 60L * 1000L

    fun send(context: Context, number: String): Boolean {
        val normalized = number.filter { it.isDigit() || it == '+' }
        if (!Regex("^\\+?[0-9]{9,15}$").matches(normalized)) return false
        if (isException(context, normalized) || !CallAssistantStore.wantsAutomaticSms(context)) return false
        if (context.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            return false
        }

        val prefs = AccountScopedPreferences.get(context, PREFS)
        val key = "last_sent_${normalized.takeLast(9)}"
        val now = System.currentTimeMillis()
        if (now - prefs.getLong(key, 0L) < COOLDOWN_MS) return false

        val message = modeMessage(context, CallAssistantStore.activeMode(context))
            .ifBlank { CallAssistantStore.followUpMessage(context) }.trim()
            .ifBlank { "I can't answer right now. I'll get back to you when I'm available." }

        return runCatching {
            val manager = if (Build.VERSION.SDK_INT >= 31) {
                context.getSystemService(SmsManager::class.java)
            } else {
                @Suppress("DEPRECATION")
                SmsManager.getDefault()
            } ?: return false

            val parts = manager.divideMessage(message)
            manager.sendMultipartTextMessage(normalized, null, parts, null, null)
            // This timestamp prevents repeated sends. It does not prove delivery.
            prefs.edit().putLong(key, now).apply()
            true
        }.getOrDefault(false)
    }
}
