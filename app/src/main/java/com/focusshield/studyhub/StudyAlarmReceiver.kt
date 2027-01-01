package com.focusshield.studyhub

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import com.google.gson.JsonObject
import java.util.Calendar

object StudySchedulers {
    const val ROUTINES_KEY = "routines"
    const val ALARMS_KEY = "morning_alarms"
    const val ACTION_ROUTINE = "com.focusshield.studyhub.ROUTINE"
    const val ACTION_MORNING = "com.focusshield.studyhub.MORNING_ALARM"
    const val ACTION_ALARM_CONTROL = "com.focusshield.studyhub.ALARM_CONTROL"
    const val TYPE_START = "routine_start"
    const val TYPE_END = "routine_end"
    const val TYPE_ALARM = "alarm"

    fun scheduleRoutine(context: Context, routine: JsonObject) {
        if (!StudyPersistence.canScheduleExact(context)) return
        val id = routine.get("id")?.asInt ?: return
        val days = routine.getAsJsonArray("days")?.mapNotNull { it.asIntOrNull() }?.toSet().orEmpty()
        val start = routine.get("startMinute")?.asInt ?: return
        val end = routine.get("endMinute")?.asInt ?: return
        scheduleDaily(context, id, TYPE_START, start, days, ACTION_ROUTINE)
        scheduleDaily(context, id, TYPE_END, end, days, ACTION_ROUTINE)
    }

    fun scheduleMorningAlarm(context: Context, alarm: JsonObject) {
        if (!StudyPersistence.canScheduleExact(context)) return
        if (alarm.get("enabled")?.asBoolean != true) return
        val id = alarm.get("id")?.asInt ?: return
        val minute = alarm.get("minute")?.asInt ?: return
        val days = alarm.getAsJsonArray("days")?.mapNotNull { it.asIntOrNull() }?.toSet().orEmpty()
        scheduleDaily(context, id, TYPE_ALARM, minute, days, ACTION_MORNING)
    }

    fun scheduleDaily(context: Context, id: Int, type: String, minute: Int, days: Set<Int>, action: String) {
        if (days.isEmpty()) return
        val now = Calendar.getInstance()
        val candidate = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, minute / 60)
            set(Calendar.MINUTE, minute % 60)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            if (timeInMillis <= now.timeInMillis || get(Calendar.DAY_OF_WEEK) !in days) {
                add(Calendar.DAY_OF_YEAR, 1)
                while (get(Calendar.DAY_OF_WEEK) !in days) add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            this.action = action
            putExtra("schedule_id", id)
            putExtra("schedule_type", type)
        }
        val pending = PendingIntent.getBroadcast(
            context, requestCode(id, type), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val manager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        if (action == ACTION_MORNING) {
            val showIntent = PendingIntent.getActivity(
                context, requestCode(id, "show"),
                Intent(context, AlarmRingingActivity::class.java)
                    .putExtra("label", "Morning alarm")
                    .putExtra("math_wake_up", false),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            manager.setAlarmClock(AlarmManager.AlarmClockInfo(candidate.timeInMillis, showIntent), pending)
        } else {
            manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, candidate.timeInMillis, pending)
        }
    }

