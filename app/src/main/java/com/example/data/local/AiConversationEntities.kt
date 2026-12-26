package com.example.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

@Serializable
@Entity(
    tableName = "ai_conversations",
    indices = [
        Index(value = ["businessId", "actorUid", "updatedAt"])
    ]
)
data class AiConversationEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val businessId: String = "",
    val actorUid: String = "",
    val title: String,
    val lastLanguageCode: String = "en",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

@Serializable
@Entity(
    tableName = "ai_messages",
    foreignKeys = [
        ForeignKey(
            entity = AiConversationEntity::class,
            parentColumns = ["id"],
            childColumns = ["conversationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["conversationId", "createdAt"])
    ]
)
data class AiMessageEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val conversationId: Long,
    val role: String, // USER | ASSISTANT
    val mode: String, // GENERAL | BUSINESS | OFFLINE_BUSINESS | PERMISSION_DENIED
    val content: String,
    @ColumnInfo(defaultValue = "")
    val factPackJson: String = "",
    val status: String = "COMPLETED", // STREAMING | COMPLETED | ERROR
    @ColumnInfo(defaultValue = "")
    val errorMessage: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
