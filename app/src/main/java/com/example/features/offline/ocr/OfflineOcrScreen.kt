package com.example.features.offline.ocr

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DocumentScanner
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.StopCircle
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.BaluTtsController
import com.example.core.FileShareHelper
import com.example.data.HistoryRepository
import com.example.ui.components.EmptyStateCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PremiumToolIconBadge
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.BrandRed
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.launch

@Composable
fun OfflineOcrScreen(
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit,
    onSaveToNotes: (title: String, content: String, tag: String) -> Unit,
    onSendToChat: (prompt: String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var extractedText by remember { mutableStateOf("") }
    var isScanning by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var blockCount by remember { mutableStateOf(0) }

    val ttsController = remember(context) { BaluTtsController(context) }
    val speakingId by ttsController.speakingId.collectAsStateWithLifecycle()

    DisposableEffect(ttsController) {
        onDispose { ttsController.shutdown() }
    }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("offline_photo_ocr")
    }

    fun scanImage(uri: Uri) {
        selectedUri = uri
        isScanning = true
        errorMessage = null
        extractedText = ""
        blockCount = 0

        runCatching {
            val image = InputImage.fromFilePath(context, uri)
            val recognizer = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            recognizer.process(image)
                .addOnSuccessListener { visionText ->
                    isScanning = false
                    val text = visionText.text.trim()
                    extractedText = text
                    blockCount = visionText.textBlocks.size
                    recognizer.close()
                    if (text.isEmpty()) {
                        errorMessage = "No printed text was detected in this photo. Try a sharper, well-lit image."
                    } else {
                        scope.launch {
                            historyRepository.recordHistory(
                                toolId = "offline_photo_ocr",
                                category = "Offline OCR",
                                title = "OCR Scan (${visionText.textBlocks.size} blocks)",
                                inputSummary = "On-device Photo Text Scan",
                                outputContent = text
                            )
                        }
                    }
                }
                .addOnFailureListener { exc ->
                    isScanning = false
                    recognizer.close()
                    errorMessage = exc.message ?: "Unable to scan text from this image."
                }
        }.onFailure { exc ->
            isScanning = false
            errorMessage = exc.message ?: "Unable to open selected image."
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scanImage(uri)
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Photo Text Scanner (OCR)",
                subtitle = "100% Offline On-Device ML Kit",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("offline_ocr_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                SaasCard {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PremiumToolIconBadge(
                            icon = Icons.Outlined.DocumentScanner,
                            accentColor = BrandRed,
                            contentDescription = "Offline OCR"
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Extract Text From Any Photo",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Uses zero-permission Photo Picker & on-device recognition. Works completely offline for printed English/Latin text; send to AI Chat for Telugu translation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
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
                            .testTag("ocr_pick_photo_button")
                    ) {
                        Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(19.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(if (selectedUri == null) "Pick Photo or Screenshot" else "Pick Another Photo")
                    }
                }
            }

            selectedUri?.let { uri ->
                item {
                    SaasCard(contentPadding = PaddingValues(12.dp)) {
                        AsyncImage(
                            model = uri,
                            contentDescription = "Selected photo for OCR",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant)
                        )
                    }
                }
            }

            if (isScanning) {
                item {
                    SaasCard {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.4.dp)
                            Text(
                                text = "Scanning text locally on device…",
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    ErrorBanner(
                        message = errorMessage.orEmpty(),
                        onRetry = selectedUri?.let { uri -> { scanImage(uri) } }
                    )
                }
            }

            if (extractedText.isNotBlank()) {
                item {
                    val wordCount = remember(extractedText) {
                        extractedText.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.size
                    }
                    SaasCard {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Extracted Text",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer
                            ) {
                                Text(
                                    text = "$wordCount words • $blockCount blocks",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = extractedText,
                            onValueChange = { extractedText = it },
                            minLines = 6,
                            maxLines = 14,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("ocr_extracted_text_field")
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    FileShareHelper.copyToClipboard(context, "Scanned Text", extractedText)
                                    Toast.makeText(context, "Text copied", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ocr_copy_button")
                            ) {
                                Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Copy")
                            }
                            OutlinedButton(
                                onClick = {
                                    if (speakingId == "ocr_read") {
                                        ttsController.stop()
                                    } else {
                                        ttsController.speak(extractedText, utteranceId = "ocr_read")
                                    }
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ocr_speak_button")
                            ) {
                                Icon(
                                    imageVector = if (speakingId == "ocr_read") Icons.Outlined.StopCircle else Icons.Outlined.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(if (speakingId == "ocr_read") "Stop" else "Read")
                            }
                            OutlinedButton(
                                onClick = { FileShareHelper.shareText(context, "Scanned Text", extractedText) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Share")
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    onSaveToNotes(
                                        "OCR Scan: ${extractedText.take(28)}",
                                        extractedText,
                                        "OCR"
                                    )
                                    Toast.makeText(context, "Saved to Private Notes", Toast.LENGTH_SHORT).show()
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ocr_save_note_button")
                            ) {
                                Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Save Note")
                            }
                            Button(
                                onClick = {
                                    onSendToChat("Summarize or translate this scanned text:\n\n$extractedText")
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("ocr_send_chat_button")
                            ) {
                                Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Ask AI")
                            }
                        }
                    }
                }
            } else if (!isScanning && selectedUri == null) {
                item {
                    EmptyStateCard(
                        icon = Icons.Outlined.DocumentScanner,
                        title = "Ready to Scan Offline",
                        subtitle = "Pick a receipt, book page, whiteboard photo, or screenshot to extract editable text locally."
                    )
                }
            }
        }
    }
}