    fun cancel(context: Context, id: Int, type: String, action: String) {
        val intent = Intent(context, StudyAlarmReceiver::class.java).apply {
            this.action = action
            putExtra("schedule_id", id)
            putExtra("schedule_type", type)
        }
        val pending = PendingIntent.getBroadcast(
            context, requestCode(id, type), intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        (context.getSystemService(Context.ALARM_SERVICE) as AlarmManager).cancel(pending)
    }

    fun deactivateRoutine(context: Context, id: Int) {
        val prefs = context.getSharedPreferences("focusshield", Context.MODE_PRIVATE)
        val active = (prefs.getStringSet("active_routine_ids", emptySet()) ?: emptySet()).toMutableSet()
        active.remove(id.toString())
        prefs.edit().putStringSet("active_routine_ids", active).putBoolean("routine_active", active.isNotEmpty()).apply()
        val startedAt = prefs.getLong("routine_started_$id", 0L)
        if (startedAt > 0L) StudyPersistence.addCompletedStudy(context, (System.currentTimeMillis() - startedAt) / 1000)
        prefs.edit().remove("routine_started_$id").apply()
        if (!StudyPersistence.sessionActive(context)) StudyPersistence.setDoNotDisturb(context, false)
    }

    private fun requestCode(id: Int, type: String) = 31 * id + type.hashCode()

    private fun com.google.gson.JsonElement?.asIntOrNull(): Int? =
        runCatching { this?.asInt }.getOrNull()
}

class StudyAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        intent ?: return
        val id = intent.getIntExtra("schedule_id", -1)
        when (intent.action) {
            StudySchedulers.ACTION_ROUTINE -> handleRoutine(context, id, intent.getStringExtra("schedule_type"))
            StudySchedulers.ACTION_MORNING -> handleMorningAlarm(context, id)
        }
    }

    private fun handleRoutine(context: Context, id: Int, type: String?) {
        val routine = StudyPersistence.readArray(context, StudySchedulers.ROUTINES_KEY)
            .firstOrNull { it.asJsonObject.get("id")?.asInt == id }?.asJsonObject ?: return
        if (routine.get("enabled")?.asBoolean != true) return
        val prefs = context.getSharedPreferences("focusshield", Context.MODE_PRIVATE)
        if (type == StudySchedulers.TYPE_START) {
            syncFocusConfig(ContentStore.load(context), prefs)
            val active = (prefs.getStringSet("active_routine_ids", emptySet()) ?: emptySet()).toMutableSet()
            active.add(id.toString())
            prefs.edit().putStringSet("active_routine_ids", active).putBoolean("routine_active", true)
                .putLong("routine_started_$id", System.currentTimeMillis()).apply()
            StudyPersistence.setDoNotDisturb(context, true)
        } else if (type == StudySchedulers.TYPE_END) {
            val active = (prefs.getStringSet("active_routine_ids", emptySet()) ?: emptySet()).toMutableSet()
            active.remove(id.toString())
            prefs.edit().putStringSet("active_routine_ids", active).putBoolean("routine_active", active.isNotEmpty()).apply()
            val startedAt = prefs.getLong("routine_started_$id", 0L)
            if (startedAt > 0L) StudyPersistence.addCompletedStudy(context, (System.currentTimeMillis() - startedAt) / 1000)
            prefs.edit().remove("routine_started_$id").apply()
            if (!StudyPersistence.sessionActive(context)) StudyPersistence.setDoNotDisturb(context, false)
        }
        StudySchedulers.scheduleRoutine(context, routine)
    }

    private fun handleMorningAlarm(context: Context, id: Int) {
        val alarm = StudyPersistence.readArray(context, StudySchedulers.ALARMS_KEY)
            .firstOrNull { it.asJsonObject.get("id")?.asInt == id }?.asJsonObject ?: return
        if (alarm.get("enabled")?.asBoolean != true) return
        StudySchedulers.scheduleMorningAlarm(context, alarm)
        val service = Intent(context, AlarmForegroundService::class.java).apply {
            action = AlarmForegroundService.ACTION_START
            putExtra("label", alarm.get("label")?.asString ?: "Morning alarm")
            putExtra("ringtone_uri", alarm.get("ringtone_uri")?.asString)
            putExtra("math_wake_up", alarm.get("math_wake_up")?.asBoolean == true)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) context.startForegroundService(service)
        else context.startService(service)
    }
}

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action !in setOf(
                Intent.ACTION_BOOT_COMPLETED,
                Intent.ACTION_TIME_CHANGED,
                Intent.ACTION_TIMEZONE_CHANGED
            )
        ) return
        context.getSharedPreferences("focusshield", Context.MODE_PRIVATE).edit()
            .putBoolean("routine_active", false)
            .putStringSet("active_routine_ids", emptySet())
            .apply()
        StudyPersistence.setDoNotDisturb(context, false)
        StudyPersistence.readArray(context, StudySchedulers.ROUTINES_KEY).forEach { item ->
            StudySchedulers.scheduleRoutine(context, item.asJsonObject)
        }
        StudyPersistence.readArray(context, StudySchedulers.ALARMS_KEY).forEach { item ->
            StudySchedulers.scheduleMorningAlarm(context, item.asJsonObject)
        }
    }
}
