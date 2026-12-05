package com.remi.app.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.time.Instant
import java.time.ZoneId

@Entity(tableName = "reminders")
data class ReminderEntity(
    @PrimaryKey(autoGenerate = true) val id: Int = 0,
    val title: String,
    val triggerTimeMillis: Long,
    val colorHex: String = "#7C4DFF",          // e.g., "#7C4DFF"
    val urgencyMode: String = "GENTLE",        // "GENTLE", "PERSISTENT", "ALARM"
    val repeatRule: String = "NONE",           // "NONE", "DAILY", "WEEKLY", "MONTHLY", or "CUSTOM:<minutes>"
    val isCompleted: Boolean = false,
    val completedAtMillis: Long? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class UrgencyMode(val displayName: String, val subtitle: String) {
    GENTLE(
        displayName = "Gentle",
        subtitle = "Standard heads-up notification"
    ),
    PERSISTENT(
        displayName = "Persistent",
        subtitle = "Sticky + nags periodically until done"
    ),
    ALARM(
        displayName = "Alarm",
        subtitle = "Full-screen wake-up alert"
    );

    companion object {
        fun fromValue(value: String): UrgencyMode {
            return entries.firstOrNull { it.name.equals(value, ignoreCase = true) } ?: GENTLE
        }
    }
}

enum class RepeatRule(val displayName: String) {
    NONE("Once"),
    DAILY("Daily"),
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    CUSTOM("Custom Interval");

    companion object {
        private const val CUSTOM_PREFIX = "CUSTOM:"
        const val DEFAULT_CUSTOM_MINUTES = 120

        fun customRule(intervalMinutes: Int): String {
            return "$CUSTOM_PREFIX${intervalMinutes.coerceAtLeast(1)}"
        }

        fun parseType(rule: String): RepeatRule {
            if (rule.startsWith(CUSTOM_PREFIX, ignoreCase = true)) {
                return CUSTOM
            }
            return entries.firstOrNull { it.name.equals(rule, ignoreCase = true) } ?: NONE
        }

        fun parseCustomMinutes(rule: String): Int? {
            if (!rule.startsWith(CUSTOM_PREFIX, ignoreCase = true)) return null
            return rule.substringAfter(':').toIntOrNull()?.takeIf { it > 0 }
        }

        fun isRecurring(rule: String): Boolean = parseType(rule) != NONE

        fun formatDisplayLabel(rule: String): String {
            return when (val type = parseType(rule)) {
                CUSTOM -> {
                    val mins = parseCustomMinutes(rule) ?: DEFAULT_CUSTOM_MINUTES
                    when {
                        mins % (24 * 60) == 0 -> {
                            val days = mins / (24 * 60)
                            if (days == 1) "Every day" else "Every $days days"
                        }
                        mins % 60 == 0 -> {
                            val hours = mins / 60
                            if (hours == 1) "Every hour" else "Every $hours hours"
                        }
                        else -> "Every $mins min"
                    }
                }
                else -> type.displayName
            }
        }

        fun computeNextTriggerMillis(
            currentTriggerMillis: Long,
            rule: String,
            nowMillis: Long = System.currentTimeMillis(),
            zoneId: ZoneId = ZoneId.systemDefault()
        ): Long? {
            val type = parseType(rule)
            if (type == NONE) return null

            var zoned = Instant.ofEpochMilli(currentTriggerMillis).atZone(zoneId)
            val customMins = (parseCustomMinutes(rule) ?: DEFAULT_CUSTOM_MINUTES).toLong()

            do {
                zoned = when (type) {
                    NONE -> return null
                    DAILY -> zoned.plusDays(1)
                    WEEKLY -> zoned.plusWeeks(1)
                    MONTHLY -> zoned.plusMonths(1)
                    CUSTOM -> zoned.plusMinutes(customMins)
                }
            } while (zoned.toInstant().toEpochMilli() <= nowMillis)

            return zoned.toInstant().toEpochMilli()
        }
    }
}
