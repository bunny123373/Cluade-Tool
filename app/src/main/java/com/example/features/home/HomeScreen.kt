package com.example.features.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Image
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.core.LocalAppCopy
import com.example.core.UiLanguage
import com.example.database.GeneratedImageEntity
import com.example.database.RecentToolEntity
import com.example.domain.AppSettings
import com.example.domain.ChatEngineMode
import com.example.domain.ToolCatalog
import com.example.domain.ToolCategory
import com.example.domain.ToolItem
import com.example.ui.components.ClaudeCodeSparkMark
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.PremiumToolIconBadge
import com.example.ui.components.SaasBrandMonogram
import com.example.ui.components.SaasCard
import com.example.ui.components.ToPremiumBadge
import com.example.ui.components.UpgradedCategoryBadgeIcon
import com.example.ui.components.UpgradedFeaturedToolTile
import com.example.ui.theme.ClaudeTerracotta
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SerifDisplayFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.WarningAmber
import java.io.File

@Composable
fun HomeScreen(
    settings: AppSettings,
    recentTools: List<RecentToolEntity>,
    recentGeneratedImages: List<GeneratedImageEntity> = emptyList(),
    pinnedToolIds: Set<String> = emptySet(),
    onTogglePin: (String) -> Unit = {},
    onOpenTool: (ToolItem) -> Unit,
    onOpenChat: () -> Unit,
    onOpenToolsHub: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGallery: () -> Unit = {},
    onOpenThumbnailStudio: () -> Unit = {},
    onOpenBackup: () -> Unit = {},
    localModelCount: Int = 0,
    onOpenLocalModels: () -> Unit = {},
    onOpenWhatsNew: () -> Unit = {},
    onToggleLanguage: () -> Unit,
    onOpenSidebar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val copy = LocalAppCopy.current
    val lang = settings.uiLanguage
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilterName by rememberSaveable { mutableStateOf(HomeFilterTab.ALL.name) }
    val selectedFilter = HomeFilterTab.entries.firstOrNull { it.name == selectedFilterName } ?: HomeFilterTab.ALL

    val pinnedTools = remember(pinnedToolIds) {
        pinnedToolIds.mapNotNull { ToolCatalog.findById(it) }
    }

    val filteredTools = remember(searchQuery, selectedFilter) {
        val byCategory = when (selectedFilter) {
            HomeFilterTab.ALL -> ToolCatalog.allTools
            HomeFilterTab.WRITING -> ToolCatalog.allTools.filter { it.category == ToolCategory.AI_TEXT }
            HomeFilterTab.CREATOR -> ToolCatalog.allTools.filter { it.category == ToolCategory.AI_CREATOR }
            HomeFilterTab.LOCAL_CLI -> ToolCatalog.allTools.filter { it.category == ToolCategory.LOCAL_CLI_SUPPORT }
            HomeFilterTab.VAULT -> ToolCatalog.allTools.filter { it.category == ToolCategory.VAULT_NOTES }
            HomeFilterTab.IMAGE -> ToolCatalog.allTools.filter {
                it.category == ToolCategory.AI_VISUAL || it.category == ToolCategory.OFFLINE_IMAGE
            }
            HomeFilterTab.AUDIO -> ToolCatalog.allTools.filter { it.category == ToolCategory.OFFLINE_AUDIO }
            HomeFilterTab.DOCS -> ToolCatalog.allTools.filter { it.category == ToolCategory.OFFLINE_DOCUMENT }
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) byCategory
        else byCategory.filter {
            it.titleEn.lowercase().contains(q) ||
                it.titleTe.lowercase().contains(q) ||
                it.descEn.lowercase().contains(q) ||
                it.descTe.lowercase().contains(q) ||
                it.category.titleEn.lowercase().contains(q)
        }
    }

    val resolvedRecent = remember(recentTools) {
        val fromDb = recentTools.mapNotNull { entity ->
            ToolCatalog.findById(entity.toolId)?.let { tool -> tool to entity.lastUsedAt }
        }
        if (fromDb.isNotEmpty()) {
            fromDb
        } else {
            listOfNotNull(
                ToolCatalog.findById("offline_image_studio"),
                ToolCatalog.findById("offline_qr_generator"),
                ToolCatalog.findById("video_prompt"),
                ToolCatalog.findById("ai_writing")
            ).map { it to 0L }
        }
    }

    val isAiReady = settings.aiConfig.isConfigured

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("home_screen_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Claude Code Editorial Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    if (onOpenSidebar != null) {
                        Surface(
                            onClick = onOpenSidebar,
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .size(48.dp)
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
                        Spacer(modifier = Modifier.width(10.dp))
                    }
                    SaasBrandMonogram(size = 38.dp, cornerRadius = 10.dp)
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            Text(
                                text = "Balu AI Tools",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = SerifDisplayFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = (-0.2).sp
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Surface(
                                onClick = onOpenWhatsNew,
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier.testTag("home_version_badge")
                            ) {
                                Text(
                                    text = "v2.0",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = "workspace • balu jeswanth",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        onClick = onToggleLanguage,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shadowElevation = 0.dp,
                        modifier = Modifier.testTag("home_language_toggle")
                    ) {
                        Text(
                            text = if (lang == UiLanguage.ENGLISH) "EN/తె" else "తె/EN",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 10.dp)
                        )
                    }
                    Surface(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_settings_shortcut")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Outlined.Settings,
                                contentDescription = copy.navSettings,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        // 2. Claude Code Terminal Session Hero Card (flat hairline surface, warm editorial serif + terracotta)
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                shadowElevation = 0.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // Subtle terminal session status header bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(7.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            val isLocalEngine = settings.chatEngineMode == ChatEngineMode.LOCAL_LITERT
                            val engineOnline = isAiReady || (isLocalEngine && localModelCount > 0)
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(if (engineOnline) SuccessGreen else WarningAmber)
                            )
                            Text(
                                text = when {
                                    isLocalEngine && localModelCount > 0 -> "local litert-lm • $localModelCount offline"
                                    isAiReady -> "xkiro • ${settings.aiConfig.modelId.ifBlank { "ready" }}"
                                    localModelCount > 0 -> "offline ready • $localModelCount local models"
                                    else -> "xkiro or /models offline"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Text(
                                text = "${ToolCatalog.allTools.size} tools",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ClaudeCodeSparkMark(
                                size = 24.dp,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Text(
                                    text = if (lang == UiLanguage.TELUGU) {
                                        "మీ ఆల్-ఇన్-వన్ AI & ఆఫ్‌లైన్ స్టూడియో"
                                    } else {
                                        "Your All-in-One AI & Offline Studio"
                                    },
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = SerifDisplayFontFamily,
                                        fontWeight = FontWeight.Medium,
                                        lineHeight = 29.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (lang == UiLanguage.TELUGU) {
                                        "తెలుగు & ఇంగ్లీష్ AI చాట్, కంటెంట్ టూల్స్, ఇమేజ్, ఆడియో & లోకల్ CLI యుటిలిటీలు."
                                    } else {
                                        "Telugu & English AI chat, SenseNova U1.5 Lite imaging, local CLI & private offline utilities."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        // Signature Claude Code Quick Prompt Bar (launches AI Chat in one tap)
                        Surface(
                            onClick = onOpenChat,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_claude_quick_prompt_bar")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = ">",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (lang == UiLanguage.TELUGU) {
                                            "AI ని అడగండి లేదా /models, /image రన్ చేయండి…"
                                        } else {
                                            "Ask AI, or run /models, /image, /seo…"
                                        },
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.ArrowUpward,
                                            contentDescription = "Open AI Chat",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onOpenChat,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_ai_assistant_card")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Forum,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (lang == UiLanguage.TELUGU) "AI చాట్" else "Open AI Chat",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                                )
                            }
                            OutlinedButton(
                                onClick = onOpenLocalModels,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurface
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("home_local_models_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Memory,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (localModelCount > 0) {
                                        "Local AI ($localModelCount)"
                                    } else if (lang == UiLanguage.TELUGU) {
                                        "లోకల్ AI"
                                    } else {
                                        "Local Models"
                                    },
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Flat Technical Command Search Input
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input"),
                placeholder = {
                    Text(
                        text = if (lang == UiLanguage.TELUGU) {
                            "టూల్స్ వెతకండి (/image, /seo, /pdf)..."
                        } else {
                            "Search tools, /commands, utilities..."
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Search,
                        contentDescription = "Search tools",
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline,
                    focusedBorderColor = MaterialTheme.colorScheme.primary
                )
            )
        }

        // 3b. Horizontal SaaS Category Filter Bar (All, Writing, Creator, Image, Audio, PDF & QR)
        item {
            HomeCategoryFilterBar(
                selected = selectedFilter,
                language = lang,
                onSelect = { selectedFilterName = it.name }
            )
        }

        if (searchQuery.isNotBlank() || selectedFilter != HomeFilterTab.ALL) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (lang == UiLanguage.TELUGU) {
                                selectedFilter.labelTe
                            } else {
                                if (selectedFilter == HomeFilterTab.ALL) "Search Results"
                                else "${selectedFilter.labelEn} Tools"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "${filteredTools.size}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    if (selectedFilter != HomeFilterTab.ALL) {
                        Surface(
                            onClick = { selectedFilterName = HomeFilterTab.ALL.name },
                            shape = RoundedCornerShape(10.dp),
                            color = Color.Transparent,
                            modifier = Modifier.testTag("home_filter_reset")
                        ) {
                            Text(
                                text = if (lang == UiLanguage.TELUGU) "అన్నీ చూపు" else "Show all",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            if (filteredTools.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Rounded.Search,
                        title = "No matching tools",
                        subtitle = "Try clearing your search query or switching back to All tools."
                    )
                }
            } else {
                items(filteredTools, key = { "filtered_${selectedFilter.name}_${it.id}" }) { tool ->
                    SaasRecentToolCard(
                        tool = tool,
                        subtitleOverride = if (lang == UiLanguage.TELUGU) tool.descTe else tool.descEn,
                        language = lang,
                        isPinned = tool.id in pinnedToolIds,
                        onTogglePin = { onTogglePin(tool.id) },
                        onClick = { onOpenTool(tool) }
                    )
                }
            }
        } else {
            // 3c. Pinned Favorite Tools Strip (User-customizable quick access)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SaasSectionHeaderRow(
                        title = if (lang == UiLanguage.TELUGU) "పిన్ చేసిన ఫేవరెట్స్" else "Pinned Favorites",
                        actionLabel = if (lang == UiLanguage.TELUGU) "టూల్స్ పిన్ చేయండి" else "Manage",
                        onAction = onOpenToolsHub
                    )
                    if (pinnedTools.isEmpty()) {
                        Surface(
                            onClick = onOpenToolsHub,
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_pinned_empty_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.PushPin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = if (lang == UiLanguage.TELUGU) {
                                        "టూల్స్ డైరెక్టరీలో ఏదైనా టూల్‌పై పిన్ నొక్కి ఇక్కడ త్వరగా ఓపెన్ చేయండి."
                                    } else {
                                        "Tap the pin icon on any tool to keep your favorites right here."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_pinned_favorites_row")
                        ) {
                            items(pinnedTools, key = { "pinned_${it.id}" }) { tool ->
                                val title = if (lang == UiLanguage.TELUGU) tool.titleTe else tool.titleEn
                                Surface(
                                    onClick = { onOpenTool(tool) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier
                                        .width(156.dp)
                                        .testTag("pinned_tool_card_${tool.id}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            tool.ToPremiumBadge(
                                                size = 34.dp,
                                                iconSize = 17.dp,
                                                cornerRadius = 8.dp,
                                                contentDescription = title
                                            )
                                            IconButton(
                                                onClick = { onTogglePin(tool.id) },
                                                modifier = Modifier.size(28.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.PushPin,
                                                    contentDescription = "Unpin $title",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 4. Quick AI Assistant Launch Card (Claude Code flat hairline tile)
            item {
                Surface(
                    onClick = onOpenChat,
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            PremiumToolIconBadge(
                                icon = Icons.Outlined.Forum,
                                accentColor = ClaudeTerracotta,
                                contentDescription = "AI Assistant",
                                size = 40.dp,
                                iconSize = 20.dp,
                                cornerRadius = 9.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = if (lang == UiLanguage.TELUGU) "AI చాట్ అసిస్టెంట్" else "AI Chat Assistant",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (lang == UiLanguage.TELUGU) {
                                        "xkiro streaming • తెలుగు & english"
                                    } else {
                                        "xkiro streaming • telugu & english"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                            ) {
                                Text(
                                    text = if (lang == UiLanguage.TELUGU) "చాట్" else "Chat",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "Open AI Chat",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                }
            }

            // 4b. Creator & Local Workspace Quick Strip (AI Gallery, Thumbnail Studio, Local Backup)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = if (lang == UiLanguage.TELUGU) "క్రియేటర్ & లోకల్ స్టూడియో" else "Creator & Local Studio",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HomeQuickStudioTile(
                            icon = Icons.Outlined.Collections,
                            title = if (lang == UiLanguage.TELUGU) "AI గ్యాలరీ" else "AI Gallery",
                            subtitle = if (recentGeneratedImages.isNotEmpty()) "${recentGeneratedImages.size}+ saved" else "SenseNova",
                            onClick = onOpenGallery,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_quick_gallery_tile")
                        )
                        HomeQuickStudioTile(
                            icon = Icons.Outlined.DashboardCustomize,
                            title = if (lang == UiLanguage.TELUGU) "థంబ్‌నెయిల్" else "Thumbnails",
                            subtitle = "16:9 & Collage",
                            onClick = onOpenThumbnailStudio,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_quick_thumbnail_tile")
                        )
                        HomeQuickStudioTile(
                            icon = Icons.Outlined.Backup,
                            title = if (lang == UiLanguage.TELUGU) "బ్యాకప్" else "Backup",
                            subtitle = "JSON & .md",
                            onClick = onOpenBackup,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("home_quick_backup_tile")
                        )
                    }
                }
            }

            // 4c. Recent SenseNova Creations Rail (shown when local generated artworks exist)
            if (recentGeneratedImages.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SaasSectionHeaderRow(
                            title = if (lang == UiLanguage.TELUGU) "ఇటీవలి AI చిత్రాలు" else "Recent SenseNova Creations",
                            actionLabel = if (lang == UiLanguage.TELUGU) "గ్యాలరీ" else "View all",
                            onAction = onOpenGallery
                        )
                        LazyRow(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_recent_creations_rail")
                        ) {
                            items(recentGeneratedImages, key = { "creation_${it.id}" }) { item ->
                                Surface(
                                    onClick = onOpenGallery,
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shadowElevation = 0.dp,
                                    modifier = Modifier.width(146.dp)
                                ) {
                                    Column {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(92.dp)
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            AsyncImage(
                                                model = File(item.filePath),
                                                contentDescription = item.prompt,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .padding(6.dp)
                                            ) {
                                                Text(
                                                    text = item.aspectRatio,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.prompt,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 8.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 5. Featured Tools — Spacious 2x2 Elevated SaaS Cards (18dp corners)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SaasSectionHeaderRow(
                        title = if (lang == UiLanguage.TELUGU) "ప్రముఖ టూల్స్" else "Featured Tools",
                        actionLabel = if (lang == UiLanguage.TELUGU) "అన్నీ చూడండి" else "View all",
                        onAction = onOpenToolsHub
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UpgradedFeaturedToolTile(
                            toolKey = "ai_image_gen",
                            title = if (lang == UiLanguage.TELUGU) "AI ఇమేజ్ జనరేటర్" else "AI Image Gen",
                            subtitle = "SenseNova U1.5 Lite • xKiro",
                            badgeLabel = "AI",
                            onClick = { ToolCatalog.findById("ai_image_gen")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_card_ai_image_gen")
                        )
                        UpgradedFeaturedToolTile(
                            toolKey = "youtube_seo",
                            title = if (lang == UiLanguage.TELUGU) "YouTube SEO" else "YouTube SEO",
                            subtitle = "Titles, tags & hooks",
                            badgeLabel = "Creator",
                            onClick = { ToolCatalog.findById("youtube_seo")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_card_youtube_seo")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        UpgradedFeaturedToolTile(
                            toolKey = "telugu_lyrics",
                            title = if (lang == UiLanguage.TELUGU) "తెలుగు లిరిక్స్" else "Telugu Lyrics",
                            subtitle = "Pallavi & Charanam",
                            badgeLabel = "Telugu",
                            onClick = { ToolCatalog.findById("telugu_lyrics")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_card_telugu_lyrics")
                        )
                        UpgradedFeaturedToolTile(
                            toolKey = "ai_translator",
                            title = if (lang == UiLanguage.TELUGU) "AI ట్రాన్స్‌లేటర్" else "AI Translator",
                            subtitle = "Telugu ↔ English",
                            badgeLabel = "Bilingual",
                            onClick = { ToolCatalog.findById("ai_translator")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("tool_card_ai_translator")
                        )
                    }
                }
            }

            // 6. Categories — Clean 2x2 Elevated SaaS Cards (18dp corners, spacious captions)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = if (lang == UiLanguage.TELUGU) "వర్గాలు" else "Categories",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SaasCategoryCard(
                            categoryKey = "image",
                            title = if (lang == UiLanguage.TELUGU) "ఇమేజ్ టూల్స్" else "Image Tools",
                            subtitle = "Compress, crop & EXIF",
                            onClick = { ToolCatalog.findById("offline_image_studio")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_image_tools")
                        )
                        SaasCategoryCard(
                            categoryKey = "audio",
                            title = if (lang == UiLanguage.TELUGU) "ఆడియో టూల్స్" else "Audio Tools",
                            subtitle = "Media3 player & trim",
                            onClick = { ToolCatalog.findById("offline_audio_player")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_audio_tools")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SaasCategoryCard(
                            categoryKey = "pdf",
                            title = if (lang == UiLanguage.TELUGU) "OCR, PDF & QR" else "OCR, PDF & QR",
                            subtitle = "Photo OCR, PDF & QR",
                            onClick = { ToolCatalog.findById("offline_photo_ocr")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_pdf_tools")
                        )
                        SaasCategoryCard(
                            categoryKey = "creator",
                            title = if (lang == UiLanguage.TELUGU) "క్రియేటర్ AI" else "Creator AI",
                            subtitle = "Scripts, SEO & writing",
                            onClick = onOpenToolsHub,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_creator_tools")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SaasCategoryCard(
                            categoryKey = "console",
                            title = if (lang == UiLanguage.TELUGU) "లోకల్ CLI" else "Local CLI",
                            subtitle = "Commands & support",
                            onClick = { ToolCatalog.findById("offline_local_console")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_console_tools")
                        )
                        SaasCategoryCard(
                            categoryKey = "vault",
                            title = if (lang == UiLanguage.TELUGU) "నోట్స్ & వాల్ట్" else "Notes & Vault",
                            subtitle = "Notes & templates",
                            onClick = { ToolCatalog.findById("local_private_vault")?.let(onOpenTool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("category_vault_tools")
                        )
                    }
                }
            }

            // 7. Recently Used — Elevated Grouped SaaS Card Container (20dp corners, subtle shadow)
            item {
                SaasSectionHeaderRow(
                    title = if (lang == UiLanguage.TELUGU) "ఇటీవల ఉపయోగించినవి" else "Recently Used",
                    actionLabel = if (lang == UiLanguage.TELUGU) "అన్నీ చూడండి" else "View all",
                    onAction = onOpenToolsHub
                )
            }

            item {
                val recentSlice = resolvedRecent.take(5)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    shadowElevation = 0.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        recentSlice.forEachIndexed { index, (tool, ts) ->
                            val timeLabel = if (ts > 0L) formatRelativeTime(ts) else {
                                if (tool.isOffline) "offline utility • ready" else "ai workflow"
                            }
                            SaasGroupedRecentRow(
                                tool = tool,
                                subtitleOverride = timeLabel,
                                language = lang,
                                onClick = { onOpenTool(tool) }
                            )
                            if (index < recentSlice.lastIndex) {
                                HorizontalDivider(
                                    thickness = 1.dp,
                                    color = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.padding(horizontal = 14.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeQuickStudioTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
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
                .padding(horizontal = 11.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = title,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SaasSectionHeaderRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Surface(
            onClick = onAction,
            color = Color.Transparent,
            shape = RoundedCornerShape(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = MonoFontFamily,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun SaasCategoryCard(
    categoryKey: String,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 0.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            UpgradedCategoryBadgeIcon(
                categoryKey = categoryKey,
                contentDescription = "$title — $subtitle"
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SaasGroupedRecentRow(
    tool: ToolItem,
    subtitleOverride: String,
    language: UiLanguage,
    onClick: () -> Unit
) {
    val title = if (language == UiLanguage.TELUGU) tool.titleTe else tool.titleEn
    Surface(
        onClick = onClick,
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_tool_row_${tool.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                tool.ToPremiumBadge(
                    size = 38.dp,
                    iconSize = 18.dp,
                    cornerRadius = 9.dp,
                    contentDescription = title
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleOverride,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SaasRecentToolCard(
    tool: ToolItem,
    subtitleOverride: String,
    language: UiLanguage,
    isPinned: Boolean = false,
    onTogglePin: (() -> Unit)? = null,
    onClick: () -> Unit
) {
    val title = if (language == UiLanguage.TELUGU) tool.titleTe else tool.titleEn
    SaasCard(
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("recent_tool_row_${tool.id}")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                tool.ToPremiumBadge(
                    size = 38.dp,
                    iconSize = 18.dp,
                    cornerRadius = 9.dp,
                    contentDescription = title
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitleOverride,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (onTogglePin != null) {
                IconButton(
                    onClick = onTogglePin,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = if (isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                        contentDescription = if (isPinned) "Unpin $title" else "Pin $title",
                        tint = if (isPinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = "Open $title",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

private enum class HomeFilterTab(
    val labelEn: String,
    val labelTe: String,
    val icon: ImageVector
) {
    ALL("All", "అన్నీ", Icons.Outlined.Apps),
    WRITING("Writing", "రైటింగ్", Icons.Outlined.EditNote),
    CREATOR("Creator", "క్రియేటర్", Icons.Outlined.AutoAwesome),
    LOCAL_CLI("Local CLI", "లోకల్ CLI", Icons.Outlined.Terminal),
    VAULT("Vault", "వాల్ట్", Icons.Outlined.Lock),
    IMAGE("Image", "ఇమేజ్", Icons.Outlined.Image),
    AUDIO("Audio & Voice", "ఆడియో", Icons.Outlined.GraphicEq),
    DOCS("OCR, PDF & QR", "OCR & PDF", Icons.Outlined.PictureAsPdf)
}

@Composable
private fun HomeCategoryFilterBar(
    selected: HomeFilterTab,
    language: UiLanguage,
    onSelect: (HomeFilterTab) -> Unit
) {
    LazyRow(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("home_category_filter_bar"),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(vertical = 2.dp)
    ) {
        items(HomeFilterTab.entries, key = { it.name }) { tab ->
            val isSelected = tab == selected
            val label = if (language == UiLanguage.TELUGU) tab.labelTe else tab.labelEn
            Surface(
                onClick = { onSelect(tab) },
                shape = RoundedCornerShape(9.dp),
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.outline
                    }
                ),
                shadowElevation = 0.dp,
                modifier = Modifier.testTag("home_filter_${tab.name.lowercase()}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = label,
                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}

private fun formatRelativeTime(timestampMs: Long): String {
    val diffSec = ((System.currentTimeMillis() - timestampMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60 -> "Just now"
        diffSec < 3600 -> "${diffSec / 60} min ago"
        diffSec < 86400 -> "${diffSec / 3600} hr ago"
        else -> "${diffSec / 86400} d ago"
    }
}
