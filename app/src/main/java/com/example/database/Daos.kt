package com.example.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface ChatDao {
    @Query("SELECT * FROM chat_conversations ORDER BY updatedAt DESC")
    fun observeConversations(): Flow<List<ChatConversationEntity>>

    @Query("SELECT * FROM chat_conversations ORDER BY updatedAt DESC")
    suspend fun getAllConversationsOnce(): List<ChatConversationEntity>

    @Query("SELECT * FROM chat_conversations WHERE id = :conversationId LIMIT 1")
    suspend fun getConversation(conversationId: Long): ChatConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: ChatConversationEntity): Long

    @Query("UPDATE chat_conversations SET title = :title, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameConversation(id: Long, title: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE chat_conversations SET updatedAt = :updatedAt, modelId = :modelId WHERE id = :id")
    suspend fun touchConversation(id: Long, modelId: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM chat_conversations WHERE id = :id")
    suspend fun deleteConversation(id: Long)

    @Query("DELETE FROM chat_conversations")
    suspend fun clearAllConversations()

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    fun observeMessages(conversationId: Long): Flow<List<ChatMessageEntity>>

    @Query("SELECT * FROM chat_messages WHERE conversationId = :conversationId ORDER BY timestamp ASC, id ASC")
    suspend fun getMessagesOnce(conversationId: Long): List<ChatMessageEntity>

    @Query("SELECT * FROM chat_messages ORDER BY timestamp ASC, id ASC")
    suspend fun getAllMessagesOnce(): List<ChatMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: ChatMessageEntity): Long

    @Query("UPDATE chat_messages SET content = :content, isError = :isError WHERE id = :id")
    suspend fun updateMessageContent(id: Long, content: String, isError: Boolean = false)

    @Query("DELETE FROM chat_messages WHERE id = :id")
    suspend fun deleteMessage(id: Long)
}

@Dao
interface HistoryDao {
    @Query("SELECT * FROM tool_history ORDER BY timestamp DESC")
    fun observeAllHistory(): Flow<List<ToolHistoryEntity>>

    @Query("SELECT * FROM tool_history ORDER BY timestamp DESC")
    suspend fun getAllHistoryOnce(): List<ToolHistoryEntity>

    @Query(
        """
        SELECT * FROM tool_history
        WHERE title LIKE '%' || :query || '%'
           OR category LIKE '%' || :query || '%'
           OR inputSummary LIKE '%' || :query || '%'
           OR outputContent LIKE '%' || :query || '%'
        ORDER BY timestamp DESC
        """
    )
    fun searchHistory(query: String): Flow<List<ToolHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(item: ToolHistoryEntity): Long

    @Query("DELETE FROM tool_history WHERE id = :id")
    suspend fun deleteHistoryItem(id: Long)

    @Query("DELETE FROM tool_history")
    suspend fun clearAllHistory()

    @Query("SELECT * FROM recent_tools ORDER BY lastUsedAt DESC LIMIT 8")
    fun observeRecentTools(): Flow<List<RecentToolEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRecentTool(recent: RecentToolEntity)

    @Query("DELETE FROM recent_tools")
    suspend fun clearRecentTools()
}

