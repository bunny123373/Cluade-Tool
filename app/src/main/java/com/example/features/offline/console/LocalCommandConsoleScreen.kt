package com.example.features.offline.console

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Storage
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.FileShareHelper
import com.example.data.HistoryRepository
import com.example.ui.components.PremiumToolIconBadge
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.BrandRed
import com.example.ui.theme.ClaudeTerracotta
import com.example.ui.theme.CodeBlockBackground
import com.example.ui.theme.CodeBlockBorder
import com.example.ui.theme.CodeBlockMuted
import com.example.ui.theme.CodeBlockText
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen

@Composable
fun LocalCommandConsoleScreen(
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Console, 1 = Support Utilities
    var commandInput by rememberSaveable { mutableStateOf("") }
    val entries = remember {
        mutableStateListOf(
            ConsoleEntry(
                command = "welcome",
                output = "Balu AI Tools • Offline Local Console (100% On-Device)\nTap a quick chip below or type `help` to explore 14 built-in commands."
            )
        )
    }
    val commandHistory = remember { mutableStateListOf<String>() }
    var historyCursor by remember { mutableIntStateOf(-1) }
    var supportSnapshot by remember { mutableStateOf(LocalCommandEngine.captureSupportSnapshot(context)) }
    val listState = rememberLazyListState()

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("offline_local_console")
    }

    LaunchedEffect(entries.size) {
        if (entries.isNotEmpty()) {
            listState.animateScrollToItem(entries.lastIndex)
        }
    }

    fun runCommand(raw: String) {
        val cleaned = raw.trim()
        if (cleaned.isEmpty()) return
        if (cleaned.equals("clear", ignoreCase = true) || cleaned.equals("cls", ignoreCase = true)) {
            entries.clear()
            commandInput = ""
            return
        }
        commandHistory.add(0, cleaned)
        if (commandHistory.size > 30) commandHistory.removeAt(commandHistory.lastIndex)
        historyCursor = -1
        val result = LocalCommandEngine.execute(cleaned, context)
        entries.add(result)
        commandInput = ""
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Local Command Console",
                subtitle = "100% Offline CLI & Support Utilities",
                onNavigateBack = onNavigateBack,
                actions = {
                    if (activeTab == 0 && entries.isNotEmpty()) {
                        IconButton(
                            onClick = { entries.clear() },
                            modifier = Modifier.testTag("console_clear_button")
                        ) {
                            Icon(Icons.Outlined.DeleteSweep, contentDescription = "Clear console")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Segmented SaaS Mode Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ConsoleSegmentButton(
                    label = "Command Console",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("console_tab_cli")
                )
                ConsoleSegmentButton(
                    label = "Support Tools",
                    selected = activeTab == 1,
                    onClick = {
                        activeTab = 1
                        supportSnapshot = LocalCommandEngine.captureSupportSnapshot(context)
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("console_tab_support")
                )
            }

            if (activeTab == 0) {
                // Quick-run chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LocalCommandEngine.quickCommands.forEach { (cmd, label) ->
                        Surface(
                            onClick = { runCommand(cmd) },
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            shadowElevation = 0.dp,
                            modifier = Modifier.testTag("console_chip_${label.lowercase()}")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)
                            )
                        }
                    }
                }

                // Terminal output surface card (Claude Code warm obsidian)
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = CodeBlockBackground,
                    border = BorderStroke(1.dp, CodeBlockBorder),
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    LazyColumn(
                        state = listState,
                        contentPadding = PaddingValues(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("console_output_list")
                    ) {
                        items(entries, key = { it.id }) { entry ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "$ ${entry.command}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = MonoFontFamily,
                                            fontWeight = FontWeight.Bold
                                        ),
                                        color = ClaudeTerracotta,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = {
                                            FileShareHelper.copyToClipboard(context, "Console Output", entry.output)
                                            Toast.makeText(context, "Output copied", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.ContentCopy,
                                            contentDescription = "Copy output",
                                            tint = CodeBlockMuted,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = entry.output,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontFamily = MonoFontFamily,
                                        lineHeight = 19.sp
                                    ),
                                    color = if (entry.isError) ErrorRed else CodeBlockText
                                )
                                HorizontalDivider(
                                    thickness = 0.8.dp,
                                    color = CodeBlockBorder,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }

                // Command input bar with history recall
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (commandHistory.isNotEmpty()) {
                        Surface(
                            onClick = {
                                val next = (historyCursor + 1).coerceAtMost(commandHistory.lastIndex)
                                historyCursor = next
                                commandInput = commandHistory[next]
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("console_history_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.History,
                                    contentDescription = "Previous command",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = commandInput,
                        onValueChange = { commandInput = it },
                        placeholder = {
                            Text(
                                text = "Run command (e.g. calc 12*8, uuid, help)...",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace)
                            )
                        },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { runCommand(commandInput) }),
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surface,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surface
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("console_command_input")
                    )

                    Surface(
                        onClick = { runCommand(commandInput) },
                        enabled = commandInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        color = if (commandInput.isNotBlank()) BrandRed else MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("console_run_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = "Run command",
                                tint = if (commandInput.isNotBlank()) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            } else {
                // Support Utilities & Device Diagnostics Tab
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 16.dp)
                ) {
                    item {
                        SaasCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    PremiumToolIconBadge(
                                        icon = Icons.Outlined.Terminal,
                                        accentColor = BrandRed,
                                        contentDescription = "Support Diagnostics"
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column {
                                        Text(
                                            text = "Device & Support Diagnostics",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                        Text(
                                            text = "100% local read-only health snapshot",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = {
                                        supportSnapshot = LocalCommandEngine.captureSupportSnapshot(context)
                                        Toast.makeText(context, "Diagnostics refreshed", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(Icons.Outlined.Refresh, contentDescription = "Refresh diagnostics")
                                }
                            }
                        }
                    }

                    item {
                        SupportMetricCard(
                            icon = Icons.Outlined.Memory,
                            accent = BrandRed,
                            title = "Device & Android OS",
                            primary = supportSnapshot.deviceName,
                            secondary = "Android ${supportSnapshot.androidVersion} (API ${supportSnapshot.apiLevel}) • ABI: ${supportSnapshot.abi} • App v${supportSnapshot.appVersion}"
                        )
                    }

                    item {
                        SupportMetricCard(
                            icon = Icons.Outlined.NetworkCheck,
                            accent = SuccessGreen,
                            title = "Connectivity Status",
                            primary = supportSnapshot.networkStatus,
                            secondary = "All local utilities (CLI, OCR, Voice, Watermark, Vault) work even when offline."
                        )
                    }

                    item {
                        SupportMetricCard(
                            icon = Icons.Outlined.Storage,
                            accent = MaterialTheme.colorScheme.primary,
                            title = "Local Storage Health",
                            primary = "${supportSnapshot.freeStorage} available",
                            secondary = "Total internal partition: ${supportSnapshot.totalStorage} • Local Room DB v2 active"
                        )
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = {
                                    FileShareHelper.copyToClipboard(
                                        context,
                                        "Support Report",
                                        supportSnapshot.toPlainReport()
                                    )
                                    Toast.makeText(context, "Support report copied (no API keys included)", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("support_copy_report_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copy Report")
                            }
                            OutlinedButton(
                                onClick = {
                                    FileShareHelper.shareText(
                                        context,
                                        "Balu AI Tools Support Report",
                                        supportSnapshot.toPlainReport()
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConsoleSegmentButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier.height(44.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun SupportMetricCard(
    icon: ImageVector,
    accent: Color,
    title: String,
    primary: String,
    secondary: String
) {
    SaasCard {
        Row(
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PremiumToolIconBadge(
                icon = icon,
                accentColor = accent,
                contentDescription = title
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = primary,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = secondary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
