package com.remi.app.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.remi.app.ui.theme.RemiShapesTokens
import com.remi.app.ui.theme.RemiTheme

enum class RemiNavTab(val label: String) {
    REMINDERS("Reminders"),
    COMPLETED("Completed")
}

@Composable
fun FloatingNavBar(
    selectedTab: RemiNavTab,
    onTabSelected: (RemiNavTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 20.dp, vertical = 16.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Centered floating pill container holding Reminders & Completed tabs (flat, zero drop shadow)
        Surface(
            shape = RemiShapesTokens.PillShape,
            color = remiColors.floatingContainer,
            border = BorderStroke(1.dp, remiColors.divider),
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier.padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                NavPillTabItem(
                    label = RemiNavTab.REMINDERS.label,
                    selected = selectedTab == RemiNavTab.REMINDERS,
                    activeIcon = Icons.Rounded.Notifications,
                    inactiveIcon = Icons.Outlined.Notifications,
                    onClick = { onTabSelected(RemiNavTab.REMINDERS) }
                )

                NavPillTabItem(
                    label = RemiNavTab.COMPLETED.label,
                    selected = selectedTab == RemiNavTab.COMPLETED,
                    activeIcon = Icons.Rounded.CheckCircle,
                    inactiveIcon = Icons.Outlined.CheckCircle,
                    onClick = { onTabSelected(RemiNavTab.COMPLETED) }
                )
            }
        }

        Spacer(modifier = Modifier.width(12.dp))

        // Separate 56.dp solid black (dark mode: soft white) circular FAB (flat, zero drop shadow)
        Surface(
            onClick = onAddClick,
            modifier = Modifier.size(56.dp),
            shape = CircleShape,
            color = remiColors.navPillBg,
            contentColor = remiColors.navPillText,
            shadowElevation = 0.dp,
            tonalElevation = 0.dp
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Add Reminder",
                    modifier = Modifier.size(26.dp)
                )
            }
        }
    }
}

@Composable
private fun NavPillTabItem(
    label: String,
    selected: Boolean,
    activeIcon: ImageVector,
    inactiveIcon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val remiColors = RemiTheme.colors
    val pillBgColor by animateColorAsState(
        targetValue = if (selected) remiColors.navPillBg else Color.Transparent,
        animationSpec = tween(durationMillis = 200),
        label = "NavTabPillBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) remiColors.navPillText else remiColors.textSecondary,
        animationSpec = tween(durationMillis = 200),
        label = "NavTabContentColor"
    )

    Row(
        modifier = modifier
            .height(44.dp)
            .clip(RemiShapesTokens.PillShape)
            .background(pillBgColor)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick
            )
            .padding(horizontal = if (selected) 18.dp else 16.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = if (selected) activeIcon else inactiveIcon,
            contentDescription = label,
            tint = contentColor,
            modifier = Modifier.size(20.dp)
        )

        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(animationSpec = tween(180)) + expandHorizontally(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            ),
            exit = fadeOut(animationSpec = tween(120)) + shrinkHorizontally(
                animationSpec = tween(180)
            )
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge,
                    color = contentColor
                )
            }
        }
    }
}
