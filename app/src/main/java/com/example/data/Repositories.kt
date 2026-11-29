package com.example.data

import com.example.core.OutputLanguage
import com.example.core.SettingsDataStore
import com.example.core.UiLanguage
import com.example.database.ChatConversationEntity
import com.example.database.ChatDao
import com.example.database.ChatMessageEntity
import com.example.database.HistoryDao
import com.example.database.RecentToolEntity
import com.example.database.ToolHistoryEntity
import com.example.domain.AppSettings
import kotlinx.coroutines.flow.Flow

class ChatRepository(private val chatDao: ChatDao) {
    val conversations: Flow<List<ChatConversationEntity>> = chatDao.observeConversations()

    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>> =
        chatDao.observeMessages(conversationId)

    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity> =
        chatDao.getMessagesOnce(conversationId)

    suspend fun getAllConversationsOnce(): List<ChatConversationEntity> =
        chatDao.getAllConversationsOnce()

    suspend fun createConversation(title: String, modelId: String): Long =
        chatDao.insertConversation(
            ChatConversationEntity(
                title = title,
                modelId = modelId
            )
        )

    suspend fun renameConversation(id: Long, newTitle: String) {
        val cleaned = newTitle.trim()
        if (cleaned.isNotEmpty()) {
            chatDao.renameConversation(id, cleaned)
        }
    }

    suspend fun touchConversation(id: Long, modelId: String) =
        chatDao.touchConversation(id, modelId)

    suspend fun deleteConversation(id: Long) = chatDao.deleteConversation(id)

    suspend fun clearAllConversations() = chatDao.clearAllConversations()

    suspend fun insertMessage(
        conversationId: Long,
        role: String,
        content: String,
        isError: Boolean = false
    ): Long = chatDao.insertMessage(
        ChatMessageEntity(
            conversationId = conversationId,
            role = role,
            content = content,
            isError = isError
        )
    )

    suspend fun updateMessage(id: Long, content: String, isError: Boolean = false) =
        chatDao.updateMessageContent(id, content, isError)

    suspend fun deleteMessage(id: Long) = chatDao.deleteMessage(id)
}

class HistoryRepository(
    private val historyDao: HistoryDao,
    private val isPrivateMode: suspend () -> Boolean = { false }
) {
    val allHistory: Flow<List<ToolHistoryEntity>> = historyDao.observeAllHistory()
    val recentTools: Flow<List<RecentToolEntity>> = historyDao.observeRecentTools()

    fun searchHistory(query: String): Flow<List<ToolHistoryEntity>> =
        if (query.isBlank()) historyDao.observeAllHistory()
        else historyDao.searchHistory(query.trim())

    suspend fun recordHistory(
        toolId: String,
        category: String,
        title: String,
        inputSummary: String,
        outputContent: String
    ): Long {
        if (isPrivateMode()) return -1L
        return historyDao.insertHistory(
            ToolHistoryEntity(
                toolId = toolId,
                category = category,
                title = title,
                inputSummary = inputSummary,
                outputContent = outputContent
            )
        )
    }

    suspend fun deleteHistoryItem(id: Long) = historyDao.deleteHistoryItem(id)

    suspend fun clearAllHistory() = historyDao.clearAllHistory()

    suspend fun recordRecentTool(toolId: String) {
        if (isPrivateMode()) return
        historyDao.upsertRecentTool(RecentToolEntity(toolId = toolId, lastUsedAt = System.currentTimeMillis()))
    }

    suspend fun clearRecentTools() = historyDao.clearRecentTools()
}

class SettingsRepository(private val dataStore: SettingsDataStore) {
    val settings: Flow<AppSettings> = dataStore.settingsFlow
    val cachedModels: Flow<List<String>> = dataStore.savedModelsFlow

    suspend fun setDarkTheme(enabled: Boolean) = dataStore.setDarkTheme(enabled)
    suspend fun setUiLanguage(language: UiLanguage) = dataStore.setUiLanguage(language)
    suspend fun setDefaultOutputLanguage(language: OutputLanguage) =
        dataStore.setDefaultOutputLanguage(language)

    suspend fun setPrivacyScreenShield(enabled: Boolean) = dataStore.setPrivacyScreenShield(enabled)
    suspend fun setPrivateModeNoHistory(enabled: Boolean) = dataStore.setPrivateModeNoHistory(enabled)
    suspend fun setAiMemoryEnabled(enabled: Boolean) = dataStore.setAiMemoryEnabled(enabled)

    suspend fun saveAiConfig(baseUrl: String, apiKey: String, modelId: String) =
        dataStore.saveAiConfig(baseUrl, apiKey, modelId)

    suspend fun clearXkiroApiKey() = dataStore.clearXkiroApiKey()

    suspend fun saveSelectedModel(modelId: String) = dataStore.saveSelectedModel(modelId)
    suspend fun saveSelectedImageModel(modelId: String) = dataStore.saveSelectedImageModel(modelId)
    suspend fun saveCachedModels(models: List<String>) = dataStore.saveCachedModels(models)

