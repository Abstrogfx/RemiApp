package com.remi.app.ui

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.remi.app.alarm.AlarmAlertController
import com.remi.app.alarm.AlarmReceiver
import com.remi.app.alarm.AlarmScheduler
import com.remi.app.alarm.NotificationHelper
import com.remi.app.data.AppThemeMode
import com.remi.app.data.BackupManager
import com.remi.app.data.PreferencesManager
import com.remi.app.data.RemiDatabase
import com.remi.app.data.ReminderDao
import com.remi.app.data.ReminderEntity
import com.remi.app.data.RepeatRule
import com.remi.app.data.UrgencyMode
import com.remi.app.data.UserPreferences
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class RemiSnackbarEvent(
    val message: String,
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

class RemiViewModel(
    private val appContext: Context,
    private val reminderDao: ReminderDao,
    private val preferencesManager: PreferencesManager,
    private val alarmScheduler: AlarmScheduler
) : ViewModel() {

    val activeReminders: StateFlow<List<ReminderEntity>> = reminderDao
        .getActiveReminders()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val completedReminders: StateFlow<List<ReminderEntity>> = reminderDao
        .getCompletedReminders()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = emptyList()
        )

    val userPreferences: StateFlow<UserPreferences> = preferencesManager
        .userPreferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = UserPreferences()
        )

    private val _snackbarEvents = MutableSharedFlow<RemiSnackbarEvent>(extraBufferCapacity = 1)
    val snackbarEvents: SharedFlow<RemiSnackbarEvent> = _snackbarEvents.asSharedFlow()

    fun saveReminder(
        existingReminder: ReminderEntity?,
        title: String,
        triggerTimeMillis: Long,
        colorHex: String,
        urgencyMode: UrgencyMode,
        repeatRule: String
    ) {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isEmpty()) return

        viewModelScope.launch {
            if (existingReminder == null || existingReminder.id == 0) {
                val newEntity = ReminderEntity(
                    title = trimmedTitle,
                    triggerTimeMillis = triggerTimeMillis,
                    colorHex = colorHex,
                    urgencyMode = urgencyMode.name,
                    repeatRule = repeatRule,
                    isCompleted = false,
                    completedAtMillis = null
                )
                val insertedId = reminderDao.insertReminder(newEntity).toInt()
                alarmScheduler.schedule(newEntity.copy(id = insertedId))
            } else {
                val updatedEntity = existingReminder.copy(
                    title = trimmedTitle,
                    triggerTimeMillis = triggerTimeMillis,
                    colorHex = colorHex,
                    urgencyMode = urgencyMode.name,
                    repeatRule = repeatRule,
                    isCompleted = false,
                    completedAtMillis = null
                )
                AlarmAlertController.stopIfMatching(appContext, updatedEntity.id)
                NotificationHelper.cancelNotification(appContext, updatedEntity.id)
                reminderDao.updateReminder(updatedEntity)
                alarmScheduler.schedule(updatedEntity)
            }
        }
    }

    fun completeReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            val completionResult = AlarmReceiver.performComplete(appContext, reminder.id)
                ?: return@launch
            val isRecurring = RepeatRule.isRecurring(completionResult.previousReminder.repeatRule)
            val message = if (isRecurring) {
                "Completed \"${reminder.title}\" • Next scheduled"
            } else {
                "Completed \"${reminder.title}\""
            }
            _snackbarEvents.tryEmit(
                RemiSnackbarEvent(
                    message = message,
                    actionLabel = "Undo",
                    onAction = { undoCompletion(completionResult) }
                )
            )
        }
    }

    private fun undoCompletion(result: AlarmReceiver.CompletionResult) {
        viewModelScope.launch {
            AlarmReceiver.undoComplete(appContext, result)
        }
    }

    fun deleteReminder(reminder: ReminderEntity) {
        viewModelScope.launch {
            AlarmAlertController.stopIfMatching(appContext, reminder.id)
            NotificationHelper.cancelNotification(appContext, reminder.id)
            alarmScheduler.cancelAllForReminder(reminder.id)
            reminderDao.deleteReminderById(reminder.id)
        }
    }

    fun clearCompletedReminders() {
        viewModelScope.launch {
            reminderDao.clearCompletedReminders()
        }
    }

    fun setThemeMode(mode: AppThemeMode) {
        viewModelScope.launch {
            preferencesManager.setThemeMode(mode)
        }
    }

    fun setSnoozePreset1Minutes(minutes: Int) {
        viewModelScope.launch {
            preferencesManager.setSnoozePreset1Minutes(minutes)
        }
    }

    fun setSnoozePreset2Minutes(minutes: Int) {
        viewModelScope.launch {
            preferencesManager.setSnoozePreset2Minutes(minutes)
        }
    }

    fun setNagIntervalMinutes(minutes: Int) {
        viewModelScope.launch {
            preferencesManager.setNagIntervalMinutes(minutes)
        }
    }

    fun exportBackupToUri(targetUri: Uri) {
        viewModelScope.launch {
            BackupManager.exportToUri(appContext, targetUri)
                .onSuccess { count ->
                    _snackbarEvents.tryEmit(
                        RemiSnackbarEvent("Exported $count reminders to JSON backup.")
                    )
                }
                .onFailure { error ->
                    _snackbarEvents.tryEmit(
                        RemiSnackbarEvent(
                            "Backup failed: ${error.localizedMessage ?: "Unable to write file"}"
                        )
                    )
                }
        }
    }

    fun importBackupFromUri(sourceUri: Uri) {
        viewModelScope.launch {
            BackupManager.importFromUri(appContext, sourceUri)
                .onSuccess { count ->
                    val msg = if (count == 0) {
                        "All reminders in this backup are already present."
                    } else {
                        "Restored $count reminders and scheduled active alarms."
                    }
                    _snackbarEvents.tryEmit(RemiSnackbarEvent(msg))
                }
                .onFailure { error ->
                    _snackbarEvents.tryEmit(
                        RemiSnackbarEvent(
                            "Restore failed: ${error.localizedMessage ?: "Invalid backup JSON"}"
                        )
                    )
                }
        }
    }

    companion object {
        fun factory(context: Context): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    val dao = RemiDatabase.getInstance(appContext).reminderDao()
                    val prefs = PreferencesManager.getInstance(appContext)
                    val scheduler = AlarmScheduler(appContext)
                    return RemiViewModel(appContext, dao, prefs, scheduler) as T
                }
            }
        }
    }
}
