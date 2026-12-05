package com.remi.app

import android.content.Intent
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.remi.app.alarm.AlarmAlertController
import com.remi.app.alarm.AlarmReceiver
import com.remi.app.data.PreferencesManager
import com.remi.app.data.RemiDatabase
import com.remi.app.data.ReminderEntity
import com.remi.app.data.UserPreferences
import com.remi.app.ui.components.ReminderTimeFormatter
import com.remi.app.ui.theme.RemiFontFamily
import com.remi.app.ui.theme.RemiShapesTokens
import com.remi.app.ui.theme.RemiTheme
import com.remi.app.ui.theme.RemiTypographyTokens
import com.remi.app.ui.theme.ReminderAccentPalette
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Minimalist Full-Screen Wake-Up Alert Activity for Alarm Mode (displays over lock screen).
 */
class AlarmActivity : ComponentActivity() {

    private var currentReminderId by mutableIntStateOf(-1)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        configureLockScreenWakeUp()
        enableEdgeToEdge()

        currentReminderId = intent?.getIntExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1) ?: -1
        if (currentReminderId <= 0) {
            finishAndRemoveTask()
            return
        }

        if (AlarmAlertController.activeAlarmReminderId.value != currentReminderId) {
            AlarmAlertController.start(applicationContext, currentReminderId)
        }

        val dao = RemiDatabase.getInstance(applicationContext).reminderDao()
        val preferencesManager = PreferencesManager.getInstance(applicationContext)

        setContent {
            val userPreferences by preferencesManager.userPreferencesFlow.collectAsStateWithLifecycle(
                initialValue = UserPreferences()
            )
            val activeRingingId by AlarmAlertController.activeAlarmReminderId.collectAsStateWithLifecycle()

            var reminder by remember { mutableStateOf<ReminderEntity?>(null) }
            var loaded by remember { mutableStateOf(false) }

            LaunchedEffect(currentReminderId) {
                loaded = false
                reminder = dao.getReminderById(currentReminderId)
                loaded = true
                if (reminder == null || reminder?.isCompleted == true) {
                    AlarmAlertController.stop(applicationContext)
                    finishAndRemoveTask()
                }
            }

            // Close automatically if dismissed via notification button on watch/shade
            LaunchedEffect(activeRingingId, loaded) {
                if (loaded && activeRingingId == null && reminder != null) {
                    val refreshed = dao.getReminderById(currentReminderId)
                    if (refreshed == null || refreshed.isCompleted ||
                        refreshed.triggerTimeMillis > System.currentTimeMillis() + 30_000L
                    ) {
                        finishAndRemoveTask()
                    }
                }
            }

            val scope = rememberCoroutineScope()

            RemiTheme(themeMode = userPreferences.themeMode) {
                // Prevent accidental back swipe from leaving alarm orphaned
                BackHandler(enabled = true) {
                    // Require explicit Complete or Snooze action
                }

                reminder?.let { activeReminder ->
                    AlarmWakeUpScreen(
                        reminder = activeReminder,
                        userPreferences = userPreferences,
                        onComplete = {
                            scope.launch {
                                AlarmReceiver.performComplete(applicationContext, activeReminder.id)
                                finishAndRemoveTask()
                            }
                        },
                        onSnooze = { snoozeMinutes ->
                            scope.launch {
                                AlarmReceiver.performSnooze(
                                    applicationContext,
                                    activeReminder.id,
                                    snoozeMinutes
                                )
                                finishAndRemoveTask()
                            }
                        }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        configureLockScreenWakeUp()
        val newId = intent.getIntExtra(AlarmReceiver.EXTRA_REMINDER_ID, -1)
        if (newId > 0) {
            currentReminderId = newId
            AlarmAlertController.start(applicationContext, newId)
        }
    }

    private fun configureLockScreenWakeUp() {
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        @Suppress("DEPRECATION")
        window.addFlags(
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON or
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON
        )
    }
}

@Composable
private fun AlarmWakeUpScreen(
    reminder: ReminderEntity,
    userPreferences: UserPreferences,
    onComplete: () -> Unit,
    onSnooze: (Int) -> Unit
) {
    val remiColors = RemiTheme.colors
    val haptic = LocalHapticFeedback.current
    val palette = remember(reminder.colorHex) { ReminderAccentPalette.fromHex(reminder.colorHex) }

    val currentTimeMillis by produceState(initialValue = System.currentTimeMillis()) {
        while (true) {
            delay(5_000L)
            value = System.currentTimeMillis()
        }
    }
    val clockLabel = remember(currentTimeMillis) {
        ReminderTimeFormatter.formatTimePill(currentTimeMillis)
    }

    val infiniteTransition = rememberInfiniteTransition(label = "AlarmPulseTransition")
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.38f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AlarmPulseScale"
    )
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 0.28f,
        targetValue = 0.05f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "AlarmPulseAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(remiColors.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 28.dp, vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top Clock & Mode Pill
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .clip(RemiShapesTokens.PillShape)
                    .background(palette.pillBackground(remiColors.isDark))
                    .padding(horizontal = 16.dp, vertical = 7.dp)
            ) {
                Text(
                    text = "ALARM REMINDER",
                    style = RemiTypographyTokens.PillBadge,
                    color = palette.accentColor
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = clockLabel,
                fontFamily = RemiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 44.sp,
                letterSpacing = (-1).sp,
                color = remiColors.textPrimary
            )
        }

        // Center Pulsing Icon + Task Title
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(140.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(96.dp)
                        .graphicsLayer {
                            scaleX = pulseScale
                            scaleY = pulseScale
                            alpha = pulseAlpha
                        }
                        .clip(CircleShape)
                        .background(palette.accentColor)
                )

                Box(
                    modifier = Modifier
                        .size(88.dp)
                        .clip(CircleShape)
                        .background(palette.pillBackground(remiColors.isDark)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Alarm,
                        contentDescription = null,
                        tint = palette.accentColor,
                        modifier = Modifier.size(42.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            Text(
                text = reminder.title,
                fontFamily = RemiFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 28.sp,
                lineHeight = 36.sp,
                color = remiColors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Bottom Action Buttons: Complete & Snooze
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Button(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                    onComplete()
                },
                shape = RemiShapesTokens.PillShape,
                contentPadding = PaddingValues(vertical = 18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = palette.accentColor,
                    contentColor = palette.onAccentColor
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(22.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Complete",
                    style = MaterialTheme.typography.titleMedium.copy(color = palette.onAccentColor)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onSnooze(userPreferences.snoozePreset1Minutes)
                },
                shape = RemiShapesTokens.PillShape,
                border = BorderStroke(1.5.dp, remiColors.divider),
                contentPadding = PaddingValues(vertical = 17.dp),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = remiColors.surfaceCard,
                    contentColor = remiColors.textPrimary
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(
                    imageVector = Icons.Rounded.Snooze,
                    contentDescription = null,
                    tint = palette.accentColor,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "Snooze (${PreferencesManager.formatDurationLabel(userPreferences.snoozePreset1Minutes)})",
                    style = MaterialTheme.typography.titleSmall,
                    color = remiColors.textPrimary
                )
            }

            if (userPreferences.snoozePreset2Minutes != userPreferences.snoozePreset1Minutes) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSnooze(userPreferences.snoozePreset2Minutes)
                        }
                    ) {
                        Text(
                            text = "Or snooze for ${PreferencesManager.formatDurationLabel(userPreferences.snoozePreset2Minutes)}",
                            style = RemiTypographyTokens.PillBadge,
                            color = remiColors.textSecondary
                        )
                    }
                }
            }
        }
    }
}
