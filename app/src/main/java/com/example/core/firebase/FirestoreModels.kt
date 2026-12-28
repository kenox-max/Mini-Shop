package com.example.core.firebase

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import kotlinx.serialization.Serializable

@Keep
@IgnoreExtraProperties
data class CloudAgent(
    @DocumentId val id: String = "",
    val agentCode: String = "",
    val name: String = "",
    val phone: String = "",
    val notes: String = "",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudUserAccount(
    @DocumentId val id: String = "",
    val email: String = "",
    val ownerName: String = "",
    val shopName: String = "",
    val shopType: String = "",
    val city: String = "",
    val phone: String = "",
    val status: String = "ACTIVE",
    val statusChangedAt: Timestamp? = null,
    val statusChangedBy: String = "",
    val statusReason: String = "",
    val onboardingCompleted: Boolean = false,
    val referredByAgentId: String = "",
    val referredByAgentCode: String = "",
    val referredByAgentName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @ServerTimestamp val lastActiveAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudShopProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shopName: String = "",
    val ownerName: String = "",
    val shopType: String = "",
    val city: String = "",
    val phone: String = "",
    val currency: String = "ETB",
    val taxRateBps: Int = 0,
    val costingMethod: String = "FIFO",
    val allowNegativeStock: Boolean = false,
    val referredByAgentId: String = "",
    val referredByAgentCode: String = "",
    val referredByAgentName: String = "",
    val hasMultipleBusinesses: Boolean = false,
    val selectedBusinessTypes: List<String> = emptyList(),
    val hasMultipleBranches: Boolean = false,
    val branchCount: Int = 1,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudShopType(
    @DocumentId val id: String = "",
    val name: String = "",
    val active: Boolean = true,
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudMeasurementUnit(
    @DocumentId val id: String = "",
    val unitId: String = "",
    val nameEn: String = "",
    val nameAm: String = "",
    val nameOm: String = "",
    val symbol: String = "",
    val active: Boolean = true,
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudComplaintTicket(
    @DocumentId val id: String = "",
    val ticketCode: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val shopName: String = "",
    val deviceId: String = "",
    val category: String = "BUG",
    val subject: String = "",
    val description: String = "",
    val attachmentBase64: String = "",
    val attachmentName: String = "",
    val status: String = "SUBMITTED",
    val priority: String = "MEDIUM",
    val adminResponse: String = "",
    val hasUnreadAdminReply: Boolean = false,
    val resolvedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudComplaintMessage(
    @DocumentId val id: String = "",
    val ticketId: String = "",
    val userId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderRole: String = "USER",
    val body: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Serializable
@Keep
@IgnoreExtraProperties
data class CloudContactConfig(
    @DocumentId val id: String = "",
    val officialEmail: String = "",
    val supportPhone: String = "",
    val websiteUrl: String = "",
    val telegramUrl: String = "",
    val facebookUrl: String = "",
    val tiktokUrl: String = "",
    val xUrl: String = "",
    val instagramUrl: String = "",
    val youtubeUrl: String = ""
)
