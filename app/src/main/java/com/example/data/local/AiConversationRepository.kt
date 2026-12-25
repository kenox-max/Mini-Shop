package com.example.data.local

import com.example.core.ai.AiChatRole
import com.example.core.ai.AiConversationSummary
import com.example.core.ai.AiMessageMode
import com.example.core.ai.AiMessageStatus
import com.example.core.ai.AiUiMessage
import com.example.core.ai.VerifiedBusinessFactPack
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

class AiConversationRepository(private val dao: AiConversationDao) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    fun observeConversations(businessId: String, actorUid: String): Flow<List<AiConversationSummary>> =
        dao.observeConversations(businessId, actorUid).map { list ->
            list.map {
                AiConversationSummary(
                    id = it.id,
                    title = it.title,
                    updatedAt = it.updatedAt,
                    lastLanguageCode = it.lastLanguageCode
                )
            }
        }

    fun observeMessages(
        conversationId: Long,
        businessId: String,
        actorUid: String
    ): Flow<List<AiUiMessage>> =
        dao.observeMessagesScoped(conversationId, businessId, actorUid).map { list ->
            list.map { entity -> entity.toUiMessage() }
        }

    suspend fun createConversation(
        businessId: String,
        actorUid: String,
        title: String,
        languageCode: String
    ): Long {
        val now = System.currentTimeMillis()
        return dao.insertConversation(
            AiConversationEntity(
                businessId = businessId,
                actorUid = actorUid,
                title = title.trim().take(60).ifBlank { "New Chat" },
                lastLanguageCode = languageCode,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    suspend fun ensureConversationExists(
        conversationId: Long?,
        businessId: String,
        actorUid: String,
        firstPrompt: String,
        languageCode: String
    ): Long {
        if (conversationId != null && conversationId > 0L) {
            val existing = dao.getConversationScoped(conversationId, businessId, actorUid)
            if (existing != null) {
                dao.touchConversation(conversationId, businessId, actorUid, languageCode, System.currentTimeMillis())
                return conversationId
            }
        }
        return createConversation(
            businessId = businessId,
            actorUid = actorUid,
            title = deriveTitle(firstPrompt),
            languageCode = languageCode
        )
    }

    suspend fun appendMessage(
        conversationId: Long,
        role: AiChatRole,
        mode: AiMessageMode,
        content: String,
        factPack: VerifiedBusinessFactPack? = null,
        status: AiMessageStatus = AiMessageStatus.COMPLETED,
        errorMessage: String = ""
    ): Long {
        val packJson = factPack?.let { runCatching { json.encodeToString(it) }.getOrDefault("") }.orEmpty()
        return dao.insertMessage(
            AiMessageEntity(
                conversationId = conversationId,
                role = role.code,
                mode = mode.code,
                content = content,
                factPackJson = packJson,
                status = status.code,
                errorMessage = errorMessage,
                createdAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun updateMessage(
        messageId: Long,
        content: String,
        mode: AiMessageMode,
        factPack: VerifiedBusinessFactPack? = null,
        status: AiMessageStatus,
        errorMessage: String = ""
    ) {
        val packJson = factPack?.let { runCatching { json.encodeToString(it) }.getOrDefault("") }.orEmpty()
        dao.updateMessage(
            messageId = messageId,
            content = content,
            mode = mode.code,
            factPackJson = packJson,
            status = status.code,
            errorMessage = errorMessage
        )
    }

    suspend fun clearConversationMessages(conversationId: Long, businessId: String, actorUid: String) {
        dao.clearMessagesScoped(conversationId, businessId, actorUid)
    }

    suspend fun deleteConversation(conversationId: Long, businessId: String, actorUid: String) {
        dao.deleteConversationScoped(conversationId, businessId, actorUid)
    }

    private fun AiMessageEntity.toUiMessage(): AiUiMessage {
        val parsedPack = if (factPackJson.isNotBlank()) {
            runCatching { json.decodeFromString<VerifiedBusinessFactPack>(factPackJson) }.getOrNull()
        } else null
        return AiUiMessage(
            id = id,
            conversationId = conversationId,
            role = AiChatRole.fromCode(role),
            mode = AiMessageMode.fromCode(mode),
            content = content,
            factPack = parsedPack,
            status = AiMessageStatus.fromCode(status),
            errorMessage = errorMessage.ifBlank { null },
            createdAt = createdAt
        )
    }

    companion object {
        fun deriveTitle(prompt: String): String {
            val clean = prompt.trim().replace(Regex("\\s+"), " ")
            return if (clean.length <= 44) clean.ifBlank { "New Chat" }
            else clean.take(43).trimEnd() + "…"
        }
    }
}
