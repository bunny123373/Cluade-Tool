package com.example.features.offline.pdf

import android.graphics.Bitmap
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.automirrored.rounded.NavigateBefore
import androidx.compose.material.icons.automirrored.rounded.NavigateNext
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Merge
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.dp
import com.example.core.FileShareHelper
import com.example.data.HistoryRepository
import com.example.features.offline.image.OfflineImageProcessor
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun OfflinePdfToolsScreen(
    initialTab: Int = 0,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val tabs = listOf("PDF Viewer", "Images to PDF", "PDF Merge", "PDF Info")
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, tabs.lastIndex)) }

    var selectedPdfUri by remember { mutableStateOf<Uri?>(null) }
    var pdfInfo by remember { mutableStateOf<PdfInfoReport?>(null) }
    var currentPage by remember { mutableIntStateOf(0) }
    var renderedPage by remember { mutableStateOf<Bitmap?>(null) }

    var mergeUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var imageUris by remember { mutableStateOf<List<Uri>>(emptyList()) }
    var outputPdfFile by remember { mutableStateOf<File?>(null) }
    var isWorking by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("offline_pdf_tools")
    }

    fun loadPage(uri: Uri, pageIdx: Int) {
        scope.launch {
            isWorking = true
            OfflinePdfProcessor.renderPage(context, uri, pageIdx).onSuccess { bmp ->
                renderedPage = bmp
                currentPage = pageIdx
                isWorking = false
            }.onFailure {
                isWorking = false
                errorMessage = it.message ?: "Failed to render PDF page."
            }
        }
    }

    val singlePdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedPdfUri = uri
            errorMessage = null
            currentPage = 0
            scope.launch {
                OfflinePdfProcessor.inspectPdf(context, uri).onSuccess { info ->
                    pdfInfo = info
                    if (info.pageCount > 0) loadPage(uri, 0)
                }.onFailure {
                    errorMessage = it.message ?: "Unable to read PDF."
                }
            }
        }
    }

    val multiPdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) {
            mergeUris = uris
            outputPdfFile = null
            errorMessage = null
        }
    }

    val multiImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            imageUris = uris
            outputPdfFile = null
            errorMessage = null
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Offline PDF Tools",
                subtitle = "Viewer • Images to PDF • Merge • Info",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("offline_pdf_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ChipSelectorRow(
                    options = tabs,
                    selected = tabs[selectedTab],
                    onSelected = {
                        selectedTab = tabs.indexOf(it)
                        errorMessage = null
                    }
                )
            }

            when (selectedTab) {
                0, 3 -> {
                    item {
                        SaasCard {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(
                                    onClick = { singlePdfPicker.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("pdf_pick_single_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(pdfInfo?.displayName ?: "Open PDF Document")
                                }

                                if (selectedPdfUri != null && pdfInfo != null) {
                                    OutlinedButton(
                                        onClick = {
                                            scope.launch {
                                                OfflinePdfProcessor.copyPdfToShareFile(
                                                    context,
                                                    selectedPdfUri!!,
                                                    pdfInfo!!.displayName
                                                ).onSuccess { file ->
                                                    FileShareHelper.shareFile(context, file, "application/pdf", "Share PDF")
                                                }.onFailure {
                                                    Toast.makeText(context, "Share failed", Toast.LENGTH_SHORT).show()
                                                }
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share PDF")
                                    }
                                }
                            }
                        }
                    }

                    if (selectedTab == 0 && renderedPage != null && pdfInfo != null) {
                        item {
                            SaasCard {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { if (currentPage > 0) loadPage(selectedPdfUri!!, currentPage - 1) },
                                        enabled = currentPage > 0 && !isWorking
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.NavigateBefore, contentDescription = "Previous page")
                                    }
                                    Text(
                                        text = "Page ${currentPage + 1} of ${pdfInfo!!.pageCount}",
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                    IconButton(
                                        onClick = { if (currentPage < pdfInfo!!.pageCount - 1) loadPage(selectedPdfUri!!, currentPage + 1) },
                                        enabled = currentPage < pdfInfo!!.pageCount - 1 && !isWorking
                                    ) {
                                        Icon(Icons.AutoMirrored.Rounded.NavigateNext, contentDescription = "Next page")
                                    }
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                Image(
                                    bitmap = renderedPage!!.asImageBitmap(),
                                    contentDescription = "PDF Page ${currentPage + 1}",
                                    contentScale = ContentScale.FillWidth,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                )
                            }
                        }
                    }

                    if (selectedTab == 3 && pdfInfo != null) {
                        val info = pdfInfo!!
                        item {
                            SaasCard {
                                Text("PDF Document Information", style = MaterialTheme.typography.titleMedium)
                                Spacer(modifier = Modifier.height(10.dp))
                                PdfInfoRow("File Name", info.displayName)
                                PdfInfoRow("Pages", "${info.pageCount}")
                                PdfInfoRow("File Size", FileShareHelper.formatFileSize(info.fileSizeBytes))
                                PdfInfoRow("Page Size (pts)", "${info.firstPageWidthPts} × ${info.firstPageHeightPts} pt")
                                PdfInfoRow(
                                    "Page Size (mm)",
                                    "${(info.firstPageWidthPts * 0.3528f).toInt()} × ${(info.firstPageHeightPts * 0.3528f).toInt()} mm"
                                )
                            }
                        }
                    }
                }

                1 -> {
                    // Images to PDF
                    item {
                        SaasCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Images to PDF", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Pick multiple photos via Android Photo Picker and bundle them into a clean A4 PDF offline.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = {
                                        multiImagePicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (imageUris.isEmpty()) "Select Images" else "${imageUris.size} Image(s) Selected")
                                }
                                Button(
                                    onClick = {
                                        isWorking = true
                                        errorMessage = null
                                        scope.launch {
                                            val res = OfflineImageProcessor.imagesToPdf(context, imageUris)
                                            isWorking = false
                                            res.onSuccess { outputPdfFile = it }
                                                .onFailure { errorMessage = it.message }
                                        }
                                    },
                                    enabled = imageUris.isNotEmpty() && !isWorking,
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (isWorking) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Text("Generate PDF")
                                    }
                                }
                            }
                        }
                    }
                }

                2 -> {
                    // PDF Merge
                    item {
                        SaasCard {
                            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                Text("Merge Multiple PDFs", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Select 2 or more PDF files from your device to combine them offline into one document.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedButton(
                                    onClick = { multiPdfPicker.launch(arrayOf("application/pdf")) },
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.Merge, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(if (mergeUris.isEmpty()) "Select 2+ PDF Files" else "${mergeUris.size} PDFs Selected")
                                }
                                Button(
                                    onClick = {
                                        isWorking = true
                                        errorMessage = null
                                        scope.launch {
                                            val res = OfflinePdfProcessor.mergePdfs(context, mergeUris)
                                            isWorking = false
                                            res.onSuccess { outputPdfFile = it }
                                                .onFailure { errorMessage = it.message }
                                        }
                                    },
                                    enabled = mergeUris.size >= 2 && !isWorking,
                                    modifier = Modifier.fillMaxWidth().height(48.dp),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    if (isWorking) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                    } else {
                                        Text("Merge PDFs Offline")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            outputPdfFile?.let { file ->
                item {
                    SaasCard {
                        Text("PDF Export Ready", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            "${file.name} • ${FileShareHelper.formatFileSize(file.length())}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    FileShareHelper.saveDocumentToDownloads(context, file, file.name, "application/pdf")
                                        .onSuccess { loc ->
                                            Toast.makeText(context, "Saved to $loc", Toast.LENGTH_LONG).show()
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
                                    FileShareHelper.shareFile(context, file, "application/pdf", "Share PDF")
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

            if (!errorMessage.isNullOrBlank()) {
                item { ErrorBanner(message = errorMessage.orEmpty()) }
            }
        }
    }
}

@Composable
private fun PdfInfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
    }
}
