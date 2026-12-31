package com.example.core.firebase

import android.content.Context
import android.util.Log
import com.example.R
import com.example.core.security.AppPermission
import com.example.core.security.EmployeeAccountStatus
import com.example.core.security.PermissionSession
import com.example.core.security.SecurityEventLogger
import com.example.data.local.BranchEntity
import com.example.data.local.CategoryEntity
import com.example.data.local.CustomRoleEntity
import com.example.data.local.CustomerEntity
import com.example.data.local.DepartmentEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.MiniShopDatabase
import com.example.data.local.ProductEntity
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

data class CloudRoleSnapshot(
    val roleKey: String = "",
    val name: String = "",
    val description: String = "",
    val permissions: Set<AppPermission> = emptySet()
)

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
    val shopProfile: CloudShopProfile? = null,
    val workspaceBusinessId: String = "",
    val workspaceBusinessName: String = ""
)

data class EmployeePresenceSnapshot(
    val uid: String = "",
    val email: String = "",
    val fullName: String = "",
    val roleName: String = "",
    val workspaceBusinessId: String = "",
    val isOnWork: Boolean = false,
    val workStartedAtMs: Long = 0L,
    val lastSeenAtMs: Long = 0L,
    val endedBy: String = ""
)

/**
 * Cloud sync helper for independent multi-device employee sign-in, email invitations,
 * custom roles, real-time revocation, and two-way authorized shop data synchronization.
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
                    shopProfile = shopSnap?.toObject(CloudShopProfile::class.java),
                    workspaceBusinessId = memberSnap.getString("workspaceBusinessId").orEmpty(),
                    workspaceBusinessName = memberSnap.getString("workspaceBusinessName").orEmpty()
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
                "workspaceBusinessId" to invite.getString("workspaceBusinessId").orEmpty(),
                "workspaceBusinessName" to invite.getString("workspaceBusinessName").orEmpty(),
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
                shopProfile = shopSnap?.toObject(CloudShopProfile::class.java),
                workspaceBusinessId = invite.getString("workspaceBusinessId").orEmpty(),
                workspaceBusinessName = invite.getString("workspaceBusinessName").orEmpty()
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
                    departmentName = snap.getString("departmentName").orEmpty(),
                    workspaceBusinessId = snap.getString("workspaceBusinessId").orEmpty(),
                    workspaceBusinessName = snap.getString("workspaceBusinessName").orEmpty()
                )
            )
        }
        awaitClose { reg.remove() }
    }

    fun observeRole(businessId: String, roleId: String): Flow<CloudRoleSnapshot?> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || businessId.isBlank() || roleId.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(businessId)
            .collection("roles").document(safeId(roleId))
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null || !snap.exists()) return@addSnapshotListener
                val rawPerms = (snap.get("permissions") as? List<*>)?.mapNotNull { it as? String }.orEmpty()
                trySend(
                    CloudRoleSnapshot(
                        roleKey = snap.getString("roleKey").orEmpty().ifBlank { roleId },
                        name = snap.getString("name").orEmpty(),
                        description = snap.getString("description").orEmpty(),
                        permissions = AppPermission.parseKeys(rawPerms)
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
        departmentName: String,
        workspaceBusinessId: String = "",
        workspaceBusinessName: String = ""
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
                    "workspaceBusinessId" to workspaceBusinessId.ifBlank { employee.businessId },
                    "workspaceBusinessName" to workspaceBusinessName,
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
                        "workspaceBusinessId" to workspaceBusinessId.ifBlank { employee.businessId },
                        "workspaceBusinessName" to workspaceBusinessName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        } else if (employee.status == EmployeeAccountStatus.INVITED.name || employee.status == EmployeeAccountStatus.ACTIVE.name) {
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + 30L * 86_400_000L))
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
                        "workspaceBusinessId" to workspaceBusinessId.ifBlank { employee.businessId },
                        "workspaceBusinessName" to workspaceBusinessName,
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

    suspend fun updateEmployeePresence(
        shopOwnerUid: String,
        employeeUid: String,
        email: String,
        fullName: String,
        roleName: String,
        workspaceBusinessId: String,
        isOnWork: Boolean,
        workStartedAtMs: Long,
        endedBy: String = ""
    ): Result<Unit> = runCatching {
        val db = firestoreOrNull() ?: return@runCatching
        if (shopOwnerUid.isBlank() || employeeUid.isBlank()) return@runCatching
        val now = System.currentTimeMillis()
        db.collection("shop_profiles").document(shopOwnerUid)
            .collection("employee_presence").document(employeeUid)
            .set(
                mapOf(
                    "uid" to employeeUid,
                    "email" to email.trim().lowercase(),
                    "fullName" to fullName,
                    "roleName" to roleName,
                    "workspaceBusinessId" to workspaceBusinessId,
                    "isOnWork" to isOnWork,
                    "workStartedAtMs" to (if (isOnWork && workStartedAtMs > 0L) workStartedAtMs else if (isOnWork) now else 0L),
                    "lastSeenAtMs" to now,
                    "endedBy" to endedBy,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }.onFailure { Log.w(TAG, "updateEmployeePresence skipped: ${it.message}") }

    fun observeEmployeePresence(shopOwnerUid: String): Flow<Map<String, EmployeePresenceSnapshot>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || shopOwnerUid.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(shopOwnerUid)
            .collection("employee_presence")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val byKey = mutableMapOf<String, EmployeePresenceSnapshot>()
                for (doc in snap.documents) {
                    val uid = doc.getString("uid").orEmpty().ifBlank { doc.id }
                    val email = doc.getString("email").orEmpty().trim().lowercase()
                    val item = EmployeePresenceSnapshot(
                        uid = uid,
                        email = email,
                        fullName = doc.getString("fullName").orEmpty(),
                        roleName = doc.getString("roleName").orEmpty(),
                        workspaceBusinessId = doc.getString("workspaceBusinessId").orEmpty(),
                        isOnWork = doc.getBoolean("isOnWork") ?: false,
                        workStartedAtMs = (doc.get("workStartedAtMs") as? Number)?.toLong() ?: 0L,
                        lastSeenAtMs = (doc.get("lastSeenAtMs") as? Number)?.toLong() ?: 0L,
                        endedBy = doc.getString("endedBy").orEmpty()
                    )
                    if (uid.isNotBlank()) byKey[uid] = item
                    if (email.isNotBlank()) byKey[email] = item
                }
                trySend(byKey)
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteEmployees(businessId: String): Flow<List<ShopUserEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || businessId.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(businessId)
            .collection("employees")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { doc ->
                    val email = doc.getString("email").orEmpty().trim().lowercase()
                    val name = doc.getString("fullName").orEmpty().trim()
                    if (email.isBlank() && name.isBlank()) return@mapNotNull null
                    val rawStatus = doc.getString("status").orEmpty().ifBlank { EmployeeAccountStatus.ACTIVE.name }
                    val parsedStatus = EmployeeAccountStatus.fromRaw(rawStatus)
                    val roleName = doc.getString("roleName").orEmpty().ifBlank { "CASHIER" }
                    val roleId = doc.getString("roleId").orEmpty().ifBlank { "cashier" }
                    val workspaceBizId = doc.getString("workspaceBusinessId").orEmpty().ifBlank { businessId }
                    ShopUserEntity(
                        name = name.ifBlank { email.substringBefore("@").ifBlank { "Employee" } },
                        email = email,
                        firebaseUid = doc.getString("firebaseUid").orEmpty(),
                        role = roleName,
                        roleId = roleId,
                        status = parsedStatus.name,
                        branchId = doc.getString("branchId").orEmpty(),
                        departmentId = doc.getString("departmentId").orEmpty(),
                        businessId = workspaceBizId,
                        isActive = parsedStatus == EmployeeAccountStatus.ACTIVE || parsedStatus == EmployeeAccountStatus.INVITED
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteRoles(businessId: String): Flow<List<CustomRoleEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || businessId.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(businessId)
            .collection("roles")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { doc ->
                    val roleKey = doc.getString("roleKey").orEmpty().ifBlank { doc.id }
                    val name = doc.getString("name").orEmpty().trim()
                    if (roleKey.isBlank() || name.isBlank()) return@mapNotNull null
                    val perms = (doc.get("permissions") as? List<*>)
                        ?.mapNotNull { it?.toString()?.trim()?.takeIf { p -> p.isNotBlank() } }
                        ?: emptyList()
                    CustomRoleEntity(
                        roleKey = roleKey,
                        name = name,
                        description = doc.getString("description").orEmpty(),
                        permissionsCsv = perms.joinToString(","),
                        isTemplate = doc.getBoolean("isTemplate") ?: false
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    suspend fun applyRemoteRoles(localDb: MiniShopDatabase, remote: List<CustomRoleEntity>): Boolean {
        if (remote.isEmpty()) return false
        val dao = localDb.accessControlDao()
        val existingByKey = dao.getAllRoles().associateBy { it.roleKey }
        var changed = false
        for (role in remote) {
            val match = existingByKey[role.roleKey]
            if (match == null) {
                dao.upsertRole(role)
                changed = true
            } else if (match.name != role.name ||
                match.description != role.description ||
                match.permissionsCsv != role.permissionsCsv
            ) {
                dao.upsertRole(
                    match.copy(
                        name = role.name,
                        description = role.description,
                        permissionsCsv = role.permissionsCsv,
                        isTemplate = role.isTemplate
                    )
                )
                changed = true
            }
        }
        return changed
    }

    suspend fun applyRemoteEmployees(localDb: MiniShopDatabase, remote: List<ShopUserEntity>): Boolean {
        if (remote.isEmpty()) return false
        val dao = localDb.shopUserDao()
        val existing = dao.getAll()
        val byEmail = existing.filter { it.email.isNotBlank() }.associateBy { it.email.trim().lowercase() }.toMutableMap()
        val byUid = existing.filter { it.firebaseUid.isNotBlank() }.associateBy { it.firebaseUid }.toMutableMap()
        var changed = false
        for (emp in remote) {
            val cleanEmail = emp.email.trim().lowercase()
            val match = (if (cleanEmail.isNotBlank()) byEmail[cleanEmail] else null)
                ?: (if (emp.firebaseUid.isNotBlank()) byUid[emp.firebaseUid] else null)
            if (match == null) {
                val insertedId = dao.upsert(emp)
                val saved = emp.copy(id = insertedId)
                if (cleanEmail.isNotBlank()) byEmail[cleanEmail] = saved
                if (saved.firebaseUid.isNotBlank()) byUid[saved.firebaseUid] = saved
                changed = true
            } else {
                val nextUid = emp.firebaseUid.ifBlank { match.firebaseUid }
                val nextBizId = emp.businessId.ifBlank { match.businessId }
                val nextName = emp.name.ifBlank { match.name }
                if (match.name != nextName ||
                    match.firebaseUid != nextUid ||
                    match.role != emp.role ||
                    match.roleId != emp.roleId ||
                    match.status != emp.status ||
                    match.isActive != emp.isActive ||
                    match.branchId != emp.branchId ||
                    match.departmentId != emp.departmentId ||
                    match.businessId != nextBizId
                ) {
                    val updated = match.copy(
                        name = nextName,
                        firebaseUid = nextUid,
                        role = emp.role,
                        roleId = emp.roleId,
                        status = emp.status,
                        isActive = emp.isActive,
                        branchId = emp.branchId,
                        departmentId = emp.departmentId,
                        businessId = nextBizId
                    )
                    dao.upsert(updated)
                    if (cleanEmail.isNotBlank()) byEmail[cleanEmail] = updated
                    if (updated.firebaseUid.isNotBlank()) byUid[updated.firebaseUid] = updated
                    changed = true
                }
            }
        }
        return changed
    }

    suspend fun deleteRemoteEmployee(businessId: String, employee: ShopUserEntity): Result<Unit> = runCatching {
        val db = firestoreOrNull() ?: return@runCatching
        val cleanEmail = employee.email.trim().lowercase()
        if (businessId.isBlank()) return@runCatching
        if (cleanEmail.isNotBlank()) {
            val empDocId = safeId("${businessId}_${cleanEmail}")
            runCatching {
                db.collection("shop_profiles").document(businessId)
                    .collection("employees").document(empDocId).delete().await()
            }
            runCatching {
                db.collection("employee_invites").document(empDocId).delete().await()
            }
        }
        if (employee.firebaseUid.isNotBlank()) {
            runCatching {
                db.collection("memberships").document(employee.firebaseUid).delete().await()
            }
            runCatching {
                db.collection("shop_profiles").document(businessId)
                    .collection("employee_presence").document(employee.firebaseUid).delete().await()
            }
        }
    }.onFailure { Log.w(TAG, "deleteRemoteEmployee skipped: ${it.message}") }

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
        val idemKey = sale.idempotencyKey.ifBlank { "sale_${sale.id}_${sale.createdAt}" }
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("sales").document(safeId(idemKey))
                .set(
                    mapOf(
                        "idempotencyKey" to idemKey,
                        "receiptNumber" to sale.receiptNumber,
                        "cashierName" to sale.cashierName,
                        "customerNameSnapshot" to sale.customerNameSnapshot.orEmpty(),
                        "actorUid" to sale.actorUid.ifBlank { actor.actorUid },
                        "businessId" to sale.businessId.ifBlank { businessId },
                        "branchId" to sale.branchId.ifBlank { actor.branchId },
                        "departmentId" to sale.departmentId.ifBlank { actor.departmentId },
                        "subtotalCents" to sale.subtotalCents,
                        "discountCents" to sale.discountCents,
                        "taxCents" to sale.taxCents,
                        "totalCents" to sale.totalCents,
                        "totalCostCents" to sale.totalCostCents,
                        "paidCents" to sale.paidCents,
                        "paymentMethod" to sale.paymentMethod,
                        "notes" to sale.notes,
                        "status" to sale.status,
                        "hasFlexibleItems" to sale.hasFlexibleItems,
                        "profitCalculable" to sale.profitCalculable,
                        "createdAt" to sale.createdAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { Log.w(TAG, "syncSale skipped: ${it.message}") }
    }

    suspend fun syncProduct(businessId: String, product: ProductEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank()) return
        val docKey = safeId(product.sku.ifBlank { product.barcode.ifBlank { "prod_${product.name}" } })
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("products").document(docKey)
                .set(
                    mapOf(
                        "name" to product.name,
                        "nameEn" to product.nameEn,
                        "nameAm" to product.nameAm,
                        "nameOm" to product.nameOm,
                        "sku" to product.sku,
                        "barcode" to product.barcode,
                        "costPriceCents" to product.costPriceCents,
                        "sellPriceCents" to product.sellPriceCents,
                        "stockQty" to product.stockQty,
                        "stockQtyMilli" to product.stockQtyMilli,
                        "lowStockThreshold" to product.lowStockThreshold,
                        "unit" to product.unit,
                        "purchaseUnitId" to product.purchaseUnitId,
                        "piecesPerPackageScaled" to product.piecesPerPackageScaled,
                        "expiryDateMs" to (product.expiryDateMs ?: 0L),
                        "batchNumber" to product.batchNumber,
                        "isActive" to product.isActive,
                        "businessId" to product.businessId.ifBlank { businessId },
                        "updatedAtMs" to product.updatedAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { Log.w(TAG, "syncProduct skipped: ${it.message}") }
    }

    suspend fun deleteRemoteProduct(businessId: String, product: ProductEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank()) return
        val docKey = safeId(product.sku.ifBlank { product.barcode.ifBlank { "prod_${product.name}" } })
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("products").document(docKey)
                .delete().await()
        }.onFailure { Log.w(TAG, "deleteRemoteProduct skipped: ${it.message}") }
    }

    suspend fun syncCategory(businessId: String, category: CategoryEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank() || category.name.isBlank()) return
        val docKey = safeId("cat_${category.name}")
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("categories").document(docKey)
                .set(
                    mapOf(
                        "name" to category.name,
                        "colorHex" to category.colorHex,
                        "createdAt" to category.createdAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { Log.w(TAG, "syncCategory skipped: ${it.message}") }
    }

    suspend fun syncCustomer(businessId: String, customer: CustomerEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank() || customer.name.isBlank()) return
        val docKey = safeId("cust_${customer.phone.ifBlank { customer.name }}")
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("customers").document(docKey)
                .set(
                    mapOf(
                        "name" to customer.name,
                        "phone" to customer.phone,
                        "address" to customer.address,
                        "note" to customer.note,
                        "creditBalanceCents" to customer.creditBalanceCents,
                        "businessId" to customer.businessId.ifBlank { businessId },
                        "createdAt" to customer.createdAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { Log.w(TAG, "syncCustomer skipped: ${it.message}") }
    }

    suspend fun syncExpense(businessId: String, expense: ExpenseEntity) {
        val db = firestoreOrNull() ?: return
        if (businessId.isBlank()) return
        val docKey = safeId("exp_${expense.incurredAt}_${expense.amountCents}_${expense.description.take(24)}")
        runCatching {
            db.collection("shop_profiles").document(businessId)
                .collection("expenses").document(docKey)
                .set(
                    mapOf(
                        "category" to expense.category,
                        "description" to expense.description,
                        "amountCents" to expense.amountCents,
                        "paymentMethod" to expense.paymentMethod,
                        "notes" to expense.notes,
                        "businessId" to expense.businessId.ifBlank { businessId },
                        "branchId" to expense.branchId,
                        "departmentId" to expense.departmentId,
                        "incurredAt" to expense.incurredAt,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
        }.onFailure { Log.w(TAG, "syncExpense skipped: ${it.message}") }
    }

    /**
     * Pushes owner's existing local catalog & recent sales so newly signed-in employees
     * receive up-to-date stock, prices, categories, customers, and history.
     */
    suspend fun pushOwnerCatalogSnapshot(businessId: String, actor: PermissionSession, localDb: MiniShopDatabase) {
        if (businessId.isBlank() || firestoreOrNull() == null) return
        runCatching {
            localDb.categoryDao().getAll().forEach { syncCategory(businessId, it) }
            localDb.productDao().getAll().forEach { syncProduct(businessId, it) }
            localDb.customerDao().getAll().forEach { syncCustomer(businessId, it) }
            localDb.expenseDao().getAll().take(100).forEach { syncExpense(businessId, it) }
            localDb.saleDao().getAllSales().take(100).forEach { syncSale(businessId, actor, it) }
        }.onFailure { Log.w(TAG, "pushOwnerCatalogSnapshot partial failure: ${it.message}") }
    }

    fun observeRemoteProducts(businessId: String): Flow<List<ProductEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || businessId.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(businessId)
            .collection("products")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    val sku = doc.getString("sku").orEmpty()
                    val stockQty = (doc.get("stockQty") as? Number)?.toInt() ?: 0
                    val rawStockMilli = (doc.get("stockQtyMilli") as? Number)?.toLong() ?: 0L
                    val stockQtyMilli = if (rawStockMilli == 0L && stockQty != 0) stockQty.toLong() * 1000L else rawStockMilli
                    val expMs = (doc.get("expiryDateMs") as? Number)?.toLong()?.takeIf { it > 0L }
                    ProductEntity(
                        name = name,
                        nameEn = doc.getString("nameEn").orEmpty(),
                        nameAm = doc.getString("nameAm").orEmpty(),
                        nameOm = doc.getString("nameOm").orEmpty(),
                        sku = sku,
                        barcode = doc.getString("barcode").orEmpty(),
                        costPriceCents = (doc.get("costPriceCents") as? Number)?.toLong() ?: 0L,
                        sellPriceCents = (doc.get("sellPriceCents") as? Number)?.toLong() ?: 0L,
                        stockQty = stockQty,
                        stockQtyMilli = stockQtyMilli,
                        lowStockThreshold = (doc.get("lowStockThreshold") as? Number)?.toInt() ?: 5,
                        unit = doc.getString("unit").orEmpty().ifBlank { "piece" },
                        purchaseUnitId = doc.getString("purchaseUnitId").orEmpty().ifBlank { "package" },
                        piecesPerPackageScaled = (doc.get("piecesPerPackageScaled") as? Number)?.toLong() ?: 1000L,
                        expiryDateMs = expMs,
                        batchNumber = doc.getString("batchNumber").orEmpty(),
                        isActive = doc.getBoolean("isActive") ?: true,
                        businessId = doc.getString("businessId").orEmpty().ifBlank { businessId },
                        updatedAt = (doc.get("updatedAtMs") as? Number)?.toLong() ?: 0L
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteCategories(businessId: String): Flow<List<CategoryEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || businessId.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(businessId)
            .collection("categories")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    CategoryEntity(
                        name = name,
                        colorHex = doc.getString("colorHex").orEmpty().ifBlank { "#115E59" },
                        createdAt = (doc.get("createdAt") as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteCustomers(businessId: String): Flow<List<CustomerEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || businessId.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(businessId)
            .collection("customers")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { doc ->
                    val name = doc.getString("name")?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                    CustomerEntity(
                        name = name,
                        phone = doc.getString("phone").orEmpty(),
                        address = doc.getString("address").orEmpty(),
                        note = doc.getString("note").orEmpty(),
                        creditBalanceCents = (doc.get("creditBalanceCents") as? Number)?.toLong() ?: 0L,
                        businessId = doc.getString("businessId").orEmpty().ifBlank { businessId },
                        createdAt = (doc.get("createdAt") as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteSales(businessId: String): Flow<List<SaleEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || businessId.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(businessId)
            .collection("sales")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { doc ->
                    val receipt = doc.getString("receiptNumber").orEmpty()
                    val idemKey = doc.getString("idempotencyKey").orEmpty().ifBlank { doc.id }
                    if (idemKey.isBlank()) return@mapNotNull null
                    val totalCents = (doc.get("totalCents") as? Number)?.toLong() ?: 0L
                    SaleEntity(
                        receiptNumber = receipt.ifBlank { idemKey.take(16) },
                        idempotencyKey = idemKey,
                        customerNameSnapshot = doc.getString("customerNameSnapshot")?.takeIf { it.isNotBlank() },
                        cashierName = doc.getString("cashierName").orEmpty().ifBlank { "Staff" },
                        subtotalCents = (doc.get("subtotalCents") as? Number)?.toLong() ?: totalCents,
                        discountCents = (doc.get("discountCents") as? Number)?.toLong() ?: 0L,
                        taxCents = (doc.get("taxCents") as? Number)?.toLong() ?: 0L,
                        totalCents = totalCents,
                        totalCostCents = (doc.get("totalCostCents") as? Number)?.toLong() ?: 0L,
                        paymentMethod = doc.getString("paymentMethod").orEmpty().ifBlank { "CASH" },
                        paidCents = (doc.get("paidCents") as? Number)?.toLong() ?: totalCents,
                        status = doc.getString("status").orEmpty().ifBlank { "COMPLETED" },
                        notes = doc.getString("notes").orEmpty(),
                        hasFlexibleItems = doc.getBoolean("hasFlexibleItems") ?: false,
                        profitCalculable = doc.getBoolean("profitCalculable") ?: true,
                        actorUid = doc.getString("actorUid").orEmpty(),
                        branchId = doc.getString("branchId").orEmpty(),
                        departmentId = doc.getString("departmentId").orEmpty(),
                        businessId = doc.getString("businessId").orEmpty().ifBlank { businessId },
                        createdAt = (doc.get("createdAt") as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    fun observeRemoteExpenses(businessId: String): Flow<List<ExpenseEntity>> = callbackFlow {
        val db = firestoreOrNull()
        if (db == null || businessId.isBlank()) {
            close()
            return@callbackFlow
        }
        val reg = db.collection("shop_profiles").document(businessId)
            .collection("expenses")
            .addSnapshotListener { snap, err ->
                if (err != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { doc ->
                    val amount = (doc.get("amountCents") as? Number)?.toLong() ?: return@mapNotNull null
                    ExpenseEntity(
                        category = doc.getString("category").orEmpty().ifBlank { "General" },
                        description = doc.getString("description").orEmpty(),
                        amountCents = amount,
                        paymentMethod = doc.getString("paymentMethod").orEmpty().ifBlank { "CASH" },
                        notes = doc.getString("notes").orEmpty(),
                        businessId = doc.getString("businessId").orEmpty().ifBlank { businessId },
                        branchId = doc.getString("branchId").orEmpty(),
                        departmentId = doc.getString("departmentId").orEmpty(),
                        incurredAt = (doc.get("incurredAt") as? Number)?.toLong() ?: System.currentTimeMillis()
                    )
                }
                trySend(items)
            }
        awaitClose { reg.remove() }
    }

    suspend fun applyRemoteProducts(localDb: MiniShopDatabase, remote: List<ProductEntity>): Boolean {
        if (remote.isEmpty()) return false
        val dao = localDb.productDao()
        val existing = dao.getAll()
        val bySku = existing.filter { it.sku.isNotBlank() }.associateBy { it.sku.trim().lowercase() }.toMutableMap()
        val byBarcode = existing.filter { it.barcode.isNotBlank() }.associateBy { it.barcode.trim().lowercase() }.toMutableMap()
        val byName = existing.associateBy { it.name.trim().lowercase() }.toMutableMap()
        var changed = false
        for (item in remote) {
            val match = bySku[item.sku.trim().lowercase()]
                ?: (if (item.barcode.isNotBlank()) byBarcode[item.barcode.trim().lowercase()] else null)
                ?: byName[item.name.trim().lowercase()]
            if (match == null) {
                dao.upsert(item)
                changed = true
            } else if (item.updatedAt > match.updatedAt) {
                dao.upsert(item.copy(id = match.id, categoryId = match.categoryId))
                changed = true
            }
        }
        return changed
    }

    suspend fun applyRemoteCategories(localDb: MiniShopDatabase, remote: List<CategoryEntity>): Boolean {
        if (remote.isEmpty()) return false
        val dao = localDb.categoryDao()
        val existingNames = dao.getAll().map { it.name.trim().lowercase() }.toSet()
        var changed = false
        for (cat in remote) {
            if (cat.name.trim().lowercase() !in existingNames) {
                dao.upsert(cat)
                changed = true
            }
        }
        return changed
    }

    suspend fun applyRemoteCustomers(localDb: MiniShopDatabase, remote: List<CustomerEntity>): Boolean {
        if (remote.isEmpty()) return false
        val dao = localDb.customerDao()
        val existing = dao.getAll()
        val byPhone = existing.filter { it.phone.isNotBlank() }.associateBy { it.phone.trim().lowercase() }
        val byName = existing.associateBy { it.name.trim().lowercase() }
        var changed = false
        for (cust in remote) {
            val match = (if (cust.phone.isNotBlank()) byPhone[cust.phone.trim().lowercase()] else null)
                ?: byName[cust.name.trim().lowercase()]
            if (match == null) {
                dao.upsert(cust)
                changed = true
            } else if (match.creditBalanceCents != cust.creditBalanceCents || match.address != cust.address) {
                dao.upsert(cust.copy(id = match.id))
                changed = true
            }
        }
        return changed
    }

    suspend fun applyRemoteSales(localDb: MiniShopDatabase, remote: List<SaleEntity>): Boolean {
        if (remote.isEmpty()) return false
        val dao = localDb.saleDao()
        var changed = false
        for (sale in remote) {
            val existing = dao.getByIdempotencyKey(sale.idempotencyKey)
            if (existing == null) {
                runCatching { dao.insertSale(sale) }.onSuccess { changed = true }
            } else {
                val nextCashier = if (existing.cashierName.isBlank() || existing.cashierName.equals("Staff", ignoreCase = true)) {
                    sale.cashierName.ifBlank { existing.cashierName }
                } else existing.cashierName
                val nextActorUid = existing.actorUid.ifBlank { sale.actorUid }
                if (existing.status != sale.status || existing.cashierName != nextCashier || existing.actorUid != nextActorUid) {
                    dao.updateSale(
                        existing.copy(
                            status = sale.status,
                            cashierName = nextCashier,
                            actorUid = nextActorUid
                        )
                    )
                    changed = true
                }
            }
        }
        return changed
    }

    suspend fun applyRemoteExpenses(localDb: MiniShopDatabase, remote: List<ExpenseEntity>): Boolean {
        if (remote.isEmpty()) return false
        val dao = localDb.expenseDao()
        val existingKeys = dao.getAll().map { "${it.incurredAt}_${it.amountCents}_${it.description.trim().lowercase()}" }.toSet()
        var changed = false
        for (exp in remote) {
            val key = "${exp.incurredAt}_${exp.amountCents}_${exp.description.trim().lowercase()}"
            if (key !in existingKeys) {
                dao.insert(exp)
                changed = true
            }
        }
        return changed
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
