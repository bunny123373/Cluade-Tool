package com.example.features.backup

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FileShareHelper
import com.example.data.HistoryRepository
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class PendingExportKind {
    JSON_BACKUP,
    MARKDOWN_CHATS,
    MARKDOWN_NOTES
}

@Composable
fun LocalBackupScreen(
    backupEngine: LocalBackupEngine,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var inventory by remember { mutableStateOf(LocalInventorySnapshot()) }
    var restoreMode by remember { mutableStateOf(BackupRestoreMode.MERGE_KEEP_EXISTING) }
    var isBusy by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var pendingExportKind by remember { mutableStateOf<PendingExportKind?>(null) }
    var pendingReplaceJson by remember { mutableStateOf<String?>(null) }

    fun refreshInventory() {
        scope.launch {
            inventory = backupEngine.getInventory()
        }
    }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("local_backup_export")
        refreshInventory()
    }

    val createJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                isBusy = true
                errorMessage = null
                val res = runCatching {
                    val json = backupEngine.buildBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open backup destination")
                    }
                    json.length
                }
                isBusy = false
                res.onSuccess { bytes ->
                    statusMessage = "Local JSON backup exported (${FileShareHelper.formatFileSize(bytes.toLong())}). Zero API keys included."
                    Toast.makeText(context, "Backup exported successfully", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    errorMessage = err.message ?: "Backup export failed."
                }
            }
        }
    }

    val createMarkdownLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        val kind = pendingExportKind
        pendingExportKind = null
        if (uri != null && kind != null) {
            scope.launch {
                isBusy = true
                errorMessage = null
                val res = runCatching {
                    val md = when (kind) {
                        PendingExportKind.MARKDOWN_CHATS -> backupEngine.exportAllChatsMarkdown()
                        PendingExportKind.MARKDOWN_NOTES -> backupEngine.exportAllNotesMarkdown()
                        PendingExportKind.JSON_BACKUP -> backupEngine.buildBackupJson()
                    }
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(md.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to open export destination")
                    }
                    md.length
                }
                isBusy = false
                res.onSuccess { bytes ->
                    val label = if (kind == PendingExportKind.MARKDOWN_CHATS) "Chats" else "Private Notes"
                    statusMessage = "Exported $label Markdown (${FileShareHelper.formatFileSize(bytes.toLong())})."
                    Toast.makeText(context, "$label exported as Markdown", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    errorMessage = err.message ?: "Markdown export failed."
                }
            }
        }
    }

    fun applyRestore(rawJson: String, mode: BackupRestoreMode) {
        scope.launch {
            isBusy = true
            errorMessage = null
            val res = backupEngine.restoreFromJson(rawJson, mode)
            isBusy = false
            res.onSuccess { summary ->
                refreshInventory()
                statusMessage = "Restored (${if (mode == BackupRestoreMode.MERGE_KEEP_EXISTING) "Merged" else "Replaced"}): " +
                    "${summary.conversationsRestored} chat(s), ${summary.messagesRestored} msg(s), " +
                    "${summary.notesRestored} note(s), ${summary.templatesRestored} template(s), ${summary.historyRestored} history item(s)."
                Toast.makeText(context, "Local backup restored", Toast.LENGTH_SHORT).show()
            }.onFailure { err ->
                errorMessage = err.message ?: "Restore failed."
            }
        }
    }

    val openBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val rawRes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("Unable to read selected backup file")
                    }
                }
                rawRes.onFailure { err ->
                    errorMessage = err.message ?: "Could not open backup file."
                }.onSuccess { rawJson ->
                    if (restoreMode == BackupRestoreMode.REPLACE_EXISTING) {
                        pendingReplaceJson = rawJson
                    } else {
                        applyRestore(rawJson, BackupRestoreMode.MERGE_KEEP_EXISTING)
                    }
                }
            }
        }
    }

    fun shareMarkdownQuick(kind: PendingExportKind) {
        scope.launch {
            isBusy = true
            errorMessage = null
            val res = runCatching {
                val (fileName, content) = when (kind) {
                    PendingExportKind.MARKDOWN_CHATS ->
                        "balu_ai_chats_${stamp()}.md" to backupEngine.exportAllChatsMarkdown()
                    PendingExportKind.MARKDOWN_NOTES ->
                        "balu_ai_notes_${stamp()}.md" to backupEngine.exportAllNotesMarkdown()
                    PendingExportKind.JSON_BACKUP ->
                        "balu_ai_backup_${stamp()}.json" to backupEngine.buildBackupJson()
                }
                val file = File(FileShareHelper.getExportsDir(context), fileName)
                withContext(Dispatchers.IO) { file.writeText(content, Charsets.UTF_8) }
                file
            }
            isBusy = false
            res.onSuccess { file ->
                val mime = if (kind == PendingExportKind.JSON_BACKUP) "application/json" else "text/markdown"
                FileShareHelper.shareFile(context, file, mime, "Share Local Export")
            }.onFailure { err ->
                errorMessage = err.message ?: "Unable to prepare share file."
            }
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Local Backup & Export",
                subtitle = "100% On-Device JSON & Markdown • Zero Cloud",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("local_backup_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Privacy Guarantee + Inventory
            item {
                SaasCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Local Workspace Inventory",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = SuccessGreenSoft,
                                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Outlined.VerifiedUser, contentDescription = null, tint = SuccessGreen, modifier = Modifier.size(13.dp))
                                    Text(
                                        text = "No API Keys",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = SuccessGreen
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InventoryStatPill("Chats", "${inventory.conversationCount}", Modifier.weight(1f))
                            InventoryStatPill("Messages", "${inventory.messageCount}", Modifier.weight(1f))
                            InventoryStatPill("Notes", "${inventory.noteCount}", Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            InventoryStatPill("Templates", "${inventory.templateCount}", Modifier.weight(1f))
                            InventoryStatPill("History", "${inventory.historyCount}", Modifier.weight(1f))
                            InventoryStatPill("Gallery", "${inventory.galleryImageCount}", Modifier.weight(1f))
                        }
                    }
                }
            }

            if (isBusy) {
                item {
                    SaasCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Text("Processing local archive…", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SuccessGreenSoft,
                        border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_status_banner")
                    ) {
                        Text(
                            text = statusMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    ErrorBanner(message = errorMessage.orEmpty())
                }
            }

            // Full JSON Backup & Restore
            item {
                SaasCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Backup, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "Full Local Backup (.json)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Chats, private notes, prompt templates, tool history & pinned tools.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    createJsonLauncher.launch("balu_ai_backup_${stamp()}.json")
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1.2f)
                                    .height(48.dp)
                                    .testTag("backup_export_json_button")
                            ) {
                                Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export JSON")
                            }
                            OutlinedButton(
                                onClick = { shareMarkdownQuick(PendingExportKind.JSON_BACKUP) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(0.9f)
                                    .height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Share")
                            }
                        }

                        Text("Restore Mode", style = MaterialTheme.typography.labelMedium)
                        ChipSelectorRow(
                            options = listOf("Merge & Keep Existing", "Replace Existing"),
                            selected = if (restoreMode == BackupRestoreMode.MERGE_KEEP_EXISTING) "Merge & Keep Existing" else "Replace Existing",
                            onSelected = { label ->
                                restoreMode = if (label.startsWith("Merge")) {
                                    BackupRestoreMode.MERGE_KEEP_EXISTING
                                } else {
                                    BackupRestoreMode.REPLACE_EXISTING
                                }
                            }
                        )

                        OutlinedButton(
                            onClick = { openBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("backup_restore_json_button")
                        ) {
                            Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Restore from Local JSON File")
                        }
                    }
                }
            }

            // Readable Markdown Exports
            item {
                SaasCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Outlined.Description, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Column {
                                Text(
                                    text = "Readable Markdown Exports (.md)",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                                )
                                Text(
                                    text = "Clean Markdown ready for Obsidian, Notion, GitHub, or offline reading.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pendingExportKind = PendingExportKind.MARKDOWN_CHATS
                                    createMarkdownLauncher.launch("balu_ai_chats_${stamp()}.md")
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("backup_export_chats_md_button")
                            ) {
                                Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Chats .md", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { shareMarkdownQuick(PendingExportKind.MARKDOWN_CHATS) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share Chats Markdown", modifier = Modifier.size(16.dp))
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    pendingExportKind = PendingExportKind.MARKDOWN_NOTES
                                    createMarkdownLauncher.launch("balu_ai_notes_${stamp()}.md")
                                },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("backup_export_notes_md_button")
                            ) {
                                Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Save Notes .md", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { shareMarkdownQuick(PendingExportKind.MARKDOWN_NOTES) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = "Share Notes Markdown", modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    pendingReplaceJson?.let { rawJson ->
        AlertDialog(
            onDismissRequest = { pendingReplaceJson = null },
            title = { Text("Replace Local Workspace?") },
            text = {
                Text("Replace Existing mode clears your current local chats, notes, templates, and history before restoring from this JSON archive. Your encrypted API keys remain untouched.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        pendingReplaceJson = null
                        applyRestore(rawJson, BackupRestoreMode.REPLACE_EXISTING)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Replace & Restore") }
            },
            dismissButton = {
                TextButton(onClick = { pendingReplaceJson = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun InventoryStatPill(
    label: String,
    count: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = count,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = MonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun stamp(): String = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
