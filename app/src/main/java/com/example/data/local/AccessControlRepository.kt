package com.example.data.local

import androidx.room.withTransaction
import com.example.core.security.AccessPolicy
import com.example.core.security.AppPermission
import com.example.core.security.AuthorizationDeniedException
import com.example.core.security.DefaultRoleTemplates
import com.example.core.security.EmployeeAccountStatus
import com.example.core.security.PermissionSession
import kotlinx.coroutines.flow.Flow
import java.util.UUID

data class EmployeeActivitySnapshot(
    val sales: List<SaleEntity> = emptyList(),
    val auditLogs: List<AuditLogEntity> = emptyList()
)

/**
 * Trusted data-layer access control repository.
 * Enforces explicit permission checks, non-self-promotion, safe role deletion,
 * and immutable audit logging for every role, employee, branch, and department operation.
 */
class AccessControlRepository(private val db: MiniShopDatabase) {
    private val dao = db.accessControlDao()
    private val shopUserDao = db.shopUserDao()
    private val auditLogDao = db.auditLogDao()

    val roles: Flow<List<CustomRoleEntity>> = dao.observeRoles()
    val branches: Flow<List<BranchEntity>> = dao.observeBranches()
    val departments: Flow<List<DepartmentEntity>> = dao.observeDepartments()

