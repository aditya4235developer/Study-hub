package com.focusshield.studyhub

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.os.Build
import android.os.IBinder
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.os.PowerManager

class AlarmForegroundService : Service() {
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopAlarm()
            ACTION_SNOOZE -> {
                val alarmPrefs = getSharedPreferences("focusshield", MODE_PRIVATE)
                val snooze = Intent(this, AlarmForegroundService::class.java).apply {
                    action = ACTION_START
                    putExtra("label", alarmPrefs.getString("ringing_alarm_label", "Snoozed alarm"))
                    putExtra("ringtone_uri", alarmPrefs.getString("ringing_alarm_uri", null))
                    putExtra("math_wake_up", alarmPrefs.getBoolean("ringing_alarm_math", false))
                }
                val pending = PendingIntent.getService(
                    this, SNOOZE_ID, snooze,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                (getSystemService(ALARM_SERVICE) as android.app.AlarmManager)
                    .setExactAndAllowWhileIdle(
                        android.app.AlarmManager.RTC_WAKEUP,
                        System.currentTimeMillis() + SNOOZE_MILLIS,
                        pending
                    )
                stopAlarm()
            }
            else -> startAlarm(
                intent?.getStringExtra("label") ?: "Morning alarm",
                intent?.getStringExtra("ringtone_uri"),
                intent?.getBooleanExtra("math_wake_up", false) == true
            )
        }
        return START_NOT_STICKY
    }

    private fun startAlarm(label: String, customRingtone: String?, mathWakeUp: Boolean) {
        getSharedPreferences("focusshield", MODE_PRIVATE).edit()
            .putString("ringing_alarm_label", label)
            .putString("ringing_alarm_uri", customRingtone)
            .putBoolean("ringing_alarm_math", mathWakeUp)
            .apply()
        createChannel()
        startForeground(NOTIFICATION_ID, notification(label, mathWakeUp))
        wakeLock = (getSystemService(POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "$packageName:morning-alarm")
            .apply { acquire(30 * 60 * 1_000L) }
        playAlarmSound(customRingtone)
        vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as VibratorManager).defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            getSystemService(VIBRATOR_SERVICE) as Vibrator
        }
        val pattern = longArrayOf(0, 500, 400)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrator?.vibrate(VibrationEffect.createWaveform(pattern, 0))
        } else {
            @Suppress("DEPRECATION")
            vibrator?.vibrate(pattern, 0)
        }
    }

    private fun playAlarmSound(customRingtone: String?) {
        val candidates = buildList<android.net.Uri> {
            customRingtone?.takeIf(String::isNotBlank)?.let { add(android.net.Uri.parse(it)) }
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.let(::add)
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE)?.let(::add)
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.let(::add)
        }.distinct()
        player?.release()
        player = null
        fun prepareCandidate(index: Int) {
            if (index >= candidates.size) {
                android.util.Log.e("FocusShieldAlarm", "No alarm, ringtone, or notification sound could be played.")
                return
            }
            val uri = candidates[index]
            val candidate = MediaPlayer()
            try {
                candidate.setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_ALARM)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
                candidate.isLooping = true
                candidate.setVolume(1f, 1f)
                candidate.setDataSource(this, uri)
                candidate.setOnPreparedListener { it.start() }
                candidate.setOnErrorListener { failed, _, _ ->
                    failed.release()
                    if (player === failed) player = null
                    prepareCandidate(index + 1)
                    true
                }
                player = candidate
                candidate.prepareAsync()
            } catch (failure: Exception) {
                candidate.release()
                prepareCandidate(index + 1)
            }
        }
        prepareCandidate(0)
    }

    private fun notification(label: String, mathWakeUp: Boolean): Notification {
        val fullScreen = PendingIntent.getActivity(
            this, 0,
            Intent(this, AlarmRingingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("label", label)
                .putExtra("math_wake_up", mathWakeUp),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, AlarmForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val snooze = PendingIntent.getService(
            this, 2, Intent(this, AlarmForegroundService::class.java).setAction(ACTION_SNOOZE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }
        return builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(label)
            .setContentText("Alarm is ringing")
            .setCategory(Notification.CATEGORY_ALARM)
            .setPriority(Notification.PRIORITY_MAX)
            .setFullScreenIntent(fullScreen, true)
            .addAction(android.R.drawable.ic_media_pause, "Dismiss", stop)
            .addAction(android.R.drawable.ic_lock_idle_alarm, "Snooze 5 min", snooze)
            .build()
    }

    private fun createChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(CHANNEL_ID, "Morning alarms", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "Scheduled FocusShield morning alarms"; lockscreenVisibility = Notification.VISIBILITY_PUBLIC }
            (getSystemService(NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
        }
    }

    private fun stopAlarm() {
        player?.runCatching { stop() }
        player?.release()
        player = null
        vibrator?.cancel()
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        player?.runCatching { stop() }
        player?.release()
        player = null
        vibrator?.cancel()
        wakeLock?.takeIf { it.isHeld }?.release()
        wakeLock = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_START = "com.focusshield.studyhub.ALARM_START"
        const val ACTION_STOP = "com.focusshield.studyhub.ALARM_STOP"
        const val ACTION_SNOOZE = "com.focusshield.studyhub.ALARM_SNOOZE"
        const val SNOOZE_ID = 820144
        const val SNOOZE_MILLIS = 5 * 60 * 1000L
        private const val CHANNEL_ID = "focusshield_alarm"
        private const val NOTIFICATION_ID = 8201
    }
}
