package com.example.features.vault

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BaluTtsController
import com.example.core.FileShareHelper
import com.example.data.HistoryRepository
import com.example.data.PromptTemplateHelper
import com.example.data.VaultRepository
import com.example.database.PrivateNoteEntity
import com.example.database.PromptTemplateEntity
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.BrandRed
import kotlinx.coroutines.launch

@Composable
fun PrivateVaultScreen(
    initialTab: Int,
    vaultRepository: VaultRepository,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit,
    onSendToChat: (prompt: String) -> Unit,
    onOpenBackup: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var activeTab by rememberSaveable(initialTab) { mutableIntStateOf(initialTab.coerceIn(0, 1)) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val notes by vaultRepository.notes.collectAsStateWithLifecycle(initialValue = emptyList())
    val templates by vaultRepository.templates.collectAsStateWithLifecycle(initialValue = emptyList())

    var editingNote by remember { mutableStateOf<PrivateNoteEntity?>(null) }
    var showNoteDialog by remember { mutableStateOf(false) }

    var editingTemplate by remember { mutableStateOf<PromptTemplateEntity?>(null) }
    var showTemplateDialog by remember { mutableStateOf(false) }

    var runningTemplate by remember { mutableStateOf<PromptTemplateEntity?>(null) }

    val ttsController = remember(context) { BaluTtsController(context) }
    val speakingId by ttsController.speakingId.collectAsStateWithLifecycle()

    DisposableEffect(ttsController) {
        onDispose { ttsController.shutdown() }
    }

    LaunchedEffect(Unit) {
        vaultRepository.ensureStarterTemplatesSeeded()
        historyRepository.recordRecentTool(
            if (initialTab == 1) "local_prompt_templates" else "local_private_vault"
        )
    }

    val filteredNotes = remember(notes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) notes
        else notes.filter {
            it.title.lowercase().contains(q) ||
                it.content.lowercase().contains(q) ||
                it.tag.lowercase().contains(q)
        }
    }

    val filteredTemplates = remember(templates, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) templates
        else templates.filter {
            it.title.lowercase().contains(q) ||
                it.category.lowercase().contains(q) ||
                it.description.lowercase().contains(q) ||
                it.promptBody.lowercase().contains(q)
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = if (activeTab == 0) "Private Notes Vault" else "Prompt Templates",
                subtitle = "100% Local On-Device Storage",
                onNavigateBack = onNavigateBack,
                actions = {
                    if (onOpenBackup != null) {
                        IconButton(
                            onClick = onOpenBackup,
                            modifier = Modifier.testTag("vault_open_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Backup,
                                contentDescription = "Local Backup & Export"
                            )
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    if (activeTab == 0) {
                        editingNote = null
                        showNoteDialog = true
                    } else {
                        editingTemplate = null
                        showTemplateDialog = true
                    }
                },
                containerColor = BrandRed,
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.testTag("vault_add_fab")
            ) {
                Icon(Icons.Outlined.Add, contentDescription = if (activeTab == 0) "New note" else "New template")
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("private_vault_screen"),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VaultSegmentButton(
                        label = "Private Notes (${notes.size})",
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_tab_notes")
                    )
                    VaultSegmentButton(
                        label = "Templates (${templates.size})",
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vault_tab_templates")
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = {
                        Text(if (activeTab == 0) "Search private notes & tags…" else "Search prompt templates…")
                    },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = "Search") },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vault_search_input")
                )
            }

            if (activeTab == 0) {
                if (filteredNotes.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Lock,
                            title = "Your Private Notes Vault is Empty",
                            subtitle = "Save offline notes, Telugu drafts, OCR scans, or voice transcripts strictly on your device.",
                            actionLabel = "Create Note",
                            onAction = {
                                editingNote = null
                                showNoteDialog = true
                            }
                        )
                    }
                } else {
                    items(filteredNotes, key = { "note_${it.id}" }) { note ->
                        val noteKey = "note_tts_${note.id}"
                        SaasCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Text(
                                            text = note.tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        scope.launch { vaultRepository.toggleNotePin(note.id, !note.isPinned) }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (note.isPinned) Icons.Rounded.PushPin else Icons.Outlined.PushPin,
                                        contentDescription = if (note.isPinned) "Unpin note" else "Pin note",
                                        tint = if (note.isPinned) BrandRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            Text(
                                text = note.content,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 5,
                                overflow = TextOverflow.Ellipsis
                            )

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    IconButton(
                                        onClick = {
                                            FileShareHelper.copyToClipboard(context, note.title, note.content)
                                            Toast.makeText(context, "Note copied", Toast.LENGTH_SHORT).show()
                                        }
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy note", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            if (speakingId == noteKey) ttsController.stop()
                                            else ttsController.speak(note.content, utteranceId = noteKey)
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (speakingId == noteKey) Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                                            contentDescription = "Read note aloud",
                                            tint = if (speakingId == noteKey) BrandRed else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            editingNote = note
                                            showNoteDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit note", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch { vaultRepository.deleteNote(note.id) }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete note",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                OutlinedButton(
                                    onClick = { onSendToChat(note.content) },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(15.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Ask AI", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
            } else {
                if (filteredTemplates.isEmpty()) {
                    item {
                        EmptyStateCard(
                            icon = Icons.Outlined.Bookmarks,
                            title = "No Prompt Templates Match",
                            subtitle = "Create reusable prompts with {{variable}} placeholders to launch workflows in AI Chat in one tap.",
                            actionLabel = "New Template",
                            onAction = {
                                editingTemplate = null
                                showTemplateDialog = true
                            }
                        )
                    }
                } else {
                    items(filteredTemplates, key = { "tmpl_${it.id}" }) { template ->
                        val vars = remember(template.promptBody) {
                            PromptTemplateHelper.extractVariables(template.promptBody)
                        }
                        SaasCard {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer
                                        ) {
                                            Text(
                                                text = template.category,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (vars.isNotEmpty()) {
                                            Text(
                                                text = "${vars.size} field${if (vars.size > 1) "s" else ""}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = template.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    if (template.description.isNotBlank()) {
                                        Text(
                                            text = template.description,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = template.promptBody,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }

                            Spacer(modifier = Modifier.height(10.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row {
                                    IconButton(
                                        onClick = {
                                            editingTemplate = template
                                            showTemplateDialog = true
                                        }
                                    ) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Edit template", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            scope.launch { vaultRepository.deleteTemplate(template.id) }
                                        }
                                    ) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete template",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                Button(
                                    onClick = { runningTemplate = template },
                                    shape = RoundedCornerShape(12.dp),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                    modifier = Modifier.testTag("run_template_${template.id}")
                                ) {
                                    Icon(Icons.Outlined.PlayArrow, contentDescription = null, modifier = Modifier.size(17.dp))
                                    Spacer(modifier = Modifier.width(5.dp))
                                    Text("Run in AI Chat")
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Create / Edit Note Dialog
    if (showNoteDialog) {
        var title by remember(editingNote) { mutableStateOf(editingNote?.title.orEmpty()) }
        var content by remember(editingNote) { mutableStateOf(editingNote?.content.orEmpty()) }
        var tag by remember(editingNote) { mutableStateOf(editingNote?.tag ?: "General") }

        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text(if (editingNote == null) "New Private Note" else "Edit Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ChipSelectorRow(
                        options = listOf("General", "Ideas", "Prompts", "Work", "Study", "Telugu"),
                        selected = tag,
                        onSelected = { tag = it }
                    )
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Note Content") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (content.isNotBlank() || title.isNotBlank()) {
                            scope.launch {
                                vaultRepository.saveNote(
                                    id = editingNote?.id ?: 0L,
                                    title = title,
                                    content = content,
                                    tag = tag,
                                    isPinned = editingNote?.isPinned ?: false
                                )
                            }
                            showNoteDialog = false
                        }
                    }
                ) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Create / Edit Prompt Template Dialog
    if (showTemplateDialog) {
        var title by remember(editingTemplate) { mutableStateOf(editingTemplate?.title.orEmpty()) }
        var category by remember(editingTemplate) { mutableStateOf(editingTemplate?.category ?: "Creator") }
        var desc by remember(editingTemplate) { mutableStateOf(editingTemplate?.description.orEmpty()) }
        var body by remember(editingTemplate) { mutableStateOf(editingTemplate?.promptBody.orEmpty()) }

        AlertDialog(
            onDismissRequest = { showTemplateDialog = false },
            title = { Text(if (editingTemplate == null) "New Prompt Template" else "Edit Template") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Template Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    ChipSelectorRow(
                        options = listOf("Creator", "Work", "Study", "Coding", "Telugu", "General"),
                        selected = category,
                        onSelected = { category = it }
                    )
                    OutlinedTextField(
                        value = desc,
                        onValueChange = { desc = it },
                        label = { Text("Short Description (optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = body,
                        onValueChange = { body = it },
                        label = { Text("Prompt Body (use {{topic}}, {{tone}})") },
                        minLines = 4,
                        maxLines = 8,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (body.isNotBlank()) {
                            scope.launch {
                                vaultRepository.saveTemplate(
                                    id = editingTemplate?.id ?: 0L,
                                    title = title,
                                    category = category,
                                    description = desc,
                                    promptBody = body
                                )
                            }
                            showTemplateDialog = false
                        }
                    }
                ) { Text("Save Template") }
            },
            dismissButton = {
                TextButton(onClick = { showTemplateDialog = false }) { Text("Cancel") }
            }
        )
    }

    // Dynamic {{variable}} Fill-in & Run Dialog
    runningTemplate?.let { template ->
        val variables = remember(template.id, template.promptBody) {
            PromptTemplateHelper.extractVariables(template.promptBody)
        }
        val values = remember(template.id) { mutableStateMapOf<String, String>() }

        AlertDialog(
            onDismissRequest = { runningTemplate = null },
            title = { Text(template.title) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (variables.isEmpty()) {
                        Text(
                            text = template.promptBody,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    } else {
                        Text(
                            text = "Fill in the fields to build your prompt:",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        variables.forEach { key ->
                            OutlinedTextField(
                                value = values[key].orEmpty(),
                                onValueChange = { values[key] = it },
                                label = { Text(key.replaceFirstChar { it.uppercase() }) },
                                singleLine = key.lowercase() != "code" && key.lowercase() != "context",
                                maxLines = 4,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val rendered = PromptTemplateHelper.renderTemplate(template.promptBody, values)
                        scope.launch { vaultRepository.recordTemplateUsage(template.id) }
                        runningTemplate = null
                        onSendToChat(rendered)
                    }
                ) { Text("Open in AI Chat") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            val rendered = PromptTemplateHelper.renderTemplate(template.promptBody, values)
                            FileShareHelper.copyToClipboard(context, template.title, rendered)
                            Toast.makeText(context, "Prompt copied", Toast.LENGTH_SHORT).show()
                            runningTemplate = null
                        }
                    ) { Text("Copy") }
                    TextButton(onClick = { runningTemplate = null }) { Text("Cancel") }
                }
            }
        )
    }
}

@Composable
private fun VaultSegmentButton(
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
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
