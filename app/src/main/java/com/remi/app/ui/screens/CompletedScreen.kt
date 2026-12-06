package com.remi.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.remi.app.data.ReminderEntity
import com.remi.app.data.UrgencyMode
import com.remi.app.ui.components.ReminderTimeFormatter
import com.remi.app.ui.theme.LeafGreenAccent
import com.remi.app.ui.theme.RemiShapesTokens
import com.remi.app.ui.theme.RemiTheme
import com.remi.app.ui.theme.RemiTypographyTokens
import com.remi.app.ui.theme.ReminderAccentPalette

@Composable
fun CompletedScreen(
    completedReminders: List<ReminderEntity>,
    onDeleteReminder: (ReminderEntity) -> Unit,
    onRestoreReminder: (ReminderEntity) -> Unit,
    onClearAll: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    var showClearConfirmDialog by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(remiColors.background)
            .statusBarsPadding()
    ) {
        // Top Bar: "Completed" title + "Clear all" outlined pill button + Settings icon
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Completed",
                style = RemiTypographyTokens.ScreenTitle,
                color = remiColors.textPrimary
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                AnimatedVisibility(
                    visible = completedReminders.isNotEmpty(),
                    enter = fadeIn(tween(180)),
                    exit = fadeOut(tween(150))
                ) {
                    OutlinedButton(
                        onClick = { showClearConfirmDialog = true },
                        shape = RemiShapesTokens.PillShape,
                        border = BorderStroke(1.dp, remiColors.divider),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier.height(36.dp)
                    ) {
                        Text(
                            text = "Clear all",
                            style = RemiTypographyTokens.PillBadge,
                            color = remiColors.textSecondary
                        )
                    }
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(onClick = onOpenSettings) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = "Settings",
                        tint = remiColors.textPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

        Crossfade(
            targetState = completedReminders.isEmpty(),
            animationSpec = tween(durationMillis = 220),
            label = "CompletedEmptyCrossfade",
            modifier = Modifier.fillMaxSize()
        ) { isEmpty ->
            if (isEmpty) {
                EmptyCompletedState(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 96.dp)
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 20.dp,
                        end = 20.dp,
                        top = 6.dp,
                        bottom = 120.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = completedReminders,
                        key = { it.id },
                        contentType = { "completed_reminder" }
                    ) { reminder ->
                        SwipeableCompletedCard(
                            reminder = reminder,
                            onSwipeDelete = { onDeleteReminder(reminder) },
                            onTapRestore = { onRestoreReminder(reminder) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    if (showClearConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showClearConfirmDialog = false },
            containerColor = remiColors.surfaceCard,
            title = {
                Text(
                    text = "Clear completed tasks?",
                    style = MaterialTheme.typography.titleMedium,
                    color = remiColors.textPrimary
                )
            },
            text = {
                Text(
                    text = "This will permanently remove all ${completedReminders.size} completed reminders.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = remiColors.textSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearConfirmDialog = false
                        onClearAll()
                    }
                ) {
                    Text("Clear all", color = remiColors.overdueStatus)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirmDialog = false }) {
                    Text("Cancel", color = remiColors.textSecondary)
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableCompletedCard(
    reminder: ReminderEntity,
    onSwipeDelete: () -> Unit,
    onTapRestore: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    val haptic = LocalHapticFeedback.current

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { targetValue ->
            when (targetValue) {
                SwipeToDismissBoxValue.Settled -> true
                SwipeToDismissBoxValue.EndToStart -> {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onSwipeDelete()
                    true
                }
                SwipeToDismissBoxValue.StartToEnd -> false
            }
        }
    )

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = false,
        enableDismissFromEndToStart = true,
        modifier = modifier,
        backgroundContent = {
            val isDismissing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart
            val bgColor by animateColorAsState(
                targetValue = if (isDismissing) {
                    remiColors.statusErrorBg
                } else {
                    Color.Transparent
                },
                animationSpec = tween(160),
                label = "SwipeDeleteBg"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RemiShapesTokens.CompletedCardShape)
                    .background(bgColor)
                    .padding(horizontal = 22.dp),
                contentAlignment = Alignment.CenterEnd
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete completed reminder",
                    tint = remiColors.overdueStatus,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    ) {
        CompletedTaskCard(
            reminder = reminder,
            onClick = onTapRestore
        )
    }
}

@Composable
private fun CompletedTaskCard(
    reminder: ReminderEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    val palette = remember(reminder.colorHex) { ReminderAccentPalette.fromHex(reminder.colorHex) }
    val urgency = remember(reminder.urgencyMode) { UrgencyMode.fromValue(reminder.urgencyMode) }

    val formattedTimestamp = remember(reminder.completedAtMillis, reminder.triggerTimeMillis) {
        val millis = reminder.completedAtMillis ?: reminder.triggerTimeMillis
        ReminderTimeFormatter.formatCompletedTimestamp(millis)
    }

    val leadingIcon = if (urgency == UrgencyMode.ALARM) {
        Icons.Rounded.Star
    } else {
        Icons.Rounded.Notifications
    }

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RemiShapesTokens.CompletedCardShape,
        color = remiColors.surfaceCard,
        shadowElevation = 0.dp,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(palette.pillBackground(remiColors.isDark)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = palette.accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(14.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = formattedTimestamp,
                    style = RemiTypographyTokens.StatusLabel,
                    color = remiColors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = reminder.title,
                    style = RemiTypographyTokens.CardTitle,
                    color = remiColors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun EmptyCompletedState(modifier: Modifier = Modifier) {
    val remiColors = RemiTheme.colors
    val greenBg = ReminderAccentPalette.LEAF_GREEN.pillBackground(remiColors.isDark)

    Column(
        modifier = modifier.padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(greenBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Outlined.CheckCircle,
                contentDescription = null,
                tint = LeafGreenAccent,
                modifier = Modifier.size(34.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "No completed tasks yet",
            style = MaterialTheme.typography.titleMedium,
            color = remiColors.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Finished reminders appear here. Tap any card to restore or swipe left to delete.",
            style = MaterialTheme.typography.bodyMedium,
            color = remiColors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}
