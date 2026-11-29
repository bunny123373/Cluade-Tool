package com.example.features.offline.image

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.FileShareHelper
import com.example.data.HistoryRepository
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.roundToInt

@Composable
fun OfflineImageToolsScreen(
    initialTab: Int = 0,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val tabs = listOf("Compress", "Resize", "Crop", "Convert", "Image to PDF", "EXIF Info")
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, tabs.lastIndex)) }

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var multiUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var imageInfo by remember { mutableStateOf<ImageInfoReport?>(null) }
    var processResult by remember { mutableStateOf<ImageProcessResult?>(null) }
    var generatedPdf by remember { mutableStateOf<File?>(null) }
    var showAfterPreview by remember { mutableStateOf(true) }
    var isWorking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var savedLocation by remember { mutableStateOf<String?>(null) }

    // Tool controls
    var quality by remember { mutableFloatStateOf(78f) }
    var widthInput by remember { mutableStateOf("1080") }
    var heightInput by remember { mutableStateOf("1080") }
    var lockAspect by remember { mutableStateOf(true) }
    var cropAspect by remember { mutableStateOf("1:1") }
    var cropZoom by remember { mutableFloatStateOf(1f) }
    var convertFormat by remember { mutableStateOf("WEBP") }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("offline_image_studio")
    }

    val singlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            processResult = null
            savedLocation = null
            errorMessage = null
            scope.launch {
                OfflineImageProcessor.inspectImage(context, uri).onSuccess { report ->
                    imageInfo = report
                    if (report.width > 0 && report.height > 0) {
                        widthInput = report.width.toString()
                        heightInput = report.height.toString()
                    }
                }
            }
        }
    }

    val multiPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            multiUris = uris
            generatedPdf = null
            errorMessage = null
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Offline Image Studio",
                subtitle = "100% on-device • Zero internet required",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("offline_image_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ChipSelectorRow(
                    options = tabs,
                    selected = tabs[selectedTab],
                    onSelected = { label ->
                        selectedTab = tabs.indexOf(label)
                        errorMessage = null
                        savedLocation = null
                    }
                )
            }

            if (selectedTab == 4) {
                // Image to PDF
                item {
                    SaasCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("Convert Photos to PDF", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Pick one or multiple photos via Android Photo Picker to create a crisp A4 PDF offline.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            OutlinedButton(
                                onClick = {
                                    multiPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    if (multiUris.isEmpty()) "Select Photos (Up to 20)"
                                    else "${multiUris.size} Photo(s) Selected"
                                )
                            }
                            if (multiUris.isNotEmpty()) {
                                Button(
                                    onClick = {
                                        isWorking = true
                                        errorMessage = null
                                        scope.launch {
                                            val res = OfflineImageProcessor.imagesToPdf(context, multiUris)
                                            isWorking = false
                                            res.onSuccess { pdfFile ->
                                                generatedPdf = pdfFile
                                                Toast.makeText(context, "PDF created offline!", Toast.LENGTH_SHORT).show()
                                            }.onFailure {
                                                errorMessage = it.message ?: "Failed to create PDF"
                                            }
                                        }
                                    },
                                    enabled = !isWorking,
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (isWorking) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Create PDF (${multiUris.size} pages)")
                                    }
                                }
                            }
                        }
                    }
                }

                generatedPdf?.let { pdf ->
                    item {
                        SaasCard {
                            Text("PDF Ready", style = MaterialTheme.typography.titleMedium)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${pdf.name} • ${FileShareHelper.formatFileSize(pdf.length())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        FileShareHelper.saveDocumentToDownloads(
                                            context, pdf, pdf.name, "application/pdf"
                                        ).onSuccess { path ->
                                            Toast.makeText(context, "Saved to $path", Toast.LENGTH_LONG).show()
                                        }
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save")
                                }
                                OutlinedButton(
                                    onClick = {
                                        FileShareHelper.shareFile(context, pdf, "application/pdf", "Share PDF")
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Share")
                                }
                            }
                        }
                    }
                }
            } else {
                // Single-image selector + tools
                item {
                    SaasCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            OutlinedButton(
                                onClick = {
                                    singlePicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("offline_image_pick_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(if (selectedUri == null) "Pick Image (Android Photo Picker)" else "Choose Another Image")
                            }

                            if (selectedUri != null) {
                                if (processResult != null) {
                                    ChipSelectorRow(
                                        options = listOf("After", "Before"),
                                        selected = if (showAfterPreview) "After" else "Before",
                                        onSelected = { showAfterPreview = it == "After" }
                                    )
                                }
                                AsyncImage(
                                    model = if (processResult != null && showAfterPreview) processResult!!.outputFile else selectedUri,
                                    contentDescription = "Image workspace preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(220.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                )
                            }
                        }
                    }
                }

                if (selectedUri != null) {
                    when (selectedTab) {
                        0 -> {
                            // Compress
                            item {
                                SaasCard {
                                    Text("JPEG Quality: ${quality.roundToInt()}%", style = MaterialTheme.typography.titleSmall)
                                    Slider(
                                        value = quality,
                                        onValueChange = { quality = it },
                                        valueRange = 15f..98f
                                    )
                                    Button(
                                        onClick = {
                                            isWorking = true
                                            errorMessage = null
                                            scope.launch {
                                                val res = OfflineImageProcessor.compressImage(context, selectedUri!!, quality.roundToInt())
                                                isWorking = false
                                                res.onSuccess {
                                                    processResult = it
                                                    showAfterPreview = true
                                                }.onFailure { errorMessage = it.message }
                                            }
                                        },
                                        enabled = !isWorking,
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        Icon(Icons.Rounded.Tune, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(if (isWorking) "Compressing…" else "Compress Image")
                                    }
                                }
                            }
                        }

                        1 -> {
                            // Resize
                            item {
                                SaasCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text("Lock Aspect Ratio", style = MaterialTheme.typography.titleSmall)
                                            Switch(checked = lockAspect, onCheckedChange = { lockAspect = it })
                                        }
                                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            OutlinedTextField(
                                                value = widthInput,
                                                onValueChange = { raw ->
                                                    val clean = raw.filter { it.isDigit() }.take(4)
                                                    widthInput = clean
                                                    val info = imageInfo
                                                    val wVal = clean.toIntOrNull()
                                                    if (lockAspect && info != null && info.width > 0 && wVal != null) {
                                                        heightInput = ((wVal.toFloat() * info.height) / info.width).roundToInt().toString()
                                                    }
                                                },
                                                label = { Text("Width (px)") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                            OutlinedTextField(
                                                value = heightInput,
                                                onValueChange = { raw ->
                                                    heightInput = raw.filter { it.isDigit() }.take(4)
                                                },
                                                label = { Text("Height (px)") },
                                                singleLine = true,
                                                modifier = Modifier.weight(1f),
                                                shape = RoundedCornerShape(12.dp)
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                val w = widthInput.toIntOrNull() ?: 1080
                                                val h = heightInput.toIntOrNull() ?: 1080
                                                isWorking = true
                                                errorMessage = null
                                                scope.launch {
                                                    val res = OfflineImageProcessor.resizeImage(context, selectedUri!!, w, h)
                                                    isWorking = false
                                                    res.onSuccess {
                                                        processResult = it
                                                        showAfterPreview = true
                                                    }.onFailure { errorMessage = it.message }
                                                }
                                            },
                                            enabled = !isWorking,
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text(if (isWorking) "Resizing…" else "Resize Image")
                                        }
                                    }
                                }
                            }
                        }

                        2 -> {
                            // Crop
                            item {
                                SaasCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Aspect Ratio Preset", style = MaterialTheme.typography.titleSmall)
                                        ChipSelectorRow(
                                            options = listOf("1:1", "16:9", "9:16", "4:3", "3:4"),
                                            selected = cropAspect,
                                            onSelected = { cropAspect = it }
                                        )
                                        Text(
                                            text = "Center Crop Zoom: ${String.format("%.1fx", cropZoom)}",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                        Slider(
                                            value = cropZoom,
                                            onValueChange = { cropZoom = it },
                                            valueRange = 1f..2.2f
                                        )
                                        Button(
                                            onClick = {
                                                isWorking = true
                                                errorMessage = null
                                                scope.launch {
                                                    val res = OfflineImageProcessor.cropImage(context, selectedUri!!, cropAspect, cropZoom)
                                                    isWorking = false
                                                    res.onSuccess {
                                                        processResult = it
                                                        showAfterPreview = true
                                                    }.onFailure { errorMessage = it.message }
                                                }
                                            },
                                            enabled = !isWorking,
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text(if (isWorking) "Cropping…" else "Apply Crop ($cropAspect)")
                                        }
                                    }
                                }
                            }
                        }

                        3 -> {
                            // Convert
                            item {
                                SaasCard {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Text("Target Format", style = MaterialTheme.typography.titleSmall)
                                        ChipSelectorRow(
                                            options = listOf("JPEG", "PNG", "WEBP"),
                                            selected = convertFormat,
                                            onSelected = { convertFormat = it }
                                        )
                                        if (convertFormat != "PNG") {
                                            Text("Quality: ${quality.roundToInt()}%", style = MaterialTheme.typography.labelLarge)
                                            Slider(
                                                value = quality,
                                                onValueChange = { quality = it },
                                                valueRange = 20f..100f
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                isWorking = true
                                                errorMessage = null
                                                scope.launch {
                                                    val res = OfflineImageProcessor.convertImageFormat(
                                                        context, selectedUri!!, convertFormat, quality.roundToInt()
                                                    )
                                                    isWorking = false
                                                    res.onSuccess {
                                                        processResult = it
                                                        showAfterPreview = true
                                                    }.onFailure { errorMessage = it.message }
                                                }
                                            },
                                            enabled = !isWorking,
                                            modifier = Modifier.fillMaxWidth().height(48.dp),
                                            shape = RoundedCornerShape(14.dp)
                                        ) {
                                            Text(if (isWorking) "Converting…" else "Convert to $convertFormat")
                                        }
                                    }
                                }
                            }
                        }

                        5 -> {
                            // Image Info & EXIF
                            imageInfo?.let { report ->
                                item {
                                    SaasCard {
                                        Text("Image Format Information", style = MaterialTheme.typography.titleMedium)
                                        Spacer(modifier = Modifier.height(10.dp))
                                        InfoRow("File Name", report.displayName)
                                        InfoRow("Dimensions", "${report.width} × ${report.height} px (${report.megapixels})")
                                        InfoRow("File Size", FileShareHelper.formatFileSize(report.fileSizeBytes))
                                        InfoRow("MIME Type", report.mimeType)
                                        InfoRow("Color Config", report.colorConfig)
                                        if (report.exifDetails.isNotEmpty()) {
                                            HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                                            Text("EXIF Metadata", style = MaterialTheme.typography.titleSmall)
                                            Spacer(modifier = Modifier.height(6.dp))
                                            report.exifDetails.forEach { (k, v) ->
                                                InfoRow(k, v)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    processResult?.let { result ->
                        item {
                            SaasCard {
                                Text("Output Ready", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(6.dp))
                                InfoRow("Resolution", "${result.width} × ${result.height} px")
                                InfoRow("Original Size", FileShareHelper.formatFileSize(result.originalSizeBytes))
                                InfoRow("Output Size", FileShareHelper.formatFileSize(result.outputSizeBytes))
                                if (!savedLocation.isNullOrBlank()) {
                                    InfoRow("Saved Location", savedLocation!!)
                                }
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = {
                                            FileShareHelper.saveImageToGallery(
                                                context,
                                                result.outputFile,
                                                result.outputFile.name,
                                                result.mimeType
                                            ).onSuccess { loc ->
                                                savedLocation = loc
                                                Toast.makeText(context, "Saved to $loc", Toast.LENGTH_LONG).show()
                                            }.onFailure {
                                                Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save")
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            FileShareHelper.shareFile(
                                                context, result.outputFile, result.mimeType, "Share Processed Image"
                                            )
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item { ErrorBanner(message = errorMessage.orEmpty()) }
            }
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
