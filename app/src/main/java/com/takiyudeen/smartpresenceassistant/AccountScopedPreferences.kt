package com.takiyudeen.smartpresenceassistant

import android.content.Context
import android.content.SharedPreferences

/**
 * Per-account local preferences. The first account migrates a copy of legacy
 * shared settings; the old file is retained so no existing data is destroyed.
 */
object AccountScopedPreferences {
    fun get(context: Context, legacyName: String): SharedPreferences {
        val hint = context.getSharedPreferences("account_hint", Context.MODE_PRIVATE)
        val userId = AuthRepository.currentUserId()
            ?.also { if (hint.getString("id", null) != it) hint.edit().putString("id", it).apply() }
            ?: hint.getString("id", null)
        if (userId.isNullOrBlank()) {
            return context.getSharedPreferences("$legacyName-signed_out", Context.MODE_PRIVATE)
        }
        val scoped = context.getSharedPreferences("$legacyName-$userId", Context.MODE_PRIVATE)
        if (!scoped.getBoolean("_legacy_migrated", false)) {
            val legacy = context.getSharedPreferences(legacyName, Context.MODE_PRIVATE)
            val editor = scoped.edit()
            legacy.all.forEach { (key, value) ->
                when (value) {
                    is String -> editor.putString(key, value)
                    is Boolean -> editor.putBoolean(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Set<*> -> {
                        @Suppress("UNCHECKED_CAST")
                        editor.putStringSet(key, value as Set<String>)
                    }
                }
            }
            editor.putBoolean("_legacy_migrated", true).apply()
        }
        return scoped
    }
}
