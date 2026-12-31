package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.export.formatMoney
import com.example.core.i18n.AppLanguage
import com.example.core.security.AppPermission
import com.example.core.security.EmployeeAccountStatus
import com.example.core.security.PermissionCategory
import com.example.core.security.PermissionSession
import com.example.core.security.StaffStrings
import com.example.data.local.BranchEntity
import com.example.data.local.CustomRoleEntity
import com.example.data.local.DepartmentEntity
import com.example.data.local.EmployeeActivitySnapshot
import com.example.data.local.ShopUserEntity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EmployeeRolesManagementScreen(
    language: AppLanguage,
    currency: String,
    session: PermissionSession,
    employees: List<ShopUserEntity>,
    roles: List<CustomRoleEntity>,
    branches: List<BranchEntity>,
    departments: List<DepartmentEntity>,
    selectedActivity: EmployeeActivitySnapshot?,
    onSaveEmployee: (ShopUserEntity) -> Unit,
    onChangeEmployeeRole: (ShopUserEntity, CustomRoleEntity) -> Unit,
    onChangeEmployeeStatus: (ShopUserEntity, EmployeeAccountStatus) -> Unit,
    onLoadEmployeeActivity: (ShopUserEntity) -> Unit,
    onClearEmployeeActivity: () -> Unit,
    onSaveRole: (CustomRoleEntity) -> Unit,
    onDuplicateRole: (CustomRoleEntity) -> Unit,
    onDeleteRole: (CustomRoleEntity) -> Unit,
    onSaveBranch: (BranchEntity) -> Unit,
    onDeleteBranch: (BranchEntity) -> Unit,
    onSaveDepartment: (DepartmentEntity) -> Unit,
    onDeleteDepartment: (DepartmentEntity) -> Unit,
    allowMultiBranch: Boolean = true,
    activeBusinessName: String = "",
    hasMultipleBusinesses: Boolean = false,
    presenceMap: Map<String, com.example.core.firebase.EmployeePresenceSnapshot> = emptyMap(),
    onEndEmployeeShift: (ShopUserEntity) -> Unit = {},
    onDeleteEmployee: (ShopUserEntity) -> Unit = {},
    onBack: () -> Unit
) {
    val canViewEmployees = session.isOwner || session.has(AppPermission.EMPLOYEES_VIEW)
    val canCreateEmployees = session.isOwner || session.has(AppPermission.EMPLOYEES_CREATE)
    val canAssignRoles = session.isOwner || session.has(AppPermission.EMPLOYEES_ASSIGN_ROLES)

    if (!canViewEmployees) {
        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text(StaffStrings.employeesAndRolesTitle(language)) },
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("employees_back_btn")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = StaffStrings.back(language))
                        }
                    }
                )
            }
        ) { padding ->
            Column(
                modifier = Modifier.fillMaxSize().padding(padding).padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                Text(StaffStrings.accessDeniedTitle(language), style = MaterialTheme.typography.titleLarge)
                Text(StaffStrings.accessDeniedBody(language), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    var showInviteDialog by remember { mutableStateOf(false) }
    var editingRole by remember { mutableStateOf<CustomRoleEntity?>(null) }
    var showRoleDialog by remember { mutableStateOf(false) }
    var roleChangeTarget by remember { mutableStateOf<ShopUserEntity?>(null) }
    var activityTarget by remember { mutableStateOf<ShopUserEntity?>(null) }
    var deleteEmployeeTarget by remember { mutableStateOf<ShopUserEntity?>(null) }
    var showBranchDialog by remember { mutableStateOf(false) }

    val roleCountMap = remember(employees) {
        employees.groupingBy { it.roleId }.eachCount()
    }
    val branchMap = remember(branches) { branches.associateBy { it.branchKey } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(StaffStrings.employeesAndRolesTitle(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("employees_back_btn")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = StaffStrings.back(language))
                    }
                }
            )
        },
        floatingActionButton = {
            when {
                selectedTab == 0 && canCreateEmployees -> {
                    FloatingActionButton(
                        onClick = { showInviteDialog = true },
                        modifier = Modifier.testTag("invite_employee_fab")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = StaffStrings.addEmployee(language))
                    }
                }
                selectedTab == 1 && session.isOwner -> {
                    FloatingActionButton(
                        onClick = {
                            editingRole = null
                            showRoleDialog = true
                        },
                        modifier = Modifier.testTag("create_role_fab")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = StaffStrings.createRole(language))
                    }
                }
            }
        }
    ) { padding ->
        Column(modifier = Modifier.fillMaxSize().padding(padding)) {
            TabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text(StaffStrings.tabEmployees(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("tab_employees")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text(StaffStrings.tabRoles(language), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    modifier = Modifier.testTag("tab_roles")
                )
                if (allowMultiBranch) {
                    Tab(
                        selected = selectedTab == 2,
                        onClick = { selectedTab = 2 },
                        text = {
                            Text(
                                StaffStrings.branchesTitle(language),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        modifier = Modifier.testTag("tab_branches")
                    )
                }
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        item {
                            Surface(
                                color = MaterialTheme.colorScheme.secondaryContainer,
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    if (hasMultipleBusinesses && activeBusinessName.isNotBlank()) {
                                        Text(
                                            "Account: $activeBusinessName — employees here are unique to this business.",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer
                                        )
                                    }
                                    Text(
                                        StaffStrings.independentAccountNote(language),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                        item {
                            val onWorkCount = employees.count { emp ->
                                val p = presenceMap[emp.firebaseUid] ?: presenceMap[emp.email.trim().lowercase()]
                                p?.isOnWork == true
                            }
                            if (employees.isNotEmpty()) {
                                Surface(
                                    color = if (onWorkCount > 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                    shape = MaterialTheme.shapes.medium,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = if (onWorkCount > 0) {
                                            "$onWorkCount of ${employees.size} employee(s) currently On Work"
                                        } else {
                                            "0 of ${employees.size} employee(s) currently On Work"
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (onWorkCount > 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                    )
                                }
                            }
                        }
                        items(employees, key = { it.id }) { emp ->
                            val status = EmployeeAccountStatus.fromRaw(emp.status)
                            val branchName = branchMap[emp.branchId]?.name.orEmpty()
                            val presence = presenceMap[emp.firebaseUid] ?: presenceMap[emp.email.trim().lowercase()]
                            val isOnWork = presence?.isOnWork == true && status == EmployeeAccountStatus.ACTIVE
                            val statusLabel = when (status) {
                                EmployeeAccountStatus.ACTIVE -> StaffStrings.statusActive(language)
                                EmployeeAccountStatus.INVITED -> StaffStrings.statusInvited(language)
                                EmployeeAccountStatus.DEACTIVATED -> StaffStrings.statusDeactivated(language)
                                EmployeeAccountStatus.SUSPENDED -> StaffStrings.statusSuspended(language)
                            }
                            val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }
                            val workStatusText = when {
                                isOnWork && presence != null && presence.workStartedAtMs > 0L ->
                                    "On Work • since ${timeFmt.format(Date(presence.workStartedAtMs))}"
                                isOnWork -> "On Work"
                                presence != null && presence.lastSeenAtMs > 0L ->
                                    "Off Work • last seen ${SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(presence.lastSeenAtMs))}"
                                else -> "Not clocked in yet"
                            }
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Badge, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text(emp.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    buildString {
                                                        append(emp.role)
                                                        if (emp.email.isNotBlank()) append(" • ${emp.email}")
                                                    },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                Text(
                                                    text = workStatusText,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = if (isOnWork) FontWeight.SemiBold else FontWeight.Normal,
                                                    color = if (isOnWork) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                if (allowMultiBranch && branchName.isNotBlank()) {
                                                    Text(
                                                        branchName,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                        }
                                        AssistChip(
                                            onClick = {},
                                            label = { Text(if (isOnWork) "On Work" else statusLabel) }
                                        )
                                    }
                                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                activityTarget = emp
                                                onLoadEmployeeActivity(emp)
                                            }
                                        ) {
                                            Icon(Icons.Default.History, contentDescription = null)
                                            Spacer(Modifier.width(4.dp))
                                            Text(StaffStrings.activityHistory(language))
                                        }
                                        if (session.isOwner && isOnWork) {
                                            OutlinedButton(
                                                onClick = { onEndEmployeeShift(emp) },
                                                modifier = Modifier.testTag("end_shift_btn_${emp.id}")
                                            ) {
                                                Text("End Shift")
                                            }
                                        }
                                        if (canAssignRoles && !emp.role.equals("OWNER", ignoreCase = true)) {
                                            OutlinedButton(onClick = { roleChangeTarget = emp }) {
                                                Text(StaffStrings.changeRole(language))
                                            }
                                        }
                                        if (session.isOwner && !emp.role.equals("OWNER", ignoreCase = true)) {
                                            if (status != EmployeeAccountStatus.ACTIVE) {
                                                OutlinedButton(onClick = { onChangeEmployeeStatus(emp, EmployeeAccountStatus.ACTIVE) }) {
                                                    Text(StaffStrings.activate(language))
                                                }
                                            }
                                            if (status == EmployeeAccountStatus.ACTIVE || status == EmployeeAccountStatus.INVITED) {
                                                OutlinedButton(onClick = { onChangeEmployeeStatus(emp, EmployeeAccountStatus.DEACTIVATED) }) {
                                                    Text(StaffStrings.deactivate(language))
                                                }
                                                TextButton(onClick = { onChangeEmployeeStatus(emp, EmployeeAccountStatus.SUSPENDED) }) {
                                                    Text(StaffStrings.suspend(language))
                                                }
                                            }
                                            TextButton(
                                                onClick = { deleteEmployeeTarget = emp },
                                                modifier = Modifier.testTag("delete_employee_btn_${emp.id}")
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = "Remove employee", tint = MaterialTheme.colorScheme.error)
                                                Spacer(Modifier.width(4.dp))
                                                Text("Remove", color = MaterialTheme.colorScheme.error)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(roles, key = { it.roleKey }) { role ->
                            val assignedCount = roleCountMap[role.roleKey] ?: 0
                            val perms = AppPermission.parseKeys(role.permissionKeys())
                            Card(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            modifier = Modifier.weight(1f),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(Icons.Default.Security, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text(role.name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                                if (role.description.isNotBlank()) {
                                                    Text(role.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                        }
                                        AssistChip(onClick = {}, label = { Text("${perms.size} perms") })
                                    }
                                    Text(
                                        "${if (role.isTemplate) "Template • " else ""}$assignedCount assigned employee(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (session.isOwner) {
                                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedButton(onClick = {
                                                editingRole = role
                                                showRoleDialog = true
                                            }) {
                                                Icon(Icons.Default.Edit, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text(StaffStrings.editRole(language))
                                            }
                                            OutlinedButton(onClick = { onDuplicateRole(role) }) {
                                                Icon(Icons.Default.ContentCopy, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text(StaffStrings.duplicateRole(language))
                                            }
                                            TextButton(
                                                enabled = assignedCount == 0,
                                                onClick = { onDeleteRole(role) }
                                            ) {
                                                Icon(Icons.Default.Delete, contentDescription = null)
                                                Spacer(Modifier.width(4.dp))
                                                Text(StaffStrings.deleteRole(language))
                                            }
                                        }
                                        if (assignedCount > 0) {
                                            Text(
                                                StaffStrings.roleInUseWarning(language),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    LazyColumn(
                        contentPadding = PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        if (allowMultiBranch) {
                            item {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(StaffStrings.branchesTitle(language), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                    if (session.isOwner) {
                                        OutlinedButton(onClick = { showBranchDialog = true }, modifier = Modifier.testTag("add_branch_btn")) {
                                            Text(StaffStrings.addBranch(language))
                                        }
                                    }
                                }
                            }
                            if (branches.isEmpty()) {
                                item {
                                    Text(
                                        "Optional — single-location businesses can skip branches.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            items(branches, key = { it.id }) { br ->
                                Card(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            Icon(Icons.Default.Storefront, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                            Column {
                                                Text(br.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                if (br.city.isNotBlank() || br.phone.isNotBlank()) {
                                                    Text(listOf(br.city, br.phone).filter { it.isNotBlank() }.joinToString(" • "), style = MaterialTheme.typography.bodySmall)
                                                }
                                            }
                                        }
                                        if (session.isOwner) {
                                            IconButton(onClick = { onDeleteBranch(br) }) {
                                                Icon(Icons.Default.Delete, contentDescription = StaffStrings.deleteRole(language))
                                            }
                                        }
                                    }
                                }
                            }
                            item {
                                Spacer(Modifier.width(4.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    if (showInviteDialog) {
        InviteEmployeeDialog(
            language = language,
            roles = roles,
            branches = if (allowMultiBranch) branches else emptyList(),
            departments = departments,
            onDismiss = { showInviteDialog = false },
            onSave = {
                onSaveEmployee(it)
                showInviteDialog = false
            }
        )
    }

    if (showRoleDialog) {
        RoleEditorDialog(
            language = language,
            existing = editingRole,
            onDismiss = { showRoleDialog = false },
            onSave = {
                onSaveRole(it)
                showRoleDialog = false
            }
        )
    }

    roleChangeTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { roleChangeTarget = null },
            title = { Text("${StaffStrings.changeRole(language)}: ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    roles.forEach { role ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable {
                                onChangeEmployeeRole(target, role)
                                roleChangeTarget = null
                            },
                            colors = CardDefaults.cardColors(
                                containerColor = if (target.roleId == role.roleKey) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.surfaceContainerLow
                            )
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(role.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                Text("${AppPermission.parseKeys(role.permissionKeys()).size} permissions", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { roleChangeTarget = null }) { Text(StaffStrings.cancel(language)) }
            }
        )
    }

    activityTarget?.let { emp ->
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US) }
        AlertDialog(
            onDismissRequest = {
                activityTarget = null
                onClearEmployeeActivity()
            },
            title = { Text("${emp.name} — ${StaffStrings.activityHistory(language)}") },
            text = {
                Column(
                    modifier = Modifier.heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val sales = selectedActivity?.sales.orEmpty()
                    val logs = selectedActivity?.auditLogs.orEmpty()
                    Text("Transactions (${sales.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (sales.isEmpty()) {
                        Text("No sales recorded yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        sales.take(20).forEach { s ->
                            Text(
                                "${s.receiptNumber} • ${formatMoney(s.totalCents, currency)} • ${fmt.format(Date(s.createdAt))}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                    HorizontalDivider()
                    Text("Audit Events (${logs.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    if (logs.isEmpty()) {
                        Text("No audit entries yet.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        logs.take(25).forEach { log ->
                            Text(
                                "[${log.action}] ${log.summary} (${fmt.format(Date(log.createdAt))})",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    activityTarget = null
                    onClearEmployeeActivity()
                }) { Text(StaffStrings.cancel(language)) }
            }
        )
    }

    if (showBranchDialog) {
        var name by remember { mutableStateOf("") }
        var city by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBranchDialog = false },
            title = { Text(StaffStrings.addBranch(language)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Branch Name") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = city, onValueChange = { city = it }, label = { Text("City") }, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("Phone") }, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        onSaveBranch(BranchEntity(branchKey = "", name = name.trim(), city = city.trim(), phone = phone.trim()))
                        showBranchDialog = false
                    }
                ) { Text(StaffStrings.save(language)) }
            },
            dismissButton = { TextButton(onClick = { showBranchDialog = false }) { Text(StaffStrings.cancel(language)) } }
        )
    }

    deleteEmployeeTarget?.let { emp ->
        AlertDialog(
            onDismissRequest = { deleteEmployeeTarget = null },
            title = { Text("Remove ${emp.name}?") },
            text = {
                Text(
                    "This removes ${emp.name}'s account and revokes their sign-in access for this business immediately."
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteEmployee(emp)
                        deleteEmployeeTarget = null
                    },
                    modifier = Modifier.testTag("confirm_delete_employee_btn")
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteEmployeeTarget = null }) {
                    Text(StaffStrings.cancel(language))
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun InviteEmployeeDialog(
    language: AppLanguage,
    roles: List<CustomRoleEntity>,
    branches: List<BranchEntity>,
    departments: List<DepartmentEntity>,
    onDismiss: () -> Unit,
    onSave: (ShopUserEntity) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var email by remember { mutableStateOf("") }
    var selectedRole by remember { mutableStateOf(roles.firstOrNull()) }
    var selectedBranch by remember { mutableStateOf<BranchEntity?>(null) }
    var selectedDept by remember { mutableStateOf<DepartmentEntity?>(null) }
    var roleExp by remember { mutableStateOf(false) }
    var branchExp by remember { mutableStateOf(false) }
    var deptExp by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(StaffStrings.addEmployee(language)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(StaffStrings.fullNameLabel(language)) },
                    modifier = Modifier.fillMaxWidth().testTag("emp_name_input")
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(StaffStrings.emailLabel(language)) },
                    supportingText = {
                        Text(
                            "When they sign in with this email, they enter directly with this role's permissions — no setup or separate payment needed.",
                            style = MaterialTheme.typography.labelSmall
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("emp_email_input")
                )
                ExposedDropdownMenuBox(expanded = roleExp, onExpandedChange = { roleExp = !roleExp }) {
                    OutlinedTextField(
                        value = selectedRole?.name ?: "Select Role",
                        onValueChange = {},
                        readOnly = true,
                        label = { Text(StaffStrings.roleLabel(language)) },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(roleExp) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    )
                    ExposedDropdownMenu(expanded = roleExp, onDismissRequest = { roleExp = false }) {
                        roles.forEach { r ->
                            DropdownMenuItem(text = { Text(r.name) }, onClick = { selectedRole = r; roleExp = false })
                        }
                    }
                }
                if (branches.isNotEmpty()) {
                    ExposedDropdownMenuBox(expanded = branchExp, onExpandedChange = { branchExp = !branchExp }) {
                        OutlinedTextField(
                            value = selectedBranch?.name ?: StaffStrings.noneOption(language),
                            onValueChange = {},
                            readOnly = true,
                            label = { Text(StaffStrings.branchOptionalLabel(language)) },
                            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(branchExp) },
                            modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        )
                        ExposedDropdownMenu(expanded = branchExp, onDismissRequest = { branchExp = false }) {
                            DropdownMenuItem(text = { Text(StaffStrings.noneOption(language)) }, onClick = { selectedBranch = null; branchExp = false })
                            branches.forEach { b ->
                                DropdownMenuItem(text = { Text(b.name) }, onClick = { selectedBranch = b; branchExp = false })
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank() && selectedRole != null,
                onClick = {
                    val role = selectedRole ?: return@Button
                    val cleanEmail = email.trim().lowercase()
                    onSave(
                        ShopUserEntity(
                            name = name.trim(),
                            email = cleanEmail,
                            role = role.name,
                            roleId = role.roleKey,
                            status = if (cleanEmail.isNotBlank()) EmployeeAccountStatus.INVITED.name else EmployeeAccountStatus.ACTIVE.name,
                            branchId = selectedBranch?.branchKey.orEmpty(),
                            departmentId = selectedDept?.departmentKey.orEmpty()
                        )
                    )
                },
                modifier = Modifier.testTag("save_employee_invite_btn")
            ) { Text(StaffStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(StaffStrings.cancel(language)) } }
    )
}

@Composable
private fun RoleEditorDialog(
    language: AppLanguage,
    existing: CustomRoleEntity?,
    onDismiss: () -> Unit,
    onSave: (CustomRoleEntity) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var description by remember { mutableStateOf(existing?.description.orEmpty()) }
    var selectedKeys by remember {
        mutableStateOf(existing?.permissionKeys() ?: emptySet())
    }
    val grouped = remember { AppPermission.byCategory() }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) StaffStrings.createRole(language) else StaffStrings.editRole(language)) },
        text = {
            Column(
                modifier = Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(StaffStrings.roleNameLabel(language)) },
                    modifier = Modifier.fillMaxWidth().testTag("role_name_input")
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text(StaffStrings.descriptionLabel(language)) },
                    modifier = Modifier.fillMaxWidth()
                )
                grouped.forEach { (category, perms) ->
                    HorizontalDivider()
                    Text(
                        category.label(language),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    perms.forEach { perm ->
                        val checked = perm.key in selectedKeys
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    selectedKeys = if (checked) selectedKeys - perm.key else selectedKeys + perm.key
                                }
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { isChecked ->
                                    selectedKeys = if (isChecked) selectedKeys + perm.key else selectedKeys - perm.key
                                }
                            )
                            Text(perm.label(language), style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                enabled = name.isNotBlank(),
                onClick = {
                    val base = existing ?: CustomRoleEntity(roleKey = "", name = "")
                    onSave(
                        base.copy(
                            name = name.trim(),
                            description = description.trim(),
                            permissionsCsv = selectedKeys.sorted().joinToString(",")
                        )
                    )
                },
                modifier = Modifier.testTag("save_role_btn")
            ) { Text(StaffStrings.save(language)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(StaffStrings.cancel(language)) } }
    )
}
