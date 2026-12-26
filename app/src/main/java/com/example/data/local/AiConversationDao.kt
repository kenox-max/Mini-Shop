package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AiConversationDao {
    @Query(
        """
        SELECT * FROM ai_conversations
        WHERE businessId = :businessId AND actorUid = :actorUid
        ORDER BY updatedAt DESC, id DESC
        """
    )
    fun observeConversations(businessId: String, actorUid: String): Flow<List<AiConversationEntity>>

    @Query(
        """
        SELECT * FROM ai_conversations
        WHERE id = :conversationId AND businessId = :businessId AND actorUid = :actorUid
        LIMIT 1
        """
    )
    suspend fun getConversationScoped(
        conversationId: Long,
        businessId: String,
        actorUid: String
    ): AiConversationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertConversation(conversation: AiConversationEntity): Long

    @Query(
        """
        UPDATE ai_conversations
        SET title = :title, lastLanguageCode = :languageCode, updatedAt = :updatedAt
        WHERE id = :conversationId AND businessId = :businessId AND actorUid = :actorUid
        """
    )
    suspend fun updateConversationMeta(
        conversationId: Long,
        businessId: String,
        actorUid: String,
        title: String,
        languageCode: String,
        updatedAt: Long
    )

    @Query(
        """
        UPDATE ai_conversations
        SET updatedAt = :updatedAt, lastLanguageCode = :languageCode
        WHERE id = :conversationId AND businessId = :businessId AND actorUid = :actorUid
        """
    )
    suspend fun touchConversation(
        conversationId: Long,
        businessId: String,
        actorUid: String,
        languageCode: String,
        updatedAt: Long
    )

    @Query(
        """
        DELETE FROM ai_conversations
        WHERE id = :conversationId AND businessId = :businessId AND actorUid = :actorUid
        """
    )
    suspend fun deleteConversationScoped(
        conversationId: Long,
        businessId: String,
        actorUid: String
    )

    @Query(
        """
        SELECT m.* FROM ai_messages m
        INNER JOIN ai_conversations c ON m.conversationId = c.id
        WHERE m.conversationId = :conversationId
          AND c.businessId = :businessId
          AND c.actorUid = :actorUid
        ORDER BY m.createdAt ASC, m.id ASC
        """
    )
    fun observeMessagesScoped(
        conversationId: Long,
        businessId: String,
        actorUid: String
    ): Flow<List<AiMessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: AiMessageEntity): Long

    @Query(
        """
        UPDATE ai_messages
        SET content = :content, mode = :mode, factPackJson = :factPackJson,
            status = :status, errorMessage = :errorMessage
        WHERE id = :messageId
        """
    )
    suspend fun updateMessage(
        messageId: Long,
        content: String,
        mode: String,
        factPackJson: String,
        status: String,
        errorMessage: String
    )

    @Query(
        """
        DELETE FROM ai_messages
        WHERE conversationId = :conversationId
          AND conversationId IN (
              SELECT id FROM ai_conversations
              WHERE businessId = :businessId AND actorUid = :actorUid
          )
        """
    )
    suspend fun clearMessagesScoped(
        conversationId: Long,
        businessId: String,
        actorUid: String
    )

    @Query("SELECT * FROM ai_conversations ORDER BY id ASC")
    suspend fun getAllConversations(): List<AiConversationEntity>

    @Query("SELECT * FROM ai_messages ORDER BY id ASC")
    suspend fun getAllMessages(): List<AiMessageEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllConversations(items: List<AiConversationEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAllMessages(items: List<AiMessageEntity>)

    @Query("DELETE FROM ai_messages")
    suspend fun deleteAllMessages()

    @Query("DELETE FROM ai_conversations")
    suspend fun deleteAllConversations()
}
