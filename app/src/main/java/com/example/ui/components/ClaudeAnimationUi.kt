package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SerifDisplayFontFamily
import kotlinx.coroutines.delay
import java.io.File
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * High-craft Claude Code-style preparing animation card shown while an AI image is
 * being generated in either the AI Image Generator screen or inline inside AI Chat.
 *
 * Uses pure Compose Canvas + InfiniteTransition physics (60fps, zero heavy external deps)
 * with aspect-ratio awareness, warm parchment/terracotta aurora drift, horizontal scan beam,
 * orbiting spark rings, and animated generation stage transitions.
 */
@Composable
fun ClaudeImagePreparingCard(
    prompt: String,
    aspectRatio: String,
    modelId: String,
    statusText: String?,
    modifier: Modifier = Modifier
) {
    val ratioFloat = remember(aspectRatio) {
        when (aspectRatio.trim()) {
            "16:9" -> 16f / 9f
            "9:16" -> 0.78f // Keep vertical preparing frame compact and elegant inside lists
            else -> 1.15f
        }
    }

    val stages = remember {
        listOf(
            "Interpreting prompt…",
            "Composing framing & lighting…",
            "Synthesizing fine textures…",
            "Rendering final artwork…"
        )
    }
    var stageIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(prompt) {
        stageIndex = 0
        while (true) {
            delay(1900L)
            stageIndex = (stageIndex + 1) % stages.size
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "claude_img_prep")
    val shimmerPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "img_shimmer_phase"
    )
    val scanY by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "img_scan_beam"
    )
    val sparkRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "img_spark_rotation"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "img_pulse_scale"
    )

    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val surface = MaterialTheme.colorScheme.surface
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = surface,
        border = BorderStroke(1.dp, primary.copy(alpha = 0.42f)),
        shadowElevation = 0.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("claude_image_preparing_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Animated Generative Canvas Preview Frame
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(ratioFloat)
                    .clip(RoundedCornerShape(11.dp))
                    .background(surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val w = size.width
                    val h = size.height
                    val angleRad = shimmerPhase * 2f * PI.toFloat()

                    // Soft drifting warm terracotta + parchment aurora orbs
                    val orb1 = Offset(
                        x = w * (0.28f + 0.18f * cos(angleRad)),
                        y = h * (0.32f + 0.16f * sin(angleRad))
                    )
                    val orb2 = Offset(
                        x = w * (0.72f - 0.16f * cos(angleRad)),
                        y = h * (0.68f - 0.16f * sin(angleRad))
                    )

                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.22f),
                                primaryContainer.copy(alpha = 0.10f),
                                Color.Transparent
                            ),
                            center = orb1,
                            radius = maxOf(w, h) * 0.72f
                        )
                    )
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.15f),
                                Color.Transparent
                            ),
                            center = orb2,
                            radius = maxOf(w, h) * 0.65f
                        )
                    )

                    // Subtle studio architectural grid lines
                    val step = 36.dp.toPx()
                    val gridColor = outline.copy(alpha = 0.28f)
                    var gx = step
                    while (gx < w) {
                        drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                        gx += step
                    }
                    var gy = step
                    while (gy < h) {
                        drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                        gy += step
                    }

                    // Moving diagonal shimmer sheen
                    val sheenOffset = (shimmerPhase * 2.2f - 0.6f) * w
                    drawRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.Transparent,
                                surface.copy(alpha = 0.24f),
                                primary.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            start = Offset(sheenOffset, 0f),
                            end = Offset(sheenOffset + w * 0.45f, h)
                        )
                    )

                    // Horizontal generative scan beam
                    val beamY = h * (0.12f + 0.76f * scanY)
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                primary.copy(alpha = 0.18f),
                                primary.copy(alpha = 0.48f),
                                primary.copy(alpha = 0.18f),
                                Color.Transparent
                            ),
                            startY = beamY - 22.dp.toPx(),
                            endY = beamY + 22.dp.toPx()
                        ),
                        topLeft = Offset(0f, beamY - 22.dp.toPx()),
                        size = Size(w, 44.dp.toPx())
                    )
                    drawLine(
                        color = primary.copy(alpha = 0.85f),
                        start = Offset(0f, beamY),
                        end = Offset(w, beamY),
                        strokeWidth = 1.6.dp.toPx()
                    )

                    // Corner viewfinder framing brackets
                    val pad = 12.dp.toPx()
                    val len = 14.dp.toPx()
                    val bracketColor = primary.copy(alpha = 0.55f)
                    val strokeW = 2.dp.toPx()
                    // Top-left
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad + len, pad), strokeW)
                    drawLine(bracketColor, Offset(pad, pad), Offset(pad, pad + len), strokeW)
                    // Top-right
                    drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad - len, pad), strokeW)
                    drawLine(bracketColor, Offset(w - pad, pad), Offset(w - pad, pad + len), strokeW)
                    // Bottom-left
                    drawLine(bracketColor, Offset(pad, h - pad), Offset(pad + len, h - pad), strokeW)
                    drawLine(bracketColor, Offset(pad, h - pad), Offset(pad, h - pad - len), strokeW)
                    // Bottom-right
                    drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad - len, h - pad), strokeW)
                    drawLine(bracketColor, Offset(w - pad, h - pad), Offset(w - pad, h - pad - len), strokeW)

                    // Center orbital ring around spark emblem
                    val center = Offset(w / 2f, h / 2f)
                    val ringRadius = 30.dp.toPx()
                    drawCircle(
                        color = primary.copy(alpha = 0.25f),
                        radius = ringRadius * pulseScale,
                        center = center,
                        style = Stroke(
                            width = 1.5.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), shimmerPhase * 36f)
                        )
                    )
                    drawRoundRect(
                        color = outline.copy(alpha = 0.45f),
                        cornerRadius = CornerRadius(11.dp.toPx(), 11.dp.toPx()),
                        style = Stroke(width = 1.dp.toPx())
                    )
                }

                // Center pulsing & gently rotating Claude spark badge
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .size(52.dp)
                            .graphicsLayer {
                                scaleX = pulseScale
                                scaleY = pulseScale
                            }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            ClaudeCodeSparkMark(
                                size = 26.dp,
                                color = primary,
                                modifier = Modifier.graphicsLayer {
                                    rotationZ = sparkRotation
                                }
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = surface.copy(alpha = 0.92f),
                        border = BorderStroke(1.dp, outline)
                    ) {
                        AnimatedContent(
                            targetState = statusText?.takeIf { it.isNotBlank() } ?: stages[stageIndex],
                            transitionSpec = {
                                (fadeIn(tween(240)) + slideInVertically(tween(240)) { it / 3 }) togetherWith
                                    (fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 3 })
                            },
                            label = "claude_img_stage_text"
                        ) { label ->
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }

            // Metadata footer + animated wave progress bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = prompt.ifBlank { "Preparing AI artwork…" },
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = primaryContainer
                    ) {
                        Text(
                            text = "${modelId.substringAfterLast('/').take(18)} • $aspectRatio",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = primary,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }

                // Smooth sweeping indeterminate progress ribbon
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(RoundedCornerShape(999.dp))
                ) {
                    drawRect(color = primaryContainer.copy(alpha = 0.65f))
                    val barW = size.width * 0.36f
                    val startX = (shimmerPhase * (size.width + barW)) - barW
                    drawRoundRect(
                        brush = Brush.horizontalGradient(
                            colors = listOf(
                                primary.copy(alpha = 0.2f),
                                primary,
                                primary.copy(alpha = 0.2f)
                            ),
                            startX = startX,
                            endX = startX + barW
                        ),
                        topLeft = Offset(startX, 0f),
                        size = Size(barW, size.height),
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f)
                    )
                }
            }
        }
    }
}