    suspend fun ensureTemplateRolesSeeded(businessId: String = "") {
        val existing = dao.getAllRoles()
        if (existing.isNotEmpty()) return
        val now = System.currentTimeMillis()
        DefaultRoleTemplates.templates.forEach { tpl ->
            dao.upsertRole(
                CustomRoleEntity(
                    roleKey = tpl.roleKey,
                    name = tpl.name,
                    description = tpl.description,
                    permissionsCsv = tpl.permissions.joinToString(",") { it.key },
                    isTemplate = true,
                    businessId = businessId,
                    createdAt = now,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun getRoleByKey(roleKey: String): CustomRoleEntity? = dao.getRoleByKey(roleKey)

    suspend fun resolvePermissionsForRoleKey(roleKey: String): Set<AppPermission> {
        if (roleKey.equals("OWNER", ignoreCase = true)) return AppPermission.entries.toSet()
        val role = dao.getRoleByKey(roleKey) ?: return emptySet()
        return AppPermission.parseKeys(role.permissionKeys())
    }

    suspend fun saveRole(
        actor: PermissionSession,
        role: CustomRoleEntity
    ): Result<CustomRoleEntity> = runCatching {
        actor.requireOwner("Creating or editing roles")
        val cleanName = role.name.trim()
        require(cleanName.isNotBlank()) { "Role name is required." }
        val cleanKey = role.roleKey.ifBlank {
            "role_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${UUID.randomUUID().toString().take(6)}"
        }
        val safePerms = AppPermission.parseKeys(role.permissionKeys()).joinToString(",") { it.key }
        val now = System.currentTimeMillis()
        val toSave = role.copy(
            roleKey = cleanKey,
            name = cleanName,
            description = role.description.trim(),
            permissionsCsv = safePerms,
            businessId = role.businessId.ifBlank { actor.businessId },
            updatedAt = now
        )
        db.withTransaction {
            val id = dao.upsertRole(toSave)
            logAudit(
                actor = actor,
                action = if (role.id == 0L) "ROLE_CREATED" else "ROLE_UPDATED",
                entityType = "ROLE",
                entityId = cleanKey,
                summary = "Saved role '${toSave.name}' (${AppPermission.parseKeys(toSave.permissionKeys()).size} permissions)"
            )
            toSave.copy(id = id)
        }
    }

    suspend fun duplicateRole(
        actor: PermissionSession,
        source: CustomRoleEntity
    ): Result<CustomRoleEntity> {
        val copy = source.copy(
            id = 0,
            roleKey = "",
            name = "${source.name} (Copy)",
            isTemplate = false,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        return saveRole(actor, copy)
    }

    suspend fun deleteRole(
        actor: PermissionSession,
        role: CustomRoleEntity
    ): Result<Unit> = runCatching {
        actor.requireOwner("Deleting roles")
        val assignedCount = dao.countAllEmployeesWithRole(role.roleKey)
        if (!AccessPolicy.canDeleteRole(assignedCount)) {
            throw IllegalStateException("Cannot delete '${role.name}': still assigned to $assignedCount employee(s).")
        }
        db.withTransaction {
            dao.deleteRoleByKey(role.roleKey)
            logAudit(
                actor = actor,
                action = "ROLE_DELETED",
                entityType = "ROLE",
                entityId = role.roleKey,
                summary = "Deleted role '${role.name}'"
            )
        }
    }

    suspend fun saveEmployee(
        actor: PermissionSession,
        employee: ShopUserEntity,
        activeBusinessId: String = "",
        defaultBusinessId: String = "",
        businessNameLookup: (String) -> String = { "another business account" }
    ): Result<ShopUserEntity> = runCatching {
        if (employee.id == 0L) {
            actor.require(AppPermission.EMPLOYEES_CREATE)
        } else {
            actor.require(AppPermission.EMPLOYEES_EDIT)
        }
        if (employee.roleId.equals("OWNER", ignoreCase = true) || employee.role.equals("OWNER", ignoreCase = true)) {
            actor.requireOwner("Managing owner profile")
            if (!actor.isOwner) {
                throw AuthorizationDeniedException(null, "Employees cannot create or promote Owner accounts.")
            }
        }
        if (!actor.isOwner && AccessPolicy.isSelfTarget(actor, employee.firebaseUid, employee.email)) {
            throw AuthorizationDeniedException(null, "Employees cannot modify their own account, role, or permissions.")
        }
        val cleanName = employee.name.trim()
        require(cleanName.isNotBlank()) { "Employee name is required." }

        val targetBusinessId = employee.businessId.ifBlank {
            activeBusinessId.ifBlank { actor.businessId }
        }
        val cleanEmail = employee.email.trim().lowercase()
        val normDefault = defaultBusinessId.ifBlank { actor.businessId }
        fun normalizeBiz(raw: String): String =
            if (raw.isBlank() || (normDefault.isNotBlank() && raw == normDefault)) normDefault else raw

        val targetNorm = normalizeBiz(targetBusinessId)
        val existingEmployees = shopUserDao.getAll()
        if (employee.id != 0L) {
            val existing = existingEmployees.firstOrNull { it.id == employee.id }
            if (existing != null && activeBusinessId.isNotBlank()) {
                val existingNorm = normalizeBiz(existing.businessId)
                val activeNorm = normalizeBiz(activeBusinessId)
                if (existingNorm != activeNorm) {
                    throw IllegalStateException("This employee belongs to '${businessNameLookup(existing.businessId)}' and cannot be moved between accounts.")
                }
            }
        }
        if (cleanEmail.isNotBlank()) {
            val duplicate = existingEmployees.firstOrNull {
                it.id != employee.id && it.email.trim().equals(cleanEmail, ignoreCase = true)
            }
            if (duplicate != null) {
                val dupNorm = normalizeBiz(duplicate.businessId)
                if (dupNorm != targetNorm) {
                    val otherName = businessNameLookup(duplicate.businessId)
                    throw IllegalStateException("'$cleanEmail' is already assigned to '$otherName'. Employees are unique per business account — use a different email.")
                }
            }
        }

        val assignedRole = if (employee.roleId.isNotBlank()) dao.getRoleByKey(employee.roleId) else null
        val roleSnapshot = assignedRole?.name ?: employee.role.ifBlank { "Employee" }
        val normStatus = EmployeeAccountStatus.fromRaw(employee.status).name
        val now = System.currentTimeMillis()
        val toSave = employee.copy(
            name = cleanName,
            email = cleanEmail,
            role = roleSnapshot,
            status = normStatus,
            isActive = normStatus == EmployeeAccountStatus.ACTIVE.name || normStatus == EmployeeAccountStatus.INVITED.name,
            businessId = targetBusinessId,
            updatedAt = now
        )
        db.withTransaction {
            val id = shopUserDao.upsert(toSave)
            logAudit(
                actor = actor,
                action = if (employee.id == 0L) "EMPLOYEE_CREATED" else "EMPLOYEE_UPDATED",
                entityType = "EMPLOYEE",
                entityId = id.toString(),
                summary = "Employee '${toSave.name}' role=$roleSnapshot status=$normStatus biz=$targetBusinessId"
            )
            toSave.copy(id = id)
        }
    }

    suspend fun changeEmployeeRole(
        actor: PermissionSession,
        employee: ShopUserEntity,
        newRole: CustomRoleEntity
    ): Result<ShopUserEntity> = runCatching {
        if (!AccessPolicy.canModifyEmployeeRole(actor, employee.firebaseUid, employee.email, newRole.roleKey)) {
            throw AuthorizationDeniedException(
                AppPermission.EMPLOYEES_ASSIGN_ROLES,
                "Not authorized to assign role '${newRole.name}'."
            )
        }
        val updated = employee.copy(
            roleId = newRole.roleKey,
            role = newRole.name,
            updatedAt = System.currentTimeMillis()
        )
        db.withTransaction {
            shopUserDao.upsert(updated)
            logAudit(
                actor = actor,
                action = "EMPLOYEE_ROLE_CHANGED",
                entityType = "EMPLOYEE",
                entityId = employee.id.toString(),
                summary = "Changed '${employee.name}' role from '${employee.role}' to '${newRole.name}'"
            )
            updated
        }
    }

    suspend fun changeEmployeeStatus(
        actor: PermissionSession,
        employee: ShopUserEntity,
        newStatus: EmployeeAccountStatus
    ): Result<ShopUserEntity> = runCatching {
        actor.requireOwner("Changing employee status")
        val updated = employee.copy(
            status = newStatus.name,
            isActive = newStatus == EmployeeAccountStatus.ACTIVE || newStatus == EmployeeAccountStatus.INVITED,
            updatedAt = System.currentTimeMillis()
        )
        db.withTransaction {
            shopUserDao.upsert(updated)
            logAudit(
                actor = actor,
                action = "EMPLOYEE_STATUS_${newStatus.name}",
                entityType = "EMPLOYEE",
                entityId = employee.id.toString(),
                summary = "Set employee '${employee.name}' status to ${newStatus.name}"
            )
            updated
        }
    }

    suspend fun deleteEmployee(
        actor: PermissionSession,
        employee: ShopUserEntity
    ): Result<Unit> = runCatching {
        actor.requireOwner("Removing employees")
        if (employee.roleId.equals("OWNER", ignoreCase = true) || employee.role.equals("OWNER", ignoreCase = true)) {
            throw IllegalStateException("Cannot remove the owner account.")
        }
        db.withTransaction {
            shopUserDao.deleteById(employee.id)
            logAudit(
                actor = actor,
                action = "EMPLOYEE_DELETED",
                entityType = "EMPLOYEE",
                entityId = employee.id.toString(),
                summary = "Removed employee '${employee.name}' (${employee.email.ifBlank { employee.role }})"
            )
        }
    }

    suspend fun saveBranch(actor: PermissionSession, branch: BranchEntity): Result<BranchEntity> = runCatching {
        actor.requireOwner("Managing branches")
        val cleanName = branch.name.trim()
        require(cleanName.isNotBlank()) { "Branch name is required." }
        val key = branch.branchKey.ifBlank {
            "br_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${UUID.randomUUID().toString().take(5)}"
        }
        val toSave = branch.copy(branchKey = key, name = cleanName, city = branch.city.trim(), phone = branch.phone.trim())
        val id = dao.upsertBranch(toSave)
        logAudit(actor, "BRANCH_SAVED", "BRANCH", key, "Saved branch '$cleanName'")
        toSave.copy(id = id)
    }

    suspend fun deleteBranch(actor: PermissionSession, branch: BranchEntity): Result<Unit> = runCatching {
        actor.requireOwner("Deleting branches")
        dao.deleteBranch(branch.id)
        logAudit(actor, "BRANCH_DELETED", "BRANCH", branch.branchKey, "Deleted branch '${branch.name}'")
    }

    suspend fun saveDepartment(actor: PermissionSession, dept: DepartmentEntity): Result<DepartmentEntity> = runCatching {
        if (!actor.isOwner && !actor.has(AppPermission.SETTINGS_DEPARTMENT)) {
            throw AuthorizationDeniedException(AppPermission.SETTINGS_DEPARTMENT, "Not authorized to manage departments.")
        }
        val cleanName = dept.name.trim()
        require(cleanName.isNotBlank()) { "Department name is required." }
        val key = dept.departmentKey.ifBlank {
            "dep_${cleanName.lowercase().replace(Regex("[^a-z0-9]+"), "_")}_${UUID.randomUUID().toString().take(5)}"
        }
        val toSave = dept.copy(departmentKey = key, name = cleanName)
        val id = dao.upsertDepartment(toSave)
        logAudit(actor, "DEPARTMENT_SAVED", "DEPARTMENT", key, "Saved department '$cleanName'")
        toSave.copy(id = id)
    }

    suspend fun deleteDepartment(actor: PermissionSession, dept: DepartmentEntity): Result<Unit> = runCatching {
        actor.requireOwner("Deleting departments")
        dao.deleteDepartment(dept.id)
        logAudit(actor, "DEPARTMENT_DELETED", "DEPARTMENT", dept.departmentKey, "Deleted department '${dept.name}'")
    }

    suspend fun getEmployeeActivity(
        employee: ShopUserEntity,
        isDefaultBusiness: Boolean = true
    ): EmployeeActivitySnapshot {
        val empBiz = employee.businessId
        val sales = dao.getSalesForEmployee(employee.name, employee.firebaseUid).filter { s ->
            empBiz.isBlank() || s.businessId == empBiz || (isDefaultBusiness && s.businessId.isBlank())
        }
        val logs = dao.getAuditLogsForEmployee(employee.name, employee.firebaseUid)
        return EmployeeActivitySnapshot(sales = sales, auditLogs = logs)
    }

    suspend fun logAction(
        actor: PermissionSession,
        action: String,
        entityType: String,
        entityId: String,
        summary: String
    ) {
        logAudit(actor, action, entityType, entityId, summary)
    }

    private suspend fun logAudit(
        actor: PermissionSession,
        action: String,
        entityType: String,
        entityId: String,
        summary: String
    ) {
        auditLogDao.insert(
            AuditLogEntity(
                action = action,
                entityType = entityType,
                entityId = entityId,
                summary = summary,
                actorRole = "${actor.actorName} (${actor.roleName})",
                actorUid = actor.actorUid,
                branchId = actor.branchId,
                departmentId = actor.departmentId
            )
        )
    }
}
