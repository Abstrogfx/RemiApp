package com.remi.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.remi.app.data.ReminderEntity
import com.remi.app.data.RepeatRule
import com.remi.app.data.UrgencyMode
import com.remi.app.ui.theme.RemiShapesTokens
import com.remi.app.ui.theme.RemiTheme
import com.remi.app.ui.theme.RemiTypographyTokens
import com.remi.app.ui.theme.ReminderAccentPalette
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

data class StatusLabelUi(
    val text: String,
    val isOverdue: Boolean
)

object ReminderTimeFormatter {

    private val sameYearDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d", Locale.ENGLISH)
    private val diffYearDateFormatter = DateTimeFormatter.ofPattern("EEE, MMM d, yyyy", Locale.ENGLISH)
    private val timeFormatter = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private val completedFormatter = DateTimeFormatter.ofPattern("'At' h:mm a, EEE, MMM d, yyyy", Locale.ENGLISH)

    fun formatRelativeStatus(
        triggerTimeMillis: Long,
        nowMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): StatusLabelUi {
        val diffMillis = triggerTimeMillis - nowMillis
        if (diffMillis <= 0L) {
            val overdueMinutes = (-diffMillis) / 60_000L
            val label = when {
                overdueMinutes < 1L -> "Time is up"
                overdueMinutes < 60L -> "Overdue by ${overdueMinutes}m"
                overdueMinutes < 24L * 60L -> {
                    val hours = overdueMinutes / 60L
                    val mins = overdueMinutes % 60L
                    if (mins == 0L) "Overdue by ${hours}h" else "Overdue by ${hours}h ${mins}m"
                }
                else -> {
                    val days = overdueMinutes / (24L * 60L)
                    if (days == 1L) "Overdue by 1 day" else "Overdue by $days days"
                }
            }
            return StatusLabelUi(text = label, isOverdue = true)
        }

        val nowDate = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val triggerDate = Instant.ofEpochMilli(triggerTimeMillis).atZone(zoneId).toLocalDate()
        val dayDiff = ChronoUnit.DAYS.between(nowDate, triggerDate)
        val ceilMinutes = (diffMillis + 59_999L) / 60_000L

        val label = when {
            ceilMinutes <= 1L -> "In 1 min"
            ceilMinutes < 60L -> "In $ceilMinutes mins"
            diffMillis < 12L * 3_600_000L -> {
                val hours = diffMillis / 3_600_000L
                val mins = (diffMillis % 3_600_000L) / 60_000L
                if (mins == 0L) "In ${hours}h" else "In ${hours}h ${mins}m"
            }
            dayDiff == 0L -> {
                val hours = diffMillis / 3_600_000L
                val mins = (diffMillis % 3_600_000L) / 60_000L
                if (mins == 0L) "In ${hours}h" else "In ${hours}h ${mins}m"
            }
            dayDiff == 1L -> "Tomorrow"
            else -> "In $dayDiff days"
        }
        return StatusLabelUi(text = label, isOverdue = false)
    }

    fun formatDatePill(
        epochMillis: Long,
        nowMillis: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        val zoned = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val nowYear = Instant.ofEpochMilli(nowMillis).atZone(zoneId).year
        return if (zoned.year == nowYear) {
            zoned.format(sameYearDateFormatter)
        } else {
            zoned.format(diffYearDateFormatter)
        }
    }

    fun formatTimePill(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(timeFormatter)
    }

