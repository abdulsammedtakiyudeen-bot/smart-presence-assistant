package com.takiyudeen.smartpresenceassistant

import android.content.Context

fun callExceptions(context: Context): Set<String> =
    AccountScopedPreferences.get(context, "call_exceptions").getStringSet("numbers", emptySet())!!.toSet()

fun isException(context: Context, number: String?): Boolean =
    number != null && number.filter { it.isDigit() }.takeLast(9) in callExceptions(context)

fun modeMessage(context: Context, mode: String): String =
    AccountScopedPreferences.get(context, "mode_messages").getString(mode, "") ?: ""

fun saveModeMessage(context: Context, mode: String, text: String) =
    AccountScopedPreferences.get(context, "mode_messages").edit().putString(mode, text).apply()
