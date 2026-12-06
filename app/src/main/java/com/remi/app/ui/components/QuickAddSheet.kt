package com.remi.app.ui.components

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.remi.app.data.ReminderEntity
import com.remi.app.data.RepeatRule
import com.remi.app.data.UrgencyMode
import com.remi.app.ui.theme.RemiShapesTokens
import com.remi.app.ui.theme.RemiTheme
import com.remi.app.ui.theme.RemiTypographyTokens
import com.remi.app.ui.theme.ReminderAccentPalette
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlinx.coroutines.delay

private enum class QuickTimePreset(val label: String) {
    PLUS_15_MIN("+15 min"),
    PLUS_1_HOUR("+1 hour"),
    TONIGHT_8_PM("Tonight (8 PM)"),
    TOMORROW_9_AM("Tomorrow (9 AM)"),
    CUSTOM("Custom Date/Time")
}

private enum class CustomIntervalUnit(val label: String, val multiplierMinutes: Int) {
    MINUTES("Min", 1),
    HOURS("Hours", 60),
    DAYS("Days", 24 * 60)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickAddSheet(
    existingReminder: ReminderEntity?,
    nagIntervalMinutes: Int,
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        triggerTimeMillis: Long,
        colorHex: String,
        urgencyMode: UrgencyMode,
        repeatRule: String
    ) -> Unit,
    onDelete: ((ReminderEntity) -> Unit)? = null
) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val remiColors = RemiTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val focusRequester = remember { FocusRequester() }

    val isEditing = existingReminder != null && existingReminder.id != 0
    val isRestoringCompleted = existingReminder?.isCompleted == true

    val initialNow = remember { System.currentTimeMillis() }
    val initialTriggerMillis = remember(existingReminder) {
        when {
            existingReminder == null -> computePresetMillis(QuickTimePreset.PLUS_15_MIN, initialNow)
            existingReminder.isCompleted && existingReminder.triggerTimeMillis <= initialNow -> {
                computePresetMillis(QuickTimePreset.PLUS_1_HOUR, initialNow)
            }
            else -> existingReminder.triggerTimeMillis
        }
    }

    var title by remember(existingReminder) { mutableStateOf(existingReminder?.title.orEmpty()) }
    var triggerTimeMillis by remember(existingReminder) { mutableLongStateOf(initialTriggerMillis) }
    var selectedPreset by remember(existingReminder) {
        mutableStateOf(if (existingReminder == null) QuickTimePreset.PLUS_15_MIN else null)
    }
    var selectedPalette by remember(existingReminder) {
        mutableStateOf(ReminderAccentPalette.fromHex(existingReminder?.colorHex))
    }
    var selectedUrgency by remember(existingReminder) {
        mutableStateOf(
            existingReminder?.urgencyMode?.let { UrgencyMode.fromValue(it) } ?: UrgencyMode.GENTLE
        )
    }

    val initialRepeatType = remember(existingReminder) {
        existingReminder?.repeatRule?.let { RepeatRule.parseType(it) } ?: RepeatRule.NONE
    }
    val initialCustomTotalMins = remember(existingReminder) {
        existingReminder?.repeatRule?.let { RepeatRule.parseCustomMinutes(it) }
            ?: RepeatRule.DEFAULT_CUSTOM_MINUTES
    }
    val (initialUnit, initialAmount) = remember(initialCustomTotalMins) {
        when {
            initialCustomTotalMins % (24 * 60) == 0 -> {
                CustomIntervalUnit.DAYS to (initialCustomTotalMins / (24 * 60))
            }
            initialCustomTotalMins % 60 == 0 -> {
                CustomIntervalUnit.HOURS to (initialCustomTotalMins / 60)
            }
            else -> CustomIntervalUnit.MINUTES to initialCustomTotalMins
        }
    }

    var selectedRepeatType by remember(existingReminder) { mutableStateOf(initialRepeatType) }
    var customAmountText by remember(existingReminder) { mutableStateOf(initialAmount.toString()) }
    var customUnit by remember(existingReminder) { mutableStateOf(initialUnit) }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var pendingPickedDate by remember { mutableStateOf<LocalDate?>(null) }

    // Auto-focus title input when creating a new reminder
    LaunchedEffect(existingReminder) {
        if (existingReminder == null) {
            delay(120L)
            runCatching { focusRequester.requestFocus() }
        }
    }

    val zoneId = ZoneId.systemDefault()
    val formattedSchedulePreview = remember(triggerTimeMillis) {
        val dateStr = ReminderTimeFormatter.formatDatePill(triggerTimeMillis)
        val timeStr = ReminderTimeFormatter.formatTimePill(triggerTimeMillis)
        "$dateStr • $timeStr"
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RemiShapesTokens.BottomSheetShape,
        containerColor = remiColors.surfaceCard,
        contentColor = remiColors.textPrimary,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 22.dp)
                .padding(bottom = 24.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = when {
                        isRestoringCompleted -> "Restore Reminder"
                        isEditing -> "Edit Reminder"
                        else -> "New Reminder"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = remiColors.textPrimary
                )

                if (isEditing && existingReminder != null && onDelete != null) {
                    IconButton(
                        onClick = {
                            onDelete(existingReminder)
                            onDismiss()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete reminder",
                            tint = remiColors.overdueStatus
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // 1. Auto-focused Clean Title Input
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                placeholder = {
                    Text(
                        text = "What do you need to remember?",
                        style = MaterialTheme.typography.bodyLarge,
                        color = remiColors.textSecondary
                    )
                },
                textStyle = RemiTypographyTokens.CardTitle.copy(color = remiColors.textPrimary),
                singleLine = false,
                maxLines = 3,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = remiColors.background,
                    unfocusedContainerColor = remiColors.background,
                    focusedBorderColor = selectedPalette.accentColor,
                    unfocusedBorderColor = Color.Transparent,
                    cursorColor = selectedPalette.accentColor
                ),
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = { focusManager.clearFocus() }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 2. Quick Time Chips + Live Schedule Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                SectionLabel("Schedule")

                Row(
                    modifier = Modifier
                        .clip(RemiShapesTokens.PillShape)
                        .background(selectedPalette.pillBackground(remiColors.isDark))
                        .clickable {
                            selectedPreset = QuickTimePreset.CUSTOM
                            showDatePicker = true
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = selectedPalette.accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formattedSchedulePreview,
                        style = RemiTypographyTokens.PillBadge,
                        color = remiColors.textPrimary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickTimePreset.entries.forEach { preset ->
                    val isSelected = selectedPreset == preset
                    SelectablePillChip(
                        label = preset.label,
                        selected = isSelected,
                        accentPalette = selectedPalette,
                        onClick = {
                            selectedPreset = preset
                            if (preset == QuickTimePreset.CUSTOM) {
                                showDatePicker = true
                            } else {
                                triggerTimeMillis = computePresetMillis(preset, System.currentTimeMillis())
                            }
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 3. Color Picker Row (6 circular color dots)
            SectionLabel("Accent Color")
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ReminderAccentPalette.entries.forEach { palette ->
                    val isSelected = palette == selectedPalette
                    ColorPickerDot(
                        palette = palette,
                        selected = isSelected,
                        onClick = { selectedPalette = palette }
                    )
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 4. Urgency Mode Selector (3 Pills)
            SectionLabel("Urgency Mode")
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                UrgencyMode.entries.forEach { mode ->
                    val isSelected = selectedUrgency == mode
                    val icon = when (mode) {
                        UrgencyMode.GENTLE -> Icons.Rounded.Notifications
                        UrgencyMode.PERSISTENT -> Icons.Rounded.NotificationsActive
                        UrgencyMode.ALARM -> Icons.Rounded.Alarm
                    }
                    UrgencyModePill(
                        mode = mode,
                        icon = icon,
                        selected = isSelected,
                        accentPalette = selectedPalette,
                        onClick = { selectedUrgency = mode },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = when (selectedUrgency) {
                    UrgencyMode.GENTLE -> "Standard heads-up notification with sound & vibration."
                    UrgencyMode.PERSISTENT ->
                        "Sticky notification • Re-pings every ${nagIntervalMinutes}m until Done."
                    UrgencyMode.ALARM ->
                        "Full-screen wake-up alert over the lock screen."
                },
                style = RemiTypographyTokens.StatusLabel,
                color = remiColors.textSecondary
            )

            Spacer(modifier = Modifier.height(18.dp))

            // 5. Repeat Selector
            SectionLabel("Repeat")
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RepeatRule.entries.forEach { ruleType ->
                    SelectablePillChip(
                        label = ruleType.displayName,
                        selected = selectedRepeatType == ruleType,
                        accentPalette = selectedPalette,
                        onClick = { selectedRepeatType = ruleType }
                    )
                }
            }

            AnimatedVisibility(
                visible = selectedRepeatType == RepeatRule.CUSTOM,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Every",
                        style = MaterialTheme.typography.bodyMedium,
                        color = remiColors.textSecondary
                    )

                    OutlinedTextField(
                        value = customAmountText,
                        onValueChange = { input ->
                            val digits = input.filter { it.isDigit() }.take(4)
                            customAmountText = digits
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.labelLarge.copy(color = remiColors.textPrimary),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = remiColors.background,
                            unfocusedContainerColor = remiColors.background,
                            focusedBorderColor = selectedPalette.accentColor,
                            unfocusedBorderColor = remiColors.divider
                        ),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier.width(76.dp)
                    )

                    CustomIntervalUnit.entries.forEach { unit ->
                        SelectablePillChip(
                            label = unit.label,
                            selected = customUnit == unit,
                            accentPalette = selectedPalette,
                            onClick = { customUnit = unit }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // 6. Full-width Pill Save Button in Selected Accent Color
            val canSave = title.isNotBlank()
            Button(
                onClick = {
                    val encodedRepeatRule = if (selectedRepeatType == RepeatRule.CUSTOM) {
                        val qty = (customAmountText.toIntOrNull() ?: 1).coerceAtLeast(1)
                        RepeatRule.customRule(qty * customUnit.multiplierMinutes)
                    } else {
                        selectedRepeatType.name
                    }
                    onSave(
                        title.trim(),
                        triggerTimeMillis,
                        selectedPalette.hex,
                        selectedUrgency,
                        encodedRepeatRule
                    )
                    onDismiss()
                },
                enabled = canSave,
                shape = RemiShapesTokens.PillShape,
                contentPadding = PaddingValues(vertical = 16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = selectedPalette.accentColor,
                    contentColor = selectedPalette.onAccentColor,
                    disabledContainerColor = selectedPalette.accentColor.copy(alpha = 0.38f),
                    disabledContentColor = selectedPalette.onAccentColor.copy(alpha = 0.6f)
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = when {
                        isRestoringCompleted -> "Restore & Schedule"
                        isEditing -> "Save Changes"
                        else -> "Save Reminder"
                    },
                    style = MaterialTheme.typography.titleSmall
                )
            }
        }
    }

    // Custom Date Picker Dialog
    if (showDatePicker) {
        val currentZoned = remember(triggerTimeMillis) {
            Instant.ofEpochMilli(triggerTimeMillis).atZone(zoneId)
        }
        val initialUtcMidnight = remember(currentZoned) {
            currentZoned.toLocalDate().atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialUtcMidnight)

        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
            confirmButton = {
                TextButton(
                    onClick = {
                        val pickedUtc = datePickerState.selectedDateMillis
                        pendingPickedDate = if (pickedUtc != null) {
                            Instant.ofEpochMilli(pickedUtc).atZone(ZoneOffset.UTC).toLocalDate()
                        } else {
                            currentZoned.toLocalDate()
                        }
                        showDatePicker = false
                        showTimePicker = true
                    }
                ) {
                    Text("Next", color = selectedPalette.accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancel", color = remiColors.textSecondary)
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    // Custom Time Picker Dialog
    if (showTimePicker) {
        val currentZoned = remember(triggerTimeMillis) {
            Instant.ofEpochMilli(triggerTimeMillis).atZone(zoneId)
        }
        val timePickerState = rememberTimePickerState(
            initialHour = currentZoned.hour,
            initialMinute = currentZoned.minute,
            is24Hour = DateFormat.is24HourFormat(context)
        )

        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 0.dp,
            containerColor = remiColors.surfaceCard,
            title = {
                Text(
                    text = "Select Time",
                    style = MaterialTheme.typography.titleMedium,
                    color = remiColors.textPrimary
                )
            },
            text = {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    TimePicker(state = timePickerState)
                }
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        val date = pendingPickedDate ?: currentZoned.toLocalDate()
                        val time = LocalTime.of(timePickerState.hour, timePickerState.minute)
                        triggerTimeMillis = ZonedDateTime.of(date, time, zoneId)
                            .toInstant()
                            .toEpochMilli()
                        showTimePicker = false
                    }
                ) {
                    Text("Confirm", color = selectedPalette.accentColor)
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel", color = remiColors.textSecondary)
                }
            }
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = RemiTheme.colors.textSecondary
    )
}

@Composable
private fun SelectablePillChip(
    label: String,
    selected: Boolean,
    accentPalette: ReminderAccentPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            accentPalette.pillBackground(remiColors.isDark)
        } else {
            remiColors.background
        },
        animationSpec = tween(160),
        label = "ChipBgColor"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentPalette.accentColor else Color.Transparent,
        animationSpec = tween(160),
        label = "ChipBorderColor"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) remiColors.textPrimary else remiColors.textSecondary,
        animationSpec = tween(160),
        label = "ChipTextColor"
    )

    Box(
        modifier = modifier
            .clip(RemiShapesTokens.PillShape)
            .background(bgColor)
            .border(width = 1.5.dp, color = borderColor, shape = RemiShapesTokens.PillShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = RemiTypographyTokens.PillBadge,
            color = textColor
        )
    }
}

@Composable
private fun UrgencyModePill(
    mode: UrgencyMode,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    accentPalette: ReminderAccentPalette,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            accentPalette.pillBackground(remiColors.isDark)
        } else {
            remiColors.background
        },
        animationSpec = tween(160),
        label = "UrgencyBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) accentPalette.accentColor else Color.Transparent,
        animationSpec = tween(160),
        label = "UrgencyBorder"
    )
    val contentColor = if (selected) remiColors.textPrimary else remiColors.textSecondary
    val iconTint = if (selected) accentPalette.accentColor else remiColors.textSecondary

    Row(
        modifier = modifier
            .clip(RemiShapesTokens.PillShape)
            .background(bgColor)
            .border(width = 1.5.dp, color = borderColor, shape = RemiShapesTokens.PillShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = mode.displayName,
            style = RemiTypographyTokens.PillBadge,
            color = contentColor,
            maxLines = 1
        )
    }
}

@Composable
private fun ColorPickerDot(
    palette: ReminderAccentPalette,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.12f else 1f,
        animationSpec = tween(160),
        label = "ColorDotScale"
    )

    Box(
        modifier = modifier
            .size(40.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .then(
                if (selected) {
                    Modifier.border(
                        width = 2.5.dp,
                        color = RemiTheme.colors.textPrimary,
                        shape = CircleShape
                    )
                } else {
                    Modifier
                }
            )
            .padding(if (selected) 4.dp else 2.dp)
            .clip(CircleShape)
            .background(palette.accentColor)
            .clickable(
                role = Role.RadioButton,
                onClickLabel = palette.displayName,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = palette.displayName,
                tint = palette.onAccentColor,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

private fun computePresetMillis(
    preset: QuickTimePreset,
    nowMillis: Long,
    zoneId: ZoneId = ZoneId.systemDefault()
): Long {
    val nowZoned = Instant.ofEpochMilli(nowMillis).atZone(zoneId).withSecond(0).withNano(0)
    return when (preset) {
        QuickTimePreset.PLUS_15_MIN -> nowMillis + 15L * 60_000L
        QuickTimePreset.PLUS_1_HOUR -> nowMillis + 60L * 60_000L
        QuickTimePreset.TONIGHT_8_PM -> {
            val todayEightPm = nowZoned.withHour(20).withMinute(0)
            val target = if (todayEightPm.toInstant().toEpochMilli() > nowMillis) {
                todayEightPm
            } else {
                todayEightPm.plusDays(1)
            }
            target.toInstant().toEpochMilli()
        }
        QuickTimePreset.TOMORROW_9_AM -> {
            nowZoned.plusDays(1).withHour(9).withMinute(0).toInstant().toEpochMilli()
        }
        QuickTimePreset.CUSTOM -> nowMillis + 60L * 60_000L
    }
}
