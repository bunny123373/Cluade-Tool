package com.example.features.offline.watermark

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Typeface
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.FilterVintage
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.FileShareHelper
import com.example.core.ToolHandoffBus
import com.example.data.HistoryRepository
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.BrandRed
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

enum class ImageFilterPreset(val label: String) {
    ORIGINAL("Original"),
    VIVID("Vivid"),
    WARM("Warm"),
    COOL("Cool"),
    BW("B&W"),
    SEPIA("Sepia"),
    HIGH_CONTRAST("Contrast+")
}

enum class WatermarkAnchor(val label: String) {
    BOTTOM_RIGHT("Bottom-Right"),
    BOTTOM_LEFT("Bottom-Left"),
    TOP_LEFT("Top-Left"),
    TOP_RIGHT("Top-Right"),
    CENTER("Center")
}

object OfflineWatermarkEngine {
    fun renderFilteredAndWatermarked(
        source: Bitmap,
        filter: ImageFilterPreset,
        brightness: Float,
        watermarkText: String,
        anchor: WatermarkAnchor,
        textSizeFactor: Float,
        opacity: Float,
        textColorArgb: Int
    ): Bitmap {
        val output = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        val matrix = ColorMatrix()
        when (filter) {
            ImageFilterPreset.ORIGINAL -> Unit
            ImageFilterPreset.VIVID -> matrix.setSaturation(1.45f)
            ImageFilterPreset.WARM -> matrix.set(
                floatArrayOf(
                    1.12f, 0f, 0f, 0f, 12f,
                    0f, 1.03f, 0f, 0f, 4f,
                    0f, 0f, 0.88f, 0f, -6f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.COOL -> matrix.set(
                floatArrayOf(
                    0.90f, 0f, 0f, 0f, -4f,
                    0f, 1.02f, 0f, 0f, 4f,
                    0f, 0f, 1.16f, 0f, 12f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.BW -> matrix.setSaturation(0f)
            ImageFilterPreset.SEPIA -> matrix.set(
                floatArrayOf(
                    0.393f, 0.769f, 0.189f, 0f, 0f,
                    0.349f, 0.686f, 0.168f, 0f, 0f,
                    0.272f, 0.534f, 0.131f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            ImageFilterPreset.HIGH_CONTRAST -> {
                val c = 1.28f
                val t = (-0.5f * c + 0.5f) * 255f
                matrix.set(
                    floatArrayOf(
                        c, 0f, 0f, 0f, t,
                        0f, c, 0f, 0f, t,
                        0f, 0f, c, 0f, t,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }
        }

        if (brightness != 0f) {
            val bMatrix = ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, brightness,
                    0f, 1f, 0f, 0f, brightness,
                    0f, 0f, 1f, 0f, brightness,
                    0f, 0f, 0f, 1f, 0f
                )
            )
            matrix.postConcat(bMatrix)
        }

        paint.colorFilter = ColorMatrixColorFilter(matrix)
        canvas.drawBitmap(source, 0f, 0f, paint)

        val cleanedWatermark = watermarkText.trim()
        if (cleanedWatermark.isNotEmpty()) {
            val minDim = minOf(source.width, source.height).toFloat()
            val textSizePx = (minDim * 0.045f * textSizeFactor).coerceAtLeast(18f)
            val margin = (minDim * 0.04f).coerceAtLeast(16f)

            val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = textColorArgb
                alpha = (opacity.coerceIn(0.15f, 1f) * 255f).toInt()
                textSize = textSizePx
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                setShadowLayer(4f, 2f, 2f, android.graphics.Color.argb(140, 0, 0, 0))
            }

            val textWidth = textPaint.measureText(cleanedWatermark)
            val fm = textPaint.fontMetrics
            val textHeight = fm.descent - fm.ascent

            val x = when (anchor) {
                WatermarkAnchor.TOP_LEFT, WatermarkAnchor.BOTTOM_LEFT -> margin
                WatermarkAnchor.TOP_RIGHT, WatermarkAnchor.BOTTOM_RIGHT ->
                    (source.width - textWidth - margin).coerceAtLeast(margin)
                WatermarkAnchor.CENTER -> ((source.width - textWidth) / 2f).coerceAtLeast(margin)
            }
            val y = when (anchor) {
                WatermarkAnchor.TOP_LEFT, WatermarkAnchor.TOP_RIGHT -> margin - fm.ascent
                WatermarkAnchor.BOTTOM_LEFT, WatermarkAnchor.BOTTOM_RIGHT ->
                    (source.height - margin - fm.descent).coerceAtLeast(textHeight)
                WatermarkAnchor.CENTER -> (source.height / 2f) - ((fm.ascent + fm.descent) / 2f)
            }

            canvas.drawText(cleanedWatermark, x, y, textPaint)
        }

        return output
    }
}

@Composable
fun OfflineImageWatermarkScreen(
    historyRepository: HistoryRepository,
    handoffBus: ToolHandoffBus? = null,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var sourceBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var selectedFilter by remember { mutableStateOf(ImageFilterPreset.ORIGINAL) }
    var brightness by remember { mutableFloatStateOf(0f) }
    var watermarkText by remember { mutableStateOf("© Balu AI Tools") }
    var anchor by remember { mutableStateOf(WatermarkAnchor.BOTTOM_RIGHT) }
    var textSizeFactor by remember { mutableFloatStateOf(1.0f) }
    var opacity by remember { mutableFloatStateOf(0.85f) }
    var selectedColorIdx by remember { mutableIntStateOf(0) }
    var isSaving by remember { mutableStateOf(false) }

    val colorSwatches = remember {
        listOf(
            Color.White,
            BrandRed,
            Color(0xFF111827),
            Color(0xFFF59E0B)
        )
    }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("offline_image_watermark")
        val prefill = handoffBus?.consumeWatermarkPrefill()
        if (prefill != null) {
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(prefill.sourceImagePath)
                    if (!file.exists()) return@runCatching null
                    val raw = BitmapFactory.decodeFile(file.absolutePath) ?: return@runCatching null
                    val maxDim = 1600
                    val longest = maxOf(raw.width, raw.height)
                    if (longest > maxDim) {
                        val scale = maxDim.toFloat() / longest
                        Bitmap.createScaledBitmap(
                            raw,
                            (raw.width * scale).toInt().coerceAtLeast(1),
                            (raw.height * scale).toInt().coerceAtLeast(1),
                            true
                        )
                    } else raw
                }.getOrNull()
            }
            if (loaded != null) {
                sourceBitmap = loaded
            }
        }
    }

    LaunchedEffect(
        sourceBitmap,
        selectedFilter,
        brightness,
        watermarkText,
        anchor,
        textSizeFactor,
        opacity,
        selectedColorIdx
    ) {
        val src = sourceBitmap ?: return@LaunchedEffect
        val rendered = withContext(Dispatchers.Default) {
            OfflineWatermarkEngine.renderFilteredAndWatermarked(
                source = src,
                filter = selectedFilter,
                brightness = brightness,
                watermarkText = watermarkText,
                anchor = anchor,
                textSizeFactor = textSizeFactor,
                opacity = opacity,
                textColorArgb = colorSwatches[selectedColorIdx].toArgb()
            )
        }
        previewBitmap = rendered
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.use { stream ->
                            val raw = BitmapFactory.decodeStream(stream) ?: return@use null
                            val maxDim = 1600
                            val longest = maxOf(raw.width, raw.height)
                            if (longest > maxDim) {
                                val scale = maxDim.toFloat() / longest
                                Bitmap.createScaledBitmap(
                                    raw,
                                    (raw.width * scale).toInt().coerceAtLeast(1),
                                    (raw.height * scale).toInt().coerceAtLeast(1),
                                    true
                                )
                            } else raw
                        }
                    }.getOrNull()
                }
                if (loaded != null) {
                    sourceBitmap = loaded
                } else {
                    Toast.makeText(context, "Unable to open selected image", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun exportBitmap(shareAfter: Boolean) {
        val bmp = previewBitmap ?: return
        isSaving = true
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = "balu_watermark_${System.currentTimeMillis()}.jpg"
                    val tempFile = File(FileShareHelper.getExportsDir(context), fileName)
                    FileOutputStream(tempFile).use { out ->
                        bmp.compress(Bitmap.CompressFormat.JPEG, 92, out)
                    }
                    if (!shareAfter) {
                        FileShareHelper.saveImageToGallery(context, tempFile, fileName, "image/jpeg").getOrThrow()
                    }
                    tempFile
                }
            }
            isSaving = false
            result.onSuccess { file ->
                if (shareAfter) {
                    FileShareHelper.shareFile(context, file, "image/jpeg", "Share Edited Image")
                } else {
                    Toast.makeText(context, "Saved to Pictures/BaluAITools", Toast.LENGTH_SHORT).show()
                }
                historyRepository.recordHistory(
                    toolId = "offline_image_watermark",
                    category = "Offline Image",
                    title = "Watermark & Filter (${selectedFilter.label})",
                    inputSummary = watermarkText.ifBlank { "No text watermark" },
                    outputContent = "Exported ${bmp.width}x${bmp.height} image locally"
                )
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "Export failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Image Watermark & Filters",
                subtitle = "100% Offline Photo Editor",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("offline_watermark_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Button(
                    onClick = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("watermark_pick_photo_button")
                ) {
                    Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (sourceBitmap == null) "Pick Photo from Gallery" else "Change Photo")
                }
            }

            if (previewBitmap == null) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.FilterVintage,
                        title = "Offline Filters & Custom Watermark",
                        subtitle = "Choose any photo using the zero-permission Photo Picker to apply crisp filters and custom text watermarks locally."
                    )
                }
            } else {
                item {
                    SaasCard(contentPadding = PaddingValues(10.dp)) {
                        Image(
                            bitmap = previewBitmap!!.asImageBitmap(),
                            contentDescription = "Filtered and watermarked image preview",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }

                item {
                    SaasCard {
                        Text(
                            text = "Color Filters",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        ChipSelectorRow(
                            options = ImageFilterPreset.entries.map { it.label },
                            selected = selectedFilter.label,
                            onSelected = { label ->
                                selectedFilter = ImageFilterPreset.entries.first { it.label == label }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Brightness", style = MaterialTheme.typography.labelMedium)
                            Text("${brightness.toInt()}", style = MaterialTheme.typography.labelMedium, color = BrandRed)
                        }
                        Slider(
                            value = brightness,
                            onValueChange = { brightness = it },
                            valueRange = -70f..70f
                        )
                    }
                }

                item {
                    SaasCard {
                        Text(
                            text = "Text Watermark",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = watermarkText,
                            onValueChange = { watermarkText = it },
                            label = { Text("Watermark Text (leave empty for filter only)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("watermark_text_input")
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Position", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(6.dp))
                        ChipSelectorRow(
                            options = WatermarkAnchor.entries.map { it.label },
                            selected = anchor.label,
                            onSelected = { label ->
                                anchor = WatermarkAnchor.entries.first { it.label == label }
                            }
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Watermark Color", style = MaterialTheme.typography.labelMedium)
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            colorSwatches.forEachIndexed { idx, swatch ->
                                Surface(
                                    onClick = { selectedColorIdx = idx },
                                    shape = CircleShape,
                                    color = swatch,
                                    border = BorderStroke(
                                        width = if (idx == selectedColorIdx) 3.dp else 1.dp,
                                        color = if (idx == selectedColorIdx) BrandRed else MaterialTheme.colorScheme.outline
                                    ),
                                    modifier = Modifier.size(34.dp)
                                ) {}
                            }
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Text Size", style = MaterialTheme.typography.labelMedium)
                            Text("${(textSizeFactor * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = BrandRed)
                        }
                        Slider(
                            value = textSizeFactor,
                            onValueChange = { textSizeFactor = it },
                            valueRange = 0.6f..2.0f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Opacity", style = MaterialTheme.typography.labelMedium)
                            Text("${(opacity * 100).toInt()}%", style = MaterialTheme.typography.labelMedium, color = BrandRed)
                        }
                        Slider(
                            value = opacity,
                            onValueChange = { opacity = it },
                            valueRange = 0.2f..1.0f
                        )
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { exportBitmap(shareAfter = false) },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("watermark_save_button")
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSaving) "Saving…" else "Save to Gallery")
                        }
                        OutlinedButton(
                            onClick = { exportBitmap(shareAfter = true) },
                            enabled = !isSaving,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Share")
                        }
                    }
                }
            }
        }
    }
}
