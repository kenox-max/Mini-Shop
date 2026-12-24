package com.example.core.security

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.core.i18n.AppLanguage
import kotlinx.serialization.Serializable

@Serializable
enum class AccountType {
    OWNER,
    EMPLOYEE
}

@Serializable
enum class EmployeeAccountStatus {
    INVITED,
    ACTIVE,
    DEACTIVATED,
    SUSPENDED;

    companion object {
        fun fromRaw(raw: String): EmployeeAccountStatus =
            entries.firstOrNull { it.name.equals(raw.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

@Serializable
enum class PermissionCategory(
    val titleEn: String,
    val titleAm: String,
    val titleOm: String
) {
    PRODUCTS("Products", "እቃዎች", "Meeshaalee"),
    SALES("Sales", "ሽያጭ", "Gurgurtaa"),
    INVENTORY("Inventory", "ክምችት", "Kuusaa"),
    FINANCIAL("Financial", "ፋይናንስ", "Faayinaansii"),
    CUSTOMERS("Customers", "ደንበኞች", "Maamiltoota"),
    EMPLOYEE_MANAGEMENT("Employee Management", "ሰራተኞች አስተዳደር", "Bulchiinsa Hojjettootaa"),
    REPORTS("Reports", "ሪፖርቶች", "Gabaasa"),
    SETTINGS("Settings", "ቅንብሮች", "Qindaa'ina");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> titleEn
        AppLanguage.AMHARIC -> titleAm
        AppLanguage.AFAAN_OROMO -> titleOm
    }
}

/**
 * Explicit granular permission registry.
 * Employees NEVER gain permissions from a role name—only from the exact permission keys
 * stored on their assigned role (or Owner status).
 */
@Serializable
enum class AppPermission(
    val key: String,
    val category: PermissionCategory,
    val titleEn: String,
    val titleAm: String,
    val titleOm: String
) {
    // PRODUCTS
    PRODUCTS_VIEW("products.view", PermissionCategory.PRODUCTS, "View products", "እቃዎችን እይ", "Meeshaalee ilaali"),
    PRODUCTS_CREATE("products.create", PermissionCategory.PRODUCTS, "Create products", "እቃ ጨምር", "Meeshaa uumi"),
    PRODUCTS_EDIT("products.edit", PermissionCategory.PRODUCTS, "Edit products", "እቃ አስተካክል", "Meeshaa gulaali"),
    PRODUCTS_DELETE("products.delete", PermissionCategory.PRODUCTS, "Delete products", "እቃ አጥፋ", "Meeshaa haqi"),
    PRODUCTS_CHANGE_PRICE("products.change_price", PermissionCategory.PRODUCTS, "Change selling prices", "የመሸጫ ዋጋ ቀይር", "Gatii gurgurtaa jijjiiri"),

    // SALES
    SALES_CREATE("sales.create", PermissionCategory.SALES, "Make sales", "ሽያጭ ፈጽም", "Gurgurtaa raawwadhu"),
    SALES_VIEW_HISTORY("sales.view_history", PermissionCategory.SALES, "View sales history", "የሽያጭ ታሪክ እይ", "Seenaa gurgurtaa ilaali"),
    SALES_APPLY_DISCOUNT("sales.apply_discount", PermissionCategory.SALES, "Apply discounts", "ቅናሽ ስጥ", "Hir'ina gatii kenni"),
    SALES_PROCESS_RETURN("sales.process_return", PermissionCategory.SALES, "Process returns", "ተመላሽ አስተናግድ", "Deebii keessummeessi"),
    SALES_CANCEL("sales.cancel", PermissionCategory.SALES, "Cancel transactions", "ግብይት ሰርዝ", "Daldala haqi"),

    // INVENTORY
    INVENTORY_VIEW("inventory.view", PermissionCategory.INVENTORY, "View inventory", "ክምችት እይ", "Kuusaa ilaali"),
    INVENTORY_ADJUST("inventory.adjust", PermissionCategory.INVENTORY, "Adjust stock", "ክምችት አስተካክል", "Kuusaa sirreessi"),
    INVENTORY_RECEIVE_PURCHASE("inventory.receive_purchase", PermissionCategory.INVENTORY, "Receive purchases", "ግዥ ተቀበል", "Bittaa fudhadhu"),
    INVENTORY_TRANSFER("inventory.transfer", PermissionCategory.INVENTORY, "Transfer stock", "ክምችት አዛውር", "Kuusaa dabarsi"),

    // FINANCIAL
    FINANCIAL_VIEW_EXPENSES("financial.view_expenses", PermissionCategory.FINANCIAL, "View expenses", "ወጪዎችን እይ", "Baasiiwwan ilaali"),
    FINANCIAL_RECORD_EXPENSES("financial.record_expenses", PermissionCategory.FINANCIAL, "Record expenses", "ወጪ መዝግብ", "Baasii galmeessi"),
    FINANCIAL_VIEW_REVENUE("financial.view_revenue", PermissionCategory.FINANCIAL, "View revenue", "ገቢ እይ", "Galii ilaali"),
    FINANCIAL_VIEW_PROFIT("financial.view_profit", PermissionCategory.FINANCIAL, "View profit reports", "የትርፍ ሪፖርት እይ", "Gabaasa bu'aa ilaali"),
    FINANCIAL_VIEW_PURCHASE_COST("financial.view_purchase_cost", PermissionCategory.FINANCIAL, "View purchase costs", "የግዥ ዋጋ እይ", "Gatii bittaa ilaali"),

    // CUSTOMERS
    CUSTOMERS_VIEW("customers.view", PermissionCategory.CUSTOMERS, "View customers", "ደንበኞችን እይ", "Maamiltoota ilaali"),
    CUSTOMERS_REGISTER("customers.register", PermissionCategory.CUSTOMERS, "Register customers", "ደንበኛ መዝግብ", "Maamila galmeessi"),
    CUSTOMERS_EDIT("customers.edit", PermissionCategory.CUSTOMERS, "Edit customer records", "የደንበኛ መረጃ አስተካክል", "Odeeffannoo maamilaa gulaali"),

    // EMPLOYEE MANAGEMENT
    EMPLOYEES_VIEW("employees.view", PermissionCategory.EMPLOYEE_MANAGEMENT, "View employees", "ሰራተኞችን እይ", "Hojjettoota ilaali"),
    EMPLOYEES_CREATE("employees.create", PermissionCategory.EMPLOYEE_MANAGEMENT, "Create employees", "ሰራተኛ ጨምር", "Hojjetaa uumi"),
    EMPLOYEES_EDIT("employees.edit", PermissionCategory.EMPLOYEE_MANAGEMENT, "Edit employees", "ሰራተኛ አስተካክል", "Hojjetaa gulaali"),
    EMPLOYEES_ASSIGN_ROLES("employees.assign_roles", PermissionCategory.EMPLOYEE_MANAGEMENT, "Assign roles", "ሚና መድብ", "Gahee ramadi"),

    // REPORTS
    REPORTS_SALES("reports.sales", PermissionCategory.REPORTS, "View sales reports", "የሽያጭ ሪፖርት እይ", "Gabaasa gurgurtaa ilaali"),
    REPORTS_INVENTORY("reports.inventory", PermissionCategory.REPORTS, "View inventory reports", "የክምችት ሪፖርት እይ", "Gabaasa kuusaa ilaali"),
    REPORTS_FINANCIAL("reports.financial", PermissionCategory.REPORTS, "View financial reports", "የፋይናንስ ሪፖርት እይ", "Gabaasa faayinaansii ilaali"),

    // SETTINGS
    SETTINGS_BUSINESS("settings.business", PermissionCategory.SETTINGS, "Access authorized business settings", "የንግድ ቅንብር ክፈት", "Qindaa'ina daldalaa ilaali"),
    SETTINGS_DEPARTMENT("settings.department", PermissionCategory.SETTINGS, "Manage assigned department settings", "የክፍል ቅንብር አስተዳድር", "Qindaa'ina kutaa bulchi");

    fun label(lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> titleEn
        AppLanguage.AMHARIC -> titleAm
        AppLanguage.AFAAN_OROMO -> titleOm
    }

    companion object {
        val allKeys: Set<String> = entries.map { it.key }.toSet()

        fun fromKey(raw: String): AppPermission? =
            entries.firstOrNull { it.key.equals(raw.trim(), ignoreCase = true) || it.name.equals(raw.trim(), ignoreCase = true) }

        fun byCategory(): Map<PermissionCategory, List<AppPermission>> =
            PermissionCategory.entries.associateWith { cat -> entries.filter { it.category == cat } }

        fun parseKeys(keys: Collection<String>): Set<AppPermission> =
            keys.mapNotNull { fromKey(it) }.toSet()
    }
}

data class RoleTemplateSpec(
    val roleKey: String,
    val name: String,
    val description: String,
    val permissions: Set<AppPermission>
)

/**
 * Editable starting role templates seeded for each business.
 * Owners can edit, duplicate, or delete (when unassigned) any template and create unlimited custom roles.
 */
object DefaultRoleTemplates {
    val templates: List<RoleTemplateSpec> = listOf(
        RoleTemplateSpec(
            roleKey = "tpl_cashier",
            name = "Cashier",
            description = "Handles POS sales, receipts, and basic customer lookup.",
            permissions = setOf(
                AppPermission.PRODUCTS_VIEW,
                AppPermission.SALES_CREATE,
                AppPermission.SALES_VIEW_HISTORY,
                AppPermission.CUSTOMERS_VIEW,
                AppPermission.CUSTOMERS_REGISTER
            )
        ),
        RoleTemplateSpec(
            roleKey = "tpl_salesperson",
            name = "Salesperson",
            description = "Creates sales, manages customer profiles, and applies authorized discounts.",
            permissions = setOf(
                AppPermission.PRODUCTS_VIEW,
                AppPermission.SALES_CREATE,
                AppPermission.SALES_VIEW_HISTORY,
                AppPermission.SALES_APPLY_DISCOUNT,
                AppPermission.INVENTORY_VIEW,
                AppPermission.CUSTOMERS_VIEW,
                AppPermission.CUSTOMERS_REGISTER,
                AppPermission.CUSTOMERS_EDIT
            )
        ),
        RoleTemplateSpec(
            roleKey = "tpl_inventory_manager",
            name = "Inventory Manager",
            description = "Maintains catalog, receives purchases, adjusts stock, and views stock reports.",
            permissions = setOf(
                AppPermission.PRODUCTS_VIEW,
                AppPermission.PRODUCTS_CREATE,
                AppPermission.PRODUCTS_EDIT,
                AppPermission.INVENTORY_VIEW,
                AppPermission.INVENTORY_ADJUST,
                AppPermission.INVENTORY_RECEIVE_PURCHASE,
                AppPermission.INVENTORY_TRANSFER,
                AppPermission.FINANCIAL_VIEW_PURCHASE_COST,
                AppPermission.REPORTS_INVENTORY
            )
        ),
        RoleTemplateSpec(
            roleKey = "tpl_department_manager",
            name = "Department Manager",
            description = "Oversees assigned branch/department operations, returns, stock, and sales reports.",
            permissions = setOf(
                AppPermission.PRODUCTS_VIEW,
                AppPermission.PRODUCTS_CREATE,
                AppPermission.PRODUCTS_EDIT,
                AppPermission.PRODUCTS_CHANGE_PRICE,
                AppPermission.SALES_CREATE,
                AppPermission.SALES_VIEW_HISTORY,
                AppPermission.SALES_APPLY_DISCOUNT,
                AppPermission.SALES_PROCESS_RETURN,
                AppPermission.INVENTORY_VIEW,
                AppPermission.INVENTORY_ADJUST,
                AppPermission.INVENTORY_RECEIVE_PURCHASE,
                AppPermission.CUSTOMERS_VIEW,
                AppPermission.CUSTOMERS_REGISTER,
                AppPermission.CUSTOMERS_EDIT,
                AppPermission.FINANCIAL_VIEW_EXPENSES,
                AppPermission.FINANCIAL_RECORD_EXPENSES,
                AppPermission.EMPLOYEES_VIEW,
                AppPermission.REPORTS_SALES,
                AppPermission.REPORTS_INVENTORY,
                AppPermission.SETTINGS_DEPARTMENT
            )
        ),
        RoleTemplateSpec(
            roleKey = "tpl_accountant",
            name = "Accountant",
            description = "Views revenue, expenses, purchase costs, and financial/profit reports.",
            permissions = setOf(
                AppPermission.PRODUCTS_VIEW,
                AppPermission.SALES_VIEW_HISTORY,
                AppPermission.INVENTORY_VIEW,
                AppPermission.FINANCIAL_VIEW_EXPENSES,
                AppPermission.FINANCIAL_RECORD_EXPENSES,
                AppPermission.FINANCIAL_VIEW_REVENUE,
                AppPermission.FINANCIAL_VIEW_PROFIT,
                AppPermission.FINANCIAL_VIEW_PURCHASE_COST,
                AppPermission.CUSTOMERS_VIEW,
                AppPermission.REPORTS_SALES,
                AppPermission.REPORTS_INVENTORY,
                AppPermission.REPORTS_FINANCIAL
            )
        )
    )
}

class AuthorizationDeniedException(
    val permission: AppPermission? = null,
    override val message: String
) : SecurityException(message)

@Serializable
data class PermissionSession(
    val accountType: AccountType = AccountType.OWNER,
    val businessId: String = "",
    val actorUid: String = "",
    val actorName: String = "Owner",
    val actorEmail: String = "",
    val roleId: String = "OWNER",
    val roleName: String = "Business Owner",
    val status: EmployeeAccountStatus = EmployeeAccountStatus.ACTIVE,
    val branchId: String = "",
    val branchName: String = "",
    val departmentId: String = "",
    val departmentName: String = "",
    val permissions: Set<AppPermission> = AppPermission.entries.toSet()
) {
    val isOwner: Boolean get() = accountType == AccountType.OWNER
    val isActive: Boolean get() = isOwner || status == EmployeeAccountStatus.ACTIVE

    fun has(permission: AppPermission): Boolean =
        isOwner || (status == EmployeeAccountStatus.ACTIVE && permission in permissions)

    fun hasAny(vararg perms: AppPermission): Boolean =
        isOwner || (status == EmployeeAccountStatus.ACTIVE && perms.any { it in permissions })

    fun require(permission: AppPermission) {
        if (!isActive) {
            throw AuthorizationDeniedException(
                permission = permission,
                message = "Access denied: account is ${status.name.lowercase()}."
            )
        }
        if (!has(permission)) {
            throw AuthorizationDeniedException(
                permission = permission,
                message = "Access denied: missing permission '${permission.titleEn}'."
            )
        }
    }

    fun requireOwner(actionLabel: String = "This action") {
        if (!isOwner) {
            throw AuthorizationDeniedException(
                permission = null,
                message = "Access denied: $actionLabel requires Business Owner access."
            )
        }
    }

    companion object {
        fun owner(
            businessId: String = "",
            uid: String = "",
            name: String = "Owner",
            email: String = ""
        ): PermissionSession = PermissionSession(
            accountType = AccountType.OWNER,
            businessId = businessId,
            actorUid = uid,
            actorName = name.ifBlank { "Owner" },
            actorEmail = email,
            roleId = "OWNER",
            roleName = "Business Owner",
            status = EmployeeAccountStatus.ACTIVE,
            permissions = AppPermission.entries.toSet()
        )

        fun employee(
            businessId: String,
            uid: String,
            name: String,
            email: String,
            roleId: String,
            roleName: String,
            status: EmployeeAccountStatus,
            permissions: Set<AppPermission>,
            branchId: String = "",
            branchName: String = "",
            departmentId: String = "",
            departmentName: String = ""
        ): PermissionSession = PermissionSession(
            accountType = AccountType.EMPLOYEE,
            businessId = businessId,
            actorUid = uid,
            actorName = name,
            actorEmail = email,
            roleId = roleId,
            roleName = roleName,
            status = status,
            branchId = branchId,
            branchName = branchName,
            departmentId = departmentId,
            departmentName = departmentName,
            permissions = permissions
        )

        /**
         * Single-device local Cashier fallback session (no cloud account switch).
         * Grants explicit operational cashier permissions without granting Owner privileges.
         */
        fun localCashier(name: String, allowFlexibleSelling: Boolean = false): PermissionSession {
            val perms = buildSet {
                add(AppPermission.PRODUCTS_VIEW)
                add(AppPermission.SALES_CREATE)
                add(AppPermission.SALES_VIEW_HISTORY)
                add(AppPermission.INVENTORY_VIEW)
                add(AppPermission.CUSTOMERS_VIEW)
                add(AppPermission.CUSTOMERS_REGISTER)
                add(AppPermission.FINANCIAL_VIEW_EXPENSES)
                add(AppPermission.FINANCIAL_RECORD_EXPENSES)
                if (allowFlexibleSelling) add(AppPermission.SALES_APPLY_DISCOUNT)
            }
            return PermissionSession(
                accountType = AccountType.EMPLOYEE,
                actorName = name.ifBlank { "Cashier" },
                roleId = "local_cashier",
                roleName = "Cashier",
                status = EmployeeAccountStatus.ACTIVE,
                permissions = perms
            )
        }
    }
}

/**
 * Pure policy helpers for unit testing and trusted repository/UI validation.
 */
object AccessPolicy {
    fun canDeleteRole(assignedEmployeeCount: Int): Boolean = assignedEmployeeCount <= 0

    fun canModifyEmployeeRole(
        actor: PermissionSession,
        targetEmployeeUid: String,
        targetEmployeeEmail: String,
        newRoleId: String
    ): Boolean {
        if (!actor.isActive) return false
        if (newRoleId.equals("OWNER", ignoreCase = true)) return false
        if (actor.isOwner) return true
        // Employees can NEVER modify their own role or permissions
        if (targetEmployeeUid.isNotBlank() && actor.actorUid == targetEmployeeUid) return false
        if (targetEmployeeEmail.isNotBlank() && actor.actorEmail.equals(targetEmployeeEmail, ignoreCase = true)) return false
        return actor.has(AppPermission.EMPLOYEES_ASSIGN_ROLES)
    }

    fun isSelfTarget(actor: PermissionSession, targetUid: String, targetEmail: String): Boolean =
        (targetUid.isNotBlank() && actor.actorUid == targetUid) ||
            (targetEmail.isNotBlank() && actor.actorEmail.equals(targetEmail, ignoreCase = true))

    fun canAccessBusiness(actor: PermissionSession, targetBusinessId: String): Boolean {
        if (actor.businessId.isBlank() || targetBusinessId.isBlank()) return true
        return actor.businessId == targetBusinessId && actor.isActive
    }
}

val LocalPermissionSession = staticCompositionLocalOf {
    PermissionSession.owner()
}
