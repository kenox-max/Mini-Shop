package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface AccessControlDao {
    // --- Custom Roles ---
    @Query("SELECT * FROM custom_roles ORDER BY isTemplate DESC, name ASC")
    fun observeRoles(): Flow<List<CustomRoleEntity>>

    @Query("SELECT * FROM custom_roles ORDER BY isTemplate DESC, name ASC")
    suspend fun getAllRoles(): List<CustomRoleEntity>

    @Query("SELECT * FROM custom_roles WHERE roleKey = :roleKey LIMIT 1")
    suspend fun getRoleByKey(roleKey: String): CustomRoleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRole(role: CustomRoleEntity): Long

    @Query("DELETE FROM custom_roles WHERE roleKey = :roleKey")
    suspend fun deleteRoleByKey(roleKey: String)

    @Query("DELETE FROM custom_roles")
    suspend fun deleteAllRoles()

    @Query("SELECT COUNT(*) FROM shop_users WHERE roleId = :roleKey AND status != 'DEACTIVATED'")
    suspend fun countActiveEmployeesWithRole(roleKey: String): Int

    @Query("SELECT COUNT(*) FROM shop_users WHERE roleId = :roleKey")
    suspend fun countAllEmployeesWithRole(roleKey: String): Int

    // --- Branches ---
    @Query("SELECT * FROM branches ORDER BY name ASC")
    fun observeBranches(): Flow<List<BranchEntity>>

    @Query("SELECT * FROM branches ORDER BY name ASC")
    suspend fun getAllBranches(): List<BranchEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBranch(branch: BranchEntity): Long

    @Query("DELETE FROM branches WHERE id = :id")
    suspend fun deleteBranch(id: Long)

    @Query("DELETE FROM branches")
    suspend fun deleteAllBranches()

    // --- Departments ---
    @Query("SELECT * FROM departments ORDER BY name ASC")
    fun observeDepartments(): Flow<List<DepartmentEntity>>

    @Query("SELECT * FROM departments ORDER BY name ASC")
    suspend fun getAllDepartments(): List<DepartmentEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDepartment(dept: DepartmentEntity): Long

    @Query("DELETE FROM departments WHERE id = :id")
    suspend fun deleteDepartment(id: Long)

    @Query("DELETE FROM departments")
    suspend fun deleteAllDepartments()

    // --- Employee Transaction Attribution ---
    @Query("SELECT * FROM sales WHERE cashierName = :employeeName OR (:employeeUid != '' AND actorUid = :employeeUid) ORDER BY createdAt DESC")
    suspend fun getSalesForEmployee(employeeName: String, employeeUid: String): List<SaleEntity>

    @Query("SELECT * FROM audit_logs WHERE actorRole = :actorName OR (:actorUid != '' AND actorUid = :actorUid) ORDER BY createdAt DESC LIMIT 100")
    suspend fun getAuditLogsForEmployee(actorName: String, actorUid: String): List<AuditLogEntity>
}