    suspend fun saveImageConfig(baseUrl: String, apiKey: String, modelId: String) =
        dataStore.saveImageConfig(baseUrl, apiKey, modelId)

    suspend fun clearImageApiKey() = dataStore.clearImageApiKey()

    suspend fun saveBgRemovalConfig(
        endpointUrl: String,
        apiKey: String,
        authHeaderName: String,
        useBearerPrefix: Boolean
    ) = dataStore.saveBgRemovalConfig(endpointUrl, apiKey, authHeaderName, useBearerPrefix)

    suspend fun clearBgRemovalApiKey() = dataStore.clearBgRemovalApiKey()
    suspend fun wipeAllStoredApiKeys() = dataStore.wipeAllStoredApiKeys()

    suspend fun setLastSeenVersionCode(versionCode: Int) =
        dataStore.setLastSeenVersionCode(versionCode)
}

object PromptTemplateHelper {
    private val placeholderRegex = Regex("\\{\\{\\s*([a-zA-Z0-9_\\s-]+?)\\s*\\}\\}")

    fun extractVariables(templateBody: String): List<String> {
        return placeholderRegex.findAll(templateBody)
            .map { it.groupValues[1].trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .toList()
    }

    fun renderTemplate(templateBody: String, values: Map<String, String>): String {
        return placeholderRegex.replace(templateBody) { match ->
            val key = match.groupValues[1].trim()
            values[key]?.takeIf { it.isNotBlank() } ?: match.value
        }
    }

    fun starterTemplates(): List<com.example.database.PromptTemplateEntity> = listOf(
        com.example.database.PromptTemplateEntity(
            title = "Telugu + English Video Hook",
            category = "Creator",
            description = "Write 5 scroll-stopping hooks for YouTube Shorts or Reels.",
            promptBody = "Write 5 catchy 3-second opening hooks in {{language}} for a short video about {{topic}}. Target audience: {{audience}}.",
            isBuiltIn = true
        ),
        com.example.database.PromptTemplateEntity(
            title = "Polite Professional Reply",
            category = "Work",
            description = "Draft a crisp email or WhatsApp reply in seconds.",
            promptBody = "Write a {{tone}} reply for {{channel}} regarding: {{context}}. Keep it clear, respectful, and under 120 words.",
            isBuiltIn = true
        ),
        com.example.database.PromptTemplateEntity(
            title = "Explain Like I'm New",
            category = "Study",
            description = "Break down any complex concept simply with examples.",
            promptBody = "Explain {{concept}} in simple {{language}} using a real-world analogy, 5 bullet points, and 3 quick self-check questions.",
            isBuiltIn = true
        ),
        com.example.database.PromptTemplateEntity(
            title = "Code Review & Fix",
            category = "Coding",
            description = "Audit code for bugs, edge cases, and cleaner Kotlin/JS.",
            promptBody = "Review this {{stack}} code for bugs, performance issues, and edge cases, then show the improved version:\n\n{{code}}",
            isBuiltIn = true
        )
    )
}

class VaultRepository(
    private val privateNoteDao: com.example.database.PrivateNoteDao,
    private val promptTemplateDao: com.example.database.PromptTemplateDao
) {
    val notes: Flow<List<com.example.database.PrivateNoteEntity>> = privateNoteDao.observeAllNotes()
    val templates: Flow<List<com.example.database.PromptTemplateEntity>> = promptTemplateDao.observeAllTemplates()

    suspend fun saveNote(
        id: Long = 0,
        title: String,
        content: String,
        tag: String = "General",
        isPinned: Boolean = false
    ): Long {
        val now = System.currentTimeMillis()
        val safeTitle = title.trim().ifBlank { content.trim().take(36).ifBlank { "Untitled Note" } }
        return privateNoteDao.upsertNote(
            com.example.database.PrivateNoteEntity(
                id = id,
                title = safeTitle,
                content = content.trim(),
                tag = tag.trim().ifBlank { "General" },
                isPinned = isPinned,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun toggleNotePin(id: Long, pinned: Boolean) = privateNoteDao.setNotePinned(id, pinned)
    suspend fun deleteNote(id: Long) = privateNoteDao.deleteNote(id)
    suspend fun clearAllNotes() = privateNoteDao.clearAllNotes()

    suspend fun ensureStarterTemplatesSeeded() {
        if (promptTemplateDao.countTemplates() == 0) {
            promptTemplateDao.insertAll(PromptTemplateHelper.starterTemplates())
        }
    }

    suspend fun saveTemplate(
        id: Long = 0,
        title: String,
        category: String,
        description: String,
        promptBody: String
    ): Long {
        return promptTemplateDao.upsertTemplate(
            com.example.database.PromptTemplateEntity(
                id = id,
                title = title.trim().ifBlank { "Custom Prompt" },
                category = category.trim().ifBlank { "General" },
                description = description.trim(),
                promptBody = promptBody.trim(),
                isBuiltIn = false,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun recordTemplateUsage(id: Long) = promptTemplateDao.incrementUsage(id)
    suspend fun deleteTemplate(id: Long) = promptTemplateDao.deleteTemplate(id)
}

class PinnedToolsRepository(
    private val pinnedToolDao: com.example.database.PinnedToolDao
) {
    val pinnedTools: Flow<List<com.example.database.PinnedToolEntity>> = pinnedToolDao.observePinnedTools()

    suspend fun togglePin(toolId: String): Boolean {
        val currentlyPinned = pinnedToolDao.isPinned(toolId)
        if (currentlyPinned) {
            pinnedToolDao.unpinTool(toolId)
            return false
        } else {
            pinnedToolDao.pinTool(com.example.database.PinnedToolEntity(toolId = toolId))
            return true
        }
    }

    suspend fun pin(toolId: String) {
        pinnedToolDao.pinTool(com.example.database.PinnedToolEntity(toolId = toolId))
    }

    suspend fun unpin(toolId: String) {
        pinnedToolDao.unpinTool(toolId)
    }
}

class GeneratedImageRepository(
    private val dao: com.example.database.GeneratedImageDao
) {
    val allImages: Flow<List<com.example.database.GeneratedImageEntity>> = dao.observeAllImages()
    val recentImages: Flow<List<com.example.database.GeneratedImageEntity>> = dao.observeRecentImages(6)

    suspend fun recordImage(
        prompt: String,
        style: String,
        aspectRatio: String,
        modelId: String,
        filePath: String,
        sourceType: String = "sensenova"
    ): Long {
        return dao.insertImage(
            com.example.database.GeneratedImageEntity(
                prompt = prompt.trim().ifBlank { "Generated Artwork" },
                style = style.ifBlank { "Default" },
                aspectRatio = aspectRatio.ifBlank { "1:1" },
                modelId = modelId.ifBlank { SettingsDataStore.DEFAULT_IMAGE_MODEL_ID },
                filePath = filePath,
                sourceType = sourceType
            )
        )
    }

    suspend fun toggleFavorite(id: Long, favorite: Boolean) {
        dao.setFavorite(id, favorite)
    }

    suspend fun deleteImageAndFile(entity: com.example.database.GeneratedImageEntity) {
        dao.deleteImage(entity.id)
        runCatching {
            val f = java.io.File(entity.filePath)
            if (f.exists()) f.delete()
        }
    }

    suspend fun clearAllImages() {
        val existing = dao.getAllImagesOnce()
        dao.clearAllImages()
        existing.forEach { entity ->
            runCatching {
                val f = java.io.File(entity.filePath)
                if (f.exists()) f.delete()
            }
        }
    }
}

class AiMemoryRepository(
    private val dao: com.example.database.AiMemoryDao
) {
    val memories: Flow<List<com.example.database.AiMemoryEntity>> = dao.observeAllMemories()

    suspend fun getActiveMemoriesOnce(limit: Int = 30): List<com.example.database.AiMemoryEntity> =
        dao.getActiveMemoriesOnce(limit)

    suspend fun getAllMemoriesOnce(): List<com.example.database.AiMemoryEntity> =
        dao.getAllMemoriesOnce()

    /**
     * Saves a memory fact with smart case-insensitive deduplication so repeated statements
     * refresh the existing entry instead of creating duplicates.
     */
    suspend fun rememberFact(
        content: String,
        category: String = "General",
        isPinned: Boolean = false,
        sourceConversationId: Long? = null
    ): Long {
        val cleaned = content.trim().replace(Regex("\\s+"), " ").take(240)
        if (cleaned.length < 3) return -1L
        val existing = dao.getAllMemoriesOnce()
        val match = existing.firstOrNull {
            it.content.equals(cleaned, ignoreCase = true)
        }
        val now = System.currentTimeMillis()
        if (match != null) {
            val preferredContent = if (cleaned.count { it.isUpperCase() } >= match.content.count { it.isUpperCase() }) {
                cleaned
            } else {
                match.content
            }
            dao.updateMemoryContent(
                id = match.id,
                content = preferredContent,
                category = category.ifBlank { match.category },
                updatedAt = now
            )
            if (!match.isActive) dao.setActive(match.id, true, now)
            if (isPinned && !match.isPinned) dao.setPinned(match.id, true, now)
            return match.id
        }
        return dao.insertMemory(
            com.example.database.AiMemoryEntity(
                content = cleaned,
                category = category.ifBlank { "General" },
                isPinned = isPinned,
                isActive = true,
                sourceConversationId = sourceConversationId,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun togglePinned(id: Long, pinned: Boolean) = dao.setPinned(id, pinned)

    suspend fun toggleActive(id: Long, active: Boolean) = dao.setActive(id, active)

    suspend fun deleteMemory(id: Long) = dao.deleteMemory(id)

    suspend fun forgetByKeyword(keyword: String): Int {
        val q = keyword.trim()
        if (q.isEmpty()) return 0
        return dao.deleteMatchingKeyword(q)
    }

    suspend fun clearAllMemories() = dao.clearAllMemories()
}
