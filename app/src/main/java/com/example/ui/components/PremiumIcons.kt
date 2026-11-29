package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.MusicNote
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SmartDisplay
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.domain.ToolCategory
import com.example.domain.ToolItem
import com.example.ui.theme.AccentSky
import com.example.ui.theme.AccentTeal
import com.example.ui.theme.AccentViolet
import com.example.ui.theme.ClaudeTerracotta
import com.example.ui.theme.ClaudeTerracottaBright
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Iconic Claude Code style 8-ray terracotta geometric spark mark drawn cleanly on Canvas.
 */
@Composable
fun ClaudeCodeSparkMark(
    modifier: Modifier = Modifier,
    size: Dp = 22.dp,
    color: Color = MaterialTheme.colorScheme.primary
) {
    Canvas(modifier = modifier.size(size)) {
        val cx = this.size.width / 2f
        val cy = this.size.height / 2f
        val outerR = this.size.minDimension * 0.44f
        val innerR = this.size.minDimension * 0.12f
        val stroke = (this.size.minDimension * 0.115f).coerceAtLeast(1.8f)

        for (i in 0 until 8) {
            val angle = (i * 45.0) * (PI / 180.0)
            val cosA = cos(angle).toFloat()
            val sinA = sin(angle).toFloat()
            val rayLen = if (i % 2 == 0) outerR else outerR * 0.84f
            drawLine(
                color = color,
                start = Offset(cx + cosA * innerR, cy + sinA * innerR),
                end = Offset(cx + cosA * rayLen, cy + sinA * rayLen),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
        drawCircle(
            color = color,
            radius = stroke * 0.62f,
            center = Offset(cx, cy)
        )
    }
}

/**
 * Claude Code style framed spark badge emblem used across Home, Chat, and headers.
 */
@Composable
fun SaasBrandMonogram(
    size: Dp = 38.dp,
    cornerRadius: Dp = 10.dp,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = MaterialTheme.colorScheme.primaryContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
        shadowElevation = 0.dp,
        modifier = modifier.size(size)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            ClaudeCodeSparkMark(
                size = size * 0.56f,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * Clean flat 2D Claude Code icon tile with crisp hairline border and zero elevation clutter.
 */
@Composable
fun PremiumToolIconBadge(
    icon: ImageVector,
    accentColor: Color,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 9.dp
) {
    Surface(
        shape = RoundedCornerShape(cornerRadius),
        color = accentColor.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.28f)),
        shadowElevation = 0.dp,
        modifier = modifier.size(size)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = accentColor,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

/**
 * Claude Code style featured tool tile with hairline border and monospaced slash command tag.
 */
@Composable
fun UpgradedFeaturedToolTile(
    toolKey: String,
    title: String,
    subtitle: String,
    badgeLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val (icon, accent, slashTag) = when (toolKey) {
        "ai_image_gen" -> Triple(Icons.Outlined.Brush, ClaudeTerracotta, "/image")
        "youtube_seo" -> Triple(Icons.Outlined.SmartDisplay, WarningAmber, "/seo")
        "telugu_lyrics" -> Triple(Icons.Outlined.MusicNote, AccentViolet, "/lyrics")
        else -> Triple(Icons.Outlined.Translate, AccentTeal, "/translate")
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                PremiumToolIconBadge(
                    icon = icon,
                    accentColor = accent,
                    contentDescription = title,
                    size = 36.dp,
                    iconSize = 18.dp,
                    cornerRadius = 8.dp
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = slashTag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Medium
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Clean flat Claude Code category icon tile.
 */
@Composable
fun UpgradedCategoryBadgeIcon(
    categoryKey: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val (icon, accent) = when (categoryKey) {
        "image" -> Icons.Outlined.Image to ClaudeTerracotta
        "audio" -> Icons.Outlined.GraphicEq to AccentSky
        "pdf" -> Icons.Outlined.PictureAsPdf to WarningAmber
        "console" -> Icons.Outlined.Terminal to SuccessGreen
        "vault" -> Icons.Outlined.Lock to AccentViolet
        else -> Icons.Outlined.AutoAwesome to ClaudeTerracottaBright
    }

    PremiumToolIconBadge(
        icon = icon,
        accentColor = accent,
        contentDescription = contentDescription,
        size = 34.dp,
        iconSize = 18.dp,
        cornerRadius = 8.dp,
        modifier = modifier
    )
}

/**
 * Flat Claude Code category section header icon badge for AI Tools Hub.
 */
@Composable
fun ToolCategoryHeaderIcon(
    category: ToolCategory,
    modifier: Modifier = Modifier
) {
    val (icon, color) = when (category) {
        ToolCategory.AI_CREATOR -> Icons.Outlined.AutoAwesome to ClaudeTerracotta
        ToolCategory.AI_TEXT -> Icons.Outlined.Translate to AccentTeal
        ToolCategory.AI_VISUAL -> Icons.Outlined.Brush to ClaudeTerracottaBright
        ToolCategory.LOCAL_CLI_SUPPORT -> Icons.Outlined.Terminal to SuccessGreen
        ToolCategory.VAULT_NOTES -> Icons.Outlined.Lock to AccentViolet
        ToolCategory.OFFLINE_IMAGE -> Icons.Outlined.Image to WarningAmber
        ToolCategory.OFFLINE_AUDIO -> Icons.Outlined.GraphicEq to AccentSky
        ToolCategory.OFFLINE_DOCUMENT -> Icons.Outlined.PictureAsPdf to ClaudeTerracotta
    }
    PremiumToolIconBadge(
        icon = icon,
        accentColor = color,
        contentDescription = category.titleEn,
        size = 30.dp,
        iconSize = 16.dp,
        cornerRadius = 8.dp,
        modifier = modifier
    )
}

@Composable
fun ToolItem.ToPremiumBadge(
    size: Dp = 38.dp,
    iconSize: Dp = 19.dp,
    cornerRadius: Dp = 9.dp,
    contentDescription: String? = titleEn
) {
    PremiumToolIconBadge(
        icon = icon,
        accentColor = accentColor,
        contentDescription = contentDescription,
        size = size,
        iconSize = iconSize,
        cornerRadius = cornerRadius
    )
}
