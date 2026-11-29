package com.example.features.settings

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.CloudSync
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.KeyOff
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.LockOpen
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.ScreenshotMonitor
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
import com.example.core.LocalAppCopy
import com.example.core.NetworkUtils
import com.example.core.OutputLanguage
import com.example.core.UiLanguage
import com.example.core.SettingsDataStore
import com.example.data.ChatRepository
import com.example.data.HistoryRepository
import com.example.data.SettingsRepository
import com.example.domain.ImageProviderConfig
import com.example.network.ImageGenerationService
import com.example.network.ImageModelResolver
import com.example.network.XKiroAiService
import com.example.navigation.ClaudeSidebarMenuButton
import com.example.ui.components.ChipSelectorRow
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PremiumToolIconBadge
import com.example.ui.components.SaasBrandMonogram
import com.example.ui.components.SaasCard
import com.example.ui.theme.BrandRed
import com.example.ui.theme.SuccessGreen
import com.example.ui.theme.SuccessGreenSoft
import kotlinx.coroutines.launch

@Composable
fun SettingsScreen(
    settingsRepository: SettingsRepository,
    aiService: XKiroAiService,
    imageService: ImageGenerationService? = null,
    chatRepository: ChatRepository? = null,
    historyRepository: HistoryRepository? = null,
    onOpenBackup: (() -> Unit)? = null,
    onOpenMemory: (() -> Unit)? = null,
    memoryCount: Int = 0,
    onOpenWhatsNew: (() -> Unit)? = null,
    onOpenSidebar: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val copy = LocalAppCopy.current
    val scope = rememberCoroutineScope()

    val settings by settingsRepository.settings.collectAsStateWithLifecycle(
        initialValue = com.example.domain.AppSettings()
    )
    val cachedModels by settingsRepository.cachedModels.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )

    // Protected API Vault stays collapsed by default so provider details are never exposed publicly
    var vaultExpanded by remember { mutableStateOf(false) }

    // Write-only API key inputs: stored secrets are NEVER loaded back into UI fields or revealed
    var xkiroBaseUrl by remember { mutableStateOf(settings.aiConfig.baseUrl) }
    var newXkiroApiKey by remember { mutableStateOf("") }
    var xkiroModelId by remember { mutableStateOf(settings.aiConfig.modelId) }
    var fetchingModels by remember { mutableStateOf(false) }
    var fetchModelsError by remember { mutableStateOf<String?>(null) }

    var imageBaseUrl by remember { mutableStateOf(settings.imageConfig.baseUrl) }
    var newImageApiKey by remember { mutableStateOf("") }
    var imageModelId by remember { mutableStateOf(settings.imageConfig.modelId) }
    var checkingImageModel by remember { mutableStateOf(false) }
    var imageCheckMessage by remember { mutableStateOf<String?>(null) }
    var imageCheckError by remember { mutableStateOf<String?>(null) }

    var bgEndpoint by remember { mutableStateOf(settings.bgRemovalConfig.endpointUrl) }
    var newBgApiKey by remember { mutableStateOf("") }
    var bgAuthHeader by remember { mutableStateOf(settings.bgRemovalConfig.authHeaderName) }
    var bgUseBearer by remember { mutableStateOf(settings.bgRemovalConfig.useBearerPrefix) }

    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showWipeKeysConfirm by remember { mutableStateOf(false) }
    var showClearHistoryConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(settings) {
        if (xkiroBaseUrl != settings.aiConfig.baseUrl && settings.aiConfig.baseUrl.isNotBlank()) {
            xkiroBaseUrl = settings.aiConfig.baseUrl
        }
        if (xkiroModelId.isEmpty() && settings.aiConfig.modelId.isNotEmpty()) {
            xkiroModelId = settings.aiConfig.modelId
        }
        if (imageBaseUrl.isEmpty() && settings.imageConfig.baseUrl.isNotEmpty()) {
            imageBaseUrl = settings.imageConfig.baseUrl
        }
        if (imageModelId.isEmpty() && settings.imageConfig.modelId.isNotEmpty()) {
            imageModelId = settings.imageConfig.modelId
        }
        if (bgEndpoint.isEmpty() && settings.bgRemovalConfig.endpointUrl.isNotEmpty()) {
            bgEndpoint = settings.bgRemovalConfig.endpointUrl
        }
        bgAuthHeader = settings.bgRemovalConfig.authHeaderName
        bgUseBearer = settings.bgRemovalConfig.useBearerPrefix
    }

    val hasXkiroKey = settings.aiConfig.apiKey.isNotBlank()
    val hasImageKey = settings.imageConfig.apiKey.isNotBlank()
    val hasBgKey = settings.bgRemovalConfig.apiKey.isNotBlank()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("settings_screen_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Header
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (onOpenSidebar != null) {
                    ClaudeSidebarMenuButton(onClick = onOpenSidebar)
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = copy.navSettings,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Privacy controls, encrypted API vault, language, and theme",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        // 1. Privacy & Security Controls Card (Top Priority)
        item {
            SaasCard(modifier = Modifier.testTag("settings_privacy_card")) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        PremiumToolIconBadge(
                            icon = Icons.Outlined.Security,
                            accentColor = BrandRed,
                            contentDescription = "Privacy & Security",
                            size = 42.dp,
                            iconSize = 21.dp,
                            cornerRadius = 12.dp
                        )
                        Column {
                            Text(
                                text = "Privacy & Security",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                            Text(
                                text = "Local-first • Zero accounts • Keys never displayed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // Screen Privacy Shield (Optional FLAG_SECURE)
                    PrivacyToggleRow(
                        icon = Icons.Outlined.ScreenshotMonitor,
                        title = "Block Screenshots & Screen Capture",
                        subtitle = "Optional FLAG_SECURE mode for physical phones (blacks out mirrored/streaming screens)",
                        checked = settings.privacyScreenShield,
                        onCheckedChange = { enabled ->
                            scope.launch { settingsRepository.setPrivacyScreenShield(enabled) }
                        },
                        testTag = "settings_privacy_screen_shield_switch"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))

                    // Private Mode (Pause Local History)
                    PrivacyToggleRow(
                        icon = Icons.Outlined.VisibilityOff,
                        title = "Private Mode (Pause History)",
                        subtitle = "Stop saving new tool outputs and recently used items locally",
                        checked = settings.privateModeNoHistory,
                        onCheckedChange = { enabled ->
                            scope.launch { settingsRepository.setPrivateModeNoHistory(enabled) }
                        },
                        testTag = "settings_private_mode_switch"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))

                    // Persistent AI Memory Toggle
                    PrivacyToggleRow(
                        icon = Icons.Outlined.Psychology,
                        title = "AI Memory (Remember Across Chats)",
                        subtitle = "Automatically recall saved facts, preferences & recent context in new conversations",
                        checked = settings.aiMemoryEnabled,
                        onCheckedChange = { enabled ->
                            scope.launch { settingsRepository.setAiMemoryEnabled(enabled) }
                        },
                        testTag = "settings_ai_memory_switch"
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))

                    // Quick Privacy Maintenance Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                clearDeviceClipboard(context)
                                Toast.makeText(context, "Clipboard cleared", Toast.LENGTH_SHORT).show()
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_clear_clipboard_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CleaningServices,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Clear Clipboard", style = MaterialTheme.typography.labelMedium)
                        }

                        if (chatRepository != null || historyRepository != null) {
                            OutlinedButton(
                                onClick = { showClearHistoryConfirm = true },
                                shape = RoundedCornerShape(12.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.error
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_wipe_history_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteForever,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Erase History", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (onOpenBackup != null) {
                        OutlinedButton(
                            onClick = onOpenBackup,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_open_backup_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Backup,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Local Backup & Export (.json / .md)", style = MaterialTheme.typography.labelLarge)
                        }
                    }

                    OutlinedButton(
                        onClick = { showWipeKeysConfirm = true },
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                        colors = ButtonDefaults.outlinedButtonColors(
                            contentColor = MaterialTheme.colorScheme.error
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_wipe_keys_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.KeyOff,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Wipe All Stored API Keys", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        // 2. Protected API Key Vault (Collapsed by Default, Write-Only Keys — NEVER Shown Publicly)
        item {
            SaasCard(modifier = Modifier.testTag("settings_api_vault_card")) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            PremiumToolIconBadge(
                                icon = if (vaultExpanded) Icons.Outlined.LockOpen else Icons.Outlined.Lock,
                                accentColor = BrandRed,
                                contentDescription = "Protected API Vault",
                                size = 42.dp,
                                iconSize = 21.dp,
                                cornerRadius = 12.dp
                            )
                            Column {
                                Text(
                                    text = "Protected API Vault",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "AES-256-GCM Keystore • Keys are write-only & hidden",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    // Compact Safe Status Summary (Zero Secrets Displayed)
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        VaultKeyStatusRow(
                            label = "xKiro AI Chat & Text",
                            isConfigured = hasXkiroKey,
                            usingBuildSecret = settings.aiConfig.usingBuildSecretKey,
                            detail = if (settings.aiConfig.modelId.isNotBlank()) settings.aiConfig.modelId else null
                        )
                        VaultKeyStatusRow(
                            label = "AI Image Generator",
                            isConfigured = hasImageKey,
                            usingBuildSecret = settings.imageConfig.usingBuildSecretKey,
                            detail = settings.imageConfig.modelId.ifBlank { SettingsDataStore.DEFAULT_IMAGE_MODEL_ID }
                        )
                        VaultKeyStatusRow(
                            label = "Background Remover",
                            isConfigured = hasBgKey,
                            usingBuildSecret = false,
                            detail = null
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            vaultExpanded = !vaultExpanded
                            if (!vaultExpanded) {
                                // Clear any unsaved key text from memory immediately when locking vault
                                newXkiroApiKey = ""
                                newImageApiKey = ""
                                newBgApiKey = ""
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_toggle_api_vault_button")
                    ) {
                        Icon(
                            imageVector = if (vaultExpanded) Icons.Outlined.Lock else Icons.Outlined.LockOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (vaultExpanded) "Hide & Lock API Settings" else "Manage Provider Settings",
                            style = MaterialTheme.typography.labelLarge
                        )
                    }

                    AnimatedVisibility(visible = vaultExpanded) {
                        Column(
                            modifier = Modifier.padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            // A. xKiro AI Provider
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "xKiro AI Provider",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    EncryptedBadge(active = hasXkiroKey)
                                }

                                OutlinedTextField(
                                    value = xkiroBaseUrl,
                                    onValueChange = { xkiroBaseUrl = it },
                                    label = { Text("API Base URL") },
                                    placeholder = { Text("https://api.xkiro.com/v1") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_xkiro_base_url"),
                                    shape = RoundedCornerShape(14.dp)
                                )

                                OutlinedTextField(
                                    value = newXkiroApiKey,
                                    onValueChange = { newXkiroApiKey = it },
                                    label = {
                                        Text(
                                            if (hasXkiroKey) "Replace API Key (leave blank to keep hidden key)"
                                            else "Enter Bearer API Key (hidden)"
                                        )
                                    },
                                    placeholder = { Text("••••••••••••••••") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        autoCorrectEnabled = false
                                    ),
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Outlined.Lock,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_xkiro_api_key"),
                                    shape = RoundedCornerShape(14.dp)
                                )

                                OutlinedTextField(
                                    value = xkiroModelId,
                                    onValueChange = { xkiroModelId = it },
                                    label = { Text("Model ID") },
                                    placeholder = { Text("Fetch models below or enter Model ID") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("settings_xkiro_model_id"),
                                    shape = RoundedCornerShape(14.dp)
                                )

                                if (cachedModels.isNotEmpty()) {
                                    Text("Fetched Provider Models", style = MaterialTheme.typography.labelMedium)
                                    ChipSelectorRow(
                                        options = cachedModels.take(12),
                                        selected = xkiroModelId,
                                        onSelected = { xkiroModelId = it }
                                    )
                                }

                                if (!fetchModelsError.isNullOrBlank()) {
                                    ErrorBanner(message = fetchModelsError.orEmpty())
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = {
                                            fetchingModels = true
                                            fetchModelsError = null
                                            val keyToUse = newXkiroApiKey.trim().ifBlank { settings.aiConfig.apiKey }
                                            scope.launch {
                                                val res = aiService.fetchModels(xkiroBaseUrl, keyToUse)
                                                fetchingModels = false
                                                res.onSuccess { list ->
                                                    settingsRepository.saveCachedModels(list)
                                                    if (xkiroModelId.isBlank() && list.isNotEmpty()) {
                                                        xkiroModelId = list.firstOrNull {
                                                            it.contains("free", ignoreCase = true)
                                                        } ?: list.first()
                                                    }
                                                    Toast.makeText(context, "Loaded ${list.size} model(s)", Toast.LENGTH_SHORT).show()
                                                }.onFailure { err ->
                                                    fetchModelsError = err.message
                                                }
                                            }
                                        },
                                        enabled = !fetchingModels,
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        if (fetchingModels) {
                                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                        } else {
                                            Icon(Icons.Outlined.CloudSync, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text("Fetch Models")
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            val urlCheck = NetworkUtils.validateSecureApiUrl(xkiroBaseUrl)
                                            if (urlCheck.isFailure) {
                                                fetchModelsError = urlCheck.exceptionOrNull()?.message
                                                return@Button
                                            }
                                            fetchModelsError = null
                                            val keyInput = newXkiroApiKey
                                            scope.launch {
                                                settingsRepository.saveAiConfig(xkiroBaseUrl, keyInput, xkiroModelId)
                                                newXkiroApiKey = ""
                                                Toast.makeText(context, "xKiro config saved securely", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("settings_save_xkiro_button"),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save")
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            // B. AI Image Generation Provider
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "AI Image Provider (xKiro)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    EncryptedBadge(active = hasImageKey)
                                }
                                Text(
                                    text = "Shares your xKiro Base URL & encrypted API key automatically. Default model: sensenova/sensenova-u1.5-lite (SenseNova U1.5 Lite).",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                OutlinedTextField(
                                    value = imageBaseUrl,
                                    onValueChange = { imageBaseUrl = it },
                                    label = { Text("Image API Base URL (optional override)") },
                                    placeholder = { Text(SettingsDataStore.DEFAULT_XKIRO_BASE_URL) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = newImageApiKey,
                                    onValueChange = { newImageApiKey = it },
                                    label = { Text("Optional Separate Image Key (blank = use xKiro key)") },
                                    placeholder = { Text("••••••••••••••••") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        autoCorrectEnabled = false
                                    ),
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = imageModelId,
                                    onValueChange = { imageModelId = it },
                                    label = { Text("Image Model ID") },
                                    placeholder = { Text(SettingsDataStore.DEFAULT_IMAGE_MODEL_ID) },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                ChipSelectorRow(
                                    options = ImageModelResolver.KNOWN_XKIRO_IMAGE_MODELS,
                                    selected = ImageModelResolver.normalizeImageModelId(imageModelId),
                                    onSelected = { imageModelId = it }
                                )
                                if (!imageCheckMessage.isNullOrBlank()) {
                                    Text(
                                        text = imageCheckMessage.orEmpty(),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SuccessGreen
                                    )
                                }
                                if (!imageCheckError.isNullOrBlank()) {
                                    ErrorBanner(message = imageCheckError.orEmpty())
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (imageService != null) {
                                        OutlinedButton(
                                            onClick = {
                                                checkingImageModel = true
                                                imageCheckMessage = null
                                                imageCheckError = null
                                                val keyToTest = newImageApiKey.trim()
                                                    .ifBlank { newXkiroApiKey.trim() }
                                                    .ifBlank { settings.imageConfig.apiKey }
                                                val urlToTest = imageBaseUrl.trim()
                                                    .ifBlank { xkiroBaseUrl.trim() }
                                                    .ifBlank { SettingsDataStore.DEFAULT_XKIRO_BASE_URL }
                                                val normalized = ImageModelResolver.normalizeImageModelId(imageModelId)
                                                imageModelId = normalized
                                                scope.launch {
                                                    val res = imageService.checkApiKeyAndModel(
                                                        ImageProviderConfig(
                                                            baseUrl = urlToTest,
                                                            apiKey = keyToTest,
                                                            modelId = normalized
                                                        )
                                                    )
                                                    checkingImageModel = false
                                                    res.onSuccess { checked ->
                                                        imageModelId = checked.resolvedModelId
                                                        imageCheckMessage = checked.message
                                                    }.onFailure { err ->
                                                        imageCheckError = err.message
                                                    }
                                                }
                                            },
                                            enabled = !checkingImageModel,
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("settings_verify_image_model_button"),
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            if (checkingImageModel) {
                                                CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Outlined.VerifiedUser, contentDescription = null, modifier = Modifier.size(16.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Check Model")
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (imageBaseUrl.isNotBlank()) {
                                                val check = NetworkUtils.validateSecureApiUrl(imageBaseUrl)
                                                if (check.isFailure) {
                                                    Toast.makeText(context, check.exceptionOrNull()?.message, Toast.LENGTH_LONG).show()
                                                    return@Button
                                                }
                                            }
                                            val keyInput = newImageApiKey
                                            val normalizedModel = ImageModelResolver.normalizeImageModelId(imageModelId)
                                            imageModelId = normalizedModel
                                            scope.launch {
                                                settingsRepository.saveImageConfig(imageBaseUrl, keyInput, normalizedModel)
                                                newImageApiKey = ""
                                                Toast.makeText(context, "Image provider saved securely", Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    ) {
                                        Icon(Icons.Outlined.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save")
                                    }
                                }
                            }

                            HorizontalDivider(color = MaterialTheme.colorScheme.outline)

                            // C. Background Removal Provider
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Background Removal Provider",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                                    )
                                    EncryptedBadge(active = hasBgKey)
                                }
                                OutlinedTextField(
                                    value = bgEndpoint,
                                    onValueChange = { bgEndpoint = it },
                                    label = { Text("Endpoint URL") },
                                    placeholder = { Text("https://api.remove.bg/v1.0/removebg") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = newBgApiKey,
                                    onValueChange = { newBgApiKey = it },
                                    label = {
                                        Text(
                                            if (hasBgKey) "Replace API Key (leave blank to keep hidden key)"
                                            else "Enter API Key (write-only, hidden)"
                                        )
                                    },
                                    placeholder = { Text("••••••••••••••••") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(
                                        keyboardType = KeyboardType.Password,
                                        autoCorrectEnabled = false
                                    ),
                                    leadingIcon = {
                                        Icon(Icons.Outlined.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                OutlinedTextField(
                                    value = bgAuthHeader,
                                    onValueChange = { bgAuthHeader = it },
                                    label = { Text("Auth Header Name") },
                                    placeholder = { Text("X-Api-Key or Authorization") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("Prefix Key with 'Bearer '", style = MaterialTheme.typography.bodyMedium)
                                    Switch(checked = bgUseBearer, onCheckedChange = { bgUseBearer = it })
                                }
                                Button(
                                    onClick = {
                                        if (bgEndpoint.isNotBlank()) {
                                            val check = NetworkUtils.validateSecureApiUrl(bgEndpoint)
                                            if (check.isFailure) {
                                                Toast.makeText(context, check.exceptionOrNull()?.message, Toast.LENGTH_LONG).show()
                                                return@Button
                                            }
                                        }
                                        val keyInput = newBgApiKey
                                        scope.launch {
                                            settingsRepository.saveBgRemovalConfig(bgEndpoint, keyInput, bgAuthHeader, bgUseBearer)
                                            newBgApiKey = ""
                                            Toast.makeText(context, "Background provider saved securely", Toast.LENGTH_SHORT).show()
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Save Background Provider")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Language & Appearance
        item {
            SaasCard {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Language & Appearance",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Outlined.DarkMode, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text("Dark Theme", style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    "Warm parchment light mode (default) • Toggle on for warm charcoal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Switch(
                            checked = settings.darkTheme,
                            onCheckedChange = { enabled ->
                                scope.launch { settingsRepository.setDarkTheme(enabled) }
                            },
                            modifier = Modifier.testTag("settings_dark_theme_switch")
                        )
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f))

                    Text("App Interface Language", style = MaterialTheme.typography.labelLarge)
                    ChipSelectorRow(
                        options = UiLanguage.entries.map { it.displayName },
                        selected = settings.uiLanguage.displayName,
                        onSelected = { picked ->
                            val lang = UiLanguage.entries.first { it.displayName == picked }
                            scope.launch { settingsRepository.setUiLanguage(lang) }
                        }
                    )

                    Text("Default AI Output Language", style = MaterialTheme.typography.labelLarge)
                    ChipSelectorRow(
                        options = OutputLanguage.entries.map { it.displayName },
                        selected = settings.defaultOutputLanguage.displayName,
                        onSelected = { picked ->
                            val lang = OutputLanguage.entries.first { it.displayName == picked }
                            scope.launch { settingsRepository.setDefaultOutputLanguage(lang) }
                        }
                    )
                }
            }
        }

        // 4. Privacy Policy & About
        item {
            SaasCard {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SaasBrandMonogram(size = 44.dp, cornerRadius = 11.dp)
                        Column {
                            Text("Balu AI Tools", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text(
                                "By Balu Jeswanth • v${BuildConfig.VERSION_NAME}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    if (onOpenMemory != null) {
                        OutlinedButton(
                            onClick = onOpenMemory,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_open_ai_memory"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.Psychology, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                if (memoryCount > 0) "Manage AI Memory ($memoryCount saved)"
                                else "Manage AI Memory"
                            )
                        }
                    }
                    if (onOpenWhatsNew != null) {
                        OutlinedButton(
                            onClick = onOpenWhatsNew,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_open_whats_new"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(Icons.Outlined.NewReleases, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("What's New in v${BuildConfig.VERSION_NAME}")
                        }
                    }
                    OutlinedButton(
                        onClick = { showPrivacyDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.PrivacyTip, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Privacy Policy & Data Handling")
                    }
                    OutlinedButton(
                        onClick = { showAboutDialog = true },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("About Balu AI Tools (v${BuildConfig.VERSION_NAME})")
                    }
                }
            }
        }
    }

    if (showWipeKeysConfirm) {
        AlertDialog(
            onDismissRequest = { showWipeKeysConfirm = false },
            title = { Text("Wipe All Stored API Keys?") },
            text = {
                Text("This permanently removes all user-entered API keys from Android Keystore on this device. You can add new keys anytime inside the Protected API Vault.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showWipeKeysConfirm = false
                        newXkiroApiKey = ""
                        newImageApiKey = ""
                        newBgApiKey = ""
                        scope.launch {
                            settingsRepository.wipeAllStoredApiKeys()
                            Toast.makeText(context, "All stored API keys wiped", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Wipe Keys") }
            },
            dismissButton = {
                TextButton(onClick = { showWipeKeysConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showClearHistoryConfirm) {
        AlertDialog(
            onDismissRequest = { showClearHistoryConfirm = false },
            title = { Text("Erase All Local Chats & History?") },
            text = {
                Text("This permanently deletes all saved AI conversations, generated tool outputs, and recently used history from this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearHistoryConfirm = false
                        scope.launch {
                            chatRepository?.clearAllConversations()
                            historyRepository?.clearAllHistory()
                            historyRepository?.clearRecentTools()
                            Toast.makeText(context, "All local chats and history erased", Toast.LENGTH_SHORT).show()
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) { Text("Erase All") }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryConfirm = false }) { Text("Cancel") }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text("Privacy & API Data Handling") },
            text = {
                Text(
                    """
                    • Zero Public Key Exposure: API keys are strictly write-only and are NEVER displayed, pre-filled, or revealable in the Settings UI.
                    • Hardware-Backed Encryption: Stored keys are encrypted at rest with Android Keystore (AES-256-GCM) and are never logged or shown in error messages.
                    • Screen Privacy Shield: Optional FLAG_SECURE toggle in Settings blocks screenshots, screen recording, and recent-apps thumbnails on physical phones.
                    • Private Mode & Local-First Data: All chats and tool outputs stay locally on-device in Room. Enable Private Mode to stop saving new history, or erase everything in one tap.
                    • Offline Utilities: Image, Audio, PDF, and QR tools process files 100% offline on-device with zero network uploads.
                    • HTTPS-Only Online AI: Prompts are sent strictly over HTTPS only when you trigger an online AI feature.
                    """.trimIndent()
                )
            },
            confirmButton = {
                TextButton(onClick = { showPrivacyDialog = false }) { Text("Close") }
            }
        )
    }

    if (showAboutDialog) {
        AlertDialog(
            onDismissRequest = { showAboutDialog = false },
            title = { Text("About Balu AI Tools") },
            text = {
                Text(
                    """
                    Application: Balu AI Tools
                    Developer: Balu Jeswanth
                    Version: ${BuildConfig.VERSION_NAME}
                    Languages: Telugu + English

                    Built natively for Android with Kotlin, Jetpack Compose, Material 3, Room Database, DataStore, Android Keystore, OkHttp SSE Streaming, Media3 ExoPlayer, CameraX, ML Kit, and ZXing.
                    """.trimIndent()
                )
            },
            confirmButton = {
                TextButton(onClick = { showAboutDialog = false }) { Text("Close") }
            }
        )
    }
}

@Composable
private fun PrivacyToggleRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun VaultKeyStatusRow(
    label: String,
    isConfigured: Boolean,
    usingBuildSecret: Boolean = false,
    detail: String?
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (!detail.isNullOrBlank()) {
                    Text(
                        text = "Model: $detail",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            EncryptedBadge(active = isConfigured, usingBuildSecret = usingBuildSecret)
        }
    }
}

@Composable
private fun EncryptedBadge(
    active: Boolean,
    usingBuildSecret: Boolean = false
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) SuccessGreenSoft else MaterialTheme.colorScheme.surfaceVariant
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
        ) {
            Icon(
                imageVector = if (active) Icons.Outlined.VerifiedUser else Icons.Outlined.Lock,
                contentDescription = null,
                tint = if (active) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(13.dp)
            )
            Text(
                text = when {
                    !active -> "Not Set"
                    usingBuildSecret -> "Build Secret • Active"
                    else -> "Encrypted • Active"
                },
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (active) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun clearDeviceClipboard(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
        clipboard.clearPrimaryClip()
    } else {
        clipboard.setPrimaryClip(ClipData.newPlainText("", ""))
    }
}
