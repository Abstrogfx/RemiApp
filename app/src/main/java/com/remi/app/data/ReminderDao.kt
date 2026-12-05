package com.remi.app.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface ReminderDao {

    @Query("SELECT * FROM reminders WHERE isCompleted = 0 ORDER BY triggerTimeMillis ASC")
    fun getActiveReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE isCompleted = 1 ORDER BY COALESCE(completedAtMillis, triggerTimeMillis) DESC")
    fun getCompletedReminders(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders ORDER BY triggerTimeMillis ASC")
    fun getAllRemindersFlow(): Flow<List<ReminderEntity>>

    @Query("SELECT * FROM reminders WHERE id = :id LIMIT 1")
    suspend fun getReminderById(id: Int): ReminderEntity?

    @Query("SELECT * FROM reminders WHERE isCompleted = 0 ORDER BY triggerTimeMillis ASC")
    suspend fun getActiveRemindersSnapshot(): List<ReminderEntity>

    @Query("SELECT * FROM reminders ORDER BY createdAtMillis ASC")
    suspend fun getAllRemindersSnapshot(): List<ReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminder(reminder: ReminderEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertReminders(reminders: List<ReminderEntity>): List<Long>

    @Update
    suspend fun updateReminder(reminder: ReminderEntity)

    @Delete
    suspend fun deleteReminder(reminder: ReminderEntity)

    @Query("DELETE FROM reminders WHERE id = :id")
    suspend fun deleteReminderById(id: Int)

    @Query("UPDATE reminders SET isCompleted = 1, completedAtMillis = :completedAtMillis WHERE id = :id")
    suspend fun markCompleted(id: Int, completedAtMillis: Long)

    @Query("UPDATE reminders SET isCompleted = 0, completedAtMillis = NULL, triggerTimeMillis = :newTriggerTimeMillis WHERE id = :id")
    suspend fun restoreReminder(id: Int, newTriggerTimeMillis: Long)

    @Query("UPDATE reminders SET triggerTimeMillis = :newTriggerTimeMillis, isCompleted = 0, completedAtMillis = NULL WHERE id = :id")
    suspend fun updateTriggerTime(id: Int, newTriggerTimeMillis: Long)

    @Query("DELETE FROM reminders WHERE isCompleted = 1")
    suspend fun clearCompletedReminders()

    @Query("DELETE FROM reminders")
    suspend fun deleteAllReminders()
}
