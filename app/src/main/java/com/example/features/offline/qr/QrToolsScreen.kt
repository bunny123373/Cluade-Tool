package com.example.features.offline.qr

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.core.FileShareHelper
import com.example.data.HistoryRepository
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@Composable
fun QrToolsScreen(
    initialTab: Int = 0,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current
    val tabs = listOf("QR Generator", "QR Scanner")
    var selectedTab by remember { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    // Generator state
    var qrMode by remember { mutableStateOf("Text") }
    var textOrUrl by remember { mutableStateOf("") }
    var wifiSsid by remember { mutableStateOf("") }
    var wifiPass by remember { mutableStateOf("") }
    var wifiSecurity by remember { mutableStateOf("WPA/WPA2") }
    var generatedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var genError by remember { mutableStateOf<String?>(null) }

    // Scanner state (Camera permission requested ONLY when scanning!)
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var scannerActive by remember { mutableStateOf(false) }
    var scannedResult by remember { mutableStateOf<String?>(null) }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasCameraPermission = granted
        if (granted) {
            scannerActive = true
        } else {
            Toast.makeText(context, "Camera permission is required only for QR scanning.", Toast.LENGTH_LONG).show()
        }
    }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool(if (initialTab == 1) "offline_qr_scanner" else "offline_qr_generator")
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "QR Code Tools",
                subtitle = "Text • URL • Wi-Fi Generator & Camera Scanner",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("offline_qr_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                ChipSelectorRow(
                    options = tabs,
                    selected = tabs[selectedTab],
                    onSelected = {
                        selectedTab = tabs.indexOf(it)
                        if (selectedTab == 0) scannerActive = false
                    }
                )
            }

            if (selectedTab == 0) {
                item {
                    SaasCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("QR Content Type", style = MaterialTheme.typography.labelLarge)
                            ChipSelectorRow(
                                options = listOf("Text", "URL", "Wi-Fi"),
                                selected = qrMode,
                                onSelected = {
                                    qrMode = it
                                    genError = null
                                }
                            )

                            if (qrMode == "Wi-Fi") {
                                OutlinedTextField(
                                    value = wifiSsid,
                                    onValueChange = { wifiSsid = it },
                                    label = { Text("Wi-Fi Network Name (SSID)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("qr_wifi_ssid_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                ChipSelectorRow(
                                    options = listOf("WPA/WPA2", "WEP", "Open"),
                                    selected = wifiSecurity,
                                    onSelected = { wifiSecurity = it }
                                )
                                if (wifiSecurity != "Open") {
                                    OutlinedTextField(
                                        value = wifiPass,
                                        onValueChange = { wifiPass = it },
                                        label = { Text("Wi-Fi Password") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                }
                            } else {
                                OutlinedTextField(
                                    value = textOrUrl,
                                    onValueChange = { textOrUrl = it },
                                    label = { Text(if (qrMode == "URL") "Website URL (https://…)" else "Text Content") },
                                    minLines = 2,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("qr_text_input"),
                                    shape = RoundedCornerShape(14.dp)
                                )
                            }

                            Button(
                                onClick = {
                                    val payload = if (qrMode == "Wi-Fi") {
                                        if (wifiSsid.isBlank()) "" else QrCodeHelper.buildWifiPayload(wifiSsid, wifiPass, wifiSecurity)
                                    } else {
                                        textOrUrl.trim()
                                    }
                                    QrCodeHelper.generateQrBitmap(payload).onSuccess { bmp ->
                                        generatedBitmap = bmp
                                        genError = null
                                    }.onFailure { err ->
                                        genError = err.message
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("qr_generate_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Rounded.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate QR Code")
                            }
                        }
                    }
                }

                if (!genError.isNullOrBlank()) {
                    item { ErrorBanner(message = genError.orEmpty()) }
                }

                generatedBitmap?.let { bmp ->
                    item {
                        SaasCard {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .padding(16.dp)
                                ) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Generated QR code",
                                        modifier = Modifier.size(220.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            val file = QrCodeHelper.saveQrBitmapToCache(context, bmp)
                                            FileShareHelper.saveImageToGallery(
                                                context, file, file.name, "image/png"
                                            ).onSuccess { loc ->
                                                Toast.makeText(context, "Saved QR to $loc", Toast.LENGTH_LONG).show()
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
                                            val file = QrCodeHelper.saveQrBitmapToCache(context, bmp)
                                            FileShareHelper.shareFile(context, file, "image/png", "Share QR Code")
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
            } else {
                // QR Scanner Tab
                item {
                    SaasCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("On-Device QR Code Scanner", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Camera access is only requested when you activate the scanner. Scanning runs 100% locally via ML Kit.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (!scannerActive) {
                                Button(
                                    onClick = {
                                        scannedResult = null
                                        if (hasCameraPermission) {
                                            scannerActive = true
                                        } else {
                                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                                        }
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("qr_start_scanner_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Start Camera Scanner")
                                }
                            } else {
                                CameraQrPreview(
                                    onQrDetected = { raw ->
                                        scannedResult = raw
                                        scannerActive = false
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(280.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                )
                                OutlinedButton(
                                    onClick = { scannerActive = false },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Stop Camera")
                                }
                            }
                        }
                    }
                }

                scannedResult?.let { value ->
                    item {
                        SaasCard {
                            Text("Scanned QR Content", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(value, style = MaterialTheme.typography.bodyMedium)
                            Spacer(modifier = Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = {
                                        FileShareHelper.copyToClipboard(context, "Scanned QR", value)
                                        Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Copy")
                                }
                                OutlinedButton(
                                    onClick = {
                                        FileShareHelper.shareText(context, "Scanned QR Code", value)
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
    }
}

@OptIn(ExperimentalGetImage::class)
@Composable
private fun CameraQrPreview(
    onQrDetected: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val executor = remember { Executors.newSingleThreadExecutor() }
    val scanner = remember { BarcodeScanning.getClient() }
    var detected by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                ProcessCameraProvider.getInstance(context).get().unbindAll()
            }
            scanner.close()
            executor.shutdown()
        }
    }

    AndroidView(
        factory = { ctx ->
            val previewView = PreviewView(ctx)
            val providerFuture = ProcessCameraProvider.getInstance(ctx)
            providerFuture.addListener({
                val provider = providerFuture.get()
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val analysis = ImageAnalysis.Builder()
                    .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                    .build()
                    .also { imageAnalysis ->
                        imageAnalysis.setAnalyzer(executor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage != null && !detected) {
                                val input = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees
                                )
                                scanner.process(input)
                                    .addOnSuccessListener { barcodes ->
                                        val firstVal = barcodes.firstOrNull()?.rawValue
                                        if (!firstVal.isNullOrBlank() && !detected) {
                                            detected = true
                                            onQrDetected(firstVal)
                                        }
                                    }
                                    .addOnCompleteListener { imageProxy.close() }
                            } else {
                                imageProxy.close()
                            }
                        }
                    }
                runCatching {
                    provider.unbindAll()
                    provider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis
                    )
                }
            }, ContextCompat.getMainExecutor(ctx))
            previewView
        },
        modifier = modifier
    )
}
