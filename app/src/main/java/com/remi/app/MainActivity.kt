package com.remi.app

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.remi.app.alarm.NotificationHelper
import com.remi.app.data.ReminderEntity
import com.remi.app.ui.RemiViewModel
import com.remi.app.ui.components.FloatingNavBar
import com.remi.app.ui.components.QuickAddSheet
import com.remi.app.ui.components.RemiNavTab
import com.remi.app.ui.screens.CompletedScreen
import com.remi.app.ui.screens.HomeScreen
import com.remi.app.ui.screens.SettingsScreen
import com.remi.app.ui.theme.LavenderAccent
import com.remi.app.ui.theme.LavenderPillLight
import com.remi.app.ui.theme.RemiShapesTokens
import com.remi.app.ui.theme.RemiTheme

private sealed interface ActiveScreenState {
    data class MainTab(val tab: RemiNavTab) : ActiveScreenState
    data object Settings : ActiveScreenState
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        NotificationHelper.createNotificationChannels(applicationContext)

        setContent {
            val context = LocalContext.current
            val viewModel: RemiViewModel = viewModel(
                factory = RemiViewModel.factory(context)
            )
            val userPreferences by viewModel.userPreferences.collectAsStateWithLifecycle()

            RemiTheme(themeMode = userPreferences.themeMode) {
                RemiApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
fun RemiApp(
    viewModel: RemiViewModel,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val remiColors = RemiTheme.colors

    val activeReminders by viewModel.activeReminders.collectAsStateWithLifecycle()
    val completedReminders by viewModel.completedReminders.collectAsStateWithLifecycle()
    val userPreferences by viewModel.userPreferences.collectAsStateWithLifecycle()

    var selectedTab by rememberSaveable { mutableStateOf(RemiNavTab.REMINDERS) }
    var showSettings by rememberSaveable { mutableStateOf(false) }

    var isQuickAddOpen by remember { mutableStateOf(false) }
    var editingReminder by remember { mutableStateOf<ReminderEntity?>(null) }
    var hasPromptedNotificationPermission by rememberSaveable { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ -> }

    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { event ->
            snackbarHostState.currentSnackbarData?.dismiss()
            val result = snackbarHostState.showSnackbar(
                message = event.message,
                actionLabel = event.actionLabel,
                duration = SnackbarDuration.Short
            )
            if (result == SnackbarResult.ActionPerformed) {
                event.onAction?.invoke()
            }
        }
    }

    BackHandler(enabled = showSettings) {
        showSettings = false
    }
    BackHandler(enabled = !showSettings && selectedTab == RemiNavTab.COMPLETED) {
        selectedTab = RemiNavTab.REMINDERS
    }

    val screenState: ActiveScreenState = if (showSettings) {
        ActiveScreenState.Settings
    } else {
        ActiveScreenState.MainTab(selectedTab)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(remiColors.background)
    ) {
        AnimatedContent(
            targetState = screenState,
            transitionSpec = {
                when {
                    targetState is ActiveScreenState.Settings -> {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 5 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { -it / 8 })
                    }
                    initialState is ActiveScreenState.Settings -> {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { -it / 8 }) togetherWith
                            (fadeOut(tween(180)) + slideOutHorizontally(tween(220)) { it / 5 })
                    }
                    else -> {
                        val movingRight =
                            (targetState as? ActiveScreenState.MainTab)?.tab == RemiNavTab.COMPLETED
                        val direction = if (movingRight) 1 else -1
                        (fadeIn(tween(200)) + slideInHorizontally(tween(220)) { direction * (it / 10) }) togetherWith
                            (fadeOut(tween(160)) + slideOutHorizontally(tween(200)) { -direction * (it / 10) })
                    }
                }
            },
            label = "RemiMainScreenTransition",
            modifier = Modifier.fillMaxSize()
        ) { state ->
            when (state) {
                is ActiveScreenState.Settings -> {
                    SettingsScreen(
                        userPreferences = userPreferences,
                        onThemeModeChange = viewModel::setThemeMode,
                        onSnoozePreset1Change = viewModel::setSnoozePreset1Minutes,
                        onSnoozePreset2Change = viewModel::setSnoozePreset2Minutes,
                        onNagIntervalChange = viewModel::setNagIntervalMinutes,
                        onExportBackup = viewModel::exportBackupToUri,
                        onImportBackup = viewModel::importBackupFromUri,
                        onBackClick = { showSettings = false }
                    )
                }
                is ActiveScreenState.MainTab -> {
                    when (state.tab) {
                        RemiNavTab.REMINDERS -> {
                            HomeScreen(
                                activeReminders = activeReminders,
                                onCompleteReminder = viewModel::completeReminder,
                                onEditReminder = { reminder ->
                                    editingReminder = reminder
                                    isQuickAddOpen = true
                                },
                                onOpenSettings = { showSettings = true }
                            )
                        }
                        RemiNavTab.COMPLETED -> {
                            CompletedScreen(
                                completedReminders = completedReminders,
                                onDeleteReminder = viewModel::deleteReminder,
                                onRestoreReminder = { reminder ->
                                    editingReminder = reminder
                                    isQuickAddOpen = true
                                },
                                onClearAll = viewModel::clearCompletedReminders,
                                onOpenSettings = { showSettings = true }
                            )
                        }
                    }
                }
            }
        }

        // Floating Bottom Navigation + FAB
        AnimatedVisibility(
            visible = !showSettings,
            enter = fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut(tween(150)) + slideOutVertically(tween(180)) { it / 2 },
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FloatingNavBar(
                selectedTab = selectedTab,
                onTabSelected = { tab -> selectedTab = tab },
                onAddClick = {
                    editingReminder = null
                    isQuickAddOpen = true
                }
            )
        }

        SnackbarHost(
            hostState = snackbarHostState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(
                    start = 20.dp,
                    end = 20.dp,
                    bottom = if (showSettings) 16.dp else 92.dp
                )
        ) { data ->
            Snackbar(
                snackbarData = data,
                shape = RemiShapesTokens.PillShape,
                containerColor = remiColors.navPillBg,
                contentColor = remiColors.navPillText,
                actionColor = if (remiColors.isDark) LavenderAccent else LavenderPillLight
            )
        }
    }

    if (isQuickAddOpen) {
        QuickAddSheet(
            existingReminder = editingReminder,
            nagIntervalMinutes = userPreferences.nagIntervalMinutes,
            onDismiss = {
                isQuickAddOpen = false
                editingReminder = null
            },
            onSave = { title, triggerMillis, colorHex, urgencyMode, repeatRule ->
                if (!hasPromptedNotificationPermission &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.POST_NOTIFICATIONS
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    hasPromptedNotificationPermission = true
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }

                viewModel.saveReminder(
                    existingReminder = editingReminder,
                    title = title,
                    triggerTimeMillis = triggerMillis,
                    colorHex = colorHex,
                    urgencyMode = urgencyMode,
                    repeatRule = repeatRule
                )
            },
            onDelete = { reminder ->
                viewModel.deleteReminder(reminder)
            }
        )
    }
}
