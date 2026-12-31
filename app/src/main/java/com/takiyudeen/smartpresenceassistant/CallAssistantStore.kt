package com.takiyudeen.smartpresenceassistant

import android.content.Context

object CallAssistantStore {
    private const val PREFS = "call_assistant_settings"
    private const val KEY_SCREENING_ENABLED = "screening_enabled"
    private const val KEY_SCREENING_ACTION = "screening_action"
    private const val KEY_FOLLOW_UP_MESSAGE = "follow_up_message"
    private const val KEY_AUTO_SMS_PREFERENCE = "auto_sms_preference"
    private const val KEY_ACTIVE_MODE = "active_presence_mode"

    fun isScreeningEnabled(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_SCREENING_ENABLED, false)

    fun setScreeningEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_SCREENING_ENABLED, enabled).apply()
    }

    fun screeningAction(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SCREENING_ACTION, "SILENCE") ?: "SILENCE"

    fun setScreeningAction(context: Context, action: String) {
        val safeAction = if (action == "REJECT") "REJECT" else "SILENCE"
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_SCREENING_ACTION, safeAction).apply()
    }

    fun followUpMessage(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_FOLLOW_UP_MESSAGE, "I couldn't answer your call. I'll get back to you when I'm available.")
            ?: "I couldn't answer your call. I'll get back to you when I'm available."

    fun setFollowUpMessage(context: Context, message: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_FOLLOW_UP_MESSAGE, message).apply()
    }

    // This records the user's preference only. It does not send SMS.
    fun wantsAutomaticSms(context: Context): Boolean =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(KEY_AUTO_SMS_PREFERENCE, false)

    fun setWantsAutomaticSms(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(KEY_AUTO_SMS_PREFERENCE, enabled).apply()
    }

    fun activeMode(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ACTIVE_MODE, "Available") ?: "Available"

    fun setActiveMode(context: Context, mode: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY_ACTIVE_MODE, mode).apply()
    }
}
