package com.example.core.subscription

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

@Keep
@IgnoreExtraProperties
data class SubscriptionPlan(
    val id: String = "",
    val code: String = "",
    val name: String = "",
    val durationDays: Int = 30,
    val priceEtb: Double = 0.0,
    val currency: String = "ETB",
    val description: String = "",
    val isLifetime: Boolean = false,
    val active: Boolean = true,
    val sortOrder: Int = 0
)

@Keep
@IgnoreExtraProperties
data class PaymentMethodInfo(
    val id: String = "",
    val name: String = "",
    val accountNumber: String = "",
    val accountHolder: String = "",
    val instructions: String = "",
    val active: Boolean = true,
    val sortOrder: Int = 0
)

@Keep
data class BillingScope(
    val scopeKey: String = PRIMARY_SCOPE_KEY,
    val businessId: String = "",
    val branchId: String = "",
    val label: String = "Main Business",
    val isPrimary: Boolean = true
) {
    companion object {
        const val PRIMARY_SCOPE_KEY = "primary"

        fun makeKey(businessId: String, branchId: String, isPrimary: Boolean): String {
            if (isPrimary) return PRIMARY_SCOPE_KEY
            val safeBiz = businessId.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(50)
            val safeBr = branchId.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(50)
            return if (safeBr.isBlank()) "biz_$safeBiz" else "biz_${safeBiz}__br_$safeBr"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class UserSubscription(
    val userId: String = "",
    val scopeKey: String = BillingScope.PRIMARY_SCOPE_KEY,
    val scopeLabel: String = "",
    val planId: String = "",
    val planName: String = "",
    val isLifetime: Boolean = false,
    val status: String = "NONE",
    val startedAtMs: Long? = null,
    val expiresAtMs: Long? = null,
    val suspendReason: String = "",
    val updatedAtMs: Long = 0L
) {
    fun isSuspended(): Boolean = status == "SUSPENDED"

    fun isActiveNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (status != "ACTIVE") return false
        if (isLifetime) return true
        val exp = expiresAtMs ?: return false
        return exp >= nowMs
    }

    fun daysRemaining(nowMs: Long = System.currentTimeMillis()): Long {
        if (isLifetime) return Long.MAX_VALUE
        val exp = expiresAtMs ?: return 0L
        return ((exp - nowMs) / 86_400_000L).coerceAtLeast(0L)
    }

    fun isExpired(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isLifetime || isSuspended()) return false
        val exp = expiresAtMs ?: return false
        return exp < nowMs
    }

    fun isYearlyPlan(): Boolean {
        val lower = planName.lowercase()
        return lower.contains("year") || lower.contains("annual")
    }

    fun warningThresholdDays(): Long = if (isYearlyPlan()) 14L else 7L

    fun isRenewalDueSoon(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (isLifetime || status != "ACTIVE") return false
        val exp = expiresAtMs ?: return false
        val diffMs = exp - nowMs
        if (diffMs < 0L) return true // Already expired — still warn until renewed
        val daysLeft = diffMs / 86_400_000L
        return daysLeft <= warningThresholdDays()
    }

    fun renewalAlertMessage(nowMs: Long = System.currentTimeMillis()): String {
        val label = planName.ifBlank { "Subscription" }
        return if (isSuspended()) {
            suspendReason.ifBlank { "Your $label subscription is suspended. Please contact support." }
        } else if (isExpired(nowMs)) {
            "Your $label plan has expired. Please renew to avoid interruption."
        } else {
            val days = daysRemaining(nowMs)
            if (days == 0L) "Your $label plan expires today. Please submit your renewal payment."
            else "Your $label plan expires in $days day(s). Please prepare your renewal payment."
        }
    }
}

@Keep
@IgnoreExtraProperties
data class PaymentSubmissionRecord(
    val id: String = "",
    val businessId: String = "",
    val branchId: String = "",
    val scopeKey: String = BillingScope.PRIMARY_SCOPE_KEY,
    val scopeLabel: String = "",
    val planName: String = "",
    val methodName: String = "",
    val amountEtb: Double = 0.0,
    val currency: String = "ETB",
    val payerPhone: String = "",
    val payerAccountName: String = "",
    val transactionReference: String = "",
    val status: String = "PENDING",
    val adminNote: String = "",
    val reviewedBy: String = "",
    val reviewedAtMs: Long = 0L,
    val createdAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class UserNotificationRecord(
    val id: String = "",
    val type: String = "",
    val title: String = "",
    val message: String = "",
    val relatedId: String = "",
    val read: Boolean = false,
    val createdAtMs: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class GiftRecord(
    val id: String = "",
    val senderName: String = "",
    val methodName: String = "",
    val amountEtb: Double = 0.0,
    val currency: String = "ETB",
    val transactionReference: String = "",
    val message: String = "",
    val status: String = "PENDING",
    val createdAtMs: Long = 0L
)

/**
 * Offline-friendly, zero-trust Firestore repository for manual subscriptions & gifts.
 * Plans and payment methods are loaded dynamically from Firestore (never hardcoded in Android).
 */
class SubscriptionRepository(
    private val context: Context,
    private val firestore: FirebaseFirestore = FirebaseFirestore.getInstance(
        FirebaseApp.getInstance(),
        context.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private val cachePrefs by lazy {
        context.applicationContext.getSharedPreferences("fen_subscription_cache", Context.MODE_PRIVATE)
    }

    companion object {
        private const val TAG = "SubscriptionRepo"
        private const val COL_PLANS = "subscription_plans"
        private const val COL_METHODS = "payment_methods"
        private const val COL_SUBS = "subscriptions"
        private const val COL_SUBMISSIONS = "payment_submissions"
        private const val COL_GIFTS = "gifts"
        private const val COL_ALERTS = "subscription_alerts"
        private const val COL_NOTIFICATIONS = "user_notifications"
    }

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        require(!uid.isNullOrBlank()) { "Please sign in with Google first." }
        return uid
    }

    /** Instant cached subscription read for fast startup before the live listener returns. */
    fun getCachedSubscription(userId: String): UserSubscription? {
        if (userId.isBlank()) return null
        val cachedUid = cachePrefs.getString("uid", null) ?: return null
        if (cachedUid != userId) return null
        val status = cachePrefs.getString("status", "NONE") ?: "NONE"
        val planName = cachePrefs.getString("planName", "") ?: ""
        val isLifetime = cachePrefs.getBoolean("isLifetime", false)
        val exp = cachePrefs.getLong("expiresAtMs", -1L).takeIf { it > 0L }
        val started = cachePrefs.getLong("startedAtMs", -1L).takeIf { it > 0L }
        val suspendReason = cachePrefs.getString("suspendReason", "") ?: ""
        return UserSubscription(
            userId = userId,
            planName = planName,
            isLifetime = isLifetime,
            status = status,
            startedAtMs = started,
            expiresAtMs = exp,
            suspendReason = suspendReason
        )
    }

    private fun cacheSubscription(sub: UserSubscription) {
        cachePrefs.edit()
            .putString("uid", sub.userId)
            .putString("status", sub.status)
            .putString("planName", sub.planName)
            .putBoolean("isLifetime", sub.isLifetime)
            .putLong("startedAtMs", sub.startedAtMs ?: -1L)
            .putLong("expiresAtMs", sub.expiresAtMs ?: -1L)
            .putString("suspendReason", sub.suspendReason)
            .apply()
    }

    fun observeActivePlans(onError: ((String) -> Unit)? = null): Flow<List<SubscriptionPlan>> {
        if (auth.currentUser == null) {
            onError?.invoke("Please sign in with Google to load subscription plans.")
            return flowOf(emptyList())
        }
        return firestore.collection(COL_PLANS)
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toPlan() }
                    .sortedBy { it.sortOrder }
            }
            .catch { err ->
                if (err is CancellationException && err.cause !is FirebaseFirestoreException) throw err
                Log.w(TAG, "observeActivePlans failed: ${err.message}")
                onError?.invoke(err.localizedMessage ?: "Unable to load subscription plans.")
                emit(emptyList())
            }
    }

    fun observeActivePaymentMethods(onError: ((String) -> Unit)? = null): Flow<List<PaymentMethodInfo>> {
        if (auth.currentUser == null) {
            onError?.invoke("Please sign in with Google to load payment methods.")
            return flowOf(emptyList())
        }
        return firestore.collection(COL_METHODS)
            .whereEqualTo("active", true)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toPaymentMethod() }
                    .sortedBy { it.sortOrder }
            }
            .catch { err ->
                if (err is CancellationException && err.cause !is FirebaseFirestoreException) throw err
                Log.w(TAG, "observeActivePaymentMethods failed: ${err.message}")
                onError?.invoke(err.localizedMessage ?: "Unable to load payment methods.")
                emit(emptyList())
            }
    }

    fun observeMySubscription(userId: String): Flow<UserSubscription?> {
        if (userId.isBlank()) return flowOf(null)
        return firestore.collection(COL_SUBS)
            .document(userId)
            .snapshots()
            .map { snap ->
                if (!snap.exists()) null
                else snap.toSubscription()?.also { cacheSubscription(it) }
            }
            .catch { err ->
                if (err is CancellationException && err.cause !is FirebaseFirestoreException) throw err
                Log.w(TAG, "observeMySubscription failed: ${err.message}")
                emit(getCachedSubscription(userId))
            }
    }

    fun observeMyScopedSubscriptions(userId: String): Flow<Map<String, UserSubscription>> {
        if (userId.isBlank()) return flowOf(emptyMap())
        return firestore.collection(COL_SUBS)
            .document(userId)
            .collection("scopes")
            .snapshots()
            .map { snap ->
                snap.documents.associate { doc ->
                    doc.id to doc.toSubscription(defaultScopeKey = doc.id)
                }
            }
            .catch { err ->
                if (err is CancellationException && err.cause !is FirebaseFirestoreException) throw err
                Log.w(TAG, "observeMyScopedSubscriptions failed: ${err.message}")
                emit(emptyMap())
            }
    }

    fun observeMySubmissions(
        userId: String,
        onError: ((String) -> Unit)? = null
    ): Flow<List<PaymentSubmissionRecord>> {
        if (userId.isBlank()) return flowOf(emptyList())
        // Avoid whereEqualTo + orderBy composite index requirement; sort client-side.
        return firestore.collection(COL_SUBMISSIONS)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toSubmission() }
                    .sortedByDescending { it.createdAtMs }
                    .take(30)
            }
            .catch { err ->
                if (err is CancellationException && err.cause !is FirebaseFirestoreException) throw err
                Log.w(TAG, "observeMySubmissions failed: ${err.message}")
                onError?.invoke(err.localizedMessage ?: "Unable to load payment history.")
                emit(emptyList())
            }
    }

    fun observeMyGifts(
        userId: String,
        onError: ((String) -> Unit)? = null
    ): Flow<List<GiftRecord>> {
        if (userId.isBlank()) return flowOf(emptyList())
        // Avoid whereEqualTo + orderBy composite index requirement; sort client-side.
        return firestore.collection(COL_GIFTS)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toGift() }
                    .sortedByDescending { it.createdAtMs }
                    .take(30)
            }
            .catch { err ->
                if (err is CancellationException && err.cause !is FirebaseFirestoreException) throw err
                Log.w(TAG, "observeMyGifts failed: ${err.message}")
                onError?.invoke(err.localizedMessage ?: "Unable to load gift history.")
                emit(emptyList())
            }
    }

    fun observeMyNotifications(
        userId: String,
        onError: ((String) -> Unit)? = null
    ): Flow<List<UserNotificationRecord>> {
        if (userId.isBlank()) return flowOf(emptyList())
        return firestore.collection(COL_NOTIFICATIONS)
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snap ->
                snap.documents.mapNotNull { it.toNotification() }
                    .sortedByDescending { it.createdAtMs }
                    .take(20)
            }
            .catch { err ->
                if (err is CancellationException && err.cause !is FirebaseFirestoreException) throw err
                Log.w(TAG, "observeMyNotifications failed: ${err.message}")
                onError?.invoke(err.localizedMessage ?: "Unable to load notifications.")
                emit(emptyList())
            }
    }

    suspend fun markNotificationRead(notificationId: String) {
        if (notificationId.isBlank()) return
        runCatching {
            firestore.collection(COL_NOTIFICATIONS).document(notificationId)
                .update(mapOf("read" to true, "readAt" to FieldValue.serverTimestamp()))
                .await()
        }.onFailure {
            Log.d(TAG, "markNotificationRead skipped: ${it.message}")
        }
    }

    suspend fun submitPaymentRequest(
        businessId: String,
        shopName: String,
        plan: SubscriptionPlan,
        method: PaymentMethodInfo,
        payerPhone: String,
        payerAccountName: String,
        transactionReference: String,
        notes: String,
        branchId: String = "",
        scopeKey: String = BillingScope.PRIMARY_SCOPE_KEY,
        scopeLabel: String = ""
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email.orEmpty()
            val cleanPhone = payerPhone.trim()
            val cleanOwner = payerAccountName.trim()
            val cleanRef = transactionReference.trim()
            val cleanShop = shopName.trim().ifBlank { "My Shop" }
            val cleanBiz = businessId.trim().ifBlank { uid }
            val cleanBranch = branchId.trim().take(128)
            val cleanScopeKey = scopeKey.trim().ifBlank { BillingScope.PRIMARY_SCOPE_KEY }.take(128)
            val cleanScopeLabel = scopeLabel.trim().ifBlank { cleanShop }.take(120)
            require(cleanPhone.isNotBlank()) { "Please enter the account or phone number used to pay." }
            require(cleanPhone.length <= 40) { "Account or phone number is too long." }
            require(cleanOwner.isNotBlank()) { "Please enter the account owner name used to pay." }
            require(cleanOwner.length <= 120) { "Account owner name is too long." }
            require(cleanRef.length <= 120) { "Transaction reference is too long." }
            require(plan.id.isNotBlank() && plan.priceEtb.isFinite() && plan.priceEtb > 0.0) { "Invalid subscription plan." }
            require(method.id.isNotBlank()) { "Please select a payment method." }

            val docId = "sub_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to email.take(200),
                "businessId" to cleanBiz.take(128),
                "branchId" to cleanBranch,
                "scopeKey" to cleanScopeKey,
                "scopeLabel" to cleanScopeLabel,
                "shopName" to cleanShop.take(120),
                "planId" to plan.id.take(128),
                "planName" to plan.name.trim().ifBlank { "Plan" }.take(80),
                "durationDays" to plan.durationDays.coerceAtLeast(0),
                "isLifetime" to plan.isLifetime,
                "methodId" to method.id.take(128),
                "methodName" to method.name.trim().ifBlank { "Payment Method" }.take(80),
                "amountEtb" to plan.priceEtb,
                "currency" to plan.currency.trim().ifBlank { "ETB" }.take(8),
                "transactionReference" to cleanRef,
                "payerPhone" to cleanPhone,
                "payerAccountName" to cleanOwner,
                "notes" to notes.trim().take(400),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COL_SUBMISSIONS).document(docId).set(payload).await()
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FirebaseFirestoreException) {
            Log.e(TAG, "submitPaymentRequest failed: code=${e.code} msg=${e.message}", e)
            val msg = if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "Permission denied while submitting payment. Confirm you are signed in with an active account and try again."
            } else {
                e.message ?: "Unable to submit payment reference."
            }
            Result.failure(Exception(msg, e))
        } catch (e: Exception) {
            Log.e(TAG, "submitPaymentRequest failed", e)
            Result.failure(e)
        }
    }

    suspend fun submitGift(
        senderName: String,
        method: PaymentMethodInfo,
        amountEtb: Double,
        transactionReference: String,
        message: String
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email.orEmpty()
            val cleanRef = transactionReference.trim()
            val cleanSender = senderName.trim().ifBlank { "Fen Shop User" }
            require(amountEtb.isFinite() && amountEtb > 0.0) { "Gift amount must be greater than zero." }
            require(cleanRef.isNotBlank()) { "Please enter your payment transaction reference." }
            require(cleanRef.length <= 120) { "Transaction reference is too long." }
            require(method.id.isNotBlank()) { "Please select a payment method." }

            val docId = "gift_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to email.take(200),
                "senderName" to cleanSender.take(120),
                "methodId" to method.id.take(128),
                "methodName" to method.name.trim().ifBlank { "Payment Method" }.take(80),
                "amountEtb" to amountEtb,
                "currency" to "ETB",
                "transactionReference" to cleanRef,
                "message" to message.trim().take(400),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COL_GIFTS).document(docId).set(payload).await()
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: FirebaseFirestoreException) {
            Log.e(TAG, "submitGift failed: code=${e.code} msg=${e.message}", e)
            val msg = if (e.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                "Permission denied while recording gift. Confirm you are signed in with an active account and try again."
            } else {
                e.message ?: "Unable to submit gift."
            }
            Result.failure(Exception(msg, e))
        } catch (e: Exception) {
            Log.e(TAG, "submitGift failed", e)
            Result.failure(e)
        }
    }

    /**
     * Emits a deduplicated renewal alert to Firestore `subscription_alerts` when a Monthly (<=7d)
     * or Yearly (<=14d) subscriber approaches payment time or expires.
     * Throttled locally per expiry window so admins are notified once per cycle, never spammed.
     */
    suspend fun maybeNotifyAdminOfRenewal(sub: UserSubscription, shopName: String) {
        val uid = auth.currentUser?.uid ?: return
        if (uid != sub.userId) return
        val expMs = sub.expiresAtMs ?: return
        if (!sub.isRenewalDueSoon()) return
        val expDay = expMs / 86_400_000L
        val alertKey = "alerted_${uid}_$expDay"
        if (cachePrefs.getBoolean(alertKey, false)) return
        val docId = "renew_${uid}_$expDay".take(120)
        val alertType = if (sub.isExpired()) "EXPIRED" else "DUE_SOON"
        val payload = hashMapOf<String, Any>(
            "userId" to uid,
            "userEmail" to (auth.currentUser?.email ?: "").take(200),
            "shopName" to shopName.trim().ifBlank { "My Shop" }.take(120),
            "planName" to sub.planName.ifBlank { "Subscription" }.take(80),
            "alertType" to alertType,
            "daysRemaining" to sub.daysRemaining(),
            "expiresAt" to Timestamp(java.util.Date(expMs)),
            "status" to "OPEN",
            "createdAt" to FieldValue.serverTimestamp()
        )
        runCatching {
            firestore.collection(COL_ALERTS).document(docId).set(payload).await()
            cachePrefs.edit().putBoolean(alertKey, true).apply()
        }.onFailure {
            // Non-fatal (e.g., offline or alert already exists)
            Log.d(TAG, "Skipped renewal alert write: ${it.message}")
        }
    }

    private fun DocumentSnapshot.toPlan(): SubscriptionPlan? {
        val name = getString("name")?.takeIf { it.isNotBlank() } ?: return null
        return SubscriptionPlan(
            id = id,
            code = getString("code").orEmpty(),
            name = name,
            durationDays = (get("durationDays") as? Number)?.toInt() ?: 30,
            priceEtb = (get("priceEtb") as? Number)?.toDouble() ?: 0.0,
            currency = getString("currency") ?: "ETB",
            description = getString("description").orEmpty(),
            isLifetime = getBoolean("isLifetime") ?: false,
            active = getBoolean("active") ?: true,
            sortOrder = (get("sortOrder") as? Number)?.toInt() ?: 0
        )
    }

    private fun DocumentSnapshot.toPaymentMethod(): PaymentMethodInfo? {
        val name = getString("name")?.takeIf { it.isNotBlank() } ?: return null
        return PaymentMethodInfo(
            id = id,
            name = name,
            accountNumber = getString("accountNumber").orEmpty(),
            accountHolder = getString("accountHolder").orEmpty(),
            instructions = getString("instructions").orEmpty(),
            active = getBoolean("active") ?: true,
            sortOrder = (get("sortOrder") as? Number)?.toInt() ?: 0
        )
    }

    private fun DocumentSnapshot.toSubscription(defaultScopeKey: String = BillingScope.PRIMARY_SCOPE_KEY): UserSubscription {
        val startedTs = getTimestamp("startedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val expTs = getTimestamp("expiresAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updTs = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return UserSubscription(
            userId = getString("userId") ?: id,
            scopeKey = getString("scopeKey").orEmpty().ifBlank { defaultScopeKey },
            scopeLabel = getString("scopeLabel").orEmpty(),
            planId = getString("planId").orEmpty(),
            planName = getString("planName").orEmpty(),
            isLifetime = getBoolean("isLifetime") ?: false,
            status = getString("status") ?: "NONE",
            startedAtMs = startedTs?.toDate()?.time,
            expiresAtMs = expTs?.toDate()?.time,
            suspendReason = getString("suspendReason").orEmpty(),
            updatedAtMs = updTs?.toDate()?.time ?: 0L
        )
    }

    private fun DocumentSnapshot.toSubmission(): PaymentSubmissionRecord {
        val created = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val reviewed = getTimestamp("reviewedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return PaymentSubmissionRecord(
            id = id,
            businessId = getString("businessId").orEmpty(),
            branchId = getString("branchId").orEmpty(),
            scopeKey = getString("scopeKey").orEmpty().ifBlank { BillingScope.PRIMARY_SCOPE_KEY },
            scopeLabel = getString("scopeLabel").orEmpty(),
            planName = getString("planName").orEmpty(),
            methodName = getString("methodName").orEmpty(),
            amountEtb = (get("amountEtb") as? Number)?.toDouble() ?: 0.0,
            currency = getString("currency") ?: "ETB",
            payerPhone = getString("payerPhone").orEmpty(),
            payerAccountName = getString("payerAccountName").orEmpty(),
            transactionReference = getString("transactionReference").orEmpty(),
            status = getString("status") ?: "PENDING",
            adminNote = getString("adminNote").orEmpty(),
            reviewedBy = getString("reviewedBy").orEmpty(),
            reviewedAtMs = reviewed?.toDate()?.time ?: 0L,
            createdAtMs = created?.toDate()?.time ?: 0L
        )
    }

    private fun DocumentSnapshot.toNotification(): UserNotificationRecord {
        val created = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return UserNotificationRecord(
            id = id,
            type = getString("type").orEmpty(),
            title = getString("title").orEmpty(),
            message = getString("message").orEmpty(),
            relatedId = getString("relatedId").orEmpty(),
            read = getBoolean("read") ?: false,
            createdAtMs = created?.toDate()?.time ?: 0L
        )
    }

    private fun DocumentSnapshot.toGift(): GiftRecord {
        val created = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return GiftRecord(
            id = id,
            senderName = getString("senderName").orEmpty(),
            methodName = getString("methodName").orEmpty(),
            amountEtb = (get("amountEtb") as? Number)?.toDouble() ?: 0.0,
            currency = getString("currency") ?: "ETB",
            transactionReference = getString("transactionReference").orEmpty(),
            message = getString("message").orEmpty(),
            status = getString("status") ?: "PENDING",
            createdAtMs = created?.toDate()?.time ?: 0L
        )
    }
}
