package com.example.core.subscription

import android.content.Context
import android.util.Log
import androidx.annotation.Keep
import com.example.R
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
@IgnoreExtraProperties
data class UserSubscription(
    val userId: String = "",
    val planId: String = "",
    val planName: String = "",
    val isLifetime: Boolean = false,
    val status: String = "NONE",
    val expiresAtMs: Long? = null,
    val updatedAtMs: Long = 0L
) {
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
        if (isLifetime) return false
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
        return if (isExpired(nowMs)) {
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
    val planName: String = "",
    val methodName: String = "",
    val amountEtb: Double = 0.0,
    val currency: String = "ETB",
    val transactionReference: String = "",
    val status: String = "PENDING",
    val adminNote: String = "",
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
        return UserSubscription(
            userId = userId,
            planName = planName,
            isLifetime = isLifetime,
            status = status,
            expiresAtMs = exp
        )
    }

    private fun cacheSubscription(sub: UserSubscription) {
        cachePrefs.edit()
            .putString("uid", sub.userId)
            .putString("status", sub.status)
            .putString("planName", sub.planName)
            .putBoolean("isLifetime", sub.isLifetime)
            .putLong("expiresAtMs", sub.expiresAtMs ?: -1L)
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

    suspend fun submitPaymentRequest(
        shopName: String,
        plan: SubscriptionPlan,
        method: PaymentMethodInfo,
        transactionReference: String,
        payerPhone: String,
        notes: String
    ): Result<String> {
        return try {
            val uid = requireUserId()
            val email = auth.currentUser?.email.orEmpty()
            val cleanRef = transactionReference.trim()
            val cleanShop = shopName.trim().ifBlank { "My Shop" }
            require(cleanRef.isNotBlank()) { "Please enter your payment transaction reference." }
            require(cleanRef.length <= 120) { "Transaction reference is too long." }
            require(plan.id.isNotBlank() && plan.priceEtb > 0.0) { "Invalid subscription plan." }
            require(method.id.isNotBlank()) { "Please select a payment method." }

            val docId = "sub_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to email.take(200),
                "shopName" to cleanShop.take(120),
                "planId" to plan.id.take(128),
                "planName" to plan.name.take(80),
                "durationDays" to plan.durationDays,
                "isLifetime" to plan.isLifetime,
                "methodId" to method.id.take(128),
                "methodName" to method.name.take(80),
                "amountEtb" to plan.priceEtb,
                "currency" to plan.currency.ifBlank { "ETB" }.take(8),
                "transactionReference" to cleanRef,
                "payerPhone" to payerPhone.trim().take(40),
                "notes" to notes.trim().take(400),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COL_SUBMISSIONS).document(docId).set(payload).await()
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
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
            require(amountEtb > 0.0) { "Gift amount must be greater than zero." }
            require(cleanRef.isNotBlank()) { "Please enter your payment transaction reference." }
            require(method.id.isNotBlank()) { "Please select a payment method." }

            val docId = "gift_${UUID.randomUUID().toString().replace("-", "").take(20)}"
            val payload = hashMapOf<String, Any>(
                "userId" to uid,
                "userEmail" to email.take(200),
                "senderName" to cleanSender.take(120),
                "methodId" to method.id.take(128),
                "methodName" to method.name.take(80),
                "amountEtb" to amountEtb,
                "currency" to "ETB",
                "transactionReference" to cleanRef.take(120),
                "message" to message.trim().take(400),
                "status" to "PENDING",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            firestore.collection(COL_GIFTS).document(docId).set(payload).await()
            Result.success(docId)
        } catch (ce: CancellationException) {
            throw ce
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

    private fun DocumentSnapshot.toSubscription(): UserSubscription {
        val expTs = getTimestamp("expiresAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        val updTs = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return UserSubscription(
            userId = getString("userId") ?: id,
            planId = getString("planId").orEmpty(),
            planName = getString("planName").orEmpty(),
            isLifetime = getBoolean("isLifetime") ?: false,
            status = getString("status") ?: "NONE",
            expiresAtMs = expTs?.toDate()?.time,
            updatedAtMs = updTs?.toDate()?.time ?: 0L
        )
    }

    private fun DocumentSnapshot.toSubmission(): PaymentSubmissionRecord {
        val created = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        return PaymentSubmissionRecord(
            id = id,
            planName = getString("planName").orEmpty(),
            methodName = getString("methodName").orEmpty(),
            amountEtb = (get("amountEtb") as? Number)?.toDouble() ?: 0.0,
            currency = getString("currency") ?: "ETB",
            transactionReference = getString("transactionReference").orEmpty(),
            status = getString("status") ?: "PENDING",
            adminNote = getString("adminNote").orEmpty(),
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