@Dao
interface PrivateNoteDao {
    @Query("SELECT * FROM private_notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllNotes(): Flow<List<PrivateNoteEntity>>

    @Query("SELECT * FROM private_notes ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllNotesOnce(): List<PrivateNoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: PrivateNoteEntity): Long

    @Query("UPDATE private_notes SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setNotePinned(id: Long, pinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM private_notes WHERE id = :id")
    suspend fun deleteNote(id: Long)

    @Query("DELETE FROM private_notes")
    suspend fun clearAllNotes()
}

@Dao
interface PromptTemplateDao {
    @Query("SELECT * FROM prompt_templates ORDER BY usageCount DESC, updatedAt DESC")
    fun observeAllTemplates(): Flow<List<PromptTemplateEntity>>

    @Query("SELECT * FROM prompt_templates ORDER BY usageCount DESC, updatedAt DESC")
    suspend fun getAllTemplatesOnce(): List<PromptTemplateEntity>

    @Query("SELECT COUNT(*) FROM prompt_templates")
    suspend fun countTemplates(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTemplate(template: PromptTemplateEntity): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAll(templates: List<PromptTemplateEntity>)

    @Query("UPDATE prompt_templates SET usageCount = usageCount + 1, updatedAt = :updatedAt WHERE id = :id")
    suspend fun incrementUsage(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM prompt_templates WHERE id = :id")
    suspend fun deleteTemplate(id: Long)

    @Query("DELETE FROM prompt_templates")
    suspend fun clearAllTemplates()
}

@Dao
interface PinnedToolDao {
    @Query("SELECT * FROM pinned_tools ORDER BY pinnedAt ASC")
    fun observePinnedTools(): Flow<List<PinnedToolEntity>>

    @Query("SELECT * FROM pinned_tools ORDER BY pinnedAt ASC")
    suspend fun getAllPinnedToolsOnce(): List<PinnedToolEntity>

    @Query("SELECT EXISTS(SELECT 1 FROM pinned_tools WHERE toolId = :toolId)")
    suspend fun isPinned(toolId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun pinTool(entity: PinnedToolEntity)

    @Query("DELETE FROM pinned_tools WHERE toolId = :toolId")
    suspend fun unpinTool(toolId: String)

    @Query("DELETE FROM pinned_tools")
    suspend fun clearAllPinnedTools()
}

@Dao
interface GeneratedImageDao {
    @Query("SELECT * FROM generated_images ORDER BY createdAt DESC")
    fun observeAllImages(): Flow<List<GeneratedImageEntity>>

    @Query("SELECT * FROM generated_images ORDER BY createdAt DESC LIMIT :limit")
    fun observeRecentImages(limit: Int = 6): Flow<List<GeneratedImageEntity>>

    @Query("SELECT * FROM generated_images ORDER BY createdAt DESC")
    suspend fun getAllImagesOnce(): List<GeneratedImageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertImage(entity: GeneratedImageEntity): Long

    @Query("UPDATE generated_images SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: Long, favorite: Boolean)

    @Query("DELETE FROM generated_images WHERE id = :id")
    suspend fun deleteImage(id: Long)

    @Query("DELETE FROM generated_images")
    suspend fun clearAllImages()
}

@Dao
interface AiMemoryDao {
    @Query("SELECT * FROM ai_memories ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllMemories(): Flow<List<AiMemoryEntity>>

    @Query("SELECT * FROM ai_memories WHERE isActive = 1 ORDER BY isPinned DESC, updatedAt DESC LIMIT :limit")
    suspend fun getActiveMemoriesOnce(limit: Int = 30): List<AiMemoryEntity>

    @Query("SELECT * FROM ai_memories ORDER BY isPinned DESC, updatedAt DESC")
    suspend fun getAllMemoriesOnce(): List<AiMemoryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMemory(entity: AiMemoryEntity): Long

    @Query("UPDATE ai_memories SET content = :content, category = :category, updatedAt = :updatedAt WHERE id = :id")
    suspend fun updateMemoryContent(
        id: Long,
        content: String,
        category: String,
        updatedAt: Long = System.currentTimeMillis()
    )

    @Query("UPDATE ai_memories SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: Long, pinned: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE ai_memories SET isActive = :active, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setActive(id: Long, active: Boolean, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM ai_memories WHERE id = :id")
    suspend fun deleteMemory(id: Long)

    @Query("DELETE FROM ai_memories WHERE LOWER(content) LIKE '%' || LOWER(:keyword) || '%'")
    suspend fun deleteMatchingKeyword(keyword: String): Int

    @Query("DELETE FROM ai_memories")
    suspend fun clearAllMemories()
}