    fun formatCompletedTimestamp(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault()
    ): String {
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(completedFormatter)
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReminderCard(
    reminder: ReminderEntity,
    nowMillis: Long,
    onCompleteClick: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    val palette = remember(reminder.colorHex) { ReminderAccentPalette.fromHex(reminder.colorHex) }
    val urgency = remember(reminder.urgencyMode) { UrgencyMode.fromValue(reminder.urgencyMode) }
    val isRecurring = remember(reminder.repeatRule) { RepeatRule.isRecurring(reminder.repeatRule) }

    val status = remember(reminder.triggerTimeMillis, nowMillis) {
        ReminderTimeFormatter.formatRelativeStatus(reminder.triggerTimeMillis, nowMillis)
    }
    val dateBadge = remember(reminder.triggerTimeMillis, nowMillis) {
        ReminderTimeFormatter.formatDatePill(reminder.triggerTimeMillis, nowMillis)
    }
    val timeBadge = remember(reminder.triggerTimeMillis) {
        ReminderTimeFormatter.formatTimePill(reminder.triggerTimeMillis)
    }

    val haptic = LocalHapticFeedback.current
    val coroutineScope = rememberCoroutineScope()
    var isCompleting by remember(reminder.id, reminder.triggerTimeMillis) { mutableStateOf(false) }

    val cardAlpha by animateFloatAsState(
        targetValue = if (isCompleting && !isRecurring) 0f else 1f,
        animationSpec = tween(durationMillis = 230),
        label = "ReminderCardAlpha"
    )
    val cardScale by animateFloatAsState(
        targetValue = if (isCompleting && !isRecurring) 0.95f else 1f,
        animationSpec = tween(durationMillis = 230),
        label = "ReminderCardScale"
    )

    Surface(
        onClick = {
            if (!isCompleting) onEditClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                alpha = cardAlpha
                scaleX = cardScale
                scaleY = cardScale
            },
        shape = RemiShapesTokens.ReminderCardShape,
        color = remiColors.surfaceCard,
        shadowElevation = if (remiColors.isDark) 0.dp else 2.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = status.text,
                    style = RemiTypographyTokens.StatusLabel,
                    color = if (status.isOverdue) remiColors.overdueStatus else remiColors.textSecondary
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = reminder.title,
                    style = RemiTypographyTokens.CardTitle,
                    color = remiColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(12.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PastelPillBadge(
                        text = dateBadge,
                        backgroundColor = palette.pillBackground(remiColors.isDark),
                        contentColor = palette.pillContentColor(remiColors.isDark)
                    )
                    PastelPillBadge(
                        text = timeBadge,
                        backgroundColor = palette.pillBackground(remiColors.isDark),
                        contentColor = palette.pillContentColor(remiColors.isDark)
                    )
                    if (isRecurring) {
                        Box(
                            modifier = Modifier
                                .height(26.dp)
                                .clip(RemiShapesTokens.PillShape)
                                .background(palette.pillBackground(remiColors.isDark))
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Repeat,
                                contentDescription = RepeatRule.formatDisplayLabel(reminder.repeatRule),
                                tint = palette.accentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.width(16.dp))

            CompletionRingButton(
                palette = palette,
                urgencyMode = urgency,
                isCompleting = isCompleting,
                onClick = {
                    if (!isCompleting) {
                        isCompleting = true
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        coroutineScope.launch {
                            delay(210L)
                            onCompleteClick()
                            if (isRecurring) {
                                delay(160L)
                                isCompleting = false
                            }
                        }
                    }
                }
            )
        }
    }
}

@Composable
private fun PastelPillBadge(
    text: String,
    backgroundColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RemiShapesTokens.PillShape)
            .background(backgroundColor)
            .padding(horizontal = 11.dp, vertical = 5.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = RemiTypographyTokens.PillBadge,
            color = contentColor
        )
    }
}

@Composable
private fun CompletionRingButton(
    palette: ReminderAccentPalette,
    urgencyMode: UrgencyMode,
    isCompleting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ringScale by animateFloatAsState(
        targetValue = if (isCompleting) 0.90f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "CompletionRingScale"
    )
    val fillBg by animateColorAsState(
        targetValue = if (isCompleting) {
            palette.accentColor
        } else {
            palette.accentColor.copy(alpha = 0.10f)
        },
        animationSpec = tween(durationMillis = 160),
        label = "CompletionRingFill"
    )

    val centerIcon = when {
        isCompleting -> Icons.Rounded.Check
        urgencyMode == UrgencyMode.ALARM -> Icons.Rounded.Alarm
        urgencyMode == UrgencyMode.PERSISTENT -> Icons.Rounded.NotificationsActive
        else -> Icons.Rounded.Notifications
    }

    Box(
        modifier = modifier
            .size(52.dp)
            .graphicsLayer {
                scaleX = ringScale
                scaleY = ringScale
            }
            .clip(CircleShape)
            .background(fillBg)
            .clickable(
                role = Role.Button,
                onClickLabel = "Mark reminder completed",
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(52.dp)) {
            val strokePx = 3.5.dp.toPx()
            val inset = strokePx / 2f
            drawCircle(
                color = palette.accentColor,
                radius = (size.minDimension / 2f) - inset,
                style = Stroke(width = strokePx, cap = StrokeCap.Round)
            )
        }

        Icon(
            imageVector = centerIcon,
            contentDescription = if (isCompleting) "Completed" else "Complete reminder",
            tint = if (isCompleting) palette.onAccentColor else palette.accentColor,
            modifier = Modifier.size(22.dp)
        )
    }
}
