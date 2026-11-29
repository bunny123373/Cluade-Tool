package com.example.features.offline.voice

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.BaluSpeechRecognizerHelper
import com.example.core.BaluTtsController
import com.example.core.FileShareHelper
import com.example.core.VoiceLocaleOption
import com.example.data.HistoryRepository
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.BrandRed

@Composable
fun VoiceStudioScreen(
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit,
    onSaveToNotes: (title: String, content: String, tag: String) -> Unit,
    onSendToChat: (prompt: String) -> Unit
) {
    val context = LocalContext.current
    var activeTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Dictate, 1 = Read Aloud
    var selectedLocaleName by rememberSaveable { mutableStateOf(VoiceLocaleOption.TELUGU_IN.name) }
    val selectedLocale = VoiceLocaleOption.entries.firstOrNull { it.name == selectedLocaleName }
        ?: VoiceLocaleOption.TELUGU_IN

    var transcript by rememberSaveable { mutableStateOf("") }
    var partialPreview by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var speechRate by rememberSaveable { mutableFloatStateOf(1.0f) }
    var pitch by rememberSaveable { mutableFloatStateOf(1.0f) }

    val speechHelper = remember(context) { BaluSpeechRecognizerHelper(context) }
    val ttsController = remember(context) { BaluTtsController(context) }
    val speakingId by ttsController.speakingId.collectAsStateWithLifecycle()
    val ttsStatus by ttsController.statusMessage.collectAsStateWithLifecycle()

    DisposableEffect(speechHelper, ttsController) {
        onDispose {
            speechHelper.destroy()
            ttsController.shutdown()
        }
    }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("offline_voice_studio")
    }

    fun beginDictation() {
        errorMessage = null
        partialPreview = ""
        speechHelper.startListening(
            locale = selectedLocale,
            onPartial = { partialPreview = it },
            onFinal = { finalText ->
                partialPreview = ""
                transcript = if (transcript.isBlank()) finalText else "$transcript $finalText"
            },
            onListeningChanged = { isListening = it },
            onError = { err ->
                partialPreview = ""
                errorMessage = err
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            beginDictation()
        } else {
            errorMessage = "Microphone permission was denied. Grant audio permission to dictate voice notes."
        }
    }

    fun toggleDictation() {
        if (isListening) {
            speechHelper.stopListening()
            isListening = false
            partialPreview = ""
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                beginDictation()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Telugu & English Voice Studio",
                subtitle = "On-Device Dictation & Read-Aloud",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("voice_studio_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Mode Switch
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    VoiceSegmentChip(
                        label = "Voice-to-Text",
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_tab_dictate")
                    )
                    VoiceSegmentChip(
                        label = "Read Aloud (TTS)",
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("voice_tab_tts")
                    )
                }
            }

            // Language Selector Card
            item {
                SaasCard {
                    Text(
                        text = "Voice Language",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        VoiceLocaleOption.entries.forEach { option ->
                            val isSelected = option == selectedLocale
                            Surface(
                                onClick = { selectedLocaleName = option.name },
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.background,
                                border = if (isSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(42.dp)
                                    .testTag("voice_lang_${option.shortLabel}")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = if (option == VoiceLocaleOption.TELUGU_IN) "తెలుగు" else option.label.replace("English ", "EN "),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (activeTab == 0) {
                item {
                    SaasCard {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Surface(
                                onClick = { toggleDictation() },
                                shape = CircleShape,
                                color = if (isListening) BrandRed else MaterialTheme.colorScheme.primaryContainer,
                                border = BorderStroke(
                                    width = if (isListening) 3.dp else 1.dp,
                                    color = BrandRed.copy(alpha = if (isListening) 0.4f else 0.25f)
                                ),
                                shadowElevation = if (isListening) 6.dp else 2.dp,
                                modifier = Modifier
                                    .size(78.dp)
                                    .testTag("voice_mic_button")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isListening) Icons.Outlined.Stop else Icons.Outlined.Mic,
                                        contentDescription = if (isListening) "Stop dictation" else "Start dictation",
                                        tint = if (isListening) Color.White else BrandRed,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }

                            Text(
                                text = if (isListening) {
                                    "Listening (${selectedLocale.label})… Tap to stop"
                                } else {
                                    "Tap mic to dictate in ${selectedLocale.label}"
                                },
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = if (isListening) BrandRed else MaterialTheme.colorScheme.onSurface
                            )

                            if (partialPreview.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = "Live: $partialPreview",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(10.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Read Aloud Controls
                item {
                    SaasCard {
                        Text(
                            text = "Playback Controls",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Speed", style = MaterialTheme.typography.labelMedium)
                            Text("${String.format("%.1f", speechRate)}x", style = MaterialTheme.typography.labelMedium, color = BrandRed)
                        }
                        Slider(
                            value = speechRate,
                            onValueChange = { speechRate = it },
                            valueRange = 0.6f..1.8f
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Pitch", style = MaterialTheme.typography.labelMedium)
                            Text("${String.format("%.1f", pitch)}x", style = MaterialTheme.typography.labelMedium, color = BrandRed)
                        }
                        Slider(
                            value = pitch,
                            onValueChange = { pitch = it },
                            valueRange = 0.7f..1.4f
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    if (speakingId == "voice_studio") {
                                        ttsController.stop()
                                    } else {
                                        if (transcript.isBlank()) {
                                            Toast.makeText(context, "Type or paste text below first", Toast.LENGTH_SHORT).show()
                                        } else {
                                            ttsController.speak(
                                                text = transcript,
                                                utteranceId = "voice_studio",
                                                preferredLocale = selectedLocale,
                                                speechRate = speechRate,
                                                pitch = pitch
                                            )
                                        }
                                    }
                                },
                                colors = if (speakingId == "voice_studio") {
                                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                                } else {
                                    ButtonDefaults.buttonColors()
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("voice_read_aloud_button")
                            ) {
                                Icon(
                                    imageVector = if (speakingId == "voice_studio") Icons.Outlined.Stop else Icons.Outlined.VolumeUp,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(if (speakingId == "voice_studio") "Stop Reading" else "Read Aloud")
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    selectedLocaleName = VoiceLocaleOption.TELUGU_IN.name
                                    transcript = "నమస్కారం! బాలు AI టూల్స్‌లో మీకు స్వాగతం. ఇది తెలుగు వాయిస్ రీడర్."
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("తెలుగు Sample", style = MaterialTheme.typography.labelMedium)
                            }
                            OutlinedButton(
                                onClick = {
                                    selectedLocaleName = VoiceLocaleOption.ENGLISH_IN.name
                                    transcript = "Welcome to Balu AI Tools. Your offline Telugu and English Voice Studio is ready."
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("English Sample", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            val displayError = errorMessage ?: ttsStatus
            if (!displayError.isNullOrBlank()) {
                item {
                    ErrorBanner(message = displayError)
                }
            }

            // Shared Transcript / Reader Text Card
            item {
                SaasCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (activeTab == 0) "Dictated Text" else "Text to Read Aloud",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                        )
                        if (transcript.isNotBlank()) {
                            Surface(
                                onClick = { transcript = "" },
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Transparent
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.padding(4.dp)
                                ) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Clear text",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Text(
                                        "Clear",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = transcript,
                        onValueChange = { transcript = it },
                        placeholder = { Text("Speak with the mic or type Telugu / English text here…") },
                        minLines = 5,
                        maxLines = 12,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_transcript_input")
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                if (transcript.isNotBlank()) {
                                    FileShareHelper.copyToClipboard(context, "Voice Text", transcript)
                                    Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = transcript.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Copy")
                        }
                        OutlinedButton(
                            onClick = {
                                if (transcript.isNotBlank()) {
                                    FileShareHelper.shareText(context, "Voice Studio Text", transcript)
                                }
                            },
                            enabled = transcript.isNotBlank(),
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
                                if (transcript.isNotBlank()) {
                                    onSaveToNotes("Voice Note: ${transcript.take(26)}", transcript, "Voice")
                                    Toast.makeText(context, "Saved to Private Notes", Toast.LENGTH_SHORT).show()
                                }
                            },
                            enabled = transcript.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.BookmarkAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Save Note")
                        }
                        Button(
                            onClick = {
                                if (transcript.isNotBlank()) {
                                    onSendToChat(transcript)
                                }
                            },
                            enabled = transcript.isNotBlank(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Ask AI")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VoiceSegmentChip(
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
