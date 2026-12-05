package com.remi.app.alarm

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.remi.app.AlarmActivity
import com.remi.app.MainActivity
import com.remi.app.R
import com.remi.app.data.PreferencesManager
import com.remi.app.data.ReminderEntity
import com.remi.app.data.UrgencyMode
import com.remi.app.data.UserPreferences
import com.remi.app.ui.components.ReminderTimeFormatter
import com.remi.app.ui.theme.ReminderAccentPalette

object NotificationHelper {

    const val CHANNEL_GENTLE = "remi_gentle_channel"
    const val CHANNEL_PERSISTENT = "remi_persistent_channel"
    const val CHANNEL_ALARM = "remi_alarm_channel"

    fun createNotificationChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        val notificationAudioAttrs = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()
        val defaultNotificationSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)

        val gentleChannel = NotificationChannel(
            CHANNEL_GENTLE,
            "Gentle Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Heads-up banner reminders with sound and vibration"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 220L, 120L, 220L)
            setSound(defaultNotificationSound, notificationAudioAttrs)
        }

        val persistentChannel = NotificationChannel(
            CHANNEL_PERSISTENT,
            "Persistent & Nagging Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Ongoing sticky reminders that re-ping until completed"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 320L, 160L, 320L)
            setSound(defaultNotificationSound, notificationAudioAttrs)
        }

        val alarmChannel = NotificationChannel(
            CHANNEL_ALARM,
            "Full-Screen Alarm Reminders",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Full-screen wake-up alerts over the lock screen"
            enableVibration(true)
            vibrationPattern = longArrayOf(0L, 600L, 300L, 600L)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            // Alarm audio & continuous vibration are driven by AlarmAlertController
            setSound(null, null)
        }

        manager.createNotificationChannels(
            listOf(gentleChannel, persistentChannel, alarmChannel)
        )
    }

    fun hasNotificationPermission(context: Context): Boolean {
        val systemEnabled = NotificationManagerCompat.from(context).areNotificationsEnabled()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val runtimeGranted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            runtimeGranted && systemEnabled
        } else {
            systemEnabled
        }
    }

    fun showReminderNotification(
        context: Context,
        reminder: ReminderEntity,
        preferences: UserPreferences,
        isNagPing: Boolean = false
    ) {
        val appContext = context.applicationContext
        createNotificationChannels(appContext)

        if (!hasNotificationPermission(appContext)) return

        val urgency = UrgencyMode.fromValue(reminder.urgencyMode)
        val palette = ReminderAccentPalette.fromHex(reminder.colorHex)
        val accentArgb = palette.accentColor.toArgb()

        val channelId = when (urgency) {
            UrgencyMode.GENTLE -> CHANNEL_GENTLE
            UrgencyMode.PERSISTENT -> CHANNEL_PERSISTENT
            UrgencyMode.ALARM -> CHANNEL_ALARM
        }

        val scheduledTimeLabel = ReminderTimeFormatter.formatTimePill(reminder.triggerTimeMillis)
        val contentSubtitle = when (urgency) {
            UrgencyMode.GENTLE -> "Scheduled for $scheduledTimeLabel"
            UrgencyMode.PERSISTENT -> {
                if (isNagPing) {
                    "Still pending • Re-pinging every ${preferences.nagIntervalMinutes}m"
                } else {
                    "Persistent reminder • Nags every ${preferences.nagIntervalMinutes}m until Done"
                }
            }
            UrgencyMode.ALARM -> "Alarm reminder • $scheduledTimeLabel"
        }

        val openAppIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        val openAppPendingIntent = PendingIntent.getActivity(
            appContext,
            reminder.id,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Action 1: ✓ Done
        val donePendingIntent = buildActionPendingIntent(
            context = appContext,
            reminderId = reminder.id,
            action = AlarmReceiver.ACTION_DONE,
            uriSuffix = "done"
        )

        // Action 2: +15m (or custom Preset 1)
        val snooze1Label = PreferencesManager.formatSnoozeActionLabel(preferences.snoozePreset1Minutes)
        val snooze1PendingIntent = buildActionPendingIntent(
            context = appContext,
            reminderId = reminder.id,
            action = AlarmReceiver.ACTION_SNOOZE,
            uriSuffix = "snooze1",
            snoozeMinutes = preferences.snoozePreset1Minutes
        )

        // Action 3: +1h (or custom Preset 2)
        val snooze2Label = PreferencesManager.formatSnoozeActionLabel(preferences.snoozePreset2Minutes)
        val snooze2PendingIntent = buildActionPendingIntent(
            context = appContext,
            reminderId = reminder.id,
            action = AlarmReceiver.ACTION_SNOOZE,
            uriSuffix = "snooze2",
            snoozeMinutes = preferences.snoozePreset2Minutes
        )

        val builder = NotificationCompat.Builder(appContext, channelId)
            .setSmallIcon(R.drawable.ic_stat_remi_bell)
            .setColor(accentArgb)
            .setContentTitle(reminder.title)
            .setContentText(contentSubtitle)
            .setStyle(NotificationCompat.BigTextStyle().bigText(contentSubtitle))
            .setContentIntent(openAppPendingIntent)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .addAction(0, "✓ Done", donePendingIntent)
            .addAction(0, snooze1Label, snooze1PendingIntent)
            .addAction(0, snooze2Label, snooze2PendingIntent)

        when (urgency) {
            UrgencyMode.GENTLE -> {
                builder
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setAutoCancel(true)
                    .setOngoing(false)
            }
            UrgencyMode.PERSISTENT -> {
                builder
                    .setPriority(NotificationCompat.PRIORITY_HIGH)
                    .setCategory(NotificationCompat.CATEGORY_REMINDER)
                    .setAutoCancel(false)
                    .setOngoing(true)
            }
            UrgencyMode.ALARM -> {
                val alarmFullScreenIntent = Intent(appContext, AlarmActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
                    putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminder.id)
                }
                val fullScreenPendingIntent = PendingIntent.getActivity(
                    appContext,
                    ALARM_FULLSCREEN_OFFSET + reminder.id,
                    alarmFullScreenIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )

                builder
                    .setPriority(NotificationCompat.PRIORITY_MAX)
                    .setCategory(NotificationCompat.CATEGORY_ALARM)
                    .setAutoCancel(false)
                    .setOngoing(true)
                    .setFullScreenIntent(fullScreenPendingIntent, true)
            }
        }

        try {
            NotificationManagerCompat.from(appContext).notify(reminder.id, builder.build())
        } catch (_: SecurityException) {
            // Runtime permission revoked mid-flight
        }
    }

    fun cancelNotification(context: Context, reminderId: Int) {
        if (reminderId <= 0) return
        NotificationManagerCompat.from(context.applicationContext).cancel(reminderId)
    }

    private fun buildActionPendingIntent(
        context: Context,
        reminderId: Int,
        action: String,
        uriSuffix: String,
        snoozeMinutes: Int? = null
    ): PendingIntent {
        val intent = Intent(context, AlarmReceiver::class.java).apply {
            this.action = action
            data = Uri.parse("remi://reminder/$reminderId/$uriSuffix")
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
            if (snoozeMinutes != null) {
                putExtra(AlarmReceiver.EXTRA_SNOOZE_MINUTES, snoozeMinutes)
            }
        }
        return PendingIntent.getBroadcast(
            context,
            reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private const val ALARM_FULLSCREEN_OFFSET = 900_000
}
