package com.remi.app

import com.remi.app.alarm.SystemReliabilityStatus
import com.remi.app.data.BackupManager
import com.remi.app.data.PreferencesManager
import com.remi.app.data.ReminderEntity
import com.remi.app.data.RepeatRule
import com.remi.app.data.UrgencyMode
import com.remi.app.ui.components.ReminderTimeFormatter
import com.remi.app.ui.theme.ReminderAccentPalette
import java.time.ZoneOffset
import java.time.ZonedDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

    @Test
    fun paletteLookup_matchesSpecHexTokens() {
        assertEquals(ReminderAccentPalette.LAVENDER_PURPLE, ReminderAccentPalette.fromHex("#7C4DFF"))
        assertEquals(ReminderAccentPalette.BLOSSOM_PINK, ReminderAccentPalette.fromHex("#e040fb"))
        assertEquals(ReminderAccentPalette.MINT_TEAL, ReminderAccentPalette.fromHex("#26C6DA"))
        assertEquals(ReminderAccentPalette.LEAF_GREEN, ReminderAccentPalette.fromHex("#43A047"))
        assertEquals(ReminderAccentPalette.WARM_AMBER, ReminderAccentPalette.fromHex("#FFB300"))
        assertEquals(ReminderAccentPalette.CORAL_RED, ReminderAccentPalette.fromHex("#FF5252"))
        assertEquals(ReminderAccentPalette.LAVENDER_PURPLE, ReminderAccentPalette.fromHex("unknown"))
    }

    @Test
    fun urgencyAndRepeatRules_computeCorrectly() {
        assertEquals(UrgencyMode.PERSISTENT, UrgencyMode.fromValue("persistent"))
        assertNull(RepeatRule.computeNextTriggerMillis(1_000L, "NONE", nowMillis = 2_000L))

        val base = 1_700_000_000_000L
        val nextDaily = RepeatRule.computeNextTriggerMillis(
            currentTriggerMillis = base,
            rule = "DAILY",
            nowMillis = base + 1_000L,
            zoneId = ZoneOffset.UTC
        )
        assertNotNull(nextDaily)
        assertEquals(base + 86_400_000L, nextDaily)

        val customRule = RepeatRule.customRule(45)
        assertTrue(RepeatRule.isRecurring(customRule))
        assertEquals(45, RepeatRule.parseCustomMinutes(customRule))
    }

    @Test
    fun snoozeLabels_formatCleanly() {
        assertEquals("+15m", PreferencesManager.formatSnoozeActionLabel(15))
        assertEquals("+1h", PreferencesManager.formatSnoozeActionLabel(60))
        assertEquals("15 min", PreferencesManager.formatDurationLabel(15))
        assertEquals("1 hour", PreferencesManager.formatDurationLabel(60))
    }

    @Test
    fun reminderTimeFormatter_matchesSpecFormats() {
        val now = ZonedDateTime.of(2026, 5, 2, 16, 38, 0, 0, ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()

        val in45m = ReminderTimeFormatter.formatRelativeStatus(
            triggerTimeMillis = now + 45L * 60_000L,
            nowMillis = now,
            zoneId = ZoneOffset.UTC
        )
        assertEquals("In 45 mins", in45m.text)
        assertFalse(in45m.isOverdue)

        val overdue10m = ReminderTimeFormatter.formatRelativeStatus(
            triggerTimeMillis = now - 10L * 60_000L,
            nowMillis = now,
            zoneId = ZoneOffset.UTC
        )
        assertEquals("Overdue by 10m", overdue10m.text)
        assertTrue(overdue10m.isOverdue)

        val completedStr = ReminderTimeFormatter.formatCompletedTimestamp(
            epochMillis = now,
            zoneId = ZoneOffset.UTC
        )
        assertEquals("At 4:38 PM, Sat, May 2, 2026", completedStr)
    }

    @Test
    fun backupJson_roundTripsRemindersAccurately() {
        val sample = listOf(
            ReminderEntity(
                id = 42,
                title = "Pay electricity bill",
                triggerTimeMillis = 1_780_000_000_000L,
                colorHex = "#FF5252",
                urgencyMode = "PERSISTENT",
                repeatRule = "MONTHLY",
                isCompleted = false,
                completedAtMillis = null,
                createdAtMillis = 1_779_000_000_000L
            ),
            ReminderEntity(
                id = 43,
                title = "Morning workout",
                triggerTimeMillis = 1_780_010_000_000L,
                colorHex = "#43A047",
                urgencyMode = "ALARM",
                repeatRule = "DAILY",
                isCompleted = true,
                completedAtMillis = 1_780_010_500_000L,
                createdAtMillis = 1_779_500_000_000L
            )
        )

        val json = BackupManager.encodeRemindersToJson(sample, exportedAtMillis = 1_780_020_000_000L)
        val restored = BackupManager.decodeRemindersFromJson(json)

        assertEquals(2, restored.size)
        assertEquals("Pay electricity bill", restored[0].title)
        assertEquals("#FF5252", restored[0].colorHex)
        assertEquals("PERSISTENT", restored[0].urgencyMode)
        assertEquals("MONTHLY", restored[0].repeatRule)
        assertFalse(restored[0].isCompleted)

        assertEquals("Morning workout", restored[1].title)
        assertTrue(restored[1].isCompleted)
        assertEquals(1_780_010_500_000L, restored[1].completedAtMillis)
    }

    @Test
    fun systemReliabilityStatus_evaluatesAllHealthy() {
        assertFalse(SystemReliabilityStatus(true, true, false).allHealthy)
        assertTrue(SystemReliabilityStatus(true, true, true).allHealthy)
    }
}
