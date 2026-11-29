package com.example.features.tools

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.core.FileShareHelper
import com.example.core.SettingsDataStore
import com.example.core.ToolHandoffBus
import com.example.data.GeneratedImageRepository
import com.example.data.HistoryRepository
import com.example.domain.AppSettings
import com.example.network.BackgroundRemovalService
import com.example.network.ImageGenerationService
import com.example.network.ImageModelCheckResult
import com.example.network.ImageModelResolver
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ClaudeAnimatedImageReveal
import com.example.ui.components.ClaudeImagePreparingCard
import com.example.ui.components.ErrorBanner
import com.example.ui.components.ProviderSetupCard
import com.example.ui.components.SaasCard
import com.example.ui.components.SaasTopBar
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun AiImageGenScreen(
    settings: AppSettings,
    imageService: ImageGenerationService,
    historyRepository: HistoryRepository,
    generatedImageRepository: GeneratedImageRepository? = null,
    handoffBus: ToolHandoffBus? = null,
    onSelectImageModel: (String) -> Unit,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenGallery: (() -> Unit)? = null,
    onOpenInThumbnail: ((filePath: String, prompt: String) -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var prompt by rememberSaveable { mutableStateOf("") }
    var selectedStyle by rememberSaveable { mutableStateOf("Photorealistic") }
    var selectedAspect by rememberSaveable { mutableStateOf("1:1") }
    var modelInput by remember(settings.imageConfig.modelId) {
        mutableStateOf(
            ImageModelResolver.normalizeImageModelId(
                settings.imageConfig.modelId.ifBlank { SettingsDataStore.DEFAULT_IMAGE_MODEL_ID }
            )
        )
    }
    var availableImageModels by remember {
        mutableStateOf(ImageModelResolver.KNOWN_XKIRO_IMAGE_MODELS)
    }
    var isCheckingModel by remember { mutableStateOf(false) }
    var checkResult by remember { mutableStateOf<ImageModelCheckResult?>(null) }
    var isLoading by remember { mutableStateOf(false) }
    var generationStatus by remember { mutableStateOf("Generating…") }
    var generatedFile by remember { mutableStateOf<File?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val usingSharedXkiroKey = settings.imageConfig.apiKey.isNotBlank() &&
        settings.imageConfig.apiKey == settings.aiConfig.apiKey

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("ai_image_gen")
        val prefill = handoffBus?.consumeImageGenPrefill()
        if (prefill != null) {
            if (prefill.prompt.isNotBlank()) prompt = prefill.prompt
            prefill.style?.takeIf { it.isNotBlank() }?.let { selectedStyle = it }
            prefill.aspectRatio?.takeIf { it.isNotBlank() }?.let { selectedAspect = it }
        }
    }

    fun runCheckApiKeyAndModel() {
        val normalizedModel = ImageModelResolver.normalizeImageModelId(modelInput)
        if (normalizedModel != modelInput) {
            modelInput = normalizedModel
            onSelectImageModel(normalizedModel)
        }
        errorMessage = null
        checkResult = null
        isCheckingModel = true
        scope.launch {
            val effectiveConfig = settings.imageConfig.copy(modelId = normalizedModel)
            val result = imageService.checkApiKeyAndModel(effectiveConfig)
            isCheckingModel = false
            result.onSuccess { verified ->
                checkResult = verified
                availableImageModels = verified.imageModels
                if (verified.resolvedModelId.isNotBlank() && verified.resolvedModelId != modelInput) {
                    modelInput = verified.resolvedModelId
                    onSelectImageModel(verified.resolvedModelId)
                }
            }.onFailure { err ->
                errorMessage = err.message ?: "API key & model verification failed."
            }
        }
    }

    fun runGenerate() {
        if (prompt.isBlank()) {
            errorMessage = "Please enter an image prompt first."
            return
        }
        val activeModel = ImageModelResolver.normalizeImageModelId(modelInput)
        if (activeModel != modelInput || activeModel != settings.imageConfig.modelId) {
            modelInput = activeModel
            onSelectImageModel(activeModel)
        }
        errorMessage = null
        generationStatus = "Submitting to xKiro…"
        isLoading = true
        scope.launch {
            val effectiveConfig = settings.imageConfig.copy(modelId = activeModel)
            val result = imageService.generateImage(
                config = effectiveConfig,
                prompt = prompt,
                style = selectedStyle,
                aspectRatio = selectedAspect,
                onStatusUpdate = { status ->
                    scope.launch(Dispatchers.Main) {
                        generationStatus = status
                    }
                }
            )
            isLoading = false
            result.onSuccess { file ->
                generatedFile = file
                generatedImageRepository?.recordImage(
                    prompt = prompt,
                    style = selectedStyle,
                    aspectRatio = selectedAspect,
                    modelId = activeModel,
                    filePath = file.absolutePath,
                    sourceType = "sensenova"
                )
                historyRepository.recordHistory(
                    toolId = "ai_image_gen",
                    category = "AI Image",
                    title = "AI Image ($activeModel): ${prompt.take(36)}",
                    inputSummary = "$activeModel • $selectedStyle • $selectedAspect",
                    outputContent = "Model: $activeModel\nPrompt: $prompt\nSaved local gallery: ${file.name}"
                )
            }.onFailure { err ->
                errorMessage = err.message ?: "Failed to generate image."
            }
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "AI Image Generator",
                subtitle = "SenseNova U1.5 Lite • Same xKiro Provider",
                onNavigateBack = onNavigateBack,
                actions = {
                    if (onOpenGallery != null) {
                        IconButton(
                            onClick = onOpenGallery,
                            modifier = Modifier.testTag("image_gen_open_gallery_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Collections,
                                contentDescription = "Open AI Image Gallery",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("ai_image_gen_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!settings.imageConfig.isConfigured) {
                item {
                    ProviderSetupCard(
                        title = "xKiro API Key Required for SenseNova U1.5 Lite",
                        message = "Add your xKiro API key in Settings (Protected API Vault) or AI Studio Secrets as XKIRO_API_KEY. Image generation automatically shares your xKiro provider & encrypted key.",
                        onOpenSettings = onOpenSettings
                    )
                }
            }

            item {
                SaasCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        // Safe Provider & Hidden Key Status Row (Never reveals API key)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "xKiro Image Provider",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (usingSharedXkiroKey) {
                                        "Using shared xKiro endpoint & encrypted API key"
                                    } else if (settings.imageConfig.apiKey.isNotBlank()) {
                                        "Using custom encrypted Image API key"
                                    } else {
                                        "xKiro API key not configured yet"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = if (settings.imageConfig.apiKey.isNotBlank()) SuccessGreenSoft
                                else MaterialTheme.colorScheme.surfaceVariant
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = if (settings.imageConfig.apiKey.isNotBlank()) {
                                            Icons.Outlined.VerifiedUser
                                        } else {
                                            Icons.Outlined.Lock
                                        },
                                        contentDescription = null,
                                        tint = if (settings.imageConfig.apiKey.isNotBlank()) SuccessGreen
                                        else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = when {
                                            settings.imageConfig.usingBuildSecretKey -> "Build Secret"
                                            settings.imageConfig.apiKey.isNotBlank() -> "Key Ready"
                                            else -> "No Key"
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (settings.imageConfig.apiKey.isNotBlank()) SuccessGreen
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = modelInput,
                            onValueChange = {
                                modelInput = it
                                onSelectImageModel(it)
                            },
                            label = { Text("Image Model ID (xKiro)") },
                            placeholder = { Text(SettingsDataStore.DEFAULT_IMAGE_MODEL_ID) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("image_gen_model_input"),
                            shape = RoundedCornerShape(14.dp)
                        )

                        ChipSelectorRow(
                            options = availableImageModels,
                            selected = ImageModelResolver.normalizeImageModelId(modelInput),
                            onSelected = {
                                modelInput = it
                                onSelectImageModel(it)
                            }
                        )

                        OutlinedButton(
                            onClick = { runCheckApiKeyAndModel() },
                            enabled = !isCheckingModel && !isLoading && settings.imageConfig.apiKey.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("image_gen_verify_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            if (isCheckingModel) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Checking xKiro API Key & Model…")
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.VerifiedUser,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Check API Key & Model")
                            }
                        }

                        checkResult?.let { verified ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = SuccessGreenSoft,
                                border = BorderStroke(1.dp, SuccessGreen.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("image_gen_verified_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Verified",
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = verified.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        OutlinedTextField(
                            value = prompt,
                            onValueChange = { prompt = it },
                            label = { Text("Describe the image you want to create") },
                            placeholder = { Text("e.g., Minimalist SaaS workspace desk in warm morning sunlight…") },
                            minLines = 3,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("image_gen_prompt_input"),
                            shape = RoundedCornerShape(14.dp)
                        )
                        Text("Style", style = MaterialTheme.typography.labelLarge)
                        ChipSelectorRow(
                            options = listOf("Photorealistic", "Cinematic", "Digital Art", "3D Render", "Minimalist", "Illustration", "Default"),
                            selected = selectedStyle,
                            onSelected = { selectedStyle = it }
                        )
                        Text("Aspect Ratio", style = MaterialTheme.typography.labelLarge)
                        ChipSelectorRow(
                            options = listOf("1:1", "16:9", "9:16"),
                            selected = selectedAspect,
                            onSelected = { selectedAspect = it }
                        )
                        Button(
                            onClick = { runGenerate() },
                            enabled = !isLoading && !isCheckingModel && settings.imageConfig.isConfigured,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("image_gen_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            if (isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(generationStatus, maxLines = 1)
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Generate Image")
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    ErrorBanner(
                        message = errorMessage.orEmpty(),
                        onRetry = if (settings.imageConfig.isConfigured) ({ runGenerate() }) else null,
                        onOpenSettings = onOpenSettings
                    )
                }
            }

            if (isLoading) {
                item(key = "image_gen_preparing") {
                    ClaudeImagePreparingCard(
                        prompt = prompt,
                        aspectRatio = selectedAspect,
                        modelId = ImageModelResolver.normalizeImageModelId(modelInput),
                        statusText = generationStatus
                    )
                }
            }

            generatedFile?.let { file ->
                item(key = "image_gen_result_${file.name}") {
                    SaasCard {
                        Text("Generated Preview", style = MaterialTheme.typography.titleMedium)
                        Spacer(modifier = Modifier.height(10.dp))
                        ClaudeAnimatedImageReveal(
                            file = file,
                            contentDescription = "Generated AI image preview",
                            aspectRatio = when (selectedAspect) {
                                "16:9" -> 16f / 9f
                                "9:16" -> 9f / 16f
                                else -> 1f
                            },
                            contentScale = ContentScale.Fit
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    val saved = FileShareHelper.saveImageToGallery(
                                        context,
                                        file,
                                        "balu_ai_${System.currentTimeMillis()}.png",
                                        "image/png"
                                    )
                                    saved.onSuccess { path ->
                                        Toast.makeText(context, "Saved to $path", Toast.LENGTH_LONG).show()
                                    }.onFailure {
                                        Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Save")
                            }
                            OutlinedButton(
                                onClick = {
                                    FileShareHelper.shareFile(context, file, "image/png", "Share AI Image")
                                },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Share")
                            }
                            OutlinedButton(
                                onClick = { runGenerate() },
                                enabled = !isLoading,
                                shape = RoundedCornerShape(12.dp)
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Regenerate", modifier = Modifier.size(18.dp))
                            }
                        }
                        if (onOpenInThumbnail != null || onOpenGallery != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (onOpenInThumbnail != null) {
                                    OutlinedButton(
                                        onClick = { onOpenInThumbnail(file.absolutePath, prompt.take(40)) },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.DashboardCustomize, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Make Thumbnail", maxLines = 1)
                                    }
                                }
                                if (onOpenGallery != null) {
                                    OutlinedButton(
                                        onClick = onOpenGallery,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Rounded.Collections, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(5.dp))
                                        Text("Open Gallery", maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiBgRemoverScreen(
    settings: AppSettings,
    bgRemovalService: BackgroundRemovalService,
    historyRepository: HistoryRepository,
    onNavigateBack: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedUri by remember { mutableStateOf<Uri?>(null) }
    var resultFile by remember { mutableStateOf<File?>(null) }
    var showAfter by remember { mutableStateOf(true) }
    var isProcessing by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        historyRepository.recordRecentTool("ai_bg_remover")
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            selectedUri = uri
            resultFile = null
            errorMessage = null
        }
    }

    fun runRemoveBg() {
        val uri = selectedUri ?: return
        isProcessing = true
        errorMessage = null
        scope.launch {
            val tempInput = withContext(Dispatchers.IO) {
                runCatching {
                    val file = File(context.cacheDir, "bg_src_${System.currentTimeMillis()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().use { output -> input.copyTo(output) }
                    } ?: error("Unable to read selected image")
                    file
                }
            }
            tempInput.onFailure {
                isProcessing = false
                errorMessage = it.message ?: "Failed to read selected image."
                return@launch
            }
            val result = bgRemovalService.removeBackground(
                config = settings.bgRemovalConfig,
                sourceImageFile = tempInput.getOrThrow()
            )
            isProcessing = false
            result.onSuccess { out ->
                resultFile = out
                showAfter = true
            }.onFailure { err ->
                errorMessage = err.message ?: "Background removal failed."
            }
        }
    }

    Scaffold(
        topBar = {
            SaasTopBar(
                title = "AI Background Remover",
                subtitle = "Transparent PNG export via configured API",
                onNavigateBack = onNavigateBack
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding)
                .testTag("ai_bg_remover_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (!settings.bgRemovalConfig.isConfigured) {
                item {
                    ProviderSetupCard(
                        title = "Background Removal API Setup Required",
                        message = "Configure a real background-removal endpoint URL and API key (e.g., remove.bg compatible multipart endpoint) in Settings. Balu AI Tools never simulates fake background removal.",
                        onOpenSettings = onOpenSettings
                    )
                }
            }

            item {
                SaasCard {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("bg_pick_image_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(if (selectedUri == null) "Select Image (Photo Picker)" else "Change Image")
                        }

                        if (selectedUri != null) {
                            if (resultFile != null) {
                                ChipSelectorRow(
                                    options = listOf("After (Transparent PNG)", "Before (Original)"),
                                    selected = if (showAfter) "After (Transparent PNG)" else "Before (Original)",
                                    onSelected = { showAfter = it.startsWith("After") }
                                )
                            }

                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(14.dp))
                            ) {
                                CheckerboardBackground(modifier = Modifier.fillMaxSize())
                                AsyncImage(
                                    model = if (resultFile != null && showAfter) resultFile else selectedUri,
                                    contentDescription = "Background removal preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }

                            Button(
                                onClick = { runRemoveBg() },
                                enabled = !isProcessing && settings.bgRemovalConfig.isConfigured,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("bg_remove_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                if (isProcessing) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Removing Background…")
                                } else {
                                    Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Remove Background")
                                }
                            }
                        }
                    }
                }
            }

            if (!errorMessage.isNullOrBlank()) {
                item {
                    ErrorBanner(
                        message = errorMessage.orEmpty(),
                        onOpenSettings = onOpenSettings
                    )
                }
            }

            resultFile?.let { file ->
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val saved = FileShareHelper.saveImageToGallery(
                                    context,
                                    file,
                                    "balu_nobg_${System.currentTimeMillis()}.png",
                                    "image/png"
                                )
                                saved.onSuccess { path ->
                                    Toast.makeText(context, "Saved transparent PNG to $path", Toast.LENGTH_LONG).show()
                                }.onFailure {
                                    Toast.makeText(context, "Save failed: ${it.message}", Toast.LENGTH_SHORT).show()
                                }
                            },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Save PNG")
                        }
                        OutlinedButton(
                            onClick = {
                                FileShareHelper.shareFile(context, file, "image/png", "Share Transparent PNG")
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

@Composable
fun CheckerboardBackground(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val tileSize = 24f
        val light = Color(0xFFF1F5F9)
        val dark = Color(0xFFCBD5E1)
        var y = 0f
        var row = 0
        while (y < size.height) {
            var x = 0f
            var col = 0
            while (x < size.width) {
                drawRect(
                    color = if ((row + col) % 2 == 0) light else dark,
                    topLeft = Offset(x, y),
                    size = Size(tileSize, tileSize)
                )
                x += tileSize
                col++
            }
            y += tileSize
            row++
        }
    }
}
