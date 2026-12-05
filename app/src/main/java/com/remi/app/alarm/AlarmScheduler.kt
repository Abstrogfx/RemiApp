package com.remi.app.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.remi.app.data.ReminderEntity

/**
 * Bulletproof AlarmManager scheduler using setExactAndAllowWhileIdle() for Doze-safe delivery.
 */
class AlarmScheduler(context: Context) {

    private val appContext: Context = context.applicationContext
    private val alarmManager: AlarmManager? = appContext.getSystemService(AlarmManager::class.java)

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun schedule(reminder: ReminderEntity) {
        if (reminder.id <= 0 || reminder.isCompleted) {
            if (reminder.id > 0) cancelAllForReminder(reminder.id)
            return
        }

        // Clear any stale nagging follow-up before scheduling primary alarm
        cancelNagFollowUp(reminder.id)

        val safeTriggerAtMillis = reminder.triggerTimeMillis.coerceAtLeast(
            System.currentTimeMillis() + MIN_FUTURE_DELAY_MS
        )
        val pendingIntent = buildTriggerPendingIntent(reminder.id)
        scheduleExactRtcWakeup(safeTriggerAtMillis, pendingIntent)
    }

    fun scheduleNagFollowUp(reminderId: Int, delayMinutes: Int) {
        if (reminderId <= 0) return
        val delayMillis = delayMinutes.coerceAtLeast(1) * 60_000L
        val triggerAtMillis = System.currentTimeMillis() + delayMillis
        val pendingIntent = buildNagPendingIntent(reminderId)
        scheduleExactRtcWakeup(triggerAtMillis, pendingIntent)
    }

    fun cancelPrimaryAlarm(reminderId: Int) {
        if (reminderId <= 0) return
        alarmManager?.cancel(buildTriggerPendingIntent(reminderId))
    }

    fun cancelNagFollowUp(reminderId: Int) {
        if (reminderId <= 0) return
        alarmManager?.cancel(buildNagPendingIntent(reminderId))
    }

    fun cancelAllForReminder(reminderId: Int) {
        if (reminderId <= 0) return
        cancelPrimaryAlarm(reminderId)
        cancelNagFollowUp(reminderId)
    }

    fun rescheduleAllActive(
        activeReminders: List<ReminderEntity>,
        nowMillis: Long = System.currentTimeMillis()
    ) {
        activeReminders.forEach { reminder ->
            if (!reminder.isCompleted && reminder.id > 0) {
                val targetMillis = if (reminder.triggerTimeMillis <= nowMillis) {
                    nowMillis + REBOOT_OVERDUE_DISPATCH_DELAY_MS
                } else {
                    reminder.triggerTimeMillis
                }
                val pendingIntent = buildTriggerPendingIntent(reminder.id)
                scheduleExactRtcWakeup(targetMillis, pendingIntent)
            }
        }
    }

    private fun scheduleExactRtcWakeup(triggerAtMillis: Long, pendingIntent: PendingIntent) {
        val manager = alarmManager ?: return
        try {
            if (canScheduleExactAlarms()) {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            } else {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
            }
        } catch (_: SecurityException) {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtMillis,
                pendingIntent
            )
        }
    }

    private fun buildTriggerPendingIntent(reminderId: Int): PendingIntent {
        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_TRIGGER_REMINDER
            data = Uri.parse("remi://reminder/$reminderId/trigger")
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun buildNagPendingIntent(reminderId: Int): PendingIntent {
        val intent = Intent(appContext, AlarmReceiver::class.java).apply {
            action = AlarmReceiver.ACTION_NAG_REMINDER
            data = Uri.parse("remi://reminder/$reminderId/nag")
            putExtra(AlarmReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        return PendingIntent.getBroadcast(
            appContext,
            NAG_REQUEST_OFFSET + reminderId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        private const val MIN_FUTURE_DELAY_MS = 500L
        private const val REBOOT_OVERDUE_DISPATCH_DELAY_MS = 2_500L
        private const val NAG_REQUEST_OFFSET = 500_000
    }
}
