package com.remi.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import com.remi.app.AlarmActivity
import com.remi.app.data.PreferencesManager
import com.remi.app.data.RemiDatabase
import com.remi.app.data.ReminderEntity
import com.remi.app.data.RepeatRule
import com.remi.app.data.UrgencyMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Fires Gentle, Persistent/Nagging, and Full-Screen Alarm reminders and handles
 * inline notification actions (✓ Done, +15m, +1h) without opening the app.
 */
class AlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val reminderId = intent.getIntExtra(EXTRA_REMINDER_ID, -1)
        if (reminderId <= 0) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        val powerManager = appContext.getSystemService(PowerManager::class.java)
        val wakeLock = powerManager?.newWakeLock(
            PowerManager.PARTIAL_WAKE_LOCK,
            "remi:alarm_receiver_wakelock"
        )?.apply {
            setReferenceCounted(false)
            acquire(WAKELOCK_TIMEOUT_MS)
        }

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                when (action) {
                    ACTION_TRIGGER_REMINDER -> {
                        handleTrigger(appContext, reminderId, isNagPing = false)
                    }
                    ACTION_NAG_REMINDER -> {
                        handleTrigger(appContext, reminderId, isNagPing = true)
                    }
                    ACTION_DONE -> {
                        performComplete(appContext, reminderId)
                    }
                    ACTION_SNOOZE -> {
                        val snoozeMins = intent.getIntExtra(
                            EXTRA_SNOOZE_MINUTES,
                            PreferencesManager.DEFAULT_SNOOZE_PRESET_1_MINUTES
                        )
                        performSnooze(appContext, reminderId, snoozeMins)
                    }
                }
            } finally {
                runCatching {
                    if (wakeLock?.isHeld == true) {
                        wakeLock.release()
                    }
                }
                pendingResult.finish()
            }
        }
    }

    private suspend fun handleTrigger(
        appContext: Context,
        reminderId: Int,
        isNagPing: Boolean
    ) {
        val dao = RemiDatabase.getInstance(appContext).reminderDao()
        val scheduler = AlarmScheduler(appContext)
        val reminder = dao.getReminderById(reminderId)

        if (reminder == null || reminder.isCompleted) {
            scheduler.cancelAllForReminder(reminderId)
            NotificationHelper.cancelNotification(appContext, reminderId)
            AlarmAlertController.stopIfMatching(appContext, reminderId)
            return
        }

        val preferences = PreferencesManager.getInstance(appContext).getSnapshot()
        val urgency = UrgencyMode.fromValue(reminder.urgencyMode)

        NotificationHelper.showReminderNotification(
            context = appContext,
            reminder = reminder,
            preferences = preferences,
            isNagPing = isNagPing
        )

        when (urgency) {
            UrgencyMode.GENTLE -> Unit
            UrgencyMode.PERSISTENT -> {
                scheduler.scheduleNagFollowUp(
                    reminderId = reminder.id,
                    delayMinutes = preferences.nagIntervalMinutes
                )
            }
            UrgencyMode.ALARM -> {
                AlarmAlertController.start(appContext, reminder.id)
                // Also try launching AlarmActivity directly when foreground/permitted
                runCatching {
                    val fullScreenIntent = Intent(appContext, AlarmActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                        putExtra(EXTRA_REMINDER_ID, reminder.id)
                    }
                    appContext.startActivity(fullScreenIntent)
                }
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER_REMINDER = "com.remi.app.action.TRIGGER_REMINDER"
        const val ACTION_NAG_REMINDER = "com.remi.app.action.NAG_REMINDER"
        const val ACTION_DONE = "com.remi.app.action.DONE"
        const val ACTION_SNOOZE = "com.remi.app.action.SNOOZE"

        const val EXTRA_REMINDER_ID = "extra_reminder_id"
        const val EXTRA_SNOOZE_MINUTES = "extra_snooze_minutes"

        private const val WAKELOCK_TIMEOUT_MS = 10_000L

        data class CompletionResult(
            val previousReminder: ReminderEntity,
            val completedHistoryId: Int?
        )

        suspend fun performComplete(context: Context, reminderId: Int): CompletionResult? {
            val appContext = context.applicationContext
            val dao = RemiDatabase.getInstance(appContext).reminderDao()
            val scheduler = AlarmScheduler(appContext)

            AlarmAlertController.stopIfMatching(appContext, reminderId)
            NotificationHelper.cancelNotification(appContext, reminderId)
            scheduler.cancelAllForReminder(reminderId)

            val reminder = dao.getReminderById(reminderId) ?: return null
            val now = System.currentTimeMillis()
            val nextTrigger = RepeatRule.computeNextTriggerMillis(
                currentTriggerMillis = reminder.triggerTimeMillis,
                rule = reminder.repeatRule,
                nowMillis = now
            )

            return if (nextTrigger != null) {
                val historyId = dao.insertReminder(
                    reminder.copy(
                        id = 0,
                        repeatRule = RepeatRule.NONE.name,
                        isCompleted = true,
                        completedAtMillis = now
                    )
                ).toInt()
                dao.updateTriggerTime(reminder.id, nextTrigger)
                scheduler.schedule(
                    reminder.copy(
                        triggerTimeMillis = nextTrigger,
                        isCompleted = false,
                        completedAtMillis = null
                    )
                )
                CompletionResult(
                    previousReminder = reminder,
                    completedHistoryId = historyId
                )
            } else {
                dao.markCompleted(reminder.id, now)
                CompletionResult(
                    previousReminder = reminder,
                    completedHistoryId = null
                )
            }
        }

        suspend fun undoComplete(context: Context, result: CompletionResult) {
            val appContext = context.applicationContext
            val dao = RemiDatabase.getInstance(appContext).reminderDao()
            val scheduler = AlarmScheduler(appContext)
            val original = result.previousReminder

            AlarmAlertController.stopIfMatching(appContext, original.id)
            NotificationHelper.cancelNotification(appContext, original.id)
            scheduler.cancelAllForReminder(original.id)

            if (result.completedHistoryId != null && result.completedHistoryId > 0) {
                dao.deleteReminderById(result.completedHistoryId)
            }

            val restored = original.copy(
                isCompleted = false,
                completedAtMillis = null
            )
            dao.updateReminder(restored)

            if (restored.triggerTimeMillis > System.currentTimeMillis()) {
                scheduler.schedule(restored)
            }
        }

        suspend fun performSnooze(
            context: Context,
            reminderId: Int,
            snoozeMinutes: Int
        ) {
            val appContext = context.applicationContext
            val dao = RemiDatabase.getInstance(appContext).reminderDao()
            val scheduler = AlarmScheduler(appContext)

            AlarmAlertController.stopIfMatching(appContext, reminderId)
            NotificationHelper.cancelNotification(appContext, reminderId)
            scheduler.cancelAllForReminder(reminderId)

            val reminder = dao.getReminderById(reminderId) ?: return
            val safeMinutes = snoozeMinutes.coerceAtLeast(1)
            val newTriggerMillis = System.currentTimeMillis() + safeMinutes * 60_000L

            dao.updateTriggerTime(reminder.id, newTriggerMillis)
            scheduler.schedule(
                reminder.copy(
                    triggerTimeMillis = newTriggerMillis,
                    isCompleted = false,
                    completedAtMillis = null
                )
            )
        }
    }
}
