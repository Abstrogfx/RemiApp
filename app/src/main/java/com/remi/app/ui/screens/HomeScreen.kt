package com.remi.app.ui.screens

import androidx.compose.animation.Crossfade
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
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.remi.app.data.ReminderEntity
import com.remi.app.ui.components.ReminderCard
import com.remi.app.ui.theme.LavenderAccent
import com.remi.app.ui.theme.RemiTheme
import com.remi.app.ui.theme.RemiTypographyTokens
import com.remi.app.ui.theme.ReminderAccentPalette
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    reminders: List<ReminderEntity>,
    onCompleteReminder: (ReminderEntity) -> Unit,
    onEditReminder: (ReminderEntity) -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors

    // Live ticker so relative countdown labels ("In 45 mins", "Time is up") stay current
    val nowMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(15_000L)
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
            targetState = reminders.isEmpty(),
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
                        items = reminders,
                        key = { it.id }
                    ) { reminder ->
                        ReminderCard(
                            reminder = reminder,
                            nowMillis = nowMillis,
                            onCompleteClick = { onCompleteReminder(reminder) },
                            onEditClick = { onEditReminder(reminder) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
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
