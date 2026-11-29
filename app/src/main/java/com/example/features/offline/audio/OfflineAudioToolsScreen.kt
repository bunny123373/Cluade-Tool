package com.example.features.offline.audio

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.core.FileShareHelper
import com.example.data.HistoryRepository
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

@Composable
fun OfflineAudioToolsScreen(
    initialTab: Int = 0,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val tabs = listOf("MP3 Player", "Cutter & Convert", "Metadata")
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, tabs.lastIndex)) }

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var metadata by remember { mutableStateOf<AudioMetadataReport?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(0L) }

    // Trim & Convert states
    var trimRange by remember { mutableStateOf(0f..1f) }
    var exportFormat by remember { mutableStateOf("WAV (All Formats)") }
    var isProcessing by remember { mutableStateOf(false) }
    var exportedFile by remember { mutableStateOf<File?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val exoPlayer = remember {
        ExoPlayer.Builder(context).build()
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onPlaybackStateChanged(state: Int) {
                val dur = exoPlayer.duration
                if (dur > 0) durationMs = dur
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(isPlaying, selectedUri) {
        while (selectedUri != null) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            val dur = exoPlayer.duration
            if (dur > 0) durationMs = dur
            delay(300L)
        }
    }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("offline_audio_player")
    }

    val audioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            exportedFile = null
            errorMessage = null
            exoPlayer.setMediaItem(MediaItem.fromUri(uri))
            exoPlayer.prepare()
            scope.launch {
                OfflineAudioProcessor.extractMetadata(context, uri).onSuccess { report ->
                    metadata = report
                    if (report.durationMs > 0) {
                        durationMs = report.durationMs
                        trimRange = 0f..1f
                    }
                }.onFailure {
                    errorMessage = it.message ?: "Failed to inspect audio file."
                }
            }
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "Offline Audio Studio",
                subtitle = "Media3 Player • Cutter • WAV/M4A • Metadata",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("offline_audio_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ChipSelectorRow(
                    options = tabs,
                    selected = tabs[selectedTab],
                    onSelected = { selectedTab = tabs.indexOf(it) }
                )
            }

            item {
                SaasCard {
                    OutlinedButton(
                        onClick = { audioPicker.launch(arrayOf("audio/*")) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("audio_pick_file_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = metadata?.displayName ?: "Select Audio File (MP3, M4A, WAV, OGG)",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (selectedUri != null) {
                when (selectedTab) {
                    0 -> {
                        // Media3 MP3 / Audio Player
                        item {
                            SaasCard {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = metadata?.title ?: "Audio Track",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = metadata?.artist ?: "Local Device Audio",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(14.dp))
                                    val safeDur = durationMs.coerceAtLeast(1L)
                                    Slider(
                                        value = (currentPosMs.toFloat() / safeDur).coerceIn(0f, 1f),
                                        onValueChange = { fraction ->
                                            val seekMs = (fraction * safeDur).toLong()
                                            currentPosMs = seekMs
                                            exoPlayer.seekTo(seekMs)
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            OfflineAudioProcessor.formatDuration(currentPosMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            OfflineAudioProcessor.formatDuration(durationMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(12.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = {
                                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Replay10, contentDescription = "Rewind 10s", modifier = Modifier.size(28.dp))
                                        }
                                        Surface(
                                            onClick = {
                                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                            },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .size(56.dp)
                                                .testTag("audio_play_pause_button")
                                        ) {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlaying) "Pause" else "Play",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(14.dp)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(safeDur))
                                            }
                                        ) {
                                            Icon(Icons.Rounded.Forward10, contentDescription = "Forward 10s", modifier = Modifier.size(28.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }

                    1 -> {
                        // Audio Cutter, Trimmer & Supported Format Conversion
                        item {
                            val totalMs = durationMs.coerceAtLeast(1000L)
                            val startMs = (trimRange.start * totalMs).toLong()
                            val endMs = (trimRange.endInclusive * totalMs).toLong()
                            SaasCard {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Select Trim Range", style = MaterialTheme.typography.titleMedium)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            "Start: ${OfflineAudioProcessor.formatDuration(startMs)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            "End: ${OfflineAudioProcessor.formatDuration(endMs)}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    RangeSlider(
                                        value = trimRange,
                                        onValueChange = { trimRange = it },
                                        valueRange = 0f..1f
                                    )
                                    Text("Supported Offline Output Format", style = MaterialTheme.typography.labelLarge)
                                    ChipSelectorRow(
                                        options = listOf("WAV (All Formats)", "M4A (Lossless AAC Trim)"),
                                        selected = exportFormat,
                                        onSelected = { exportFormat = it }
                                    )
                                    Text(
                                        text = "Note: Only genuinely supported on-device codecs are shown (16-bit PCM WAV for all decodable audio; lossless M4A muxing for AAC/M4A files).",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Button(
                                        onClick = {
                                            isProcessing = true
                                            errorMessage = null
                                            exportedFile = null
                                            scope.launch {
                                                val res = if (exportFormat.startsWith("M4A")) {
                                                    OfflineAudioProcessor.trimToM4aLossless(context, selectedUri!!, startMs, endMs)
                                                } else {
                                                    OfflineAudioProcessor.trimAndConvertToWav(context, selectedUri!!, startMs, endMs)
                                                }
                                                isProcessing = false
                                                res.onSuccess { file ->
                                                    exportedFile = file
                                                    Toast.makeText(context, "Audio exported offline!", Toast.LENGTH_SHORT).show()
                                                }.onFailure { err ->
                                                    errorMessage = err.message ?: "Audio export failed."
                                                }
                                            }
                                        },
                                        enabled = !isProcessing && endMs > startMs + 250L,
                                        modifier = Modifier.fillMaxWidth().height(48.dp),
                                        shape = RoundedCornerShape(14.dp)
                                    ) {
                                        if (isProcessing) {
                                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Processing Audio…")
                                        } else {
                                            Icon(Icons.Rounded.ContentCut, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text("Trim & Export")
                                        }
                                    }
                                }
                            }
                        }

                        exportedFile?.let { file ->
                            item {
                                val mime = if (file.extension == "m4a") "audio/mp4" else "audio/wav"
                                SaasCard {
                                    Text("Exported Audio Ready", style = MaterialTheme.typography.titleMedium)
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
                                                FileShareHelper.saveDocumentToDownloads(context, file, file.name, mime)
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
                                                FileShareHelper.shareFile(context, file, mime, "Share Audio")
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

                    2 -> {
                        // Audio Metadata Viewer
                        metadata?.let { meta ->
                            item {
                                SaasCard {
                                    Text("Audio Metadata Inspector", style = MaterialTheme.typography.titleMedium)
                                    Spacer(modifier = Modifier.height(10.dp))
                                    MetaRow("File", meta.displayName)
                                    MetaRow("Title", meta.title)
                                    MetaRow("Artist", meta.artist)
                                    MetaRow("Album", meta.album)
                                    MetaRow("Genre", meta.genre)
                                    MetaRow("Year", meta.year)
                                    MetaRow("Duration", OfflineAudioProcessor.formatDuration(meta.durationMs))
                                    MetaRow("Bitrate", if (meta.bitrateBps > 0) "${meta.bitrateBps / 1000} kbps" else "—")
                                    MetaRow("Sample Rate", if (meta.sampleRateHz > 0) "${meta.sampleRateHz} Hz" else "—")
                                    MetaRow("MIME Type", meta.mimeType)
                                    MetaRow("File Size", FileShareHelper.formatFileSize(meta.fileSizeBytes))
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
private fun MetaRow(label: String, value: String) {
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
