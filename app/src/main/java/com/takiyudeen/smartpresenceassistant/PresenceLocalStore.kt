package com.takiyudeen.smartpresenceassistant

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class PresenceSchedule(
    val id: Long, val title: String, val mode: String, val days: Set<Int>,
    val startHour: Int, val startMinute: Int, val endHour: Int, val endMinute: Int,
    val enabled: Boolean
)
data class ActivityEntry(val time: String, val title: String, val detail: String)

object PresenceLocalStore {
    private const val PREF = "presence_local_store"
    private const val SCHEDULES = "schedules"
    private const val HISTORY = "history"
    fun schedules(context: Context): List<PresenceSchedule> {
        val raw = AccountScopedPreferences.get(context, PREF).getString(SCHEDULES, "[]") ?: "[]"
        val a = JSONArray(raw)
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val d = o.getJSONArray("days")
            PresenceSchedule(o.getLong("id"), o.getString("title"), o.getString("mode"),
                (0 until d.length()).map { d.getInt(it) }.toSet(),
                o.getInt("sh"), o.getInt("sm"), o.getInt("eh"), o.getInt("em"), o.getBoolean("enabled"))
        }
    }
    fun saveSchedules(context: Context, rows: List<PresenceSchedule>) {
        val a = JSONArray()
        rows.forEach { s ->
            val d = JSONArray(); s.days.sorted().forEach { d.put(it) }
            a.put(JSONObject().put("id", s.id).put("title", s.title).put("mode", s.mode)
                .put("days", d).put("sh", s.startHour).put("sm", s.startMinute)
                .put("eh", s.endHour).put("em", s.endMinute).put("enabled", s.enabled))
        }
        AccountScopedPreferences.get(context, PREF).edit().putString(SCHEDULES, a.toString()).apply()
    }
    fun history(context: Context): List<ActivityEntry> {
        val a = JSONArray(AccountScopedPreferences.get(context, PREF).getString(HISTORY, "[]") ?: "[]")
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i); ActivityEntry(o.getString("time"), o.getString("title"), o.getString("detail"))
        }
    }
    fun clearHistory(context: Context) {
        AccountScopedPreferences.get(context, PREF).edit().remove(HISTORY).apply()
    }
    fun addHistory(context: Context, title: String, detail: String) {
        val p = AccountScopedPreferences.get(context, PREF)
        val a = JSONArray(p.getString(HISTORY, "[]") ?: "[]")
        val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date())
        val next = JSONArray().put(JSONObject().put("time", stamp).put("title", title).put("detail", detail))
        for (i in 0 until minOf(a.length(), 99)) next.put(a.getJSONObject(i))
        p.edit().putString(HISTORY, next.toString()).apply()
    }
}
