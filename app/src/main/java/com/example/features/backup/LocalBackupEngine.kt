package com.example.features.backup

import androidx.room.withTransaction
import com.example.database.BaluAiDatabase
import com.example.database.ChatConversationEntity
import com.example.database.ChatMessageEntity
import com.example.database.GeneratedImageEntity
import com.example.database.PinnedToolEntity
import com.example.database.PrivateNoteEntity
import com.example.database.PromptTemplateEntity
import com.example.database.ToolHistoryEntity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class LocalInventorySnapshot(
    val conversationCount: Int = 0,
    val messageCount: Int = 0,
    val noteCount: Int = 0,
    val templateCount: Int = 0,
    val historyCount: Int = 0,
    val pinnedToolCount: Int = 0,
    val galleryImageCount: Int = 0
)

enum class BackupRestoreMode {
    MERGE_KEEP_EXISTING,
    REPLACE_EXISTING
}

data class BackupRestoreSummary(
    val conversationsRestored: Int,
    val messagesRestored: Int,
    val notesRestored: Int,
    val templatesRestored: Int,
    val historyRestored: Int,
    val pinnedToolsRestored: Int,
    val mode: BackupRestoreMode
)

/**
 * 100% local on-device JSON backup/restore engine and Markdown exporter.
 * Strictly excludes encrypted API keys, Keystore aliases, and provider secrets.
 */
class LocalBackupEngine(private val database: BaluAiDatabase) {

    companion object {
        const val SCHEMA_VERSION = 1
        const val APP_IDENTIFIER = "balu_ai_tools_local_backup"
    }

    suspend fun getInventory(): LocalInventorySnapshot = withContext(Dispatchers.IO) {
        LocalInventorySnapshot(
            conversationCount = database.chatDao().getAllConversationsOnce().size,
            messageCount = database.chatDao().getAllMessagesOnce().size,
            noteCount = database.privateNoteDao().getAllNotesOnce().size,
            templateCount = database.promptTemplateDao().getAllTemplatesOnce().size,
            historyCount = database.historyDao().getAllHistoryOnce().size,
            pinnedToolCount = database.pinnedToolDao().getAllPinnedToolsOnce().size,
            galleryImageCount = database.generatedImageDao().getAllImagesOnce().size
        )
    }

    suspend fun buildBackupJson(): String = withContext(Dispatchers.IO) {
        val conversations = database.chatDao().getAllConversationsOnce()
        val messages = database.chatDao().getAllMessagesOnce()
        val notes = database.privateNoteDao().getAllNotesOnce()
        val templates = database.promptTemplateDao().getAllTemplatesOnce()
        val history = database.historyDao().getAllHistoryOnce()
        val pinned = database.pinnedToolDao().getAllPinnedToolsOnce()
        val gallery = database.generatedImageDao().getAllImagesOnce()

        val root = JSONObject().apply {
            put("app", APP_IDENTIFIER)
            put("schemaVersion", SCHEMA_VERSION)
            put("exportedAt", System.currentTimeMillis())
            put("includesApiKeys", false)
            put("conversations", JSONArray().apply {
                conversations.forEach { c ->
                    put(
                        JSONObject().apply {
                            put("id", c.id)
                            put("title", c.title)
                            put("modelId", c.modelId)
                            put("createdAt", c.createdAt)
                            put("updatedAt", c.updatedAt)
                        }
                    )
                }
            })
            put("messages", JSONArray().apply {
                messages.forEach { m ->
                    put(
                        JSONObject().apply {
                            put("conversationId", m.conversationId)
                            put("role", m.role)
                            put("content", m.content)
                            put("isError", m.isError)
                            put("timestamp", m.timestamp)
                        }
                    )
                }
            })
            put("notes", JSONArray().apply {
                notes.forEach { n ->
                    put(
                        JSONObject().apply {
                            put("title", n.title)
                            put("content", n.content)
                            put("tag", n.tag)
                            put("isPinned", n.isPinned)
                            put("createdAt", n.createdAt)
                            put("updatedAt", n.updatedAt)
                        }
                    )
                }
            })
            put("templates", JSONArray().apply {
                templates.forEach { t ->
                    put(
                        JSONObject().apply {
                            put("title", t.title)
                            put("category", t.category)
                            put("description", t.description)
                            put("promptBody", t.promptBody)
                            put("isBuiltIn", t.isBuiltIn)
                            put("usageCount", t.usageCount)
                            put("updatedAt", t.updatedAt)
                        }
                    )
                }
            })
            put("toolHistory", JSONArray().apply {
                history.forEach { h ->
                    put(
                        JSONObject().apply {
                            put("toolId", h.toolId)
                            put("category", h.category)
                            put("title", h.title)
                            put("inputSummary", h.inputSummary)
                            put("outputContent", h.outputContent)
                            put("timestamp", h.timestamp)
                        }
                    )
                }
            })
            put("pinnedTools", JSONArray().apply {
                pinned.forEach { p ->
                    put(
                        JSONObject().apply {
                            put("toolId", p.toolId)
                            put("pinnedAt", p.pinnedAt)
                        }
                    )
                }
            })
            put("galleryMetadata", JSONArray().apply {
                gallery.forEach { g ->
                    put(
                        JSONObject().apply {
                            put("prompt", g.prompt)
                            put("style", g.style)
                            put("aspectRatio", g.aspectRatio)
                            put("modelId", g.modelId)
                            put("sourceType", g.sourceType)
                            put("isFavorite", g.isFavorite)
                            put("createdAt", g.createdAt)
                        }
                    )
                }
            })
        }
        root.toString(2)
    }