/**
 * Smooth spring scale + fade-in reveal for freshly generated images.
 */
@Composable
fun ClaudeAnimatedImageReveal(
    file: File,
    contentDescription: String,
    aspectRatio: Float,
    contentScale: ContentScale = ContentScale.Fit,
    modifier: Modifier = Modifier
) {
    var revealed by remember(file.absolutePath) { mutableStateOf(false) }
    LaunchedEffect(file.absolutePath) {
        revealed = true
    }
    val scale by animateFloatAsState(
        targetValue = if (revealed) 1f else 0.94f,
        animationSpec = spring(
            dampingRatio = 0.78f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "claude_img_reveal_scale"
    )
    val alpha by animateFloatAsState(
        targetValue = if (revealed) 1f else 0f,
        animationSpec = tween(durationMillis = 320, easing = FastOutSlowInEasing),
        label = "claude_img_reveal_alpha"
    )

    AsyncImage(
        model = file,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
    )
}

/**
 * Claude Code-style animated thinking / reply preparation indicator:
 * rotating terracotta spark mark + 3 staggered spring wave dots + monospace status.
 */
@Composable
fun ClaudeThinkingIndicator(
    statusText: String? = null,
    recalledMemoryCount: Int = 0,
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "claude_thinking")
    val sparkRotation by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "thinking_spark_rot"
    )
    val dotPhase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "thinking_dots_phase"
    )

    val displayStatus = remember(statusText, recalledMemoryCount) {
        when {
            !statusText.isNullOrBlank() -> statusText
            recalledMemoryCount > 0 -> "Thinking • $recalledMemoryCount memories active"
            else -> "Thinking…"
        }
    }

    Row(
        modifier = modifier.testTag("claude_thinking_indicator"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ClaudeCodeSparkMark(
            size = 18.dp,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.graphicsLayer {
                rotationZ = sparkRotation
            }
        )

        // 3 staggered terracotta wave dots
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { index ->
                val wave = ((sin(dotPhase - index * 0.85f) + 1f) / 2f)
                Box(
                    modifier = Modifier
                        .size(5.dp)
                        .graphicsLayer {
                            translationY = -wave * 4.5f
                            alpha = 0.35f + 0.65f * wave
                            val s = 0.82f + 0.26f * wave
                            scaleX = s
                            scaleY = s
                        }
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
        }

        Text(
            text = displayStatus,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = MonoFontFamily,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

/**
 * Pulsing terracotta terminal block cursor shown at the trailing edge of live AI streaming replies.
 */
@Composable
fun ClaudeStreamingCaret(modifier: Modifier = Modifier) {
    val infiniteTransition = rememberInfiniteTransition(label = "claude_stream_caret")
    val caretAlpha by infiniteTransition.animateFloat(
        initialValue = 0.2f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "caret_alpha"
    )
    Row(
        modifier = modifier.padding(top = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .width(7.dp)
                .height(14.dp)
                .graphicsLayer { alpha = caretAlpha }
                .clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary)
        )
        Text(
            text = "streaming",
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = MonoFontFamily,
                fontSize = 10.sp
            ),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
        )
    }
}

/**
 * Spring entrance animation wrapper for chat messages so user prompts and AI replies
 * arrive with tactile Claude Code motion instead of snapping abruptly.
 */
@Composable
fun ClaudeAnimatedReplyContainer(
    messageKey: Any,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    var visible by remember(messageKey) { mutableStateOf(false) }
    LaunchedEffect(messageKey) {
        visible = true
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)) +
            slideInVertically(
                animationSpec = spring(
                    dampingRatio = 0.84f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialOffsetY = { it / 12 }
            ) +
            scaleIn(
                animationSpec = spring(
                    dampingRatio = 0.86f,
                    stiffness = Spring.StiffnessMediumLow
                ),
                initialScale = 0.98f
            ),
        modifier = modifier
    ) {
        content()
    }
}

/**
 * Subtle animated pill banner shown in AI Chat when a new fact is automatically saved to AI Memory.
 */
@Composable
fun ClaudeMemorySavedBanner(
    memoryText: String?,
    onOpenMemory: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = !memoryText.isNullOrBlank(),
        enter = fadeIn(tween(220)) + slideInVertically(
            animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
            initialOffsetY = { -it / 2 }
        ),
        exit = fadeOut(tween(180)) + slideOutVertically(tween(180)) { -it / 2 },
        modifier = modifier
    ) {
        Surface(
            onClick = onOpenMemory,
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp)
                .testTag("claude_memory_saved_banner")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Psychology,
                    contentDescription = "Memory saved",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(17.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Memory saved",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = SerifDisplayFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = memoryText.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Dismiss memory notice",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
