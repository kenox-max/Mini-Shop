package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable

/**
 * Editable custom or template role storing explicit permission keys as a comma-separated list.
 * No implicit permissions are ever granted based on the role name.
 */
@Serializable
@Entity(
    tableName = "custom_roles",
    indices = [Index(value = ["roleKey"], unique = true)]
)
data class CustomRoleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val roleKey: String,
    val name: String,
    val description: String = "",
    val permissionsCsv: String = "",
    val isTemplate: Boolean = false,
    val businessId: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun permissionKeys(): Set<String> =
        permissionsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
}

/**
 * Optional business branch (not required for single-location shops).
 */
@Serializable
@Entity(
    tableName = "branches",
    indices = [Index(value = ["branchKey"], unique = true)]
)
data class BranchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val branchKey: String,
    val name: String,
    val city: String = "",
    val phone: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Optional department scoped to a business or specific branch.
 */
@Serializable
@Entity(
    tableName = "departments",
    indices = [Index(value = ["departmentKey"], unique = true)]
)
data class DepartmentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val departmentKey: String,
    val name: String,
    val branchKey: String = "",
    val isActive: Boolean = true,
    val createdAt: Long = System.currentTimeMillis()
)
