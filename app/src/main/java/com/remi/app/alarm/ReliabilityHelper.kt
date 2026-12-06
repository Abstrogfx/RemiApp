package com.remi.app.alarm

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings

data class SystemReliabilityStatus(
    val notificationsGranted: Boolean = false,
    val exactAlarmsGranted: Boolean = false,
    val batteryOptimizationDisabled: Boolean = false
) {
    val allHealthy: Boolean
        get() = notificationsGranted && exactAlarmsGranted && batteryOptimizationDisabled
}

/**
 * Checks live Android permission & Doze exemption status and launches system settings
 * (crucial for Xiaomi/MIUI/HyperOS, Samsung OneUI, Oppo/ColorOS, and stock Android 12–15).
 */
object ReliabilityHelper {

    fun checkStatus(context: Context): SystemReliabilityStatus {
        val appContext = context.applicationContext
        val notificationsOk = NotificationHelper.hasNotificationPermission(appContext)
        val exactAlarmsOk = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            appContext.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true
        } else {
            true
        }
        val powerManager = appContext.getSystemService(PowerManager::class.java)
        val batteryUnrestricted =
            powerManager?.isIgnoringBatteryOptimizations(appContext.packageName) == true

        return SystemReliabilityStatus(
            notificationsGranted = notificationsOk,
            exactAlarmsGranted = exactAlarmsOk,
            batteryOptimizationDisabled = batteryUnrestricted
        )
    }

    fun openNotificationSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        launchWithAppDetailsFallback(context, intent)
    }

    fun openExactAlarmSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            launchWithAppDetailsFallback(context, intent)
        } else {
            openAppDetailsSettings(context)
        }
    }

    /**
     * Opens Remi's standard App Info page where the user can set Battery Saver to
     * "No restrictions" without needing REQUEST_IGNORE_BATTERY_OPTIMIZATIONS in the manifest.
     */
    fun openBatteryOptimizationSettings(context: Context) {
        openAppDetailsSettings(context)
    }

    private fun launchWithAppDetailsFallback(context: Context, primaryIntent: Intent) {
        val launched = runCatching {
            context.startActivity(primaryIntent)
            true
        }.getOrDefault(false)

        if (!launched) {
            openAppDetailsSettings(context)
        }
    }

    fun openAppDetailsSettings(context: Context) {
        runCatching {
            val appDetailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(appDetailsIntent)
        }
    }
}
