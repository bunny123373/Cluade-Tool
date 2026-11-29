package com.example.navigation

import androidx.annotation.DrawableRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.UiLanguage
import com.example.database.ChatConversationEntity
import com.example.ui.components.SaasBrandMonogram
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SerifDisplayFontFamily
import com.example.ui.theme.SuccessGreen

internal val CLAUDE_SIDEBAR_WIDTH = 292.dp

internal data class SidebarNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    @DrawableRes val customIconRes: Int? = null,
    val badgeText: String? = null
)

/**
 * Unified 48.dp touch-target sidebar trigger button styled for Claude Code Light & Dark themes.
 * Uses [surface] over parchment canvas headers, or [surfaceContainerLow] when placed on a white
 * [surface] top bar (such as AI Chat) so hairline contrast remains crisp in Light Mode.
 */
@Composable
fun ClaudeSidebarMenuButton(
    onClick: () -> Unit,
    isSurfaceHeader: Boolean = false,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val buttonScale by animateFloatAsState(
        targetValue = if (isPressed) 0.93f else 1f,
        animationSpec = spring(
            dampingRatio = 0.65f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "sidebar_menu_button_scale"
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(10.dp),
        color = if (isSurfaceHeader) {
            MaterialTheme.colorScheme.surfaceContainerLow
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 0.dp,
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = buttonScale
                scaleY = buttonScale
            }
            .testTag("open_sidebar_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.Menu,
                contentDescription = "Open sidebar",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}

@Composable
internal fun ClaudeCodeSidebarContent(
    currentRoute: String,
    navItems: List<SidebarNavItem>,
    recentConversations: List<ChatConversationEntity>,
    activeConversationId: Long?,
    localModelCount: Int,
    darkTheme: Boolean,
    uiLanguage: UiLanguage,
    showCloseButton: Boolean,
    drawerOpenFraction: Float = 1f,
    onClose: () -> Unit,
    onNewChat: () -> Unit,
    onSelectNavRoute: (String) -> Unit,
    onOpenLocalModels: () -> Unit,
    onSelectConversation: (Long) -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: () -> Unit,
    onOpenWhatsNew: () -> Unit,
    modifier: Modifier = Modifier
) {
    val visualProgress = drawerOpenFraction.coerceIn(0f, 1f)
    val springProgress = drawerOpenFraction.coerceIn(0f, 1.06f)
    val density = LocalDensity.current
    val contentSlidePx = with(density) { 18.dp.toPx() }
    val drawerShape = if (showCloseButton) {
        RoundedCornerShape(topEnd = 18.dp, bottomEnd = 18.dp)
    } else {
        RectangleShape
    }

    val containerColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "sidebar_container_color"
    )
    val borderColor by animateColorAsState(
        targetValue = MaterialTheme.colorScheme.outline,
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
        label = "sidebar_border_color"
    )

    Surface(
        shape = drawerShape,
        color = containerColor,
        contentColor = MaterialTheme.colorScheme.onSurface,
        tonalElevation = 0.dp,
        shadowElevation = if (showCloseButton) (8f * visualProgress).dp else 0.dp,
        modifier = modifier
            .width(CLAUDE_SIDEBAR_WIDTH)
            .fillMaxHeight()
            .testTag("claude_code_sidebar")
    ) {
        Row(modifier = Modifier.fillMaxHeight()) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .graphicsLayer {
                        if (showCloseButton) {
                            transformOrigin = TransformOrigin(0f, 0.5f)
                            translationX = -(1f - springProgress) * contentSlidePx
                            val scale = (0.965f + (0.035f * springProgress)).coerceIn(0.95f, 1.015f)
                            scaleX = scale
                            scaleY = scale
                            alpha = (0.5f + (0.5f * visualProgress)).coerceIn(0f, 1f)
                        }
                    }
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                // 1. Brand Header Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        SaasBrandMonogram(size = 34.dp, cornerRadius = 9.dp)
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "Balu AI",
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontFamily = SerifDisplayFontFamily,
                                        fontWeight = FontWeight.SemiBold,
                                        letterSpacing = (-0.2).sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Surface(
                                    shape = RoundedCornerShape(5.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    border = BorderStroke(
                                        1.dp,
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                    )
                                ) {
                                    Text(
                                        text = "v2.0",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp
                                        ),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                    )
                                }
                            }
                            Text(
                                text = "claude-style workspace",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    if (showCloseButton) {
                        IconButton(
                            onClick = onClose,
                            modifier = Modifier.testTag("sidebar_close_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close sidebar",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 2. Signature Claude Code "+ New chat" Primary Button
                Surface(
                    onClick = onNewChat,
                    shape = RoundedCornerShape(11.dp),
                    color = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sidebar_new_chat_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddComment,
                            contentDescription = "New chat",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "New chat",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // 3. Scrollable Workspace Nav + Recent Chats
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    item(key = "sec_workspace") {
                        Text(
                            text = "WORKSPACE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }

                    items(navItems, key = { it.route }) { item ->
                        val selected = currentRoute == item.route
                        SidebarRowItem(
                            label = item.label,
                            selected = selected,
                            icon = if (selected) item.selectedIcon else item.unselectedIcon,
                            customIconRes = item.customIconRes,
                            badgeText = item.badgeText,
                            testTagName = item.testTag,
                            onClick = { onSelectNavRoute(item.route) }
                        )
                    }

                    // Offline Local AI Models shortcut inside workspace
                    item(key = "nav_local_models") {
                        val selected = currentRoute == AppRoutes.LOCAL_MODELS
                        SidebarRowItem(
                            label = "Local AI Models",
                            selected = selected,
                            icon = Icons.Outlined.Memory,
                            badgeText = if (localModelCount > 0) "$localModelCount" else "offline",
                            badgeIsAccent = localModelCount > 0,
                            testTagName = "sidebar_local_models",
                            onClick = onOpenLocalModels
                        )
                    }

                    if (recentConversations.isNotEmpty()) {
                        item(key = "recents_divider") {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = borderColor.copy(alpha = 0.8f),
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            Text(
                                text = "RECENT CHATS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }

                        items(recentConversations.take(6), key = { "recent_${it.id}" }) { conv ->
                            val isActive = currentRoute == AppRoutes.TAB_CHAT && activeConversationId == conv.id
                            SidebarRecentChatRow(
                                title = conv.title.ifBlank { "Untitled Chat" },
                                isActive = isActive,
                                testTagName = "sidebar_recent_chat_${conv.id}",
                                onClick = { onSelectConversation(conv.id) }
                            )
                        }
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = borderColor,
                    modifier = Modifier.padding(vertical = 10.dp)
                )

                // 4. Compact Claude Code Footer Controls (Theme + Language + What's New)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        onClick = onToggleTheme,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("sidebar_theme_toggle")
                    ) {
                        AnimatedContent(
                            targetState = darkTheme,
                            transitionSpec = {
                                (fadeIn(tween(180)) + slideInVertically(tween(180)) { height ->
                                    if (targetState) height / 3 else -height / 3
                                }) togetherWith (fadeOut(tween(140)) + slideOutVertically(tween(140)) { height ->
                                    if (targetState) -height / 3 else height / 3
                                })
                            },
                            label = "sidebar_theme_label"
                        ) { isDark ->
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (isDark) Icons.Outlined.DarkMode else Icons.Outlined.LightMode,
                                    contentDescription = "Toggle Light or Dark mode",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isDark) "Dark" else "Light",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    Surface(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.testTag("sidebar_language_toggle")
                    ) {
                        Text(
                            text = if (uiLanguage == UiLanguage.ENGLISH) "EN/తె" else "తె/EN",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                        )
                    }

                    Surface(
                        onClick = onOpenWhatsNew,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, borderColor),
                        modifier = Modifier.testTag("sidebar_whats_new_button")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.NewReleases,
                                contentDescription = "What's New",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            // Crisp right vertical hairline border
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .fillMaxHeight()
                    .background(borderColor)
            )
        }
    }
}

@Composable
private fun SidebarRecentChatRow(
    title: String,
    isActive: Boolean,
    testTagName: String,
    onClick: () -> Unit
) {
    val bgColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.surface
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "recent_chat_bg"
    )
    val rowBorder by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "recent_chat_border"
    )
    val contentColor by animateColorAsState(
        targetValue = if (isActive) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "recent_chat_fg"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(9.dp),
        color = bgColor,
        border = if (isActive) BorderStroke(1.dp, rowBorder) else null,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.ChatBubbleOutline,
                contentDescription = null,
                tint = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun SidebarRowItem(
    label: String,
    selected: Boolean,
    icon: ImageVector,
    testTagName: String,
    onClick: () -> Unit,
    @DrawableRes customIconRes: Int? = null,
    badgeText: String? = null,
    badgeIsAccent: Boolean = false
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.surface
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "sidebar_row_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.34f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "sidebar_row_border"
    )
    val iconTint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "sidebar_row_icon"
    )
    val textColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
        label = "sidebar_row_text"
    )
    val accentBarHeight by animateDpAsState(
        targetValue = if (selected) 18.dp else 0.dp,
        animationSpec = spring(
            dampingRatio = 0.72f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "sidebar_accent_bar"
    )
    val customIconAlpha by animateFloatAsState(
        targetValue = if (selected) 1f else 0.78f,
        animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing),
        label = "sidebar_custom_icon_alpha"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = bgColor,
        border = if (selected) BorderStroke(1.dp, borderColor) else null,
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTagName)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 10.dp, top = 11.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            // Animated Claude Code terracotta active rail indicator
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(accentBarHeight)
                    .clip(RoundedCornerShape(999.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )

            if (customIconRes != null) {
                Image(
                    painter = painterResource(id = customIconRes),
                    contentDescription = label,
                    contentScale = ContentScale.Fit,
                    alpha = customIconAlpha,
                    modifier = Modifier.size(width = 24.dp, height = 17.dp)
                )
            } else {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(20.dp)
                )
            }

            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = textColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )

            if (!badgeText.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = if (badgeIsAccent) {
                        SuccessGreen.copy(alpha = 0.14f)
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant
                    }
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = if (badgeIsAccent) {
                            SuccessGreen
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}
