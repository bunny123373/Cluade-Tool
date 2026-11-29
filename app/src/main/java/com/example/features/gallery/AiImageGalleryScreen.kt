package com.example.features.gallery

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Brush
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.example.data.HistoryRepository
import com.example.database.GeneratedImageEntity
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.MonoFontFamily
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiImageGalleryScreen(
    generatedImageRepository: GeneratedImageRepository,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit,
    onOpenGenerator: () -> Unit,
    onRePrompt: (prompt: String, style: String, aspectRatio: String) -> Unit,
    onOpenInThumbnail: (filePath: String, prompt: String) -> Unit,
    onOpenInWatermark: (filePath: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val allImages by generatedImageRepository.allImages.collectAsStateWithLifecycle(initialValue = emptyList())
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf("All") }
    var activeDetail by remember { mutableStateOf<GeneratedImageEntity?>(null) }
    var deleteCandidate by remember { mutableStateOf<GeneratedImageEntity?>(null) }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("ai_image_gallery")
    }

    val filteredImages = remember(allImages, searchQuery, selectedFilter) {
        val byFilter = when (selectedFilter) {
            "Favorites" -> allImages.filter { it.isFavorite }
            "16:9", "9:16", "1:1" -> allImages.filter { it.aspectRatio == selectedFilter }
            "Thumbnails" -> allImages.filter { it.sourceType == "thumbnail_studio" }
            else -> allImages
        }
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) byFilter
        else byFilter.filter {
            it.prompt.lowercase().contains(q) ||
                it.style.lowercase().contains(q) ||
                it.modelId.lowercase().contains(q)
        }
    }

    // Keep detail sheet reactive when favorite is toggled
    val liveDetail = activeDetail?.let { current ->
        allImages.firstOrNull { it.id == current.id } ?: current
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "AI Image Gallery",
                subtitle = "${allImages.size} local creation(s) • SenseNova U1.5 Lite",
                onNavigateBack = onNavigateBack,
                actions = {
                    IconButton(
                        onClick = onOpenGenerator,
                        modifier = Modifier.testTag("gallery_new_generate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Brush,
                            contentDescription = "Generate new AI image",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
        ) {
            val columns = if (maxWidth >= 600.dp) 3 else 2

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("ai_image_gallery_grid"),
                contentPadding = PaddingValues(16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item(span = { GridItemSpan(columns) }) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text(
                                    text = "Search prompts, styles, models…",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = MonoFontFamily)
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Search gallery",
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
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("gallery_search_input")
                        )

                        ChipSelectorRow(
                            options = listOf("All", "Favorites", "16:9", "9:16", "1:1", "Thumbnails"),
                            selected = selectedFilter,
                            onSelected = { selectedFilter = it }
                        )
                    }
                }

                if (filteredImages.isEmpty()) {
                    item(span = { GridItemSpan(columns) }) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            EmptyStateCard(
                                icon = Icons.Outlined.Collections,
                                title = if (allImages.isEmpty()) {
                                    "No Local Creations Yet"
                                } else {
                                    "No Matching Artwork"
                                },
                                subtitle = if (allImages.isEmpty()) {
                                    "Images generated with SenseNova U1.5 Lite or saved from the Thumbnail Studio automatically appear here 100% locally."
                                } else {
                                    "Try clearing your search or switching back to the All filter."
                                }
                            )
                            if (allImages.isEmpty()) {
                                Button(
                                    onClick = onOpenGenerator,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("gallery_empty_generate_cta")
                                ) {
                                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Generate with SenseNova U1.5 Lite")
                                }
                            }
                        }
                    }
                } else {
                    items(filteredImages, key = { it.id }) { item ->
                        GalleryArtworkCard(
                            entity = item,
                            onClick = { activeDetail = item },
                            onToggleFavorite = {
                                scope.launch {
                                    generatedImageRepository.toggleFavorite(item.id, !item.isFavorite)
                                }
                            }
                        )
                    }
                }
            }
        }
    }

    liveDetail?.let { artwork ->
        val file = File(artwork.filePath)
        val dateText = remember(artwork.createdAt) {
            SimpleDateFormat("MMM dd, yyyy • HH:mm", Locale.US).format(Date(artwork.createdAt))
        }
        ModalBottomSheet(onDismissRequest = { activeDetail = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (artwork.sourceType == "thumbnail_studio") "Thumbnail Export" else "SenseNova Artwork",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "${artwork.modelId} • ${artwork.aspectRatio} • $dateText",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = {
                            scope.launch {
                                generatedImageRepository.toggleFavorite(artwork.id, !artwork.isFavorite)
                            }
                        },
                        modifier = Modifier.testTag("gallery_detail_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (artwork.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (artwork.isFavorite) "Remove favorite" else "Favorite artwork",
                            tint = if (artwork.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                    contentAlignment = Alignment.Center
                ) {
                    if (file.exists()) {
                        AsyncImage(
                            model = file,
                            contentDescription = artwork.prompt,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Text(
                            text = "Image file no longer on disk",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                SaasCard(contentPadding = PaddingValues(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "PROMPT • ${artwork.style.uppercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.primary
                        )
                        IconButton(
                            onClick = {
                                FileShareHelper.copyToClipboard(context, "Image Prompt", artwork.prompt)
                                Toast.makeText(context, "Prompt copied", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentCopy,
                                contentDescription = "Copy prompt",
                                modifier = Modifier.size(17.dp)
                            )
                        }
                    }
                    Text(
                        text = artwork.prompt,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Handoff row: Re-Prompt, Thumbnail Maker, Watermark
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            activeDetail = null
                            onRePrompt(artwork.prompt, artwork.style, artwork.aspectRatio)
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gallery_reprompt_button")
                    ) {
                        Icon(Icons.Outlined.Brush, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Re-Prompt", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (file.exists()) {
                                activeDetail = null
                                onOpenInThumbnail(artwork.filePath, artwork.prompt.take(40))
                            } else {
                                Toast.makeText(context, "Image file missing", Toast.LENGTH_SHORT).show()
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("gallery_to_thumbnail_button")
                    ) {
                        Icon(Icons.Outlined.DashboardCustomize, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Thumbnail", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (file.exists()) {
                                activeDetail = null
                                onOpenInWatermark(artwork.filePath)
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.FilterVintage, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Watermark", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = {
                            if (file.exists()) {
                                val res = FileShareHelper.saveImageToGallery(
                                    context,
                                    file,
                                    "balu_ai_${artwork.id}.png",
                                    "image/png"
                                )
                                res.onSuccess { path ->
                                    Toast.makeText(context, "Saved to $path", Toast.LENGTH_LONG).show()
                                }.onFailure {
                                    Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Save", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            if (file.exists()) {
                                FileShareHelper.shareFile(context, file, "image/png", "Share AI Image")
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Share")
                    }
                    OutlinedButton(
                        onClick = { deleteCandidate = artwork },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(
                            Icons.Outlined.DeleteOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Delete", color = MaterialTheme.colorScheme.error)
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))
            }
        }
    }

    deleteCandidate?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteCandidate = null },
            title = { Text("Delete Local Creation?") },
            text = { Text("This removes the image from your local AI Image Gallery and deletes its saved file from this device.") },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            generatedImageRepository.deleteImageAndFile(target)
                            deleteCandidate = null
                            activeDetail = null
                            Toast.makeText(context, "Creation deleted", Toast.LENGTH_SHORT).show()
                        }
                    }
                ) { Text("Delete") }
            },
            dismissButton = {
                TextButton(onClick = { deleteCandidate = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun GalleryArtworkCard(
    entity: GeneratedImageEntity,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit
) {
    val file = remember(entity.filePath) { File(entity.filePath) }
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gallery_card_${entity.id}")
    ) {
        Column {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(
                        when (entity.aspectRatio) {
                            "16:9" -> 1.35f
                            "9:16" -> 0.85f
                            else -> 1f
                        }
                    )
                    .background(MaterialTheme.colorScheme.surfaceVariant)
            ) {
                if (file.exists()) {
                    AsyncImage(
                        model = file,
                        contentDescription = entity.prompt,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = entity.aspectRatio,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Surface(
                    onClick = onToggleFavorite,
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(34.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (entity.isFavorite) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Favorite",
                            tint = if (entity.isFavorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
            Column(
                modifier = Modifier.padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = entity.prompt,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entity.style} • ${if (entity.sourceType == "thumbnail_studio") "studio" else "sensenova"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
