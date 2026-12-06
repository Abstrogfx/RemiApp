package com.remi.app.ui.screens

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.remi.app.data.ReminderEntity
import com.remi.app.ui.components.ReminderCard
import com.remi.app.ui.theme.LavenderAccent
import com.remi.app.ui.theme.RemiShapesTokens
import com.remi.app.ui.theme.RemiTheme
import com.remi.app.ui.theme.RemiTypographyTokens
import com.remi.app.ui.theme.ReminderAccentPalette
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    activeReminders: List<ReminderEntity>,
    onCompleteReminder: (ReminderEntity) -> Unit,
    onEditReminder: (ReminderEntity) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors

    // Live ticker so relative countdown labels ("In 45 mins", "Time is up") stay current
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(30_000L)
            value = System.currentTimeMillis()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(remiColors.background)
            .statusBarsPadding()
    ) {
        // Top Bar: Left-aligned "Reminders" title; right-aligned Settings gear icon button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 22.dp, end = 12.dp, top = 16.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Reminders",
                style = RemiTypographyTokens.ScreenTitle,
                color = remiColors.textPrimary
            )

            IconButton(onClick = onOpenSettings) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = "Settings",
                    tint = remiColors.textPrimary,
                    modifier = Modifier.size(24.dp)
                )
            }
        }

        Crossfade(
            targetState = activeReminders.isEmpty(),
            animationSpec = tween(durationMillis = 220),
            label = "HomeEmptyStateCrossfade",
            modifier = Modifier.fillMaxSize()
        ) { isEmpty ->
            if (isEmpty) {
                EmptyRemindersState(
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
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(
                        items = activeReminders,
                        key = { it.id },
                        contentType = { "active_reminder" }
                    ) { reminder ->
                        SwipeableReminderCard(
                            reminder = reminder,
                            nowMillis = nowMillis,
                            onComplete = { onCompleteReminder(reminder) },
                            onEdit = { onEditReminder(reminder) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SwipeableReminderCard(
    reminder: ReminderEntity,
    nowMillis: Long,
    onComplete: (ReminderEntity) -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    val palette = remember(reminder.colorHex) { ReminderAccentPalette.fromHex(reminder.colorHex) }
    val haptic = LocalHapticFeedback.current

    val currentReminder by rememberUpdatedState(reminder)
    val currentOnComplete by rememberUpdatedState(onComplete)
    var hasTriggeredSwipe by remember(reminder.id, reminder.triggerTimeMillis) {
        mutableStateOf(false)
    }
    var recurringResetTick by remember { mutableIntStateOf(0) }

    val dismissState = rememberSwipeToDismissBoxState(
        confirmValueChange = { targetValue ->
            when (targetValue) {
                SwipeToDismissBoxValue.Settled -> {
                    hasTriggeredSwipe = false
                    true
                }
                SwipeToDismissBoxValue.EndToStart -> false
                SwipeToDismissBoxValue.StartToEnd -> {
                    val item = currentReminder
                    val isOnce = item.repeatRule.equals("NONE", ignoreCase = true)
                    if (isOnce) {
                        if (!hasTriggeredSwipe) {
                            hasTriggeredSwipe = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnComplete(item)
                        }
                        true
                    } else {
                        if (!hasTriggeredSwipe) {
                            hasTriggeredSwipe = true
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            currentOnComplete(item)
                            recurringResetTick++
                        }
                        false
                    }
                }
            }
        }
    )

    // Smoothly reset SwipeToDismissBoxState back to Settled for recurring reminders
    LaunchedEffect(recurringResetTick, reminder.triggerTimeMillis) {
        if (recurringResetTick > 0 || dismissState.currentValue != SwipeToDismissBoxValue.Settled) {
            dismissState.reset()
            hasTriggeredSwipe = false
        }
    }

    SwipeToDismissBox(
        state = dismissState,
        enableDismissFromStartToEnd = true,
        enableDismissFromEndToStart = false,
        modifier = modifier,
        backgroundContent = {
            val isSwiping = dismissState.dismissDirection == SwipeToDismissBoxValue.StartToEnd
            val isPastThreshold = dismissState.targetValue == SwipeToDismissBoxValue.StartToEnd

            val bgColor by animateColorAsState(
                targetValue = when {
                    isPastThreshold -> palette.pillBackground(remiColors.isDark)
                    isSwiping -> palette.pillBackground(remiColors.isDark).copy(alpha = 0.65f)
                    else -> Color.Transparent
                },
                animationSpec = tween(150),
                label = "SwipeCompleteBg"
            )
            val iconAlpha by animateFloatAsState(
                targetValue = if (isSwiping) 1f else 0f,
                animationSpec = tween(120),
                label = "SwipeCompleteIconAlpha"
            )
            val iconScale by animateFloatAsState(
                targetValue = if (isPastThreshold) 1.15f else 0.95f,
                animationSpec = tween(150),
                label = "SwipeCompleteIconScale"
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RemiShapesTokens.ReminderCardShape)
                    .background(bgColor)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Complete reminder",
                    tint = palette.accentColor,
                    modifier = Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            alpha = iconAlpha
                            scaleX = iconScale
                            scaleY = iconScale
                        }
                )
            }
        }
    ) {
        ReminderCard(
            reminder = reminder,
            nowMillis = nowMillis,
            onCompleteClick = { onComplete(reminder) },
            onEditClick = onEdit
        )
    }
}

@Composable
private fun EmptyRemindersState(modifier: Modifier = Modifier) {
    val remiColors = RemiTheme.colors
    val lavenderBg = ReminderAccentPalette.LAVENDER_PURPLE.pillBackground(remiColors.isDark)

    Column(
        modifier = modifier.padding(horizontal = 36.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(lavenderBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.NotificationsNone,
                contentDescription = null,
                tint = LavenderAccent,
                modifier = Modifier.size(34.dp)
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "All clear for now",
            style = MaterialTheme.typography.titleMedium,
            color = remiColors.textPrimary,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Tap + below to schedule a calm, un-ignorable reminder in seconds.",
            style = MaterialTheme.typography.bodyMedium,
            color = remiColors.textSecondary,
            textAlign = TextAlign.Center
        )
    }
}
