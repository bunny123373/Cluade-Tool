package com.example.features.offline.thumbnail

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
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
import com.example.core.ToolHandoffBus
import com.example.data.GeneratedImageRepository
import com.example.data.HistoryRepository
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThumbnailStudioScreen(
    generatedImageRepository: GeneratedImageRepository,
    historyRepository: HistoryRepository,
    handoffBus: ToolHandoffBus,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val savedGallery by generatedImageRepository.allImages.collectAsStateWithLifecycle(initialValue = emptyList())

    val selectedBitmaps = remember { mutableStateListOf<Bitmap>() }
    var aspectRatio by remember { mutableStateOf(ThumbnailAspectRatio.YOUTUBE_16_9) }
    var layoutMode by remember { mutableStateOf(CollageLayoutMode.SINGLE_HERO) }
    var colorPreset by remember { mutableStateOf(ThumbnailColorPreset.TERRACOTTA_PUNCH) }
    var headline by rememberSaveable { mutableStateOf("TOP 5 AI TOOLS") }
    var subheadline by rememberSaveable { mutableStateOf("తెలుగు & English • 100% Offline") }
    var badgeText by rememberSaveable { mutableStateOf("NEW") }
    var textPosition by remember { mutableStateOf(TextVerticalPosition.BOTTOM) }
    var textSizeScale by remember { mutableFloatStateOf(1.0f) }
    var scrimStrength by remember { mutableFloatStateOf(0.65f) }
    var gapFraction by remember { mutableFloatStateOf(0.015f) }
    var showHighlightBar by remember { mutableStateOf(false) }

    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isExporting by remember { mutableStateOf(false) }
    var showGalleryPicker by remember { mutableStateOf(false) }
    var pendingSafBitmap by remember { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("offline_thumbnail_maker")
        val prefill = handoffBus.consumeThumbnailPrefill()
        if (prefill != null) {
            prefill.headline?.let { headline = it.take(60) }
            prefill.sourceImagePath?.let { path ->
                val bmp = withContext(Dispatchers.IO) { decodeScaledFile(File(path), 1400) }
                if (bmp != null) {
                    selectedBitmaps.clear()
                    selectedBitmaps.add(bmp)
                }
            }
        }
    }

    val currentConfig = remember(
        aspectRatio,
        layoutMode,
        colorPreset,
        headline,
        subheadline,
        badgeText,
        textPosition,
        textSizeScale,
        scrimStrength,
        gapFraction,
        showHighlightBar
    ) {
        ThumbnailRenderConfig(
            aspectRatio = aspectRatio,
            layoutMode = layoutMode,
            colorPreset = colorPreset,
            headline = headline,
            subheadline = subheadline,
            badgeText = badgeText,
            textPosition = textPosition,
            textSizeScale = textSizeScale,
            gapFraction = gapFraction,
            scrimStrength = scrimStrength,
            showHighlightBar = showHighlightBar
        )
    }

    LaunchedEffect(selectedBitmaps.toList(), currentConfig) {
        val photosSnapshot = selectedBitmaps.toList()
        val previewW = when (currentConfig.aspectRatio) {
            ThumbnailAspectRatio.YOUTUBE_16_9 -> 720
            ThumbnailAspectRatio.SHORTS_9_16 -> 450
            ThumbnailAspectRatio.POST_1_1 -> 600
        }
        val previewH = when (currentConfig.aspectRatio) {
            ThumbnailAspectRatio.YOUTUBE_16_9 -> 405
            ThumbnailAspectRatio.SHORTS_9_16 -> 800
            ThumbnailAspectRatio.POST_1_1 -> 600
        }
        previewBitmap = withContext(Dispatchers.Default) {
            ThumbnailStudioEngine.renderThumbnail(
                photos = photosSnapshot,
                config = currentConfig,
                outputWidth = previewW,
                outputHeight = previewH
            )
        }
    }

    val multiPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris: List<Uri> ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    uris.take(4).mapNotNull { uri -> decodeScaledUri(context, uri, 1400) }
                }
                if (loaded.isNotEmpty()) {
                    selectedBitmaps.clear()
                    selectedBitmaps.addAll(loaded)
                    layoutMode = when (loaded.size) {
                        1 -> CollageLayoutMode.SINGLE_HERO
                        2 -> CollageLayoutMode.SPLIT_VERTICAL
                        3 -> CollageLayoutMode.FEATURE_THREE
                        else -> CollageLayoutMode.GRID_FOUR
                    }
                } else {
                    Toast.makeText(context, "Unable to open selected photos", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("image/png")
    ) { targetUri: Uri? ->
        val bmp = pendingSafBitmap
        pendingSafBitmap = null
        if (targetUri != null && bmp != null) {
            scope.launch {
                isExporting = true
                val res = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openOutputStream(targetUri)?.use { out ->
                            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                        } ?: error("Unable to open destination file")
                    }
                }
                isExporting = false
                res.onSuccess {
                    Toast.makeText(context, "Thumbnail saved as PNG", Toast.LENGTH_LONG).show()
                }.onFailure { err ->
                    Toast.makeText(context, "Save failed: ${err.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun renderFullResolutionAndRun(action: String) {
        isExporting = true
        val photosSnapshot = selectedBitmaps.toList()
        scope.launch {
            val fullBmp = withContext(Dispatchers.Default) {
                ThumbnailStudioEngine.renderThumbnail(
                    photos = photosSnapshot,
                    config = currentConfig,
                    outputWidth = currentConfig.aspectRatio.exportWidth,
                    outputHeight = currentConfig.aspectRatio.exportHeight
                )
            }
            when (action) {
                "saf" -> {
                    isExporting = false
                    pendingSafBitmap = fullBmp
                    createDocumentLauncher.launch("balu_thumbnail_${System.currentTimeMillis()}.png")
                }
                "share", "gallery" -> {
                    val savedFileRes = withContext(Dispatchers.IO) {
                        runCatching {
                            val dir = File(context.filesDir, "generated_images").apply { if (!exists()) mkdirs() }
                            val file = File(dir, "thumb_${System.currentTimeMillis()}.png")
                            FileOutputStream(file).use { out ->
                                fullBmp.compress(Bitmap.CompressFormat.PNG, 100, out)
                            }
                            if (action == "gallery") {
                                FileShareHelper.saveImageToGallery(
                                    context,
                                    file,
                                    file.name,
                                    "image/png"
                                )
                            }
                            file
                        }
                    }
                    isExporting = false
                    savedFileRes.onSuccess { file ->
                        val ratioTag = when (currentConfig.aspectRatio) {
                            ThumbnailAspectRatio.YOUTUBE_16_9 -> "16:9"
                            ThumbnailAspectRatio.SHORTS_9_16 -> "9:16"
                            ThumbnailAspectRatio.POST_1_1 -> "1:1"
                        }
                        if (action == "gallery") {
                            generatedImageRepository.recordImage(
                                prompt = headline.ifBlank { "YouTube Thumbnail Collage" },
                                style = "${colorPreset.label} • ${layoutMode.label}",
                                aspectRatio = ratioTag,
                                modelId = "offline/thumbnail-studio",
                                filePath = file.absolutePath,
                                sourceType = "thumbnail_studio"
                            )
                            historyRepository.recordHistory(
                                toolId = "offline_thumbnail_maker",
                                category = "Offline Image",
                                title = "Thumbnail: ${headline.take(36)}",
                                inputSummary = "${currentConfig.aspectRatio.label} • ${selectedBitmaps.size} photo(s)",
                                outputContent = "Rendered ${fullBmp.width}×${fullBmp.height} PNG offline"
                            )
                            Toast.makeText(context, "Saved to Pictures & AI Image Gallery", Toast.LENGTH_LONG).show()
                        } else {
                            FileShareHelper.shareFile(context, file, "image/png", "Share Thumbnail")
                        }
                    }.onFailure { err ->
                        Toast.makeText(context, err.message ?: "Export failed", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Thumbnail & Collage Studio",
                subtitle = "100% Offline • ${aspectRatio.exportWidth}×${aspectRatio.exportHeight} PNG",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("offline_thumbnail_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Live Canvas Preview
            item {
                SaasCard(contentPadding = PaddingValues(10.dp)) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(aspectRatio.previewRatio.coerceIn(0.62f, 16f / 9f))
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant),
                        contentAlignment = Alignment.Center
                    ) {
                        previewBitmap?.let { bmp ->
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Live thumbnail preview",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${aspectRatio.exportWidth}×${aspectRatio.exportHeight} • ${selectedBitmaps.size} photo(s)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (selectedBitmaps.isNotEmpty()) {
                            Surface(
                                onClick = { selectedBitmaps.clear() },
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(Icons.Outlined.DeleteOutline, contentDescription = null, modifier = Modifier.size(13.dp))
                                    Text("Clear Photos", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }

            // Photos & Collage Picker
            item {
                SaasCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Photos & Collage Layout",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    multiPhotoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("thumbnail_pick_photos_button")
                            ) {
                                Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pick 1–4 Photos", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = { showGalleryPicker = true },
                                enabled = savedGallery.isNotEmpty(),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("thumbnail_from_ai_gallery_button")
                            ) {
                                Icon(Icons.Outlined.Collections, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("AI Gallery (${savedGallery.size})", maxLines = 1)
                            }
                        }

                        if (selectedBitmaps.isNotEmpty()) {
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                itemsIndexed(selectedBitmaps) { index, bmp ->
                                    Box(
                                        modifier = Modifier
                                            .size(64.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                    ) {
                                        Image(
                                            bitmap = bmp.asImageBitmap(),
                                            contentDescription = "Collage photo ${index + 1}",
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        Surface(
                                            onClick = { selectedBitmaps.removeAt(index) },
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                            modifier = Modifier
                                                .align(Alignment.TopEnd)
                                                .padding(2.dp)
                                                .size(20.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(Icons.Rounded.Close, contentDescription = "Remove photo", modifier = Modifier.size(12.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Text("Canvas Ratio", style = MaterialTheme.typography.labelMedium)
                        ChipSelectorRow(
                            options = ThumbnailAspectRatio.entries.map { it.label },
                            selected = aspectRatio.label,
                            onSelected = { label ->
                                aspectRatio = ThumbnailAspectRatio.entries.first { it.label == label }
                            }
                        )

                        Text("Collage Grid", style = MaterialTheme.typography.labelMedium)
                        ChipSelectorRow(
                            options = CollageLayoutMode.entries.map { it.label },
                            selected = layoutMode.label,
                            onSelected = { label ->
                                layoutMode = CollageLayoutMode.entries.first { it.label == label }
                            }
                        )
                    }
                }
            }

            // Telugu & English Text Overlays
            item {
                SaasCard {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Headline & Corner Badge (Telugu / English)",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold)
                        )
                        OutlinedTextField(
                            value = headline,
                            onValueChange = { headline = it },
                            label = { Text("Bold Main Headline") },
                            placeholder = { Text("e.g., TOP 5 AI TOOLS / తెలుగు ట్రిక్స్") },
                            maxLines = 2,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("thumbnail_headline_input")
                        )
                        OutlinedTextField(
                            value = subheadline,
                            onValueChange = { subheadline = it },
                            label = { Text("Sub-headline (optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        OutlinedTextField(
                            value = badgeText,
                            onValueChange = { badgeText = it },
                            label = { Text("Corner Pill Badge (e.g., NEW, LIVE, 4K, తెలుగు)") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                        ChipSelectorRow(
                            options = listOf("NEW", "LIVE", "4K", "FREE", "తెలుగు", ""),
                            selected = badgeText,
                            onSelected = { badgeText = it }
                        )

                        Text("Color Palette", style = MaterialTheme.typography.labelMedium)
                        ChipSelectorRow(
                            options = ThumbnailColorPreset.entries.map { it.label },
                            selected = colorPreset.label,
                            onSelected = { label ->
                                colorPreset = ThumbnailColorPreset.entries.first { it.label == label }
                            }
                        )

                        Text("Text Placement", style = MaterialTheme.typography.labelMedium)
                        ChipSelectorRow(
                            options = TextVerticalPosition.entries.map { it.label },
                            selected = textPosition.label,
                            onSelected = { label ->
                                textPosition = TextVerticalPosition.entries.first { it.label == label }
                            }
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Headline Highlight Box", style = MaterialTheme.typography.bodyMedium)
                            Switch(checked = showHighlightBar, onCheckedChange = { showHighlightBar = it })
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Text Scale", style = MaterialTheme.typography.labelMedium)
                            Text("${(textSizeScale * 100).toInt()}%", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(value = textSizeScale, onValueChange = { textSizeScale = it }, valueRange = 0.7f..1.45f)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Contrast Scrim", style = MaterialTheme.typography.labelMedium)
                            Text("${(scrimStrength * 100).toInt()}%", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                        }
                        Slider(value = scrimStrength, onValueChange = { scrimStrength = it }, valueRange = 0f..0.9f)

                        if (selectedBitmaps.size > 1) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Collage Gap", style = MaterialTheme.typography.labelMedium)
                                Text("${(gapFraction * 1000).toInt()}", style = MaterialTheme.typography.labelMedium.copy(fontFamily = MonoFontFamily), color = MaterialTheme.colorScheme.primary)
                            }
                            Slider(value = gapFraction, onValueChange = { gapFraction = it }, valueRange = 0f..0.04f)
                        }
                    }
                }
            }

            // Export Actions
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { renderFullResolutionAndRun("gallery") },
                        enabled = !isExporting,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("thumbnail_save_gallery_button")
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (isExporting) "Rendering HD PNG…" else "Save to Pictures & AI Gallery")
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { renderFullResolutionAndRun("saf") },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("thumbnail_save_as_button")
                        ) {
                            Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save As PNG")
                        }
                        OutlinedButton(
                            onClick = { renderFullResolutionAndRun("share") },
                            enabled = !isExporting,
                            shape = RoundedCornerShape(12.dp),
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

    if (showGalleryPicker) {
        ModalBottomSheet(onDismissRequest = { showGalleryPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Add from AI Image Gallery",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(savedGallery, key = { it.id }) { img ->
                        val f = File(img.filePath)
                        Surface(
                            onClick = {
                                showGalleryPicker = false
                                scope.launch {
                                    val bmp = withContext(Dispatchers.IO) { decodeScaledFile(f, 1400) }
                                    if (bmp != null) {
                                        if (selectedBitmaps.size >= 4) selectedBitmaps.removeAt(0)
                                        selectedBitmaps.add(bmp)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                            modifier = Modifier.width(120.dp)
                        ) {
                            Column {
                                AsyncImage(
                                    model = f,
                                    contentDescription = img.prompt,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(92.dp)
                                )
                                Text(
                                    text = img.prompt,
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(6.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }
}

private fun decodeScaledUri(context: android.content.Context, uri: Uri, maxDim: Int): Bitmap? {
    return runCatching {
        context.contentResolver.openInputStream(uri)?.use { stream ->
            val raw = BitmapFactory.decodeStream(stream) ?: return@use null
            scaleDown(raw, maxDim)
        }
    }.getOrNull()
}

private fun decodeScaledFile(file: File, maxDim: Int): Bitmap? {
    if (!file.exists()) return null
    return runCatching {
        val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return null
        scaleDown(raw, maxDim)
    }.getOrNull()
}

private fun scaleDown(raw: Bitmap, maxDim: Int): Bitmap {
    val longest = maxOf(raw.width, raw.height)
    if (longest <= maxDim) return raw
    val ratio = maxDim.toFloat() / longest.toFloat()
    return Bitmap.createScaledBitmap(
        raw,
        (raw.width * ratio).toInt().coerceAtLeast(1),
        (raw.height * ratio).toInt().coerceAtLeast(1),
        true
    )
}
