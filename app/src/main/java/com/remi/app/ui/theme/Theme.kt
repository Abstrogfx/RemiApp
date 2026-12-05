package com.remi.app.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.remi.app.data.AppThemeMode

private val LightColorScheme = lightColorScheme(
    primary = LavenderAccent,
    onPrimary = NavPillTextLight,
    primaryContainer = LavenderPillLight,
    onPrimaryContainer = TextPrimaryLight,
    secondary = NavPillBgLight,
    onSecondary = NavPillTextLight,
    secondaryContainer = LavenderPillLight,
    onSecondaryContainer = TextPrimaryLight,
    tertiary = MintTealAccent,
    onTertiary = TextPrimaryLight,
    tertiaryContainer = MintTealPillLight,
    onTertiaryContainer = TextPrimaryLight,
    background = BackgroundLight,
    onBackground = TextPrimaryLight,
    surface = SurfaceCardLight,
    onSurface = TextPrimaryLight,
    surfaceVariant = BackgroundLight,
    onSurfaceVariant = TextSecondaryLight,
    error = CoralRedAccent,
    onError = NavPillTextLight,
    errorContainer = CoralRedPillLight,
    onErrorContainer = TextPrimaryLight,
    outline = DividerLight,
    outlineVariant = DividerLight
)

private val DarkColorScheme = darkColorScheme(
    primary = LavenderAccent,
    onPrimary = NavPillTextLight,
    primaryContainer = LavenderPillDark,
    onPrimaryContainer = TextPrimaryDark,
    secondary = NavPillBgDark,
    onSecondary = NavPillTextDark,
    secondaryContainer = LavenderPillDark,
    onSecondaryContainer = TextPrimaryDark,
    tertiary = MintTealAccent,
    onTertiary = NavPillTextDark,
    tertiaryContainer = MintTealPillDark,
    onTertiaryContainer = TextPrimaryDark,
    background = BackgroundDark,
    onBackground = TextPrimaryDark,
    surface = SurfaceCardDark,
    onSurface = TextPrimaryDark,
    surfaceVariant = SurfaceCardDark,
    onSurfaceVariant = TextSecondaryDark,
    error = CoralRedAccent,
    onError = NavPillTextLight,
    errorContainer = CoralRedPillDark,
    onErrorContainer = TextPrimaryDark,
    outline = DividerDark,
    outlineVariant = DividerDark
)

/**
 * Exact shape tokens from Specification Sections 2.2 & 2.3:
 * - Pill Badges & Floating Nav / Buttons: RoundedCornerShape(50)
 * - Completed Cards: RoundedCornerShape(20.dp)
 * - Active Reminder Cards & Sheets: RoundedCornerShape(24.dp)
 */
object RemiShapesTokens {
    val PillShape = RoundedCornerShape(percent = 50)
    val CompletedCardShape = RoundedCornerShape(20.dp)
    val ReminderCardShape = RoundedCornerShape(24.dp)
    val BottomSheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
}

val RemiShapes = Shapes(
    extraSmall = RoundedCornerShape(12.dp),
    small = RemiShapesTokens.PillShape,
    medium = RemiShapesTokens.CompletedCardShape,
    large = RemiShapesTokens.ReminderCardShape,
    extraLarge = RemiShapesTokens.PillShape
)

val LocalRemiColors = staticCompositionLocalOf { LightRemiColorTokens }

object RemiTheme {
    val colors: RemiColorTokens
        @Composable
        @ReadOnlyComposable
        get() = LocalRemiColors.current
}

@Composable
fun RemiTheme(
    themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    darkTheme: Boolean = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM -> isSystemInDarkTheme()
    },
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val remiColors = if (darkTheme) DarkRemiColorTokens else LightRemiColorTokens

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalRemiColors provides remiColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = RemiTypography,
            shapes = RemiShapes,
            content = content
        )
    }
}