    suspend fun restoreFromJson(
        rawJson: String,
        mode: BackupRestoreMode
    ): Result<BackupRestoreSummary> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawJson.trim()
            require(trimmed.startsWith("{")) { "Backup file is not a valid JSON object." }
            val root = JSONObject(trimmed)
            val appTag = root.optString("app")
            val version = root.optInt("schemaVersion", -1)
            require(appTag == APP_IDENTIFIER && version in 1..SCHEMA_VERSION) {
                "Unsupported or unrecognized Balu AI Tools backup file (schemaVersion=$version)."
            }

            val convArray = root.optJSONArray("conversations") ?: JSONArray()
            val msgArray = root.optJSONArray("messages") ?: JSONArray()
            val notesArray = root.optJSONArray("notes") ?: JSONArray()
            val templatesArray = root.optJSONArray("templates") ?: JSONArray()
            val historyArray = root.optJSONArray("toolHistory") ?: JSONArray()
            val pinnedArray = root.optJSONArray("pinnedTools") ?: JSONArray()

            var convRestored = 0
            var msgRestored = 0
            var notesRestored = 0
            var templatesRestored = 0
            var historyRestored = 0
            var pinnedRestored = 0

            database.withTransaction {
                val chatDao = database.chatDao()
                val noteDao = database.privateNoteDao()
                val templateDao = database.promptTemplateDao()
                val historyDao = database.historyDao()
                val pinnedDao = database.pinnedToolDao()

                if (mode == BackupRestoreMode.REPLACE_EXISTING) {
                    chatDao.clearAllConversations()
                    noteDao.clearAllNotes()
                    templateDao.clearAllTemplates()
                    historyDao.clearAllHistory()
                    pinnedDao.clearAllPinnedTools()
                }

                // Existing deduplication keys when merging
                val existingConvKeys = chatDao.getAllConversationsOnce()
                    .associateBy { "${it.title}|${it.createdAt}" }
                    .toMutableMap()
                val existingNoteKeys = noteDao.getAllNotesOnce()
                    .map { "${it.title}|${it.content}" }
                    .toMutableSet()
                val existingTemplateKeys = templateDao.getAllTemplatesOnce()
                    .map { "${it.title}|${it.promptBody}" }
                    .toMutableSet()
                val existingHistoryKeys = historyDao.getAllHistoryOnce()
                    .map { "${it.toolId}|${it.title}|${it.timestamp}" }
                    .toMutableSet()

                val oldToNewConvId = mutableMapOf<Long, Long>()
                val skipMessagesForOldConvIds = mutableSetOf<Long>()

                for (i in 0 until convArray.length()) {
                    val obj = convArray.optJSONObject(i) ?: continue
                    val oldId = obj.optLong("id", -1L)
                    val title = obj.optString("title").ifBlank { "Restored Chat" }
                    val modelId = obj.optString("modelId")
                    val createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                    val updatedAt = obj.optLong("updatedAt", createdAt)
                    val dedupeKey = "$title|$createdAt"

                    if (mode == BackupRestoreMode.MERGE_KEEP_EXISTING && dedupeKey in existingConvKeys) {
                        if (oldId != -1L) skipMessagesForOldConvIds += oldId
                        continue
                    }

                    val newId = chatDao.insertConversation(
                        ChatConversationEntity(
                            title = title,
                            modelId = modelId,
                            createdAt = createdAt,
                            updatedAt = updatedAt
                        )
                    )
                    if (oldId != -1L) {
                        oldToNewConvId[oldId] = newId
                    }
                    convRestored++
                }

                for (i in 0 until msgArray.length()) {
                    val obj = msgArray.optJSONObject(i) ?: continue
                    val oldConvId = obj.optLong("conversationId", -1L)
                    if (oldConvId in skipMessagesForOldConvIds) continue
                    val mappedConvId = oldToNewConvId[oldConvId] ?: continue
                    val role = obj.optString("role").ifBlank { "user" }
                    val content = obj.optString("content")
                    if (content.isBlank()) continue
                    chatDao.insertMessage(
                        ChatMessageEntity(
                            conversationId = mappedConvId,
                            role = role,
                            content = content,
                            isError = obj.optBoolean("isError", false),
                            timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                    msgRestored++
                }

                for (i in 0 until notesArray.length()) {
                    val obj = notesArray.optJSONObject(i) ?: continue
                    val title = obj.optString("title").ifBlank { "Untitled Note" }
                    val content = obj.optString("content")
                    val key = "$title|$content"
                    if (mode == BackupRestoreMode.MERGE_KEEP_EXISTING && key in existingNoteKeys) continue
                    noteDao.upsertNote(
                        PrivateNoteEntity(
                            title = title,
                            content = content,
                            tag = obj.optString("tag").ifBlank { "General" },
                            isPinned = obj.optBoolean("isPinned", false),
                            createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                    existingNoteKeys += key
                    notesRestored++
                }

                for (i in 0 until templatesArray.length()) {
                    val obj = templatesArray.optJSONObject(i) ?: continue
                    val title = obj.optString("title").ifBlank { "Prompt Template" }
                    val body = obj.optString("promptBody")
                    if (body.isBlank()) continue
                    val key = "$title|$body"
                    if (mode == BackupRestoreMode.MERGE_KEEP_EXISTING && key in existingTemplateKeys) continue
                    templateDao.upsertTemplate(
                        PromptTemplateEntity(
                            title = title,
                            category = obj.optString("category").ifBlank { "General" },
                            description = obj.optString("description"),
                            promptBody = body,
                            isBuiltIn = obj.optBoolean("isBuiltIn", false),
                            usageCount = obj.optInt("usageCount", 0),
                            updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                        )
                    )
                    existingTemplateKeys += key
                    templatesRestored++
                }

                for (i in 0 until historyArray.length()) {
                    val obj = historyArray.optJSONObject(i) ?: continue
                    val toolId = obj.optString("toolId").ifBlank { "unknown" }
                    val title = obj.optString("title").ifBlank { "History Item" }
                    val timestamp = obj.optLong("timestamp", System.currentTimeMillis())
                    val key = "$toolId|$title|$timestamp"
                    if (mode == BackupRestoreMode.MERGE_KEEP_EXISTING && key in existingHistoryKeys) continue
                    historyDao.insertHistory(
                        ToolHistoryEntity(
                            toolId = toolId,
                            category = obj.optString("category").ifBlank { "General" },
                            title = title,
                            inputSummary = obj.optString("inputSummary"),
                            outputContent = obj.optString("outputContent"),
                            timestamp = timestamp
                        )
                    )
                    existingHistoryKeys += key
                    historyRestored++
                }

                for (i in 0 until pinnedArray.length()) {
                    val obj = pinnedArray.optJSONObject(i) ?: continue
                    val toolId = obj.optString("toolId").trim()
                    if (toolId.isEmpty()) continue
                    pinnedDao.pinTool(
                        PinnedToolEntity(
                            toolId = toolId,
                            pinnedAt = obj.optLong("pinnedAt", System.currentTimeMillis())
                        )
                    )
                    pinnedRestored++
                }
            }

            BackupRestoreSummary(
                conversationsRestored = convRestored,
                messagesRestored = msgRestored,
                notesRestored = notesRestored,
                templatesRestored = templatesRestored,
                historyRestored = historyRestored,
                pinnedToolsRestored = pinnedRestored,
                mode = mode
            )
        }
    }

    suspend fun exportAllChatsMarkdown(): String = withContext(Dispatchers.IO) {
        val conversations = database.chatDao().getAllConversationsOnce()
        val messagesByConv = database.chatDao().getAllMessagesOnce().groupBy { it.conversationId }
        MarkdownExporter.formatAllConversations(conversations, messagesByConv)
    }

    suspend fun exportConversationMarkdown(conversationId: Long): String? = withContext(Dispatchers.IO) {
        val conv = database.chatDao().getConversation(conversationId) ?: return@withContext null
        val msgs = database.chatDao().getMessagesOnce(conversationId)
        MarkdownExporter.formatConversation(conv, msgs)
    }

    suspend fun exportAllNotesMarkdown(): String = withContext(Dispatchers.IO) {
        val notes = database.privateNoteDao().getAllNotesOnce()
        MarkdownExporter.formatNotes(notes)
    }
}

object MarkdownExporter {
    private fun formatTime(ms: Long): String =
        SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(ms))

    fun formatConversation(
        conversation: ChatConversationEntity,
        messages: List<ChatMessageEntity>
    ): String = buildString {
        appendLine("---")
        appendLine("title: \"${conversation.title.replace("\"", "'")}\"")
        appendLine("model: ${conversation.modelId.ifBlank { "xkiro" }}")
        appendLine("updated: ${formatTime(conversation.updatedAt)}")
        appendLine("source: Balu AI Tools (Local Export)")
        appendLine("---")
        appendLine()
        appendLine("# ${conversation.title}")
        appendLine()
        if (messages.isEmpty()) {
            appendLine("_No messages in this conversation._")
        } else {
            messages.forEach { msg ->
                val speaker = if (msg.role == "user") "You" else "Assistant"
                appendLine("### $speaker · ${formatTime(msg.timestamp)}")
                appendLine()
                appendLine(msg.content.trim())
                appendLine()
                appendLine("---")
                appendLine()
            }
        }
    }.trimEnd() + "\n"

    fun formatAllConversations(
        conversations: List<ChatConversationEntity>,
        messagesByConv: Map<Long, List<ChatMessageEntity>>
    ): String = buildString {
        appendLine("# Balu AI Tools — Local Chat Archive")
        appendLine()
        appendLine("- Exported: ${formatTime(System.currentTimeMillis())}")
        appendLine("- Total Conversations: ${conversations.size}")
        appendLine("- Privacy: Zero API keys included")
        appendLine()
        if (conversations.isEmpty()) {
            appendLine("_No saved conversations found._")
        } else {
            conversations.forEach { conv ->
                appendLine("## ${conv.title}")
                appendLine()
                appendLine("> Model: `${conv.modelId.ifBlank { "xkiro" }}` · Updated: ${formatTime(conv.updatedAt)}")
                appendLine()
                val msgs = messagesByConv[conv.id].orEmpty()
                msgs.forEach { msg ->
                    val speaker = if (msg.role == "user") "**You**" else "**Assistant**"
                    appendLine("$speaker (${formatTime(msg.timestamp)}):")
                    appendLine()
                    appendLine(msg.content.trim())
                    appendLine()
                }
                appendLine("---")
                appendLine()
            }
        }
    }.trimEnd() + "\n"

    fun formatNotes(notes: List<PrivateNoteEntity>): String = buildString {
        appendLine("# Balu AI Tools — Private Notes Export")
        appendLine()
        appendLine("- Exported: ${formatTime(System.currentTimeMillis())}")
        appendLine("- Total Notes: ${notes.size}")
        appendLine()
        if (notes.isEmpty()) {
            appendLine("_No private notes saved._")
        } else {
            notes.forEach { note ->
                val pinMark = if (note.isPinned) " [Pinned]" else ""
                appendLine("## ${note.title}$pinMark")
                appendLine()
                appendLine("> Tag: `#${note.tag}` · Updated: ${formatTime(note.updatedAt)}")
                appendLine()
                appendLine(note.content.trim())
                appendLine()
                appendLine("---")
                appendLine()
            }
        }
    }.trimEnd() + "\n"
}
