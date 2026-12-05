package com.remi.app.data

import android.content.Context
import android.net.Uri
import com.remi.app.alarm.AlarmScheduler
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class RemiBackupPayload(
    val version: Int = CURRENT_BACKUP_VERSION,
    val exportedAtMillis: Long = System.currentTimeMillis(),
    val reminders: List<RemiBackupItem> = emptyList()
) {
    companion object {
        const val CURRENT_BACKUP_VERSION = 1
    }
}

@Serializable
data class RemiBackupItem(
    val title: String,
    val triggerTimeMillis: Long,
    val colorHex: String = "#7C4DFF",
    val urgencyMode: String = "GENTLE",
    val repeatRule: String = "NONE",
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

object BackupManager {

    private val jsonFormat = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun encodeRemindersToJson(
        reminders: List<ReminderEntity>,
        exportedAtMillis: Long = System.currentTimeMillis()
    ): String {
        val payload = RemiBackupPayload(
            version = RemiBackupPayload.CURRENT_BACKUP_VERSION,
            exportedAtMillis = exportedAtMillis,
            reminders = reminders.map { entity ->
                RemiBackupItem(
                    title = entity.title,
                    triggerTimeMillis = entity.triggerTimeMillis,
                    colorHex = entity.colorHex,
                    urgencyMode = entity.urgencyMode,
                    repeatRule = entity.repeatRule,
                    isCompleted = entity.isCompleted,
                    completedAtMillis = entity.completedAtMillis,
                    createdAtMillis = entity.createdAtMillis
                )
            }
        )
        return jsonFormat.encodeToString(payload)
    }

    fun decodeRemindersFromJson(rawJson: String): List<ReminderEntity> {
        val trimmed = rawJson.trim()
        require(trimmed.isNotEmpty()) { "Backup file is empty." }

        val items: List<RemiBackupItem> = if (trimmed.startsWith("[")) {
            jsonFormat.decodeFromString<List<RemiBackupItem>>(trimmed)
        } else {
            jsonFormat.decodeFromString<RemiBackupPayload>(trimmed).reminders
        }

        return items
            .filter { it.title.isNotBlank() }
            .map { dto ->
                ReminderEntity(
                    id = 0,
                    title = dto.title.trim(),
                    triggerTimeMillis = dto.triggerTimeMillis,
                    colorHex = dto.colorHex,
                    urgencyMode = UrgencyMode.fromValue(dto.urgencyMode).name,
                    repeatRule = dto.repeatRule,
                    isCompleted = dto.isCompleted,
                    completedAtMillis = dto.completedAtMillis,
                    createdAtMillis = dto.createdAtMillis
                )
            }
    }

    suspend fun exportToUri(context: Context, targetUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val dao = RemiDatabase.getInstance(appContext).reminderDao()
                val allReminders = dao.getAllRemindersSnapshot()
                val jsonString = encodeRemindersToJson(allReminders)

                val outputStream = appContext.contentResolver.openOutputStream(targetUri, "wt")
                    ?: appContext.contentResolver.openOutputStream(targetUri)
                    ?: error("Unable to open destination file for writing.")

                outputStream.use { stream ->
                    stream.write(jsonString.toByteArray(StandardCharsets.UTF_8))
                    stream.flush()
                }
                allReminders.size
            }
        }

    suspend fun importFromUri(context: Context, sourceUri: Uri): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                val appContext = context.applicationContext
                val inputStream = appContext.contentResolver.openInputStream(sourceUri)
                    ?: error("Unable to open backup file for reading.")

                val jsonString = inputStream.use { stream ->
                    stream.readBytes().toString(StandardCharsets.UTF_8)
                }

                val parsedEntities = decodeRemindersFromJson(jsonString)
                val dao = RemiDatabase.getInstance(appContext).reminderDao()
                val scheduler = AlarmScheduler(appContext)

                // Deduplicate against identical existing entries to keep imports idempotent
                val existingSignatureSet = dao.getAllRemindersSnapshot()
                    .map { "${it.title}|${it.triggerTimeMillis}|${it.isCompleted}" }
                    .toHashSet()

                val toInsert = parsedEntities.filter { candidate ->
                    val sig = "${candidate.title}|${candidate.triggerTimeMillis}|${candidate.isCompleted}"
                    existingSignatureSet.add(sig)
                }

                if (toInsert.isNotEmpty()) {
                    val insertedIds = dao.insertReminders(toInsert)
                    val now = System.currentTimeMillis()
                    val activeInserted = toInsert.zip(insertedIds).mapNotNull { (entity, rowId) ->
                        if (!entity.isCompleted && rowId > 0L) {
                            entity.copy(id = rowId.toInt())
                        } else {
                            null
                        }
                    }
                    scheduler.rescheduleAllActive(activeInserted, nowMillis = now)
                }

                toInsert.size
            }
        }
}
