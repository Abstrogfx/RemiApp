package com.remi.app.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.remi.app.alarm.ReliabilityHelper
import com.remi.app.data.AppThemeMode
import com.remi.app.data.PreferencesManager
import com.remi.app.data.UserPreferences
import com.remi.app.ui.theme.LavenderAccent
import com.remi.app.ui.theme.RemiShapesTokens
import com.remi.app.ui.theme.RemiTheme
import com.remi.app.ui.theme.RemiTypographyTokens
import com.remi.app.ui.theme.ReminderAccentPalette
import java.time.LocalDate

@Composable
fun SettingsScreen(
    userPreferences: UserPreferences,
    onThemeModeChange: (AppThemeMode) -> Unit,
    onSnoozePreset1Change: (Int) -> Unit,
    onSnoozePreset2Change: (Int) -> Unit,
    onNagIntervalChange: (Int) -> Unit,
    onExportBackup: (Uri) -> Unit,
    onImportBackup: (Uri) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val remiColors = RemiTheme.colors

    var reliabilityStatus by remember {
        mutableStateOf(ReliabilityHelper.checkStatus(context))
    }

    // Refresh permission & battery status automatically whenever returning from Android Settings
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                reliabilityStatus = ReliabilityHelper.checkStatus(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        reliabilityStatus = ReliabilityHelper.checkStatus(context)
        if (!granted) {
            ReliabilityHelper.openNotificationSettings(context)
        }
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            onExportBackup(uri)
        }
    }

    val importJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportBackup(uri)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(remiColors.background)
            .statusBarsPadding()
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 8.dp, end = 20.dp, top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBackClick) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    tint = remiColors.textPrimary
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = "Settings",
                style = RemiTypographyTokens.ScreenTitle,
                color = remiColors.textPrimary
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            // 1. Appearance Group
            SettingsSectionGroup(title = "Appearance") {
                SettingsDropdownRow(
                    title = "Theme",
                    subtitle = "Choose Light, Dark, or follow system setting",
                    selectedLabel = userPreferences.themeMode.displayName,
                    options = AppThemeMode.entries,
                    optionLabel = { it.displayName },
                    onOptionSelected = onThemeModeChange
                )
            }

            // 2. Notification Snooze & Nagging Group
            SettingsSectionGroup(title = "Notifications & Alerts") {
                SettingsDropdownRow(
                    title = "Quick Snooze 1",
                    subtitle = "First inline snooze button on notifications",
                    selectedLabel = PreferencesManager.formatDurationLabel(
                        userPreferences.snoozePreset1Minutes
                    ),
                    options = PreferencesManager.SNOOZE_PRESET_1_OPTIONS,
                    optionLabel = { PreferencesManager.formatDurationLabel(it) },
                    onOptionSelected = onSnoozePreset1Change
                )

                SettingsDivider()

                SettingsDropdownRow(
                    title = "Quick Snooze 2",
                    subtitle = "Second inline snooze button on notifications",
                    selectedLabel = PreferencesManager.formatDurationLabel(
                        userPreferences.snoozePreset2Minutes
                    ),
                    options = PreferencesManager.SNOOZE_PRESET_2_OPTIONS,
                    optionLabel = { PreferencesManager.formatDurationLabel(it) },
                    onOptionSelected = onSnoozePreset2Change
                )

                SettingsDivider()

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp)
                ) {
                    Text(
                        text = "Nagging Interval",
                        style = MaterialTheme.typography.titleSmall,
                        color = remiColors.textPrimary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "How often Persistent reminders re-ping until marked Done",
                        style = RemiTypographyTokens.StatusLabel,
                        color = remiColors.textSecondary
                    )
                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PreferencesManager.NAG_INTERVAL_OPTIONS.forEach { minutes ->
                            val isSelected = userPreferences.nagIntervalMinutes == minutes
                            NagIntervalPill(
                                label = "${minutes}m",
                                selected = isSelected,
                                onClick = { onNagIntervalChange(minutes) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 3. Reliability Check (Critical for Xiaomi/MIUI/HyperOS, Samsung, Oppo)
            SettingsSectionGroup(title = "Reliability Check") {
                ReliabilityStatusRow(
                    title = "Notification Permission",
                    subtitle = "Required to display heads-up, persistent & alarm banners",
                    isHealthy = reliabilityStatus.notificationsGranted,
                    healthyLabel = "Active",
                    unhealthyLabel = "Allow",
                    onClick = {
                        if (reliabilityStatus.notificationsGranted) {
                            ReliabilityHelper.openNotificationSettings(context)
                        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                            notificationPermissionLauncher.launch(
                                Manifest.permission.POST_NOTIFICATIONS
                            )
                        } else {
                            ReliabilityHelper.openNotificationSettings(context)
                        }
                    }
                )

                SettingsDivider()

                ReliabilityStatusRow(
                    title = "Exact Alarm Permission",
                    subtitle = "Ensures pinpoint timing via AlarmManager even in Doze mode",
                    isHealthy = reliabilityStatus.exactAlarmsGranted,
                    healthyLabel = "Active",
                    unhealthyLabel = "Enable",
                    onClick = {
                        ReliabilityHelper.openExactAlarmSettings(context)
                    }
                )

                SettingsDivider()

                ReliabilityStatusRow(
                    title = "Battery Optimization Disabled",
                    subtitle = "Prevents Xiaomi, Samsung & Oppo from killing background alarms",
                    isHealthy = reliabilityStatus.batteryOptimizationDisabled,
                    healthyLabel = "Unrestricted",
                    unhealthyLabel = "Disable",
                    onClick = {
                        ReliabilityHelper.openBatteryOptimizationSettings(context)
                    }
                )

                SettingsDivider()

                Text(
                    text = "On Xiaomi / Redmi phones, also enable Autostart and Show on Lock screen in App Info.",
                    style = RemiTypographyTokens.StatusLabel,
                    color = remiColors.textSecondary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { ReliabilityHelper.openAppDetailsSettings(context) }
                        .padding(horizontal = 18.dp, vertical = 13.dp)
                )
            }

            // 4. Backup & Restore (.json)
            SettingsSectionGroup(title = "Backup & Restore") {
                BackupActionRow(
                    title = "Export Reminders",
                    subtitle = "Save all active & completed reminders as a local .json file",
                    icon = Icons.Rounded.FileUpload,
                    accentPalette = ReminderAccentPalette.MINT_TEAL,
                    onClick = {
                        val defaultFileName = "remi_backup_${LocalDate.now()}.json"
                        exportJsonLauncher.launch(defaultFileName)
                    }
                )

                SettingsDivider()

                BackupActionRow(
                    title = "Import Reminders",
                    subtitle = "Restore reminders from a previously exported .json file",
                    icon = Icons.Rounded.FileDownload,
                    accentPalette = ReminderAccentPalette.LAVENDER_PURPLE,
                    onClick = {
                        importJsonLauncher.launch(
                            arrayOf("application/json", "text/plain", "*/*")
                        )
                    }
                )
            }

            // 5. Creator Signature (@AbstroGfx -> https://t.me/abstrogfx)
            Surface(
                onClick = {
                    runCatching {
                        val telegramIntent = Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://t.me/abstrogfx")
                        ).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        context.startActivity(telegramIntent)
                    }
                },
                modifier = Modifier.fillMaxWidth(),
                shape = RemiShapesTokens.ReminderCardShape,
                color = remiColors.surfaceCard,
                shadowElevation = 0.dp,
                tonalElevation = 0.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = buildAnnotatedString {
                                append("Made by ")
                                withStyle(
                                    SpanStyle(
                                        color = LavenderAccent,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                ) {
                                    append("@AbstroGfx")
                                }
                            },
                            style = MaterialTheme.typography.titleSmall,
                            color = remiColors.textPrimary
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "t.me/abstrogfx",
                            style = RemiTypographyTokens.StatusLabel,
                            color = remiColors.textSecondary
                        )
                    }

                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Open @AbstroGfx on Telegram",
                        tint = LavenderAccent,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
fun SettingsSectionGroup(
    title: String,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val remiColors = RemiTheme.colors
    Column(modifier = modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = remiColors.textSecondary,
            modifier = Modifier.padding(start = 6.dp, bottom = 8.dp)
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RemiShapesTokens.ReminderCardShape,
            color = remiColors.surfaceCard,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
fun SettingsDivider() {
    HorizontalDivider(
        color = RemiTheme.colors.divider,
        thickness = 0.8.dp,
        modifier = Modifier.padding(horizontal = 18.dp)
    )
}

@Composable
private fun ReliabilityStatusRow(
    title: String,
    subtitle: String,
    isHealthy: Boolean,
    healthyLabel: String,
    unhealthyLabel: String,
    onClick: () -> Unit
) {
    val remiColors = RemiTheme.colors
    val badgeBg = if (isHealthy) remiColors.statusOkBg else remiColors.statusErrorBg
    val badgeAccent = if (isHealthy) remiColors.statusOkAccent else remiColors.statusErrorAccent
    val badgeIcon = if (isHealthy) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline
    val badgeText = if (isHealthy) healthyLabel else unhealthyLabel

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = remiColors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = RemiTypographyTokens.StatusLabel,
                color = remiColors.textSecondary
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Row(
            modifier = Modifier
                .clip(RemiShapesTokens.PillShape)
                .background(badgeBg)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = badgeIcon,
                contentDescription = null,
                tint = badgeAccent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = badgeText,
                style = RemiTypographyTokens.PillBadge,
                color = badgeAccent
            )
        }
    }
}

@Composable
private fun BackupActionRow(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentPalette: ReminderAccentPalette,
    onClick: () -> Unit
) {
    val remiColors = RemiTheme.colors

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(CircleShape)
                .background(accentPalette.pillBackground(remiColors.isDark)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accentPalette.accentColor,
                modifier = Modifier.size(20.dp)
            )
        }

        Spacer(modifier = Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = remiColors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = RemiTypographyTokens.StatusLabel,
                color = remiColors.textSecondary
            )
        }

        Spacer(modifier = Modifier.width(8.dp))

        Icon(
            imageVector = Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = remiColors.textSecondary,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun <T> SettingsDropdownRow(
    title: String,
    subtitle: String,
    selectedLabel: String,
    options: List<T>,
    optionLabel: (T) -> String,
    onOptionSelected: (T) -> Unit
) {
    val remiColors = RemiTheme.colors
    var expanded by remember { mutableStateOf(false) }
    val pillBg = ReminderAccentPalette.LAVENDER_PURPLE.pillBackground(remiColors.isDark)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = true }
            .padding(horizontal = 18.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = remiColors.textPrimary
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = RemiTypographyTokens.StatusLabel,
                color = remiColors.textSecondary
            )
        }

        Spacer(modifier = Modifier.width(12.dp))

        Box {
            Row(
                modifier = Modifier
                    .clip(RemiShapesTokens.PillShape)
                    .background(pillBg)
                    .clickable { expanded = true }
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = selectedLabel,
                    style = RemiTypographyTokens.PillBadge,
                    color = remiColors.textPrimary
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = LavenderAccent,
                    modifier = Modifier.size(16.dp)
                )
            }

            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = remiColors.surfaceCard
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = optionLabel(option),
                                style = MaterialTheme.typography.bodyMedium,
                                color = remiColors.textPrimary
                            )
                        },
                        onClick = {
                            expanded = false
                            onOptionSelected(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun NagIntervalPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    val palette = ReminderAccentPalette.LAVENDER_PURPLE
    val bgColor by animateColorAsState(
        targetValue = if (selected) palette.pillBackground(remiColors.isDark) else remiColors.background,
        animationSpec = tween(160),
        label = "NagPillBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) LavenderAccent else Color.Transparent,
        animationSpec = tween(160),
        label = "NagPillBorder"
    )

    Box(
        modifier = modifier
            .clip(RemiShapesTokens.PillShape)
            .background(bgColor)
            .border(width = 1.5.dp, color = borderColor, shape = RemiShapesTokens.PillShape)
            .clickable(role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 9.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = RemiTypographyTokens.PillBadge,
            color = if (selected) remiColors.textPrimary else remiColors.textSecondary
        )
    }
}
