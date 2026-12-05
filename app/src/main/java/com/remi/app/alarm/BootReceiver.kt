package com.remi.app.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.remi.app.data.RemiDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Reschedules all active reminders with AlarmManager after device reboot, app update,
 * or system clock/timezone adjustments.
 */
class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action !in SUPPORTED_ACTIONS) return

        val appContext = context.applicationContext
        val pendingResult = goAsync()

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                NotificationHelper.createNotificationChannels(appContext)
                val activeReminders = RemiDatabase
                    .getInstance(appContext)
                    .reminderDao()
                    .getActiveRemindersSnapshot()

                if (activeReminders.isNotEmpty()) {
                    AlarmScheduler(appContext).rescheduleAllActive(activeReminders)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private val SUPPORTED_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            "android.intent.action.QUICKBOOT_POWERON",
            "com.htc.intent.action.QUICKBOOT_POWERON",
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED
        )
    }
}
