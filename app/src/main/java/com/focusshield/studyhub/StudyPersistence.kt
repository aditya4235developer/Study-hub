package com.focusshield.studyhub

import android.app.AlarmManager
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.time.LocalDate

object StudyPersistence {
    private const val FILE = "focusshield"
    private val gson = Gson()

    private fun prefs(context: Context) = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun readArray(context: Context, key: String): JsonArray =
        runCatching {
            gson.fromJson(prefs(context).getString(key, "[]"), JsonArray::class.java) ?: JsonArray()
        }.getOrElse { JsonArray() }

    fun writeArray(context: Context, key: String, value: JsonArray) {
        prefs(context).edit().putString(key, gson.toJson(value)).apply()
    }

    fun strictMode(context: Context): Boolean = prefs(context).getBoolean("strict_mode", true)

    fun setStrictMode(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("strict_mode", enabled).apply()
    }

    fun sessionActive(context: Context): Boolean =
        prefs(context).getBoolean("session_active", false) ||
            prefs(context).getBoolean("routine_active", false)

    fun setManualSession(context: Context, active: Boolean) {
        prefs(context).edit().putBoolean("session_active", active).apply()
    }

    fun addCompletedStudy(context: Context, seconds: Long) {
        val duration = seconds.coerceAtLeast(0)
        val endedAt = System.currentTimeMillis()
        updateToday(context) {
            it.addProperty("seconds", it.get("seconds").asLongOrZero() + duration)
            val sessions = it.getAsJsonArray("sessions") ?: JsonArray().also { array -> it.add("sessions", array) }
            sessions.add(JsonObject().apply {
                addProperty("startedAtMillis", endedAt - duration * 1_000)
                addProperty("endedAtMillis", endedAt)
                addProperty("durationSeconds", duration)
            })
        }
    }

    fun incrementDistractions(context: Context) {
        updateToday(context) { it.addProperty("distractions", it.get("distractions").asLongOrZero() + 1) }
    }

    fun incrementCompletedTasks(context: Context) {
        updateToday(context) { it.addProperty("tasks", it.get("tasks").asLongOrZero() + 1) }
    }

    fun analytics(context: Context): Map<LocalDate, DayStats> {
        val root = runCatching {
            gson.fromJson(prefs(context).getString("analytics", "{}"), JsonObject::class.java)
        }.getOrNull() ?: JsonObject()
        return root.entrySet().mapNotNull { (date, value) ->
            runCatching {
                val obj = value.asJsonObject
                LocalDate.parse(date) to DayStats(
                    seconds = obj.get("seconds").asLongOrZero(),
                    distractions = obj.get("distractions").asLongOrZero(),
                    tasks = obj.get("tasks").asLongOrZero(),
                    sessions = obj.getAsJsonArray("sessions")?.size() ?: 0
                )
            }.getOrNull()
        }.toMap()
    }

    private fun updateToday(context: Context, update: (JsonObject) -> Unit) {
        val prefs = prefs(context)
        val root = runCatching { gson.fromJson(prefs.getString("analytics", "{}"), JsonObject::class.java) }
            .getOrNull() ?: JsonObject()
        val today = LocalDate.now().toString()
        val stats = root.get(today)?.asJsonObject ?: JsonObject()
        update(stats)
        root.add(today, stats)
        prefs.edit().putString("analytics", gson.toJson(root)).apply()
    }

    private fun com.google.gson.JsonElement?.asLongOrZero(): Long =
        runCatching { this?.asLong ?: 0L }.getOrDefault(0L)

    fun notificationPolicyGranted(context: Context): Boolean =
        (context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .isNotificationPolicyAccessGranted

    fun requestNotificationPolicy(context: Context) {
        if (!notificationPolicyGranted(context)) {
            context.startActivity(
                Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    fun setDoNotDisturb(context: Context, enabled: Boolean) {
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (manager.isNotificationPolicyAccessGranted) {
            manager.setInterruptionFilter(
                if (enabled) NotificationManager.INTERRUPTION_FILTER_PRIORITY
                else NotificationManager.INTERRUPTION_FILTER_ALL
            )
        }
    }

    fun canScheduleExact(context: Context): Boolean {
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.S || manager.canScheduleExactAlarms()
    }

    fun requestExactAlarm(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canScheduleExact(context)) {
            context.startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:${context.packageName}"))
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }
}

data class DayStats(
    val seconds: Long = 0,
    val distractions: Long = 0,
    val tasks: Long = 0,
    val sessions: Int = 0
)
