package com.example.features.chat

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.AddComment
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BookmarkAdd
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Collections
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DashboardCustomize
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.NewReleases
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Psychology
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Stop
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.core.BaluSpeechRecognizerHelper
import com.example.core.BaluTtsController
import com.example.core.FileShareHelper
import com.example.core.LocalAppCopy
import com.example.core.VoiceLocaleOption
import com.example.data.GeneratedImageRepository
import com.example.data.SettingsRepository
import com.example.data.VaultRepository
import com.example.database.ChatConversationEntity
import com.example.database.ChatMessageEntity
import com.example.features.backup.LocalBackupEngine
import com.example.features.backup.MarkdownExporter
import com.example.features.memory.AiMemorySheet
import com.example.features.offline.console.LocalCommandEngine
import com.example.features.offline.watermark.ImageFilterPreset
import com.example.features.offline.watermark.OfflineWatermarkEngine
import com.example.features.offline.watermark.WatermarkAnchor
import com.example.features.whatsnew.WhatsNewSheet
import com.example.navigation.ClaudeSidebarMenuButton
import com.example.ui.components.ClaudeAnimatedImageReveal
import com.example.ui.components.ClaudeAnimatedReplyContainer
import com.example.ui.components.ClaudeCodeSparkMark
import com.example.ui.components.ClaudeImagePreparingCard
import com.example.ui.components.ClaudeMemorySavedBanner
import com.example.ui.components.ClaudeStreamingCaret
import com.example.ui.components.ClaudeThinkingIndicator
import com.example.ui.components.ErrorBanner
import com.example.ui.components.MarkdownContent
import com.example.ui.components.ProviderSetupCard
import com.example.ui.components.SaasBrandMonogram
import com.example.ui.components.SaasCard
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.SerifDisplayFontFamily
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiChatScreen(
    viewModel: AiChatViewModel,
    onOpenSettings: () -> Unit,
    onNavigateBack: (() -> Unit)? = null,
    onOpenSidebar: (() -> Unit)? = null,
    vaultRepository: VaultRepository? = null,
    generatedImageRepository: GeneratedImageRepository? = null,
    backupEngine: LocalBackupEngine? = null,
    settingsRepository: SettingsRepository? = null,
    onOpenMemory: (() -> Unit)? = null,
    onOpenWhatsNew: (() -> Unit)? = null,
    onSaveToNotes: ((title: String, content: String, tag: String) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val copy = LocalAppCopy.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val conversations by viewModel.conversations.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()
    val cachedModels by viewModel.cachedModels.collectAsStateWithLifecycle()
    val memories by viewModel.memories.collectAsStateWithLifecycle()
    val draftPrompt by viewModel.draftPrompt.collectAsStateWithLifecycle()

    val activeMemoryCount = remember(memories) { memories.count { it.isActive } }
    val headerEngineLabel = remember(settings.aiConfig.modelId) {
        "xkiro • ${settings.aiConfig.modelId.ifBlank { "select model" }}"
    }
    val chatBarModelLabel = settings.aiConfig.modelId

    var inputText by rememberSaveable { mutableStateOf("") }
    var showConversationsSheet by remember { mutableStateOf(false) }
    var showModelDialog by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ChatConversationEntity?>(null) }
    var showAttachmentPicker by remember { mutableStateOf(false) }
    var showAttachmentEditor by remember { mutableStateOf(false) }
    var slashPaletteForceOpen by remember { mutableStateOf(false) }

    // 100% Stay-In-Chat Tool Sheets (zero navigation jumps away from AI Chat)
    var showInlineTemplatesSheet by remember { mutableStateOf(false) }
    var showInlineNotesSheet by remember { mutableStateOf(false) }
    var showInlineGallerySheet by remember { mutableStateOf(false) }
    var inlineThumbnailSeed by remember { mutableStateOf<Pair<String, String?>?>(null) }
    var showInlineBackupSheet by remember { mutableStateOf(false) }
    var showInlineMemorySheet by remember { mutableStateOf(false) }
    var showInlineWhatsNewSheet by remember { mutableStateOf(false) }
    var pendingWatermarkText by remember { mutableStateOf("© Balu AI Tools") }

    // Voice dictation & Read-Aloud TTS state
    var voiceLocaleName by rememberSaveable { mutableStateOf(VoiceLocaleOption.ENGLISH_IN.name) }
    val voiceLocale = VoiceLocaleOption.entries.firstOrNull { it.name == voiceLocaleName }
        ?: VoiceLocaleOption.ENGLISH_IN
    var isVoiceListening by remember { mutableStateOf(false) }

    // Zero-permission Photo Picker for inline /ocr (posts extracted text straight into chat)
    val inlineOcrLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = ChatAttachmentExtractor.resolveDisplayName(context, uri, "photo.jpg")
            Toast.makeText(context, "Scanning text offline…", Toast.LENGTH_SHORT).show()
            scope.launch {
                val res = ChatAttachmentExtractor.extractFromPhoto(context, uri)
                res.onSuccess { (text, _) ->
                    val body = if (text.isBlank()) {
                        "No readable text was detected in `$name`."
                    } else {
                        "## Offline OCR Result (`$name`)\n\n$text"
                    }
                    viewModel.sendLocalOfflineCommand(
                        commandDisplay = "/ocr ($name)",
                        outputMarkdown = body,
                        isError = text.isBlank()
                    )
                }.onFailure { err ->
                    viewModel.sendLocalOfflineCommand(
                        commandDisplay = "/ocr ($name)",
                        outputMarkdown = "Offline OCR failed: ${err.message ?: "Unable to read photo"}",
                        isError = true
                    )
                }
            }
        }
    }

    // Zero-permission Photo Picker for inline /watermark (renders offline & drops image right into chat)
    val inlineWatermarkLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val labelText = pendingWatermarkText.ifBlank { "© Balu AI Tools" }
            Toast.makeText(context, "Applying offline watermark…", Toast.LENGTH_SHORT).show()
            scope.launch {
                val res = runCatching {
                    withContext(Dispatchers.IO) {
                        val src = context.contentResolver.openInputStream(uri)?.use { stream ->
                            BitmapFactory.decodeStream(stream)
                        } ?: error("Unable to open selected photo")
                        val rendered = OfflineWatermarkEngine.renderFilteredAndWatermarked(
                            source = src,
                            filter = ImageFilterPreset.ORIGINAL,
                            brightness = 0f,
                            watermarkText = labelText,
                            anchor = WatermarkAnchor.BOTTOM_RIGHT,
                            textSizeFactor = 1.0f,
                            opacity = 0.85f,
                            textColorArgb = android.graphics.Color.WHITE
                        )
                        val dir = File(context.filesDir, "generated_images").apply { mkdirs() }
                        val outFile = File(dir, "wm_chat_${System.currentTimeMillis()}.png")
                        FileOutputStream(outFile).use { out ->
                            rendered.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                        generatedImageRepository?.recordImage(
                            filePath = outFile.absolutePath,
                            prompt = labelText,
                            style = "Watermark",
                            aspectRatio = "Original",
                            modelId = "offline-watermark",
                            sourceType = "watermark"
                        )
                        outFile
                    }
                }
                res.onSuccess { outFile ->
                    viewModel.postInlineMediaMessage(
                        userDisplay = "/watermark $labelText",
                        imageFile = outFile,
                        title = labelText,
                        subtitle = "Offline Watermark • PNG"
                    )
                }.onFailure { err ->
                    viewModel.sendLocalOfflineCommand(
                        commandDisplay = "/watermark $labelText",
                        outputMarkdown = "Watermark failed: ${err.message ?: "Unable to process photo"}",
                        isError = true
                    )
                }
            }
        }
    }

    // Zero-permission Android Photo Picker for Photo OCR Q&A
    val photoAttachLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = ChatAttachmentExtractor.resolveDisplayName(context, uri, "photo.jpg")
            viewModel.setAttachmentDraft(
                ChatAttachmentDraft(
                    type = ChatAttachmentType.PHOTO,
                    displayName = name,
                    sourceUri = uri,
                    isExtracting = true,
                    progressLabel = "Scanning photo text on-device…"
                )
            )
            scope.launch {
                val res = ChatAttachmentExtractor.extractFromPhoto(context, uri) { status ->
                    viewModel.setAttachmentDraft(
                        ChatAttachmentDraft(
                            type = ChatAttachmentType.PHOTO,
                            displayName = name,
                            sourceUri = uri,
                            isExtracting = true,
                            progressLabel = status
                        )
                    )
                }
                res.onSuccess { (text, pages) ->
                    if (text.isBlank()) {
                        viewModel.setAttachmentDraft(
                            ChatAttachmentDraft(
                                type = ChatAttachmentType.PHOTO,
                                displayName = name,
                                sourceUri = uri,
                                pageCount = pages,
                                errorMessage = "No readable text detected in this photo."
                            )
                        )
                    } else {
                        viewModel.setAttachmentDraft(
                            ChatAttachmentDraft(
                                type = ChatAttachmentType.PHOTO,
                                displayName = name,
                                sourceUri = uri,
                                pageCount = pages,
                                extractedText = text
                            )
                        )
                    }
                }.onFailure { err ->
                    viewModel.setAttachmentDraft(
                        ChatAttachmentDraft(
                            type = ChatAttachmentType.PHOTO,
                            displayName = name,
                            sourceUri = uri,
                            errorMessage = err.message ?: "Photo scan failed"
                        )
                    )
                }
            }
        }
    }

    // SAF OpenDocument picker for PDF Q&A (zero storage permissions)
    val pdfAttachLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            val name = ChatAttachmentExtractor.resolveDisplayName(context, uri, "document.pdf")
            viewModel.setAttachmentDraft(
                ChatAttachmentDraft(
                    type = ChatAttachmentType.PDF,
                    displayName = name,
                    sourceUri = uri,
                    isExtracting = true,
                    progressLabel = "Opening PDF locally…"
                )
            )
            scope.launch {
                val res = ChatAttachmentExtractor.extractFromPdf(context, uri) { status ->
                    viewModel.setAttachmentDraft(
                        ChatAttachmentDraft(
                            type = ChatAttachmentType.PDF,
                            displayName = name,
                            sourceUri = uri,
                            isExtracting = true,
                            progressLabel = status
                        )
                    )
                }
                res.onSuccess { (text, pages) ->
                    if (text.isBlank()) {
                        viewModel.setAttachmentDraft(
                            ChatAttachmentDraft(
                                type = ChatAttachmentType.PDF,
                                displayName = name,
                                sourceUri = uri,
                                pageCount = pages,
                                errorMessage = "No readable text found in scanned PDF pages."
                            )
                        )
                    } else {
                        viewModel.setAttachmentDraft(
                            ChatAttachmentDraft(
                                type = ChatAttachmentType.PDF,
                                displayName = name,
                                sourceUri = uri,
                                pageCount = pages,
                                extractedText = text
                            )
                        )
                    }
                }.onFailure { err ->
                    viewModel.setAttachmentDraft(
                        ChatAttachmentDraft(
                            type = ChatAttachmentType.PDF,
                            displayName = name,
                            sourceUri = uri,
                            errorMessage = err.message ?: "PDF extraction failed"
                        )
                    )
                }
            }
        }
    }

    // SAF CreateDocument for single active chat Markdown export
    val exportActiveChatMdLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/markdown")
    ) { uri: Uri? ->
        if (uri != null) {
            val activeConv = conversations.firstOrNull { it.id == uiState.activeConversationId }
                ?: ChatConversationEntity(
                    id = 0L,
                    title = "Balu AI Chat",
                    modelId = settings.aiConfig.modelId
                )
            val snapshotMessages = messages.toList()
            scope.launch {
                val res = runCatching {
                    val md = MarkdownExporter.formatConversation(activeConv, snapshotMessages)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(md.toByteArray(Charsets.UTF_8))
                        } ?: error("Unable to write Markdown file")
                    }
                }
                res.onSuccess {
                    Toast.makeText(context, "Chat exported as Markdown (.md)", Toast.LENGTH_SHORT).show()
                }.onFailure { err ->
                    Toast.makeText(context, err.message ?: "Export failed", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    val speechHelper = remember(context) { BaluSpeechRecognizerHelper(context) }
    val ttsController = remember(context) { BaluTtsController(context) }
    val speakingId by ttsController.speakingId.collectAsStateWithLifecycle()

    DisposableEffect(speechHelper, ttsController) {
        onDispose {
            speechHelper.destroy()
            ttsController.shutdown()
        }
    }

    LaunchedEffect(draftPrompt) {
        val pending = draftPrompt
        if (!pending.isNullOrBlank()) {
            inputText = pending
            viewModel.consumeDraftPrompt()
        }
    }

    fun startVoiceDictation() {
        speechHelper.startListening(
            locale = voiceLocale,
            onPartial = { /* keep field calm until final */ },
            onFinal = { spoken ->
                inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
            },
            onListeningChanged = { isVoiceListening = it },
            onError = { err ->
                Toast.makeText(context, err, Toast.LENGTH_SHORT).show()
            }
        )
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceDictation()
        } else {
            Toast.makeText(context, "Microphone permission is required for voice input.", Toast.LENGTH_SHORT).show()
        }
    }

    fun toggleChatMic() {
        if (isVoiceListening) {
            speechHelper.stopListening()
            isVoiceListening = false
        } else {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (granted) {
                startVoiceDictation()
            } else {
                micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    val listState = rememberLazyListState()
    LaunchedEffect(messages.size, uiState.streamingBuffer.length) {
        val target = (messages.size + if (uiState.isStreaming) 1 else 0).coerceAtLeast(0)
        if (messages.isNotEmpty() || uiState.isStreaming) {
            listState.animateScrollToItem(target)
        }
    }

    val lastAssistantContent = remember(messages, uiState.streamingBuffer) {
        uiState.streamingBuffer.takeIf { it.isNotBlank() }
            ?: messages.lastOrNull { it.role == "assistant" }?.content
    }

    val slashSuggestions = remember(inputText, slashPaletteForceOpen) {
        when {
            inputText.trimStart().startsWith("/") -> SlashCommandCatalog.filterSuggestions(inputText)
            slashPaletteForceOpen -> SlashCommandCatalog.commands
            else -> emptyList()
        }
    }

    val readyAttachment = uiState.attachmentDraft?.takeIf {
        !it.isExtracting && it.errorMessage == null && it.extractedText.isNotBlank()
    }
    val canSend = (inputText.isNotBlank() || readyAttachment != null) && !uiState.isStreaming

    fun handleSend(overrideInput: String? = null) {
        val raw = (overrideInput ?: inputText).trim()
        if (uiState.isStreaming) return
        if (raw.isEmpty() && readyAttachment == null) return

        slashPaletteForceOpen = false

        when (val parsed = SlashCommandCatalog.parse(raw)) {
            is ParsedSlashCommand.Matched -> {
                val spec = parsed.spec
                val arg = parsed.argument
                inputText = ""
                when (spec.kind) {
                    SlashExecutionKind.INLINE_OFFLINE_COMMAND -> {
                        if (spec.command == "/help") {
                            viewModel.sendLocalOfflineCommand(
                                commandDisplay = raw,
                                outputMarkdown = SlashCommandCatalog.buildHelpMarkdown(),
                                isError = false
                            )
                        } else {
                            val engineCmd = when (spec.command) {
                                "/calc" -> if (arg.isBlank()) "help" else "calc $arg"
                                else -> arg.ifBlank { "help" }
                            }
                            val result = LocalCommandEngine.execute(engineCmd)
                            val formattedOutput = buildString {
                                appendLine("**Offline Local CLI (`${spec.command}`)**")
                                appendLine("```")
                                appendLine(result.output)
                                append("```")
                            }
                            viewModel.sendLocalOfflineCommand(
                                commandDisplay = raw,
                                outputMarkdown = formattedOutput,
                                isError = result.isError
                            )
                        }
                    }
                    SlashExecutionKind.INLINE_AI_PROMPT -> {
                        val (sysPrompt, userPrompt) = SlashCommandCatalog.buildInlineAiPromptPair(
                            spec = spec,
                            argument = arg,
                            hasAttachment = readyAttachment != null,
                            defaultOutputLanguage = settings.defaultOutputLanguage
                        )
                        viewModel.sendMessage(
                            rawText = raw,
                            overridePromptForAi = userPrompt,
                            customSystemPrompt = sysPrompt
                        )
                    }
                    SlashExecutionKind.INLINE_IMAGE_GEN -> {
                        val (imgPrompt, ratio) = SlashCommandCatalog.parseImagePromptAndRatio(arg)
                        if (imgPrompt.isBlank()) {
                            inputText = "/image "
                            Toast.makeText(
                                context,
                                "Type an image prompt after /image (e.g. /image 16:9 Charminar at sunset)",
                                Toast.LENGTH_SHORT
                            ).show()
                        } else {
                            viewModel.generateImageInline(
                                rawUserCommand = raw,
                                prompt = imgPrompt,
                                aspectRatio = ratio
                            )
                        }
                    }
                    SlashExecutionKind.INLINE_CHAT_UTILITY -> {
                        when (spec.command) {
                            "/remember" -> {
                                if (arg.isBlank()) {
                                    inputText = "/remember "
                                    Toast.makeText(
                                        context,
                                        "Type a fact to remember (e.g. /remember My name is Balu)",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                } else {
                                    viewModel.rememberMemoryCommand(raw, arg)
                                }
                            }
                            "/memories" -> {
                                if (onOpenMemory != null) onOpenMemory()
                                else showInlineMemorySheet = true
                            }
                            "/forget" -> {
                                if (arg.isBlank()) {
                                    if (onOpenMemory != null) onOpenMemory()
                                    else showInlineMemorySheet = true
                                } else {
                                    viewModel.forgetMemoryCommand(raw, arg)
                                }
                            }
                            "/whatsnew" -> {
                                if (onOpenWhatsNew != null) {
                                    onOpenWhatsNew()
                                } else {
                                    showInlineWhatsNewSheet = true
                                }
                            }
                            "/thumbnail" -> {
                                inlineThumbnailSeed = (arg.ifBlank { "TOP 5 AI TOOLS" }) to null
                            }
                            "/gallery" -> {
                                showInlineGallerySheet = true
                            }
                            "/ocr" -> {
                                inlineOcrLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            "/watermark" -> {
                                pendingWatermarkText = arg.ifBlank { "© Balu AI Tools" }
                                inlineWatermarkLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            }
                            "/notes" -> {
                                if (arg.isNotBlank() && onSaveToNotes != null) {
                                    onSaveToNotes(arg.take(44), arg, "AI Chat")
                                    viewModel.sendLocalOfflineCommand(
                                        commandDisplay = raw,
                                        outputMarkdown = "**Saved to Private Notes Vault (100% Local)**\n\n> $arg",
                                        isError = false
                                    )
                                } else {
                                    showInlineNotesSheet = true
                                }
                            }
                            "/templates" -> {
                                showInlineTemplatesSheet = true
                            }
                            "/backup" -> {
                                showInlineBackupSheet = true
                            }
                        }
                    }
                }
            }
            ParsedSlashCommand.NotASlashCommand -> {
                inputText = ""
                viewModel.sendMessage(raw)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding()
    ) {
        // 1. Clean Flat SaaS Top Header with Inline Model Selector Pill
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shadowElevation = 0.dp
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (onOpenSidebar != null) {
                            ClaudeSidebarMenuButton(
                                onClick = onOpenSidebar,
                                isSurfaceHeader = true
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                        } else {
                            IconButton(
                                onClick = {
                                    if (onNavigateBack != null) onNavigateBack()
                                    else showConversationsSheet = true
                                },
                                modifier = Modifier.testTag("chat_conversations_button")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Back",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ClaudeCodeSparkMark(
                                    size = 16.dp,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Text(
                                    text = copy.navChat,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                onClick = { showModelDialog = true },
                                shape = RoundedCornerShape(6.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .padding(top = 3.dp)
                                    .testTag("chat_model_selector_chip")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = headerEngineLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Select model",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = {
                                if (onOpenMemory != null) onOpenMemory()
                                else showInlineMemorySheet = true
                            },
                            modifier = Modifier.testTag("chat_memory_header_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Psychology,
                                contentDescription = "AI Memory",
                                tint = if (settings.aiMemoryEnabled && activeMemoryCount > 0) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        IconButton(
                            onClick = { showConversationsSheet = true }
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Forum,
                                contentDescription = "Conversations",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("chat_more_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "Chat Options",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Conversations (${conversations.size})") },
                                    leadingIcon = { Icon(Icons.Outlined.Forum, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showConversationsSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Switch Cloud Model") },
                                    leadingIcon = { Icon(Icons.Outlined.Tune, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        showModelDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("AI Memory ($activeMemoryCount active)") },
                                    leadingIcon = { Icon(Icons.Outlined.Psychology, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (onOpenMemory != null) onOpenMemory()
                                        else showInlineMemorySheet = true
                                    }
                                )
                                if (vaultRepository != null) {
                                    DropdownMenuItem(
                                        text = { Text("Prompt Templates (In-Chat)") },
                                        leadingIcon = { Icon(Icons.Outlined.Bookmarks, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showInlineTemplatesSheet = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Private Notes (In-Chat)") },
                                        leadingIcon = { Icon(Icons.Outlined.Lock, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showInlineNotesSheet = true
                                        }
                                    )
                                }
                                if (generatedImageRepository != null) {
                                    DropdownMenuItem(
                                        text = { Text("AI Image Gallery (In-Chat)") },
                                        leadingIcon = { Icon(Icons.Outlined.Collections, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showInlineGallerySheet = true
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Thumbnail Studio (In-Chat)") },
                                        leadingIcon = { Icon(Icons.Outlined.DashboardCustomize, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            inlineThumbnailSeed = "TOP 5 AI TOOLS" to null
                                        }
                                    )
                                }
                                if (messages.isNotEmpty()) {
                                    DropdownMenuItem(
                                        text = { Text("Export Chat (.md)") },
                                        leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            exportActiveChatMdLauncher.launch("balu_chat_${System.currentTimeMillis()}.md")
                                        }
                                    )
                                }
                                if (backupEngine != null) {
                                    DropdownMenuItem(
                                        text = { Text("Local Backup (In-Chat)") },
                                        leadingIcon = { Icon(Icons.Outlined.Backup, contentDescription = null) },
                                        onClick = {
                                            showOverflowMenu = false
                                            showInlineBackupSheet = true
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text(copy.newChat) },
                                    leadingIcon = { Icon(Icons.Outlined.AddComment, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        viewModel.startNewConversation()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("What's New (v2.0.0)") },
                                    leadingIcon = { Icon(Icons.Outlined.NewReleases, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        if (onOpenWhatsNew != null) onOpenWhatsNew()
                                        else showInlineWhatsNewSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("API Settings") },
                                    leadingIcon = { Icon(Icons.Outlined.Settings, contentDescription = null) },
                                    onClick = {
                                        showOverflowMenu = false
                                        onOpenSettings()
                                    }
                                )
                            }
                        }
                    }
                }
                HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            }
        }

        ClaudeMemorySavedBanner(
            memoryText = uiState.lastSavedMemoryNotice,
            onOpenMemory = {
                viewModel.dismissSavedMemoryNotice()
                if (onOpenMemory != null) onOpenMemory()
                else showInlineMemorySheet = true
            },
            onDismiss = { viewModel.dismissSavedMemoryNotice() }
        )

        // 2. Clean Flat SaaS Message Stream + Floating Slash Command Palette
        // Wrapping both in weight(1f) guarantees ClaudeCodeChatBar and its Send button
        // ALWAYS retain their full height and are never pushed off-screen when `/` opens.
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("chat_messages_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (!settings.aiConfig.isConfigured) {
                    item {
                        ProviderSetupCard(
                            title = "Configure xKiro API Key",
                            message = "Add your xKiro API Key in Settings (Protected API Vault) or AI Studio Secrets as XKIRO_API_KEY to start chatting and generating images.",
                            onOpenSettings = onOpenSettings
                        )
                    }
                }

                if (messages.isEmpty() && !uiState.isStreaming) {
                    item(key = "saas_empty_welcome") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            SaasBrandMonogram(size = 48.dp, cornerRadius = 12.dp)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "How can I help today?",
                                    style = MaterialTheme.typography.headlineMedium.copy(
                                        fontFamily = SerifDisplayFontFamily,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = MaterialTheme.colorScheme.onBackground,
                                    textAlign = TextAlign.Center
                                )
                                Text(
                                    text = if (settings.aiMemoryEnabled && activeMemoryCount > 0) {
                                        "మీకు నేను ఎలా సహాయం చేయగలను? • $activeMemoryCount saved memories active"
                                    } else {
                                        "మీకు నేను ఎలా సహాయం చేయగలను? • xkiro + persistent AI memory"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            val starters = listOf(
                                "/remember My name is Balu" to "/remember",
                                "/image Sunrise over Charminar" to "/image",
                                "/seo Best Android productivity apps" to "/seo",
                                "/calc (45 * 12) + sqrt(144)" to "/calc"
                            )
                            starters.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { (prompt, tag) ->
                                        Surface(
                                            onClick = { handleSend(prompt) },
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.surface,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(12.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = tag,
                                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                Text(
                                                    text = prompt,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                itemsIndexed(messages, key = { _, msg -> msg.id }) { _, message ->
                    val ttsKey = "chat_msg_${message.id}"
                    ClaudeAnimatedReplyContainer(messageKey = message.id) {
                        SaasChatBubble(
                            message = message,
                            isSpeaking = speakingId == ttsKey,
                            onToggleSpeak = {
                                if (speakingId == ttsKey) {
                                    ttsController.stop()
                                } else {
                                    ttsController.speak(message.content, utteranceId = ttsKey)
                                }
                            },
                            onCopy = {
                                FileShareHelper.copyToClipboard(context, "AI Response", message.content)
                                Toast.makeText(context, "Copied to clipboard", Toast.LENGTH_SHORT).show()
                            },
                            onSaveToNote = if (onSaveToNotes != null) {
                                {
                                    val title = message.content.lineSequence()
                                        .firstOrNull { it.isNotBlank() }
                                        ?.replace("#", "")
                                        ?.trim()
                                        ?.take(48)
                                        ?: "AI Chat Note"
                                    onSaveToNotes(title, message.content, "AI Chat")
                                    Toast.makeText(context, "Saved to Private Notes Vault", Toast.LENGTH_SHORT).show()
                                }
                            } else null,
                            onUseAsThumbnail = if (generatedImageRepository != null) {
                                {
                                    val media = ChatInlineMediaCodec.parse(message.content)
                                    if (media != null) {
                                        inlineThumbnailSeed = media.title.ifBlank { "AI ARTWORK" }.take(48) to media.filePath
                                    } else {
                                        val headline = message.content.lineSequence()
                                            .firstOrNull { it.isNotBlank() }
                                            ?.replace("#", "")
                                            ?.replace("*", "")
                                            ?.trim()
                                            ?.take(56)
                                            ?: "TOP AI TIPS"
                                        inlineThumbnailSeed = headline to null
                                    }
                                }
                            } else null,
                            onSaveInlineMedia = { file ->
                                scope.launch {
                                    val ok = withContext(Dispatchers.IO) {
                                        FileShareHelper.saveImageToGallery(
                                            context = context,
                                            sourceFile = file,
                                            displayName = "BaluAI_${System.currentTimeMillis()}.png",
                                            mimeType = "image/png"
                                        ).isSuccess
                                    }
                                    Toast.makeText(
                                        context,
                                        if (ok) "Saved to Pictures/BaluAITools" else "Could not save image",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                }
                            },
                            onShareInlineMedia = { file ->
                                if (file.exists()) {
                                    FileShareHelper.shareFile(
                                        context = context,
                                        file = file,
                                        mimeType = "image/png",
                                        chooserTitle = "Share Image"
                                    )
                                }
                            }
                        )
                    }
                }

                if (uiState.isStreaming) {
                    item(key = "streaming_bubble") {
                        SaasStreamingBubble(
                            text = uiState.streamingBuffer,
                            statusLabel = uiState.inlineStatusMessage,
                            isGeneratingImage = uiState.isGeneratingImage,
                            imagePrompt = uiState.generatingImagePrompt,
                            imageAspect = uiState.generatingImageAspect,
                            imageModel = uiState.generatingImageModel,
                            recalledMemoryCount = uiState.recalledMemoryCount
                        )
                    }
                }

                if (!uiState.errorMessage.isNullOrBlank()) {
                    item(key = "chat_error_banner") {
                        ErrorBanner(
                            message = uiState.errorMessage.orEmpty(),
                            onRetry = { viewModel.retryLastRequest() },
                            onOpenSettings = if (uiState.isConfigError) onOpenSettings else null
                        )
                    }
                }
            }

            // 2b. Live Slash Command Palette anchored above the composer (100% stays inside AI Chat)
            ChatSlashCommandPalette(
                visible = slashSuggestions.isNotEmpty() && !uiState.isStreaming,
                suggestions = slashSuggestions,
                onSelectCommand = { spec ->
                    slashPaletteForceOpen = false
                    if (!spec.requiresArgument && (spec.kind == SlashExecutionKind.INLINE_CHAT_UTILITY || spec.command == "/help")) {
                        handleSend(spec.command)
                    } else {
                        inputText = "${spec.command} "
                    }
                },
                onDismiss = {
                    slashPaletteForceOpen = false
                    if (inputText.trim() == "/") inputText = ""
                },
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            )
        }

        // 3. Claude Code Style Unified Floating Chatbar
        ClaudeCodeChatBar(
            inputText = inputText,
            onInputChange = {
                inputText = it
                if (!it.trimStart().startsWith("/")) {
                    slashPaletteForceOpen = false
                }
            },
            canSend = canSend,
            isStreaming = uiState.isStreaming,
            slashActive = slashPaletteForceOpen || inputText.trimStart().startsWith("/"),
            isVoiceListening = isVoiceListening,
            voiceLocale = voiceLocale,
            modelId = chatBarModelLabel,
            activeMemoryCount = activeMemoryCount,
            aiMemoryEnabled = settings.aiMemoryEnabled,
            attachmentDraft = uiState.attachmentDraft,
            readyAttachment = readyAttachment,
            hasAssistantContent = !lastAssistantContent.isNullOrBlank(),
            hasUserMessages = messages.any { it.role == "user" },
            hasTemplates = vaultRepository != null,
            onSend = { handleSend() },
            onStopGeneration = { viewModel.stopGeneration() },
            onToggleSlashPalette = { slashPaletteForceOpen = !slashPaletteForceOpen },
            onOpenAttachmentPicker = { showAttachmentPicker = true },
            onPreviewAttachment = { showAttachmentEditor = true },
            onRemoveAttachment = { viewModel.clearAttachment() },
            onToggleVoiceLang = {
                voiceLocaleName = if (voiceLocale == VoiceLocaleOption.TELUGU_IN) {
                    VoiceLocaleOption.ENGLISH_IN.name
                } else {
                    VoiceLocaleOption.TELUGU_IN.name
                }
            },
            onToggleVoiceMic = { toggleChatMic() },
            onOpenTemplates = { showInlineTemplatesSheet = true },
            onNewChat = { viewModel.startNewConversation() },
            onOpenModelPicker = { showModelDialog = true },
            onCopyLast = {
                val text = lastAssistantContent.orEmpty()
                if (text.isNotBlank()) {
                    FileShareHelper.copyToClipboard(context, "AI Response", text)
                    Toast.makeText(context, "Copied last response", Toast.LENGTH_SHORT).show()
                }
            },
            onRegenerateLast = { viewModel.regenerateLastResponse() },
            onRunHelp = { handleSend("/help") }
        )
    }

    if (showAttachmentPicker) {
        ChatAttachmentPickerSheet(
            onPickPhoto = {
                photoAttachLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickPdf = {
                pdfAttachLauncher.launch(arrayOf("application/pdf"))
            },
            onDismiss = { showAttachmentPicker = false }
        )
    }

    if (showAttachmentEditor) {
        uiState.attachmentDraft?.let { draft ->
            ChatAttachmentEditDialog(
                attachment = draft,
                onSaveText = { updated -> viewModel.updateAttachmentText(updated) },
                onDismiss = { showAttachmentEditor = false }
            )
        }
    }

    if (showConversationsSheet) {
        ModalBottomSheet(onDismissRequest = { showConversationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Conversations (${conversations.size})", style = MaterialTheme.typography.titleLarge)
                    Button(
                        onClick = {
                            viewModel.startNewConversation()
                            showConversationsSheet = false
                        },
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Outlined.AddComment, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(copy.newChat)
                    }
                }

                if (conversations.isEmpty()) {
                    Text(
                        text = "No saved chats yet. Start a conversation to keep local history.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                } else {
                    conversations.forEach { conv ->
                        val selected = conv.id == uiState.activeConversationId
                        SaasCard(
                            onClick = {
                                viewModel.selectConversation(conv.id)
                                showConversationsSheet = false
                            },
                            containerColor = if (selected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            contentPadding = PaddingValues(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = conv.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (conv.modelId.isNotBlank()) {
                                            Text(
                                                text = conv.modelId,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                                Row {
                                    IconButton(onClick = { renameTarget = conv }) {
                                        Icon(Icons.Outlined.Edit, contentDescription = "Rename chat", modifier = Modifier.size(18.dp))
                                    }
                                    IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                        Icon(
                                            Icons.Outlined.DeleteOutline,
                                            contentDescription = "Delete chat",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
            }
        }
    }

    if (showModelDialog) {
        var manualModel by remember(settings.aiConfig.modelId) {
            mutableStateOf(settings.aiConfig.modelId)
        }
        AlertDialog(
            onDismissRequest = { showModelDialog = false },
            title = { Text("Select Cloud AI Model") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = manualModel,
                        onValueChange = { manualModel = it },
                        label = { Text("Cloud xKiro Model ID") },
                        placeholder = { Text("Enter exact provider model ID") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (cachedModels.isNotEmpty()) {
                        Text(
                            text = "Fetched Provider Models:",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            cachedModels.take(8).forEach { model ->
                                OutlinedButton(
                                    onClick = {
                                        viewModel.selectModel(model)
                                        showModelDialog = false
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Text(model, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.selectModel(manualModel)
                        showModelDialog = false
                    }
                ) { Text("Use Model") }
            },
            dismissButton = {
                TextButton(onClick = { showModelDialog = false }) { Text("Cancel") }
            }
        )
    }

    renameTarget?.let { target ->
        var titleInput by remember(target.id) { mutableStateOf(target.title) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Conversation Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.renameConversation(target.id, titleInput)
                        renameTarget = null
                    }
                ) { Text("Rename") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    // In-Chat Modal Sheets (Zero Navigation Away from AI Chat)
    if (showInlineTemplatesSheet && vaultRepository != null) {
        ChatInlineTemplatesSheet(
            vaultRepository = vaultRepository,
            onRunPromptInChat = { renderedPrompt -> handleSend(renderedPrompt) },
            onInsertInComposer = { renderedPrompt -> inputText = renderedPrompt },
            onDismiss = { showInlineTemplatesSheet = false }
        )
    }

    if (showInlineNotesSheet && vaultRepository != null) {
        ChatInlineNotesSheet(
            vaultRepository = vaultRepository,
            onInsertInComposer = { noteText -> inputText = noteText },
            onDismiss = { showInlineNotesSheet = false }
        )
    }

    if (showInlineGallerySheet && generatedImageRepository != null) {
        ChatInlineGallerySheet(
            generatedImageRepository = generatedImageRepository,
            onRePromptInChat = { cmd -> inputText = cmd },
            onPostToChat = { item ->
                val f = File(item.filePath)
                if (f.exists()) {
                    viewModel.postInlineMediaMessage(
                        userDisplay = "/gallery • ${item.prompt.take(40)}",
                        imageFile = f,
                        title = item.prompt,
                        subtitle = "${item.modelId} • ${item.aspectRatio}"
                    )
                }
            },
            onOpenInInlineThumbnail = { imagePath, headline ->
                showInlineGallerySheet = false
                inlineThumbnailSeed = headline to imagePath
            },
            onDismiss = { showInlineGallerySheet = false }
        )
    }

    inlineThumbnailSeed?.let { (headlineSeed, imagePathSeed) ->
        if (generatedImageRepository != null) {
            ChatInlineThumbnailSheet(
                initialHeadline = headlineSeed,
                initialImagePath = imagePathSeed,
                generatedImageRepository = generatedImageRepository,
                onPostThumbnailToChat = { file, headline, ratioLabel ->
                    viewModel.postInlineMediaMessage(
                        userDisplay = "/thumbnail $headline",
                        imageFile = file,
                        title = headline,
                        subtitle = "Offline Thumbnail Studio • $ratioLabel"
                    )
                },
                onDismiss = { inlineThumbnailSeed = null }
            )
        }
    }

    if (showInlineBackupSheet && backupEngine != null) {
        ChatInlineBackupSheet(
            backupEngine = backupEngine,
            onStatusPosted = { summary ->
                viewModel.sendLocalOfflineCommand(
                    commandDisplay = "/backup",
                    outputMarkdown = "**Local Backup & Export**\n\n$summary",
                    isError = false
                )
            },
            onDismiss = { showInlineBackupSheet = false }
        )
    }

    if (showInlineMemorySheet) {
        AiMemorySheet(
            memories = memories,
            memoryEnabled = settings.aiMemoryEnabled,
            onToggleMemoryEnabled = { enabled ->
                settingsRepository?.let { repo ->
                    scope.launch { repo.setAiMemoryEnabled(enabled) }
                }
            },
            onAddMemory = { content, category -> viewModel.addMemory(content, category) },
            onTogglePinned = { id, pinned -> viewModel.toggleMemoryPinned(id, pinned) },
            onToggleActive = { id, active -> viewModel.toggleMemoryActive(id, active) },
            onDeleteMemory = { id -> viewModel.deleteMemory(id) },
            onClearAll = { viewModel.clearAllMemories() },
            onDismiss = { showInlineMemorySheet = false }
        )
    }

    if (showInlineWhatsNewSheet) {
        WhatsNewSheet(
            onOpenMemory = {
                showInlineWhatsNewSheet = false
                if (onOpenMemory != null) onOpenMemory()
                else showInlineMemorySheet = true
            },
            onDismiss = { showInlineWhatsNewSheet = false }
        )
    }
}

@Composable
private fun FlatAiAvatar(modifier: Modifier = Modifier) {
    SaasBrandMonogram(
        size = 30.dp,
        cornerRadius = 8.dp,
        modifier = modifier
    )
}

@Composable
private fun SaasChatBubble(
    message: ChatMessageEntity,
    isSpeaking: Boolean = false,
    onToggleSpeak: (() -> Unit)? = null,
    onCopy: () -> Unit,
    onSaveToNote: (() -> Unit)? = null,
    onUseAsThumbnail: (() -> Unit)? = null,
    onSaveInlineMedia: ((File) -> Unit)? = null,
    onShareInlineMedia: ((File) -> Unit)? = null
) {
    val isUser = message.role == "user"
    if (isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End,
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.widthIn(max = 286.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.Top,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Text(
                        text = ">",
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = message.content,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontFamily = if (message.content.trimStart().startsWith("/")) {
                                MonoFontFamily
                            } else {
                                MaterialTheme.typography.bodyMedium.fontFamily
                            }
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = "You",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    } else {
        val inlineMedia = remember(message.content) { ChatInlineMediaCodec.parse(message.content) }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.Top
        ) {
            FlatAiAvatar(modifier = Modifier.padding(top = 2.dp))
            Spacer(modifier = Modifier.width(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(
                    width = 1.dp,
                    color = if (isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
                ),
                shadowElevation = 0.dp,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(modifier = Modifier.padding(start = 14.dp, end = 10.dp, top = 12.dp, bottom = 4.dp)) {
                    if (inlineMedia != null) {
                        val mediaFile = File(inlineMedia.filePath)
                        if (mediaFile.exists()) {
                            ClaudeAnimatedImageReveal(
                                file = mediaFile,
                                contentDescription = inlineMedia.title.ifBlank { "Generated image" },
                                aspectRatio = 1.25f,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.testTag("chat_inline_media_${message.id}")
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                        if (inlineMedia.title.isNotBlank()) {
                            Text(
                                text = inlineMedia.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (inlineMedia.subtitle.isNotBlank()) {
                            Text(
                                text = inlineMedia.subtitle,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (inlineMedia.remainingText.isNotBlank()) {
                            Spacer(modifier = Modifier.height(6.dp))
                            MarkdownContent(
                                text = inlineMedia.remainingText,
                                textColor = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (mediaFile.exists() && onSaveInlineMedia != null) {
                                IconButton(
                                    onClick = { onSaveInlineMedia(mediaFile) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Download,
                                        contentDescription = "Save image to Gallery",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (mediaFile.exists() && onShareInlineMedia != null) {
                                IconButton(
                                    onClick = { onShareInlineMedia(mediaFile) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Share,
                                        contentDescription = "Share image",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            if (onUseAsThumbnail != null) {
                                IconButton(
                                    onClick = onUseAsThumbnail,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("chat_send_thumb_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DashboardCustomize,
                                        contentDescription = "Open in In-Chat Thumbnail Studio",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        MarkdownContent(
                            text = message.content,
                            textColor = MaterialTheme.colorScheme.onSurface
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (onSaveToNote != null) {
                                IconButton(
                                    onClick = onSaveToNote,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("chat_save_note_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.BookmarkAdd,
                                        contentDescription = "Save to Private Notes",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            if (onUseAsThumbnail != null) {
                                IconButton(
                                    onClick = onUseAsThumbnail,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("chat_send_thumb_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DashboardCustomize,
                                        contentDescription = "Open headline in In-Chat Thumbnail Studio",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                            if (onToggleSpeak != null) {
                                IconButton(
                                    onClick = onToggleSpeak,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("chat_speak_button_${message.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isSpeaking) Icons.Outlined.Stop else Icons.Outlined.VolumeUp,
                                        contentDescription = if (isSpeaking) "Stop reading aloud" else "Read response aloud",
                                        tint = if (isSpeaking) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onCopy,
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = "Copy response",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(17.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SaasStreamingBubble(
    text: String,
    statusLabel: String? = null,
    isGeneratingImage: Boolean = false,
    imagePrompt: String? = null,
    imageAspect: String = "1:1",
    imageModel: String = "SenseNova-U1.5-Lite",
    recalledMemoryCount: Int = 0
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top
    ) {
        FlatAiAvatar(modifier = Modifier.padding(top = 2.dp))
        Spacer(modifier = Modifier.width(10.dp))
        if (isGeneratingImage) {
            ClaudeImagePreparingCard(
                prompt = imagePrompt.orEmpty(),
                aspectRatio = imageAspect,
                modelId = imageModel,
                statusText = statusLabel,
                modifier = Modifier.widthIn(max = 310.dp)
            )
        } else {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    if (text.isBlank()) {
                        ClaudeThinkingIndicator(
                            statusText = statusLabel,
                            recalledMemoryCount = recalledMemoryCount
                        )
                    } else {
                        MarkdownContent(text = text)
                        ClaudeStreamingCaret()
                    }
                }
            }
        }
    }
}

