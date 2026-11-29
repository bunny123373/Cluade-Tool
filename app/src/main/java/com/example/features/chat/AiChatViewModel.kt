package com.example.features.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.ai.AiPromptBuilder
import com.example.data.AiMemoryRepository
import com.example.data.ChatRepository
import com.example.data.GeneratedImageRepository
import com.example.data.HistoryRepository
import com.example.data.SettingsRepository
import com.example.database.AiMemoryEntity
import com.example.database.ChatConversationEntity
import com.example.database.ChatMessageEntity
import com.example.domain.AiStreamEvent
import com.example.domain.AppSettings
import com.example.domain.ChatPromptMessage
import com.example.features.memory.AiMemoryExtractor
import com.example.network.ImageGenerationService
import com.example.network.ImageModelResolver
import com.example.network.XKiroAiService
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class AiChatUiState(
    val activeConversationId: Long? = null,
    val isStreaming: Boolean = false,
    val isGeneratingImage: Boolean = false,
    val generatingImagePrompt: String? = null,
    val generatingImageAspect: String = "1:1",
    val generatingImageModel: String = "",
    val streamingBuffer: String = "",
    val inlineStatusMessage: String? = null,
    val recalledMemoryCount: Int = 0,
    val lastSavedMemoryNotice: String? = null,
    val errorMessage: String? = null,
    val isConfigError: Boolean = false,
    val lastUserPrompt: String? = null,
    val attachmentDraft: ChatAttachmentDraft? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AiChatViewModel(
    private val chatRepository: ChatRepository,
    private val historyRepository: HistoryRepository,
    private val settingsRepository: SettingsRepository,
    private val aiService: XKiroAiService,
    private val imageService: ImageGenerationService? = null,
    private val generatedImageRepository: GeneratedImageRepository? = null,
    private val aiMemoryRepository: AiMemoryRepository? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(AiChatUiState())
    val uiState: StateFlow<AiChatUiState> = _uiState.asStateFlow()

    val settings: StateFlow<AppSettings> = settingsRepository.settings.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        AppSettings()
    )

    val cachedModels: StateFlow<List<String>> = settingsRepository.cachedModels.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    val memories: StateFlow<List<AiMemoryEntity>> =
        (aiMemoryRepository?.memories ?: flowOf(emptyList())).stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    val conversations: StateFlow<List<ChatConversationEntity>> = chatRepository.conversations.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList()
    )

    private val activeConvIdFlow = MutableStateFlow<Long?>(null)

    val messages: StateFlow<List<ChatMessageEntity>> = activeConvIdFlow
        .flatMapLatest { id ->
            if (id == null) flowOf(emptyList())
            else chatRepository.observeMessages(id)
        }
        .stateIn(
            viewModelScope,
            SharingStarted.WhileSubscribed(5000),
            emptyList()
        )

    private var streamJob: Job? = null
    private var lastGroundedOverride: String? = null
    private var lastSystemOverride: String? = null

    private val _draftPrompt = MutableStateFlow<String?>(null)
    val draftPrompt: StateFlow<String?> = _draftPrompt.asStateFlow()

    fun prefillPrompt(text: String) {
        val cleaned = text.trim()
        if (cleaned.isNotEmpty()) {
            _draftPrompt.value = cleaned
        }
    }

    fun consumeDraftPrompt() {
        _draftPrompt.value = null
    }

    fun setAttachmentDraft(draft: ChatAttachmentDraft?) {
        _uiState.update { it.copy(attachmentDraft = draft) }
    }

    fun updateAttachmentText(updatedText: String) {
        _uiState.update { state ->
            val current = state.attachmentDraft ?: return@update state
            state.copy(attachmentDraft = current.copy(extractedText = updatedText, errorMessage = null))
        }
    }

    fun clearAttachment() {
        _uiState.update { it.copy(attachmentDraft = null) }
    }

    fun dismissSavedMemoryNotice() {
        _uiState.update { it.copy(lastSavedMemoryNotice = null) }
    }

    fun addMemory(content: String, category: String = "General", isPinned: Boolean = false) {
        val repo = aiMemoryRepository ?: return
        val cleaned = content.trim()
        if (cleaned.length < 3) return
        viewModelScope.launch {
            repo.rememberFact(
                content = cleaned,
                category = category.ifBlank { AiMemoryExtractor.classifyCategory(cleaned) },
                isPinned = isPinned,
                sourceConversationId = activeConvIdFlow.value
            )
            _uiState.update { it.copy(lastSavedMemoryNotice = cleaned) }
        }
    }

    fun toggleMemoryPinned(id: Long, pinned: Boolean) {
        val repo = aiMemoryRepository ?: return
        viewModelScope.launch { repo.togglePinned(id, pinned) }
    }

    fun toggleMemoryActive(id: Long, active: Boolean) {
        val repo = aiMemoryRepository ?: return
        viewModelScope.launch { repo.toggleActive(id, active) }
    }

    fun deleteMemory(id: Long) {
        val repo = aiMemoryRepository ?: return
        viewModelScope.launch { repo.deleteMemory(id) }
    }

    fun clearAllMemories() {
        val repo = aiMemoryRepository ?: return
        viewModelScope.launch {
            repo.clearAllMemories()
            _uiState.update { it.copy(lastSavedMemoryNotice = null) }
        }
    }

    fun forgetMemoryCommand(rawCommand: String, keyword: String) {
        val repo = aiMemoryRepository
        val cleanKeyword = keyword.trim()
        if (repo == null || cleanKeyword.isEmpty()) {
            sendLocalOfflineCommand(
                commandDisplay = rawCommand,
                outputMarkdown = "Provide a keyword to forget, e.g. `/forget coffee`.",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            val removed = repo.forgetByKeyword(cleanKeyword)
            val reply = if (removed > 0) {
                "**AI Memory Updated**\n\nForgot **$removed** saved memory item(s) matching `$cleanKeyword`."
            } else {
                "No saved AI memories matched `$cleanKeyword`."
            }
            sendLocalOfflineCommand(
                commandDisplay = rawCommand,
                outputMarkdown = reply,
                isError = false
            )
        }
    }

    fun rememberMemoryCommand(rawCommand: String, fact: String) {
        val repo = aiMemoryRepository
        val cleaned = fact.trim()
        if (repo == null || cleaned.length < 3) {
            sendLocalOfflineCommand(
                commandDisplay = rawCommand,
                outputMarkdown = "Provide a fact to remember, e.g. `/remember My name is Balu and I build Android apps`.",
                isError = true
            )
            return
        }
        viewModelScope.launch {
            val category = AiMemoryExtractor.classifyCategory(cleaned)
            repo.rememberFact(
                content = cleaned,
                category = category,
                isPinned = false,
                sourceConversationId = activeConvIdFlow.value
            )
            _uiState.update { it.copy(lastSavedMemoryNotice = cleaned) }
            sendLocalOfflineCommand(
                commandDisplay = rawCommand,
                outputMarkdown = "**Saved to Persistent AI Memory (`$category`)**\n\n> $cleaned\n\nI will remember this across future chats.",
                isError = false
            )
        }
    }

    fun selectConversation(conversationId: Long) {
        stopGeneration()
        lastGroundedOverride = null
        activeConvIdFlow.value = conversationId
        _uiState.update {
            it.copy(
                activeConversationId = conversationId,
                errorMessage = null,
                isConfigError = false
            )
        }
    }

    fun startNewConversation() {
        stopGeneration()
        lastGroundedOverride = null
        activeConvIdFlow.value = null
        _uiState.update {
            it.copy(
                activeConversationId = null,
                errorMessage = null,
                isConfigError = false,
                streamingBuffer = "",
                isGeneratingImage = false,
                generatingImagePrompt = null,
                attachmentDraft = null
            )
        }
    }

    fun renameConversation(id: Long, newTitle: String) {
        viewModelScope.launch {
            chatRepository.renameConversation(id, newTitle)
        }
    }

    fun deleteConversation(id: Long) {
        viewModelScope.launch {
            if (activeConvIdFlow.value == id) {
                stopGeneration()
                activeConvIdFlow.value = null
                _uiState.update { it.copy(activeConversationId = null) }
            }
            chatRepository.deleteConversation(id)
        }
    }

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            settingsRepository.saveSelectedModel(modelId)
        }
    }

    fun sendLocalOfflineCommand(commandDisplay: String, outputMarkdown: String, isError: Boolean = false) {
        val cmdText = commandDisplay.trim()
        if (cmdText.isEmpty() || _uiState.value.isStreaming) return

        viewModelScope.launch {
            val currentSettings = settings.value
            val convId = activeConvIdFlow.value ?: run {
                val title = cmdText.take(44)
                val newId = chatRepository.createConversation(
                    title = title,
                    modelId = currentSettings.aiConfig.modelId.ifBlank { "offline-cli" }
                )
                activeConvIdFlow.value = newId
                _uiState.update { it.copy(activeConversationId = newId) }
                newId
            }

            chatRepository.insertMessage(convId, "user", cmdText)
            chatRepository.insertMessage(convId, "assistant", outputMarkdown, isError = isError)
            chatRepository.touchConversation(convId, currentSettings.aiConfig.modelId.ifBlank { "offline-cli" })
            historyRepository.recordRecentTool("ai_chat")
            _uiState.update { it.copy(errorMessage = null, isConfigError = false) }
        }
    }

    fun postInlineMediaMessage(
        userDisplay: String,
        imageFile: File,
        title: String,
        subtitle: String = ""
    ) {
        if (_uiState.value.isStreaming) return
        val encoded = ChatInlineMediaCodec.encode(
            filePath = imageFile.absolutePath,
            title = title,
            subtitle = subtitle
        )
        sendLocalOfflineCommand(
            commandDisplay = userDisplay,
            outputMarkdown = encoded,
            isError = false
        )
    }

    fun generateImageInline(
        rawUserCommand: String,
        prompt: String,
        aspectRatio: String = "1:1"
    ) {
        val cleanedPrompt = prompt.trim()
        if (cleanedPrompt.isEmpty() || _uiState.value.isStreaming) return
        val service = imageService ?: run {
            sendLocalOfflineCommand(
                commandDisplay = rawUserCommand,
                outputMarkdown = "Image generation service is unavailable.",
                isError = true
            )
            return
        }

        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val currentSettings = settings.value
            val normalizedModel = ImageModelResolver.normalizeImageModelId(currentSettings.imageConfig.modelId)
            val convId = activeConvIdFlow.value ?: run {
                val title = rawUserCommand.take(44)
                val newId = chatRepository.createConversation(
                    title = title,
                    modelId = currentSettings.aiConfig.modelId.ifBlank { normalizedModel }
                )
                activeConvIdFlow.value = newId
                _uiState.update { it.copy(activeConversationId = newId) }
                newId
            }

            chatRepository.insertMessage(convId, "user", rawUserCommand)
            chatRepository.touchConversation(convId, currentSettings.aiConfig.modelId.ifBlank { normalizedModel })
            historyRepository.recordRecentTool("ai_image_gen")

            _uiState.update {
                it.copy(
                    isStreaming = true,
                    isGeneratingImage = true,
                    generatingImagePrompt = cleanedPrompt,
                    generatingImageAspect = aspectRatio,
                    generatingImageModel = normalizedModel,
                    streamingBuffer = "",
                    inlineStatusMessage = "Preparing artwork ($aspectRatio)…",
                    errorMessage = null,
                    isConfigError = false
                )
            }

            val result = service.generateImage(
                config = currentSettings.imageConfig.copy(modelId = normalizedModel),
                prompt = cleanedPrompt,
                style = "Default",
                aspectRatio = aspectRatio,
                onStatusUpdate = { status ->
                    _uiState.update { it.copy(inlineStatusMessage = status) }
                }
            )

            result.onSuccess { file ->
                generatedImageRepository?.recordImage(
                    filePath = file.absolutePath,
                    prompt = cleanedPrompt,
                    style = "Default",
                    aspectRatio = aspectRatio,
                    modelId = normalizedModel,
                    sourceType = "sensenova"
                )
                val encoded = ChatInlineMediaCodec.encode(
                    filePath = file.absolutePath,
                    title = cleanedPrompt,
                    subtitle = "$normalizedModel • $aspectRatio"
                )
                chatRepository.insertMessage(convId, "assistant", encoded)
                chatRepository.touchConversation(convId, currentSettings.aiConfig.modelId.ifBlank { normalizedModel })
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        isGeneratingImage = false,
                        generatingImagePrompt = null,
                        streamingBuffer = "",
                        inlineStatusMessage = null
                    )
                }
            }.onFailure { err ->
                val isConfig = err is IllegalStateException
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        isGeneratingImage = false,
                        generatingImagePrompt = null,
                        streamingBuffer = "",
                        inlineStatusMessage = null,
                        errorMessage = err.message ?: "Image generation failed.",
                        isConfigError = isConfig
                    )
                }
            }
        }
    }

    fun sendMessage(
        rawText: String,
        overridePromptForAi: String? = null,
        customSystemPrompt: String? = null
    ) {
        val text = rawText.trim()
        val activeAttachment = _uiState.value.attachmentDraft?.takeIf {
            !it.isExtracting && it.errorMessage == null && it.extractedText.isNotBlank()
        }
        val effectiveQuestion = when {
            text.isNotEmpty() -> text
            activeAttachment != null -> "Analyze and summarize this attached ${activeAttachment.type.badgeLabel}."
            else -> return
        }
        if (_uiState.value.isStreaming) return

        val visibleUserText = if (activeAttachment != null) {
            ChatAttachmentExtractor.buildVisibleUserMessage(effectiveQuestion, activeAttachment)
        } else {
            effectiveQuestion
        }

        val groundedAiPayload = when {
            activeAttachment != null -> ChatAttachmentExtractor.buildGroundedPromptPayload(
                overridePromptForAi ?: effectiveQuestion,
                activeAttachment
            )
            !overridePromptForAi.isNullOrBlank() -> overridePromptForAi
            else -> null
        }

        viewModelScope.launch {
            val currentSettings = settings.value
            val convId = activeConvIdFlow.value ?: run {
                val title = effectiveQuestion.take(44).let { if (effectiveQuestion.length > 44) "$it…" else it }
                val newId = chatRepository.createConversation(
                    title = title,
                    modelId = currentSettings.aiConfig.modelId
                )
                activeConvIdFlow.value = newId
                _uiState.update { it.copy(activeConversationId = newId) }
                newId
            }

            // Automatically detect and persist durable facts & preferences when AI Memory is active
            var newlySavedFact: String? = null
            if (currentSettings.aiMemoryEnabled && !currentSettings.privateModeNoHistory && aiMemoryRepository != null) {
                val candidates = AiMemoryExtractor.extractCandidates(effectiveQuestion)
                candidates.forEach { candidate ->
                    val savedId = aiMemoryRepository.rememberFact(
                        content = candidate.content,
                        category = candidate.category,
                        sourceConversationId = convId
                    )
                    if (savedId > 0L && newlySavedFact == null) {
                        newlySavedFact = candidate.content
                    }
                }
            }

            chatRepository.insertMessage(convId, "user", visibleUserText)
            chatRepository.touchConversation(convId, currentSettings.aiConfig.modelId)
            historyRepository.recordRecentTool("ai_chat")
            lastGroundedOverride = groundedAiPayload
            lastSystemOverride = customSystemPrompt
            _uiState.update {
                it.copy(
                    lastUserPrompt = visibleUserText,
                    lastSavedMemoryNotice = newlySavedFact ?: it.lastSavedMemoryNotice,
                    errorMessage = null,
                    isConfigError = false,
                    attachmentDraft = null
                )
            }

            runAssistantStream(convId, groundedAiPayload, customSystemPrompt)
        }
    }

    fun regenerateLastResponse() {
        val convId = activeConvIdFlow.value ?: return
        if (_uiState.value.isStreaming) return

        viewModelScope.launch {
            val currentMessages = chatRepository.getMessagesOnce(convId)
            val lastMessage = currentMessages.lastOrNull() ?: return@launch
            if (lastMessage.role == "assistant") {
                chatRepository.deleteMessage(lastMessage.id)
            }
            runAssistantStream(convId, lastGroundedOverride, lastSystemOverride)
        }
    }

    fun retryLastRequest() {
        val convId = activeConvIdFlow.value ?: return
        if (_uiState.value.isStreaming) return
        viewModelScope.launch {
            val currentMessages = chatRepository.getMessagesOnce(convId)
            val last = currentMessages.lastOrNull()
            if (last != null && last.isError) {
                chatRepository.deleteMessage(last.id)
            }
            runAssistantStream(convId, lastGroundedOverride, lastSystemOverride)
        }
    }

    fun stopGeneration() {
        val job = streamJob
        if (job != null && job.isActive) {
            job.cancel()
            val partial = _uiState.value.streamingBuffer.trim()
            val convId = activeConvIdFlow.value
            if (convId != null && partial.isNotEmpty()) {
                viewModelScope.launch {
                    chatRepository.insertMessage(convId, "assistant", partial)
                }
            }
        }
        streamJob = null
        _uiState.update {
            it.copy(
                isStreaming = false,
                isGeneratingImage = false,
                generatingImagePrompt = null,
                streamingBuffer = "",
                inlineStatusMessage = null
            )
        }
    }

    private fun runAssistantStream(
        conversationId: Long,
        lastTurnContentOverride: String? = null,
        systemPromptOverride: String? = null
    ) {
        streamJob?.cancel()
        streamJob = viewModelScope.launch {
            val currentSettings = settings.value
            val historyMessages = chatRepository.getMessagesOnce(conversationId)
                .filter { !it.isError }
                .takeLast(24)

            val lastUserIdx = historyMessages.indexOfLast { it.role == "user" }

            // Recall saved persistent memories & recent cross-chat topics when AI Memory is enabled
            val rememberedFacts: List<String>
            val recentHints: List<String>
            if (currentSettings.aiMemoryEnabled && aiMemoryRepository != null) {
                rememberedFacts = aiMemoryRepository.getActiveMemoriesOnce(25)
                    .map { "[${it.category}] ${it.content}" }
                recentHints = chatRepository.getAllConversationsOnce()
                    .filter { it.id != conversationId && it.title.isNotBlank() }
                    .take(5)
                    .map { "Previous chat topic: ${it.title}" }
            } else {
                rememberedFacts = emptyList()
                recentHints = emptyList()
            }

            val resolvedSystemPrompt = if (!systemPromptOverride.isNullOrBlank()) {
                AiPromptBuilder.appendMemoryContext(
                    baseSystemPrompt = systemPromptOverride,
                    rememberedFacts = rememberedFacts,
                    recentConversationHints = recentHints
                )
            } else {
                AiPromptBuilder.buildChatSystemPrompt(
                    defaultOutputLanguage = currentSettings.defaultOutputLanguage,
                    rememberedFacts = rememberedFacts,
                    recentConversationHints = recentHints
                )
            }

            val promptList = buildList {
                add(
                    ChatPromptMessage(
                        role = "system",
                        content = resolvedSystemPrompt
                    )
                )
                historyMessages.forEachIndexed { idx, msg ->
                    val contentForModel = if (idx == lastUserIdx && !lastTurnContentOverride.isNullOrBlank()) {
                        lastTurnContentOverride
                    } else {
                        msg.content
                    }
                    add(ChatPromptMessage(role = msg.role, content = contentForModel))
                }
            }

            _uiState.update {
                it.copy(
                    isStreaming = true,
                    isGeneratingImage = false,
                    generatingImagePrompt = null,
                    streamingBuffer = "",
                    inlineStatusMessage = null,
                    recalledMemoryCount = rememberedFacts.size,
                    errorMessage = null,
                    isConfigError = false
                )
            }

            val accumulated = StringBuilder()
            var receivedError = false

            aiService.streamChatCompletion(
                config = currentSettings.aiConfig,
                messages = promptList
            ).collect { event ->
                when (event) {
                    is AiStreamEvent.Delta -> {
                        accumulated.append(event.text)
                        _uiState.update { it.copy(streamingBuffer = accumulated.toString()) }
                    }
                    is AiStreamEvent.Completed -> {
                        val finalContent = accumulated.toString().trim()
                        if (finalContent.isNotEmpty()) {
                            chatRepository.insertMessage(conversationId, "assistant", finalContent)
                            chatRepository.touchConversation(conversationId, currentSettings.aiConfig.modelId)
                        }
                        _uiState.update {
                            it.copy(
                                isStreaming = false,
                                streamingBuffer = "",
                                inlineStatusMessage = null
                            )
                        }
                    }
                    is AiStreamEvent.Error -> {
                        receivedError = true
                        val partial = accumulated.toString().trim()
                        if (partial.isNotEmpty()) {
                            chatRepository.insertMessage(conversationId, "assistant", partial)
                        }
                        _uiState.update {
                            it.copy(
                                isStreaming = false,
                                streamingBuffer = "",
                                inlineStatusMessage = null,
                                errorMessage = event.userMessage,
                                isConfigError = event.isConfigIssue
                            )
                        }
                    }
                }
            }

            if (!receivedError && _uiState.value.isStreaming) {
                val finalContent = accumulated.toString().trim()
                if (finalContent.isNotEmpty()) {
                    chatRepository.insertMessage(conversationId, "assistant", finalContent)
                }
                _uiState.update {
                    it.copy(
                        isStreaming = false,
                        streamingBuffer = "",
                        inlineStatusMessage = null
                    )
                }
            }
        }
    }

    class Factory(
        private val chatRepository: ChatRepository,
        private val historyRepository: HistoryRepository,
        private val settingsRepository: SettingsRepository,
        private val aiService: XKiroAiService,
        private val imageService: ImageGenerationService? = null,
        private val generatedImageRepository: GeneratedImageRepository? = null,
        private val aiMemoryRepository: AiMemoryRepository? = null
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AiChatViewModel(
                chatRepository = chatRepository,
                historyRepository = historyRepository,
                settingsRepository = settingsRepository,
                aiService = aiService,
                imageService = imageService,
                generatedImageRepository = generatedImageRepository,
                aiMemoryRepository = aiMemoryRepository
            ) as T
        }
    }
}
