package com.example.core.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.security.AppPermission
import com.example.core.security.EmployeeAccountStatus
import com.example.core.security.PermissionSession
import com.example.core.security.SecurityEventLogger
import com.example.data.local.BranchEntity
import com.example.data.local.CustomRoleEntity
import com.example.data.local.DepartmentEntity
import com.example.data.local.SaleEntity
import com.example.data.local.ShopUserEntity
import com.google.firebase.FirebaseApp
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.Date

data class CloudEmployeeMembership(
    val uid: String = "",
    val businessId: String = "",
    val email: String = "",
    val fullName: String = "",
    val roleId: String = "",
    val roleName: String = "",
    val status: String = "ACTIVE",
    val branchId: String = "",
    val branchName: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val permissions: Set<AppPermission> = emptySet(),
    val shopProfile: CloudShopProfile? = null
)

/**
 * Cloud sync helper for independent multi-device employee sign-in, email invitations,
 * custom roles, real-time revocation, and authorized sales/audit synchronization.
 */
class EmployeeCloudSyncRepository(context: Context) {
    private val appContext = context.applicationContext

    companion object {
        private const val TAG = "EmployeeCloudSync"
    }

    private fun firestoreOrNull(): FirebaseFirestore? {
        if (!GoogleAuthHelper.isFirebaseReady(appContext)) return null
        return runCatching {
            val dbId = appContext.getString(R.string.firestore_database_id)
            FirebaseFirestore.getInstance(FirebaseApp.getInstance(), dbId)
        }.getOrNull()
    }

    private fun safeId(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9_-]"), "_").take(120).ifBlank { "id_${System.currentTimeMillis()}" }

