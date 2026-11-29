package com.example.features.chat

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.FileShareHelper
import com.example.data.GeneratedImageRepository
import com.example.data.PromptTemplateHelper
import com.example.data.VaultRepository
import com.example.database.GeneratedImageEntity
import com.example.database.PromptTemplateEntity
import com.example.features.backup.BackupRestoreMode
import com.example.features.backup.LocalBackupEngine
import com.example.features.backup.LocalInventorySnapshot
import com.example.features.offline.thumbnail.CollageLayoutMode
import com.example.features.offline.thumbnail.TextVerticalPosition
import com.example.features.offline.thumbnail.ThumbnailAspectRatio
import com.example.features.offline.thumbnail.ThumbnailColorPreset
import com.example.features.offline.thumbnail.ThumbnailRenderConfig
import com.example.features.offline.thumbnail.ThumbnailStudioEngine
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.SaasCard
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * In-chat modal sheets so Templates, Private Notes, AI Image Gallery,
 * Offline Thumbnail Studio, and Local Backup all run right inside AI Chat
 * without ever jumping away to another screen.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInlineTemplatesSheet(
    vaultRepository: VaultRepository,
    onRunPromptInChat: (String) -> Unit,
    onInsertInComposer: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val templates by vaultRepository.templates.collectAsStateWithLifecycle(initialValue = emptyList())
    var selectedTemplate by remember { mutableStateOf<PromptTemplateEntity?>(null) }
    val variableValues = remember(selectedTemplate?.id) { mutableStateMapOf<String, String>() }

    LaunchedEffect(Unit) {
        vaultRepository.ensureStarterTemplatesSeeded()
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("chat_inline_templates_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Prompt Templates (In-Chat)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )

            val active = selectedTemplate
            if (active != null) {
                val vars = remember(active.id, active.promptBody) {
                    PromptTemplateHelper.extractVariables(active.promptBody)
                }
                Text(
                    text = active.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                if (vars.isEmpty()) {
                    Text(
                        text = active.promptBody,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    vars.forEach { key ->
                        OutlinedTextField(
                            value = variableValues[key].orEmpty(),
                            onValueChange = { variableValues[key] = it },
                            label = { Text(key.replaceFirstChar { it.uppercase() }) },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { selectedTemplate = null },
                        modifier = Modifier.weight(0.8f)
                    ) { Text("Back") }
                    OutlinedButton(
                        onClick = {
                            val rendered = PromptTemplateHelper.renderTemplate(active.promptBody, variableValues)
                            scope.launch { vaultRepository.recordTemplateUsage(active.id) }
                            onInsertInComposer(rendered)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Insert") }
                    Button(
                        onClick = {
                            val rendered = PromptTemplateHelper.renderTemplate(active.promptBody, variableValues)
                            scope.launch { vaultRepository.recordTemplateUsage(active.id) }
                            onRunPromptInChat(rendered)
                            onDismiss()
                        },
                        modifier = Modifier.weight(1f)
                    ) { Text("Send Now") }
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(templates, key = { it.id }) { tmpl ->
                        SaasCard(onClick = { selectedTemplate = tmpl }) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tmpl.title,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = tmpl.promptBody,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Outlined.PlayArrow,
                                    contentDescription = "Use template",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInlineNotesSheet(
    vaultRepository: VaultRepository,
    onInsertInComposer: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val notes by vaultRepository.notes.collectAsStateWithLifecycle(initialValue = emptyList())
    var quickNoteText by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("chat_inline_notes_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Private Notes Vault (${notes.size}) • In-Chat",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = quickNoteText,
                    onValueChange = { quickNoteText = it },
                    placeholder = { Text("Quick local note…") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        val txt = quickNoteText.trim()
                        if (txt.isNotEmpty()) {
                            scope.launch {
                                vaultRepository.saveNote(
                                    title = txt.take(40),
                                    content = txt,
                                    tag = "AI Chat"
                                )
                            }
                            quickNoteText = ""
                            Toast.makeText(context, "Saved note locally", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = quickNoteText.isNotBlank()
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = "Save note", modifier = Modifier.size(18.dp))
                }
            }

            if (notes.isEmpty()) {
                Text(
                    text = "No private notes yet. Add one above or use /notes <text> right in chat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(notes, key = { it.id }) { note ->
                        SaasCard {
                            Text(
                                text = note.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = note.content,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.End
                            ) {
                                TextButton(onClick = {
                                    FileShareHelper.copyToClipboard(context, note.title, note.content)
                                    Toast.makeText(context, "Note copied", Toast.LENGTH_SHORT).show()
                                }) { Text("Copy") }
                                TextButton(onClick = {
                                    onInsertInComposer(note.content)
                                    onDismiss()
                                }) { Text("Use in Chat") }
                                IconButton(onClick = {
                                    scope.launch { vaultRepository.deleteNote(note.id) }
                                }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete note",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInlineGallerySheet(
    generatedImageRepository: GeneratedImageRepository,
    onRePromptInChat: (String) -> Unit,
    onPostToChat: (GeneratedImageEntity) -> Unit,
    onOpenInInlineThumbnail: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val images by generatedImageRepository.allImages.collectAsStateWithLifecycle(initialValue = emptyList())

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("chat_inline_gallery_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "AI Image Gallery (${images.size}) • In-Chat",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            if (images.isEmpty()) {
                Text(
                    text = "No saved images yet. Type /image <prompt> right in chat to generate with SenseNova U1.5 Lite.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 420.dp)
                ) {
                    items(images, key = { it.id }) { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Column {
                                AsyncImage(
                                    model = File(item.filePath),
                                    contentDescription = item.prompt,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(1.25f)
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                                Text(
                                    text = item.prompt,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 4.dp, vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    TextButton(
                                        onClick = {
                                            onPostToChat(item)
                                            onDismiss()
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) { Text("Drop", style = MaterialTheme.typography.labelSmall) }
                                    TextButton(
                                        onClick = {
                                            onOpenInInlineThumbnail(item.filePath, item.prompt.take(36))
                                        },
                                        contentPadding = PaddingValues(horizontal = 6.dp)
                                    ) { Text("Thumb", style = MaterialTheme.typography.labelSmall) }
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                val file = File(item.filePath)
                                                if (file.exists()) {
                                                    FileShareHelper.shareFile(
                                                        context = context,
                                                        file = file,
                                                        mimeType = "image/png",
                                                        chooserTitle = "Share AI Image"
                                                    )
                                                }
                                            }
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Outlined.Share, contentDescription = "Share", modifier = Modifier.size(16.dp))
                                    }
                                    IconButton(
                                        onClick = {
                                            onRePromptInChat("/image ${item.prompt}")
                                            onDismiss()
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Outlined.ContentCopy, contentDescription = "Re-prompt", modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInlineThumbnailSheet(
    initialHeadline: String,
    initialImagePath: String? = null,
    generatedImageRepository: GeneratedImageRepository,
    onPostThumbnailToChat: (file: File, headline: String, ratioLabel: String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val selectedBitmaps = remember { mutableStateListOf<Bitmap>() }
    var headline by remember(initialHeadline) { mutableStateOf(initialHeadline.ifBlank { "TOP 5 AI TOOLS" }) }
    var subheadline by remember { mutableStateOf("తెలుగు & English • Offline") }
    var badgeText by remember { mutableStateOf("NEW") }
    var aspectRatio by remember { mutableStateOf(ThumbnailAspectRatio.YOUTUBE_16_9) }
    var colorPreset by remember { mutableStateOf(ThumbnailColorPreset.TERRACOTTA_PUNCH) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isExporting by remember { mutableStateOf(false) }

    LaunchedEffect(initialImagePath) {
        if (!initialImagePath.isNullOrBlank()) {
            val bmp = withContext(Dispatchers.IO) {
                runCatching {
                    val f = File(initialImagePath)
                    if (f.exists()) BitmapFactory.decodeFile(f.absolutePath) else null
                }.getOrNull()
            }
            if (bmp != null) {
                selectedBitmaps.clear()
                selectedBitmaps.add(bmp)
            }
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(4)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    uris.mapNotNull { uri ->
                        runCatching {
                            context.contentResolver.openInputStream(uri)?.use { stream ->
                                BitmapFactory.decodeStream(stream)
                            }
                        }.getOrNull()
                    }
                }
                if (loaded.isNotEmpty()) {
                    selectedBitmaps.clear()
                    selectedBitmaps.addAll(loaded.take(4))
                }
            }
        }
    }

    val layoutMode = when (selectedBitmaps.size) {
        2 -> CollageLayoutMode.SPLIT_VERTICAL
        3 -> CollageLayoutMode.FEATURE_THREE
        4 -> CollageLayoutMode.GRID_FOUR
        else -> CollageLayoutMode.SINGLE_HERO
    }

    val config = ThumbnailRenderConfig(
        aspectRatio = aspectRatio,
        layoutMode = layoutMode,
        colorPreset = colorPreset,
        headline = headline,
        subheadline = subheadline,
        badgeText = badgeText,
        textPosition = TextVerticalPosition.BOTTOM
    )

    LaunchedEffect(selectedBitmaps.size, headline, subheadline, badgeText, aspectRatio, colorPreset) {
        previewBitmap = withContext(Dispatchers.Default) {
            ThumbnailStudioEngine.renderThumbnail(
                photos = selectedBitmaps.toList(),
                config = config,
                outputWidth = 640,
                outputHeight = (640f / aspectRatio.previewRatio).toInt().coerceAtLeast(360)
            )
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("chat_inline_thumbnail_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Offline Thumbnail Studio (In-Chat)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspectRatio.previewRatio.coerceIn(0.65f, 1.85f))
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center
            ) {
                previewBitmap?.let { bmp ->
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Thumbnail preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        multiPhotoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Photos (${selectedBitmaps.size}/4)")
                }
                if (selectedBitmaps.isNotEmpty()) {
                    OutlinedButton(onClick = { selectedBitmaps.clear() }) {
                        Text("Clear")
                    }
                }
            }

            ChipSelectorRow(
                options = ThumbnailAspectRatio.entries.map { it.label },
                selected = aspectRatio.label,
                onSelected = { label ->
                    ThumbnailAspectRatio.entries.firstOrNull { it.label == label }?.let { aspectRatio = it }
                }
            )

            ChipSelectorRow(
                options = ThumbnailColorPreset.entries.map { it.label },
                selected = colorPreset.label,
                onSelected = { label ->
                    ThumbnailColorPreset.entries.firstOrNull { it.label == label }?.let { colorPreset = it }
                }
            )

            OutlinedTextField(
                value = headline,
                onValueChange = { headline = it },
                label = { Text("Headline (Telugu / English)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = subheadline,
                    onValueChange = { subheadline = it },
                    label = { Text("Subtitle") },
                    singleLine = true,
                    modifier = Modifier.weight(1.4f)
                )
                OutlinedTextField(
                    value = badgeText,
                    onValueChange = { badgeText = it },
                    label = { Text("Badge") },
                    singleLine = true,
                    modifier = Modifier.weight(0.8f)
                )
            }

            Button(
                onClick = {
                    isExporting = true
                    scope.launch {
                        val res = runCatching {
                            val hdBitmap = withContext(Dispatchers.Default) {
                                ThumbnailStudioEngine.renderThumbnail(
                                    photos = selectedBitmaps.toList(),
                                    config = config
                                )
                            }
                            val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
                            val file = File(dir, "thumb_chat_${System.currentTimeMillis()}.png")
                            withContext(Dispatchers.IO) {
                                FileOutputStream(file).use { out ->
                                    hdBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                                }
                            }
                            FileShareHelper.saveImageToGallery(
                                context = context,
                                sourceFile = file,
                                displayName = "BaluAI_Thumb_${System.currentTimeMillis()}.png",
                                mimeType = "image/png"
                            )
                            generatedImageRepository.recordImage(
                                filePath = file.absolutePath,
                                prompt = headline.ifBlank { "YouTube Thumbnail" },
                                style = colorPreset.label,
                                aspectRatio = aspectRatio.label.substringBefore(" "),
                                modelId = "offline-thumbnail-studio",
                                sourceType = "thumbnail_studio"
                            )
                            file
                        }
                        isExporting = false
                        res.onSuccess { file ->
                            onPostThumbnailToChat(file, headline.ifBlank { "Thumbnail" }, aspectRatio.label)
                            Toast.makeText(context, "Saved & posted in chat", Toast.LENGTH_SHORT).show()
                            onDismiss()
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "Export failed", Toast.LENGTH_LONG).show()
                        }
                    }
                },
                enabled = !isExporting,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_inline_thumbnail_post_button")
            ) {
                Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(if (isExporting) "Rendering HD PNG…" else "Save & Post in Chat")
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatInlineBackupSheet(
    backupEngine: LocalBackupEngine,
    onStatusPosted: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var inventory by remember { mutableStateOf(LocalInventorySnapshot()) }
    var busy by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        inventory = backupEngine.getInventory()
    }

    val exportJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                val res = runCatching {
                    val json = backupEngine.buildBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot write backup file")
                    }
                }
                busy = false
                res.onSuccess {
                    onStatusPosted("Exported 100% local JSON backup (zero API keys included).")
                    onDismiss()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Backup failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                val res = runCatching {
                    val json = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Cannot read backup file")
                    }
                    backupEngine.restoreFromJson(json, BackupRestoreMode.MERGE_KEEP_EXISTING).getOrThrow()
                }
                busy = false
                res.onSuccess { summary ->
                    onStatusPosted(
                        "Merged local backup: ${summary.conversationsRestored} chats, ${summary.notesRestored} notes, ${summary.templatesRestored} templates."
                    )
                    onDismiss()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Restore failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val exportMdChatsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                busy = true
                val res = runCatching {
                    val md = backupEngine.exportAllChatsMarkdown()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(md.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot write Markdown file")
                    }
                }
                busy = false
                res.onSuccess {
                    onStatusPosted("Exported all chats as clean Markdown (.md).")
                    onDismiss()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Export failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .testTag("chat_inline_backup_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Local Backup & Export (In-Chat)",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
            )
            Text(
                text = "Chats: ${inventory.conversationCount} (${inventory.messageCount} msgs) • Notes: ${inventory.noteCount} • Templates: ${inventory.templateCount} • Gallery: ${inventory.galleryImageCount}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = "100% local on-device • API keys are strictly excluded from all exports.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Button(
                onClick = { exportJsonLauncher.launch("balu_ai_backup_${System.currentTimeMillis()}.json") },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save Local JSON Backup")
            }

            OutlinedButton(
                onClick = { restoreJsonLauncher.launch(arrayOf("application/json", "*/*")) },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Restore & Merge JSON Backup")
            }

            OutlinedButton(
                onClick = { exportMdChatsLauncher.launch("balu_all_chats_${System.currentTimeMillis()}.md") },
                enabled = !busy,
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Export All Chats (.md)")
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}
