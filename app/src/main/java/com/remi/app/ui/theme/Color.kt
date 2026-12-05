package com.remi.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// ============================================================================
// Surfaces & Neutrals (Specification Section 2.1)
// ============================================================================

val BackgroundLight = Color(0xFFF6F6F8)
val BackgroundDark = Color(0xFF0F0F12)

val SurfaceCardLight = Color(0xFFFFFFFF)
val SurfaceCardDark = Color(0xFF1A1A1F)

val TextPrimaryLight = Color(0xFF111114)
val TextPrimaryDark = Color(0xFFF5F5F7)

val TextSecondaryLight = Color(0xFF7A7A85)
val TextSecondaryDark = Color(0xFF9A9AA6)

val NavPillBgLight = Color(0xFF111114)
val NavPillBgDark = Color(0xFFF5F5F7)

val NavPillTextLight = Color(0xFFFFFFFF)
val NavPillTextDark = Color(0xFF111114)

// Subtle borders / dividers & floating container surfaces
val DividerLight = Color(0xFFE8E8EE)
val DividerDark = Color(0xFF282830)

val FloatingContainerLight = Color(0xFFFFFFFF)
val FloatingContainerDark = Color(0xFF222229)

// ============================================================================
// Reminder Accent Colors & Pastel Pill Backgrounds (Specification Section 2.1)
// ============================================================================

// 1. Lavender Purple
val LavenderAccent = Color(0xFF7C4DFF)
val LavenderPillLight = Color(0xFFEDE7F6)
val LavenderPillDark = Color(0xFF2A1F4D)

// 2. Blossom Pink
val BlossomPinkAccent = Color(0xFFE040FB)
val BlossomPinkPillLight = Color(0xFFFCE4EC)
val BlossomPinkPillDark = Color(0xFF4A1A3D)

// 3. Mint Teal
val MintTealAccent = Color(0xFF26C6DA)
val MintTealPillLight = Color(0xFFE0F7FA)
val MintTealPillDark = Color(0xFF153A42)

// 4. Leaf Green
val LeafGreenAccent = Color(0xFF43A047)
val LeafGreenPillLight = Color(0xFFE8F5E9)
val LeafGreenPillDark = Color(0xFF1B3B20)

// 5. Warm Amber
val WarmAmberAccent = Color(0xFFFFB300)
val WarmAmberPillLight = Color(0xFFFFF8E1)
val WarmAmberPillDark = Color(0xFF423315)

// 6. Coral Red (Urgent)
val CoralRedAccent = Color(0xFFFF5252)
val CoralRedPillLight = Color(0xFFFFEBEE)
val CoralRedPillDark = Color(0xFF4A1C1C)

/**
 * User-selectable per-task reminder accent palettes matching Specification Section 2.1.
 */
enum class ReminderAccentPalette(
    val displayName: String,
    val hex: String,
    val accentColor: Color,
    val pillBgLight: Color,
    val pillBgDark: Color,
    val onAccentColor: Color
) {
    LAVENDER_PURPLE(
        displayName = "Lavender Purple",
        hex = "#7C4DFF",
        accentColor = LavenderAccent,
        pillBgLight = LavenderPillLight,
        pillBgDark = LavenderPillDark,
        onAccentColor = Color(0xFFFFFFFF)
    ),
    BLOSSOM_PINK(
        displayName = "Blossom Pink",
        hex = "#E040FB",
        accentColor = BlossomPinkAccent,
        pillBgLight = BlossomPinkPillLight,
        pillBgDark = BlossomPinkPillDark,
        onAccentColor = Color(0xFFFFFFFF)
    ),
    MINT_TEAL(
        displayName = "Mint Teal",
        hex = "#26C6DA",
        accentColor = MintTealAccent,
        pillBgLight = MintTealPillLight,
        pillBgDark = MintTealPillDark,
        onAccentColor = Color(0xFF111114)
    ),
    LEAF_GREEN(
        displayName = "Leaf Green",
        hex = "#43A047",
        accentColor = LeafGreenAccent,
        pillBgLight = LeafGreenPillLight,
        pillBgDark = LeafGreenPillDark,
        onAccentColor = Color(0xFFFFFFFF)
    ),
    WARM_AMBER(
        displayName = "Warm Amber",
        hex = "#FFB300",
        accentColor = WarmAmberAccent,
        pillBgLight = WarmAmberPillLight,
        pillBgDark = WarmAmberPillDark,
        onAccentColor = Color(0xFF111114)
    ),
    CORAL_RED(
        displayName = "Coral Red",
        hex = "#FF5252",
        accentColor = CoralRedAccent,
        pillBgLight = CoralRedPillLight,
        pillBgDark = CoralRedPillDark,
        onAccentColor = Color(0xFFFFFFFF)
    );

    fun pillBackground(isDark: Boolean): Color = if (isDark) pillBgDark else pillBgLight

    fun pillContentColor(isDark: Boolean): Color = if (isDark) TextPrimaryDark else TextPrimaryLight

    companion object {
        fun fromHex(hex: String?): ReminderAccentPalette {
            if (hex.isNullOrBlank()) return LAVENDER_PURPLE
            val normalized = if (hex.startsWith("#")) hex.trim() else "#${hex.trim()}"
            return entries.firstOrNull { it.hex.equals(normalized, ignoreCase = true) }
                ?: LAVENDER_PURPLE
        }

        fun parseColorOrDefault(hex: String?, default: Color = LavenderAccent): Color {
            if (hex.isNullOrBlank()) return default
            val clean = hex.trim().removePrefix("#")
            val parsed = when (clean.length) {
                6 -> clean.toLongOrNull(16)?.let { 0xFF000000L or it }
                8 -> clean.toLongOrNull(16)
                else -> null
            } ?: return default
            return Color(parsed)
        }
    }
}

@Immutable
data class RemiColorTokens(
    val background: Color,
    val surfaceCard: Color,
    val floatingContainer: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val navPillBg: Color,
    val navPillText: Color,
    val divider: Color,
    val overdueStatus: Color,
    val statusOkAccent: Color,
    val statusOkBg: Color,
    val statusErrorAccent: Color,
    val statusErrorBg: Color,
    val isDark: Boolean
)

val LightRemiColorTokens = RemiColorTokens(
    background = BackgroundLight,
    surfaceCard = SurfaceCardLight,
    floatingContainer = FloatingContainerLight,
    textPrimary = TextPrimaryLight,
    textSecondary = TextSecondaryLight,
    navPillBg = NavPillBgLight,
    navPillText = NavPillTextLight,
    divider = DividerLight,
    overdueStatus = CoralRedAccent,
    statusOkAccent = LeafGreenAccent,
    statusOkBg = LeafGreenPillLight,
    statusErrorAccent = CoralRedAccent,
    statusErrorBg = CoralRedPillLight,
    isDark = false
)

val DarkRemiColorTokens = RemiColorTokens(
    background = BackgroundDark,
    surfaceCard = SurfaceCardDark,
    floatingContainer = FloatingContainerDark,
    textPrimary = TextPrimaryDark,
    textSecondary = TextSecondaryDark,
    navPillBg = NavPillBgDark,
    navPillText = NavPillTextDark,
    divider = DividerDark,
    overdueStatus = CoralRedAccent,
    statusOkAccent = LeafGreenAccent,
    statusOkBg = LeafGreenPillDark,
    statusErrorAccent = CoralRedAccent,
    statusErrorBg = CoralRedPillDark,
    isDark = true
)