    suspend fun resolveOrAcceptEmployeeMembership(
        uid: String,
        email: String,
        emailVerified: Boolean
    ): CloudEmployeeMembership? {
        val db = firestoreOrNull() ?: return null
        val cleanEmail = email.trim().lowercase()
        return try {
            val memberSnap = db.collection("memberships").document(uid).get().await()
            if (memberSnap.exists()) {
                val businessId = memberSnap.getString("businessId").orEmpty()
                val roleId = memberSnap.getString("roleId").orEmpty()
                val status = memberSnap.getString("status").orEmpty().ifBlank { "ACTIVE" }
                if (businessId.isBlank()) return null

                val roleSnap = if (status == "ACTIVE" && roleId.isNotBlank()) {
                    runCatching { db.collection("shop_profiles").document(businessId).collection("roles").document(roleId).get().await() }.getOrNull()
                } else null
                val rawPerms = (roleSnap?.get("permissions") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                val shopSnap = if (status == "ACTIVE") {
                    runCatching { db.collection("shop_profiles").document(businessId).get().await() }.getOrNull()
                } else null

                return CloudEmployeeMembership(
                    uid = uid,
                    businessId = businessId,
                    email = memberSnap.getString("email").orEmpty().ifBlank { cleanEmail },
                    fullName = memberSnap.getString("fullName").orEmpty(),
                    roleId = roleId,
                    roleName = roleSnap?.getString("name").orEmpty().ifBlank { memberSnap.getString("roleName").orEmpty() },
                    status = status,
                    branchId = memberSnap.getString("branchId").orEmpty(),
                    branchName = memberSnap.getString("branchName").orEmpty(),
                    departmentId = memberSnap.getString("departmentId").orEmpty(),
                    departmentName = memberSnap.getString("departmentName").orEmpty(),
                    permissions = AppPermission.parseKeys(rawPerms),
                    shopProfile = shopSnap?.toObject(CloudShopProfile::class.java)
                )
            }

            // Check for a pending invitation matching this verified Google email
            if (!emailVerified || cleanEmail.isBlank()) return null
            val invites = db.collection("employee_invites")
                .whereEqualTo("email", cleanEmail)
                .whereEqualTo("status", "PENDING")
                .limit(1)
                .get()
                .await()
            val invite = invites.documents.firstOrNull() ?: return null
            val expiresAtMs = invite.getTimestamp("expiresAt")?.toDate()?.time
            if (expiresAtMs != null && expiresAtMs <= System.currentTimeMillis()) {
                runCatching { invite.reference.update("status", "EXPIRED").await() }
                runCatching {
                    SecurityEventLogger.log(
                        context = appContext,
                        eventType = "EXPIRED_INVITE_ATTEMPT",
                        severity = "WARN",
                        businessId = invite.getString("businessId").orEmpty(),
                        summary = "Blocked expired invite acceptance for $cleanEmail"
                    )
                }
                return null
            }
            val businessId = invite.getString("businessId").orEmpty()
            val roleId = invite.getString("roleId").orEmpty()
            val fullName = invite.getString("fullName").orEmpty().ifBlank { cleanEmail.substringBefore("@") }
            val branchId = invite.getString("branchId").orEmpty()
            val departmentId = invite.getString("departmentId").orEmpty()
            if (businessId.isBlank() || roleId.isBlank() || roleId.equals("OWNER", ignoreCase = true)) return null

            val membershipMap = mapOf(
                "uid" to uid,
                "businessId" to businessId,
                "email" to cleanEmail,
                "fullName" to fullName,
                "roleId" to roleId,
                "roleName" to invite.getString("roleName").orEmpty(),
                "status" to "ACTIVE",
                "branchId" to branchId,
                "branchName" to invite.getString("branchName").orEmpty(),
                "departmentId" to departmentId,
                "departmentName" to invite.getString("departmentName").orEmpty(),
                "inviteId" to invite.id,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("memberships").document(uid).set(membershipMap).await()
            invite.reference.update(
                mapOf(
                    "status" to "ACCEPTED",
                    "acceptedByUid" to uid,
                    "acceptedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            val roleSnap = runCatching {
                db.collection("shop_profiles").document(businessId).collection("roles").document(roleId).get().await()
            }.getOrNull()
            val rawPerms = (roleSnap?.get("permissions") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
            val shopSnap = runCatching {
                db.collection("shop_profiles").document(businessId).get().await()
            }.getOrNull()

            CloudEmployeeMembership(
                uid = uid,
                businessId = businessId,
                email = cleanEmail,
                fullName = fullName,
                roleId = roleId,
                roleName = roleSnap?.getString("name").orEmpty().ifBlank { invite.getString("roleName").orEmpty() },
                status = "ACTIVE",
                branchId = branchId,
                branchName = invite.getString("branchName").orEmpty(),
                departmentId = departmentId,
                departmentName = invite.getString("departmentName").orEmpty(),
                permissions = AppPermission.parseKeys(rawPerms),
                shopProfile = shopSnap?.toObject(CloudShopProfile::class.java)
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to resolve employee membership: ${e.message}")
            null
        }
    }

    fun observeMembership(uid: String): Flow<CloudEmployeeMembership?> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || uid.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("memberships").document(uid).addSnapshotListener { snap, err ->
            if (err != null || snap == null || !snap.exists()) return@addSnapshotListener
            trySend(
                CloudEmployeeMembership(
                    uid = uid,
                    businessId = snap.getString("businessId").orEmpty(),
                    email = snap.getString("email").orEmpty(),
                    fullName = snap.getString("fullName").orEmpty(),
                    roleId = snap.getString("roleId").orEmpty(),
                    roleName = snap.getString("roleName").orEmpty(),
                    status = snap.getString("status").orEmpty().ifBlank { "ACTIVE" },
                    branchId = snap.getString("branchId").orEmpty(),
                    branchName = snap.getString("branchName").orEmpty(),
                    departmentId = snap.getString("departmentId").orEmpty(),
                    departmentName = snap.getString("departmentName").orEmpty()
                )
            )
        }
        awaitClose { reg.remove() }
    }

    suspend fun syncRole(businessId: String, role: CustomRoleEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank()) return
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("roles").document(safeId(role.roleKey))
                .set(
                    mapOf(
                        "roleKey" to role.roleKey,
                        "name" to role.name,
                        "description" to role.description,
                        "permissions" to role.permissionKeys().toList().sorted(),
                        "isTemplate" to role.isTemplate,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { Log.w(TAG, "syncRole skipped: ${it.message}") }
    }

    suspend fun deleteRemoteRole(businessId: String, roleKey: String) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank()) return
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("roles").document(safeId(roleKey)).delete().await()
        }.onFailure { Log.w(TAG, "deleteRemoteRole skipped: ${it.message}") }
    }

    suspend fun createOrUpdateEmployeeInvite(
        businessId: String,
        employee: ShopUserEntity,
        roleName: String,
        branchName: String,
        departmentName: String
    ): Result<Unit> = runCatching {
        val db = firestoreOrNull() ?: return@runCatching
        val cleanEmail = employee.email.trim().lowercase()
        if (businessId.isBlank() || cleanEmail.isBlank()) return@runCatching
        val empDocId = safeId("${businessId}_${cleanEmail}")
        db.collection("shop_profiles").document(businessId)
            .collection("employees").document(empDocId)
            .set(
                mapOf(
                    "fullName" to employee.name,
                    "email" to cleanEmail,
                    "firebaseUid" to employee.firebaseUid,
                    "roleId" to employee.roleId,
                    "roleName" to roleName,
                    "status" to EmployeeAccountStatus.fromRaw(employee.status).name,
                    "branchId" to employee.branchId,
                    "branchName" to branchName,
                    "departmentId" to employee.departmentId,
                    "departmentName" to departmentName,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

        if (employee.firebaseUid.isNotBlank()) {
            db.collection("memberships").document(employee.firebaseUid)
                .update(
                    mapOf(
                        "roleId" to employee.roleId,
                        "roleName" to roleName,
                        "status" to EmployeeAccountStatus.fromRaw(employee.status).name,
                        "branchId" to employee.branchId,
                        "branchName" to branchName,
                        "departmentId" to employee.departmentId,
                        "departmentName" to departmentName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } else if (employee.status == EmployeeAccountStatus.INVITED.name || employee.status == EmployeeAccountStatus.ACTIVE.name) {
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + 7L * 86_400_000L))
            db.collection("employee_invites").document(empDocId)
                .set(
                    mapOf(
                        "businessId" to businessId,
                        "fullName" to employee.name,
                        "email" to cleanEmail,
                        "roleId" to employee.roleId,
                        "roleName" to roleName,
                        "branchId" to employee.branchId,
                        "branchName" to branchName,
                        "departmentId" to employee.departmentId,
                        "departmentName" to departmentName,
                        "status" to "PENDING",
                        "expiresAt" to expiresAt,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } else {
            // Auto-revoke pending invite when employee is deactivated or suspended
            revokeInvite(businessId, empDocId, "Employee status changed to ${employee.status}")
        }
    }

    suspend fun revokeInvite(businessId: String, empDocId: String, reason: String = "Revoked by owner") {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank() || empDocId.isBlank()) return
        runCatching {
            db.collection("employee_invites").document(empDocId)
                .update(
                    mapOf(
                        "status" to "REVOKED",
                        "revokedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            SecurityEventLogger.log(
                context = appContext,
                eventType = "INVITE_REVOKED",
                severity = "INFO",
                businessId = businessId,
                summary = "Revoked invite $empDocId: $reason"
            )
        }
    }

    suspend fun syncBranch(businessId: String, branch: BranchEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank()) return
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("branches").document(safeId(branch.branchKey))
                .set(
                    mapOf(
                        "branchKey" to branch.branchKey,
                        "name" to branch.name,
                        "city" to branch.city,
                        "phone" to branch.phone,
                        "isActive" to branch.isActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }

    suspend fun syncDepartment(businessId: String, dept: DepartmentEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank()) return
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("departments").document(safeId(dept.departmentKey))
                .set(
                    mapOf(
                        "departmentKey" to dept.departmentKey,
                        "name" to dept.name,
                        "branchKey" to dept.branchKey,
                        "isActive" to dept.isActive,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }

    suspend fun syncSale(businessId: String, actor: PermissionSession, sale: SaleEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank() || actor.actorUid.isBlank()) return
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("sales").document(safeId(sale.idempotencyKey.ifBlank { "sale_${sale.id}" }))
                .set(
                    mapOf(
                        "receiptNumber" to sale.receiptNumber,
                        "cashierName" to sale.cashierName,
                        "actorUid" to actor.actorUid,
                        "branchId" to sale.branchId.ifBlank { actor.branchId },
                        "departmentId" to sale.departmentId.ifBlank { actor.departmentId },
                        "subtotalCents" to sale.subtotalCents,
                        "discountCents" to sale.discountCents,
                        "taxCents" to sale.taxCents,
                        "totalCents" to sale.totalCents,
                        "paymentMethod" to sale.paymentMethod,
                        "status" to sale.status,
                        "createdAt" to sale.createdAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { Log.w(TAG, "syncSale skipped: ${it.message}") }
    }

    suspend fun syncAuditLog(businessId: String, actor: PermissionSession, action: String, summary: String) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank() || actor.actorUid.isBlank()) return
        runCatching {
            val id = safeId("log_${System.currentTimeMillis()}_${actor.actorUid.take(6)}")
            db.collection("shop_profiles").document(businessId)
                .collection("audit_logs").document(id)
                .set(
                    mapOf(
                        "action" to action.take(80),
                        "summary" to summary.take(500),
                        "actorUid" to actor.actorUid,
                        "actorName" to actor.actorName,
                        "roleName" to actor.roleName,
                        "branchId" to actor.branchId,
                        "departmentId" to actor.departmentId,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }
    }
}
