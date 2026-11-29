package com.example.features.chat

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.VoiceLocaleOption
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen

/**
 * Authentic Claude Code-style unified floating composer card:
 * - Warm charcoal surface (`surfaceContainer` / `surface`) with crisp `1.dp` hairline border
 *   that highlights in Claude terracotta (`primary`) when focused or in `/` command mode
 * - Monospace `>` prompt sigil + borderless multiline input supporting keyboard `ImeAction.Send`
 * - Inline attachment chip at top when a Photo or PDF is attached
 * - Subtle hairline divider separating the prompt box from the embedded toolbar row:
 *     Left: `+` (Attach), `/` (Slash commands), Mic (Voice)
 *     Middle (flexible `weight(1f)`): `model ▾` selector chip (ellipsizes cleanly, never overflows)
 *     Far-Right (pinned, ALWAYS visible on all screen widths): Terracotta `↑ Send` / Red `■ Stop` pill
 * - Signature Claude Code monospace micro-status line underneath (`▸▸ in-chat mode` | `prompts`, `EN/తె`, `copy`, `retry`, `/help`)
 */
@Composable
fun ClaudeCodeChatBar(
    inputText: String,
    onInputChange: (String) -> Unit,
    canSend: Boolean,
    isStreaming: Boolean,
    slashActive: Boolean,
    isVoiceListening: Boolean,
    voiceLocale: VoiceLocaleOption,
    modelId: String,
    isLocalMode: Boolean = false,
    attachmentDraft: ChatAttachmentDraft?,
    readyAttachment: ChatAttachmentDraft?,
    hasAssistantContent: Boolean,
    hasUserMessages: Boolean,
    hasTemplates: Boolean,
    onSend: () -> Unit,
    onStopGeneration: () -> Unit,
    onToggleSlashPalette: () -> Unit,
    onOpenAttachmentPicker: () -> Unit,
    onPreviewAttachment: () -> Unit,
    onRemoveAttachment: () -> Unit,
    onToggleVoiceLang: () -> Unit,
    onToggleVoiceMic: () -> Unit,
    onOpenTemplates: () -> Unit,
    onNewChat: () -> Unit,
    onOpenModelPicker: () -> Unit,
    onCopyLast: () -> Unit,
    onRegenerateLast: () -> Unit,
    onRunHelp: () -> Unit,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }

    val borderColor by animateColorAsState(
        targetValue = when {
            isVoiceListening -> MaterialTheme.colorScheme.primary
            isFocused || slashActive -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
            else -> MaterialTheme.colorScheme.outlineVariant
        },
        animationSpec = tween(durationMillis = 160),
        label = "claude_chatbar_border"
    )

    val promptChevronColor by animateColorAsState(
        targetValue = if (isFocused || inputText.isNotBlank() || isVoiceListening) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.82f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "claude_prompt_chevron"
    )

    val sendContainerColor by animateColorAsState(
        targetValue = if (canSend) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "claude_send_bg"
    )

    val sendContentColor by animateColorAsState(
        targetValue = if (canSend) {
            MaterialTheme.colorScheme.onPrimary
        } else {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
        },
        animationSpec = tween(durationMillis = 150),
        label = "claude_send_fg"
    )

    val shortModelLabel = remember(modelId) {
        val clean = modelId.trim()
        if (clean.isEmpty()) "model"
        else clean.substringAfterLast("/").take(14)
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.background)
            .padding(start = 10.dp, end = 10.dp, top = 4.dp, bottom = 6.dp)
    ) {
        // Unified Claude Code Composer Card (crisp white on parchment in Light Mode, warm charcoal in Dark Mode)
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(if (isFocused || slashActive) 1.25.dp else 1.dp, borderColor),
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("claude_code_chatbar_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp)
            ) {
                // Inline Attachment Pill (rendered cleanly inside top of card)
                ChatAttachmentPill(
                    attachment = attachmentDraft,
                    onPreviewEdit = onPreviewAttachment,
                    onRemove = onRemoveAttachment
                )

                // Top Prompt Input Row with Claude Code `>` sigil
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = ">",
                        style = MaterialTheme.typography.bodyLarge.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            lineHeight = 22.sp
                        ),
                        color = promptChevronColor,
                        modifier = Modifier.padding(top = 2.dp, end = 9.dp)
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 36.dp),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        if (inputText.isEmpty()) {
                            Text(
                                text = when {
                                    isVoiceListening -> "Listening (${voiceLocale.label})…"
                                    readyAttachment != null -> "Ask about ${readyAttachment.type.badgeLabel} or type /command…"
                                    else -> "Ask anything, or type / for commands…"
                                },
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    lineHeight = 22.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        BasicTextField(
                            value = inputText,
                            onValueChange = onInputChange,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(
                                color = MaterialTheme.colorScheme.onSurface,
                                fontFamily = if (inputText.trimStart().startsWith("/")) {
                                    MonoFontFamily
                                } else {
                                    MaterialTheme.typography.bodyMedium.fontFamily
                                },
                                lineHeight = 22.sp
                            ),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            maxLines = 5,
                            keyboardOptions = KeyboardOptions(
                                capitalization = KeyboardCapitalization.Sentences,
                                imeAction = ImeAction.Send
                            ),
                            keyboardActions = KeyboardActions(
                                onSend = {
                                    if (canSend && !isStreaming) {
                                        onSend()
                                    }
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .onFocusChanged { isFocused = it.isFocused }
                                .testTag("chat_message_input")
                        )
                    }
                }

                HorizontalDivider(
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f),
                    modifier = Modifier.padding(horizontal = 10.dp)
                )

                // Bottom Embedded Toolbar Row — Send/Stop button is pinned far-right outside weight(1f) so it NEVER clips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 8.dp, top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Left compact Claude Code icon cluster (`+`, `/`, Mic)
                    Row(
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        // `+` Attach Photo / PDF
                        ClaudeBarIconButton(
                            active = attachmentDraft != null,
                            onClick = onOpenAttachmentPicker,
                            testTagName = "chat_attach_button"
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Attach photo or PDF",
                                tint = if (attachmentDraft != null) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(20.dp)
                            )
                        }

                        // `/` Slash Command Keycap Toggle
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(role = Role.Button, onClick = onToggleSlashPalette)
                                .testTag("chat_slash_toggle_button")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(7.dp),
                                color = if (slashActive) {
                                    MaterialTheme.colorScheme.primaryContainer
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                border = BorderStroke(
                                    width = 1.dp,
                                    color = if (slashActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.outline
                                    }
                                )
                            ) {
                                Text(
                                    text = "/",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (slashActive) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        // Voice Mic
                        ClaudeBarIconButton(
                            active = isVoiceListening,
                            solidActive = true,
                            onClick = onToggleVoiceMic,
                            testTagName = "chat_voice_mic_button"
                        ) {
                            Icon(
                                imageVector = if (isVoiceListening) Icons.Rounded.Stop else Icons.Outlined.Mic,
                                contentDescription = if (isVoiceListening) "Stop voice input" else "Voice input (${voiceLocale.label})",
                                tint = if (isVoiceListening) {
                                    MaterialTheme.colorScheme.onPrimary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    // Flexible middle-right model chip (absorbs available space cleanly and ellipsizes without ever pushing Send offscreen)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Surface(
                            onClick = onOpenModelPicker,
                            shape = RoundedCornerShape(8.dp),
                            color = Color.Transparent,
                            modifier = Modifier.testTag("chat_bar_model_chip")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 6.dp)
                            ) {
                                if (isLocalMode) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(SuccessGreen)
                                    )
                                }
                                Text(
                                    text = shortModelLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = if (isLocalMode) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = "Switch model",
                                    tint = if (isLocalMode) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }

                    // Pinned Far-Right Send / Stop Action Pill (guaranteed 48dp touch height, unmistakably visible on all widths)
                    if (isStreaming) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(role = Role.Button, onClick = onStopGeneration)
                                .testTag("chat_stop_button")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.error
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Stop,
                                        contentDescription = "Stop generating",
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Stop",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onError,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable(
                                    enabled = canSend,
                                    role = Role.Button,
                                    onClick = onSend
                                )
                                .testTag("chat_send_button")
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = sendContainerColor,
                                border = if (canSend) {
                                    null
                                } else {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.42f))
                                }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ArrowUpward,
                                        contentDescription = "Send message",
                                        tint = sendContentColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Send",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = sendContentColor,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Signature Claude Code Monospace Footer Line underneath the composer
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onToggleSlashPalette)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "▸▸ ",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = if (isLocalMode) SuccessGreen else MaterialTheme.colorScheme.primary
                )
                Text(
                    text = if (isLocalMode) "offline local llm" else "in-chat mode",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState())
            ) {
                if (hasTemplates) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onOpenTemplates)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("chat_templates_pill")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Bookmarks,
                            contentDescription = "Prompt Templates",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "prompts",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onNewChat)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("chat_new_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AddComment,
                            contentDescription = "New Chat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "new",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text(
                    text = voiceLocale.shortLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onToggleVoiceLang)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                        .testTag("chat_voice_lang_toggle")
                )

                if (hasAssistantContent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onCopyLast)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("chat_copy_pill")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentCopy,
                            contentDescription = "Copy last response",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "copy",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (hasUserMessages && !isStreaming) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onRegenerateLast)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .testTag("chat_regenerate_pill")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Refresh,
                            contentDescription = "Retry last response",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "retry",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = "/help",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onRunHelp)
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }
    }
}

@Composable
private fun ClaudeBarIconButton(
    active: Boolean,
    solidActive: Boolean = false,
    onClick: () -> Unit,
    testTagName: String,
    content: @Composable () -> Unit
) {
    val bgColor = when {
        active && solidActive -> MaterialTheme.colorScheme.primary
        active -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(8.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTagName)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(32.dp)
                .clip(RoundedCornerShape(8.dp))
                .background(bgColor)
        ) {
            content()
        }
    }
}
