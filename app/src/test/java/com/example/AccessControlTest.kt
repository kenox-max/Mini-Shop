package com.example

import com.example.core.security.AccessPolicy
import com.example.core.security.AppPermission
import com.example.core.security.AuthorizationDeniedException
import com.example.core.security.DefaultRoleTemplates
import com.example.core.security.EmployeeAccountStatus
import com.example.core.security.PermissionCategory
import com.example.core.security.PermissionSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AccessControlTest {

    @Test
    fun defaultTemplatesIncludeFiveExpectedRoles() {
        val names = DefaultRoleTemplates.templates.map { it.name }.toSet()
        assertEquals(5, DefaultRoleTemplates.templates.size)
        assertTrue("Cashier" in names)
        assertTrue("Salesperson" in names)
        assertTrue("Inventory Manager" in names)
        assertTrue("Department Manager" in names)
        assertTrue("Accountant" in names)
    }

    @Test
    fun permissionRegistryHasEightCategoriesAndThirtyOneKeys() {
        assertEquals(8, PermissionCategory.entries.size)
        assertEquals(31, AppPermission.entries.size)
        assertEquals(31, AppPermission.allKeys.size)
        val grouped = AppPermission.byCategory()
        PermissionCategory.entries.forEach { cat ->
            assertTrue("Category $cat must have permissions", !grouped[cat].isNullOrEmpty())
        }
    }

    @Test
    fun roleNameAloneNeverGrantsPermissions() {
        val employee = PermissionSession.employee(
            businessId = "shop_a",
            uid = "emp_1",
            name = "Alex",
            email = "alex@example.com",
            roleId = "custom_owner_like",
            roleName = "Business Owner",
            status = EmployeeAccountStatus.ACTIVE,
            permissions = emptySet()
        )
        assertFalse(employee.isOwner)
        assertFalse(employee.has(AppPermission.SALES_CREATE))
        assertFalse(employee.has(AppPermission.PRODUCTS_DELETE))
        assertFalse(employee.has(AppPermission.EMPLOYEES_ASSIGN_ROLES))
    }

    @Test
    fun roleDeletionAllowedOnlyWhenUnassigned() {
        assertTrue(AccessPolicy.canDeleteRole(0))
        assertFalse(AccessPolicy.canDeleteRole(1))
        assertFalse(AccessPolicy.canDeleteRole(5))
    }

    @Test
    fun employeeCannotModifySelfOrPromoteToOwner() {
        val delegatedManager = PermissionSession.employee(
            businessId = "shop_a",
            uid = "mgr_1",
            name = "Sara",
            email = "sara@example.com",
            roleId = "tpl_department_manager",
            roleName = "Department Manager",
            status = EmployeeAccountStatus.ACTIVE,
            permissions = setOf(AppPermission.EMPLOYEES_ASSIGN_ROLES)
        )
        assertFalse(AccessPolicy.canModifyEmployeeRole(delegatedManager, "mgr_1", "sara@example.com", "tpl_cashier"))
        assertFalse(AccessPolicy.canModifyEmployeeRole(delegatedManager, "emp_2", "other@example.com", "OWNER"))
        assertTrue(AccessPolicy.canModifyEmployeeRole(delegatedManager, "emp_2", "other@example.com", "tpl_cashier"))

        val owner = PermissionSession.owner(businessId = "shop_a", uid = "owner_1", email = "owner@example.com")
        assertFalse(AccessPolicy.canModifyEmployeeRole(owner, "emp_2", "other@example.com", "OWNER"))
        assertTrue(AccessPolicy.canModifyEmployeeRole(owner, "emp_2", "other@example.com", "tpl_accountant"))
    }

    @Test(expected = AuthorizationDeniedException::class)
    fun requireThrowsWhenPermissionMissing() {
        val cashier = PermissionSession.employee(
            businessId = "shop_a",
            uid = "emp_1",
            name = "Mika",
            email = "mika@example.com",
            roleId = "tpl_cashier",
            roleName = "Cashier",
            status = EmployeeAccountStatus.ACTIVE,
            permissions = setOf(AppPermission.SALES_CREATE)
        )
        cashier.require(AppPermission.FINANCIAL_VIEW_PROFIT)
    }

    @Test(expected = AuthorizationDeniedException::class)
    fun requireThrowsWhenEmployeeDeactivated() {
        val deactivated = PermissionSession.employee(
            businessId = "shop_a",
            uid = "emp_1",
            name = "Mika",
            email = "mika@example.com",
            roleId = "tpl_cashier",
            roleName = "Cashier",
            status = EmployeeAccountStatus.DEACTIVATED,
            permissions = AppPermission.entries.toSet()
        )
        deactivated.require(AppPermission.SALES_CREATE)
    }

    @Test
    fun crossBusinessAccessIsBlocked() {
        val empA = PermissionSession.employee(
            businessId = "shop_a",
            uid = "emp_1",
            name = "Mika",
            email = "mika@example.com",
            roleId = "tpl_cashier",
            roleName = "Cashier",
            status = EmployeeAccountStatus.ACTIVE,
            permissions = setOf(AppPermission.SALES_CREATE)
        )
        assertTrue(AccessPolicy.canAccessBusiness(empA, "shop_a"))
        assertFalse(AccessPolicy.canAccessBusiness(empA, "shop_b"))
    }

    @Test
    fun localCashierHasOperationalScopeOnly() {
        val cashier = PermissionSession.localCashier("Abel", allowFlexibleSelling = false)
        assertFalse(cashier.isOwner)
        assertTrue(cashier.has(AppPermission.SALES_CREATE))
        assertTrue(cashier.has(AppPermission.PRODUCTS_VIEW))
        assertFalse(cashier.has(AppPermission.SALES_APPLY_DISCOUNT))
        assertFalse(cashier.has(AppPermission.SALES_PROCESS_RETURN))
        assertFalse(cashier.has(AppPermission.PRODUCTS_DELETE))
        assertFalse(cashier.has(AppPermission.EMPLOYEES_VIEW))
        assertFalse(cashier.has(AppPermission.FINANCIAL_VIEW_PROFIT))
        assertFalse(cashier.has(AppPermission.SETTINGS_BUSINESS))
    }
}
