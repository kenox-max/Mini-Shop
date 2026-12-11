package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.ContactSupport
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material3.Badge
import androidx.compose.material3.Card
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.UserRole
import com.example.ui.navigation.AppRoute

@Composable
fun ManageHubScreen(
    currentRole: UserRole,
    unreadSupportCount: Int = 0,
    isAdmin: Boolean = false,
    onNavigate: (AppRoute) -> Unit,
    onOpenCalculator: () -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val isCashier = currentRole == UserRole.CASHIER

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(strings.navMore, style = MaterialTheme.typography.headlineMedium)
        }
        item {
            ManageTile(
                title = strings.calculatorTitle,
                icon = Icons.Default.Calculate,
                locked = false,
                onClick = onOpenCalculator,
                modifier = Modifier.testTag("manage_calculator")
            )
        }
        item {
            ManageTile(
                title = strings.suppliersAndPo,
                icon = Icons.Default.LocalShipping,
                locked = isCashier,
                onClick = { onNavigate(AppRoute.Suppliers) },
                modifier = Modifier.testTag("manage_suppliers")
            )
        }
        item {
            ManageTile(
                title = strings.customersAndCredit,
                icon = Icons.Default.People,
                locked = false,
                onClick = { onNavigate(AppRoute.Customers) },
                modifier = Modifier.testTag("manage_customers")
            )
        }
        item {
            ManageTile(
                title = strings.expenses,
                icon = Icons.AutoMirrored.Filled.ReceiptLong,
                locked = false,
                onClick = { onNavigate(AppRoute.Expenses) },
                modifier = Modifier.testTag("manage_expenses")
            )
        }
        item {
            ManageTile(
                title = strings.reports,
                icon = Icons.Default.Assessment,
                locked = isCashier,
                onClick = { onNavigate(AppRoute.Reports) },
                modifier = Modifier.testTag("manage_reports")
            )
        }
        item {
            ManageTile(
                title = strings.backupAndSecurity,
                icon = Icons.Default.Security,
                locked = isCashier,
                onClick = { onNavigate(AppRoute.SecurityBackup) },
                modifier = Modifier.testTag("manage_security")
            )
        }
        item {
            ManageTile(
                title = strings.developerSupportTitle,
                icon = Icons.Default.SupportAgent,
                locked = false,
                badgeText = if (unreadSupportCount > 0) "$unreadSupportCount ${strings.newAdminReplyBadge}" else null,
                onClick = { onNavigate(AppRoute.DeveloperSupport) },
                modifier = Modifier.testTag("manage_support")
            )
        }
        item {
            ManageTile(
                title = strings.contactUsTitle,
                icon = Icons.Default.ContactSupport,
                locked = false,
                onClick = { onNavigate(AppRoute.ContactUs) },
                modifier = Modifier.testTag("manage_contact_us")
            )
        }
        if (isAdmin) {
            item {
                ManageTile(
                    title = strings.adminConsoleTitle,
                    icon = Icons.Default.AdminPanelSettings,
                    locked = isCashier,
                    onClick = { onNavigate(AppRoute.AdminConsole) },
                    modifier = Modifier.testTag("manage_admin_console")
                )
            }
        }
    }
}

@Composable
private fun ManageTile(
    title: String,
    icon: ImageVector,
    locked: Boolean,
    badgeText: String? = null,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium)
            }
            if (!badgeText.isNullOrBlank()) {
                Badge { Text(badgeText) }
            }
            if (locked) {
                val strings = LocalAppStrings.current
                Icon(Icons.Default.Lock, contentDescription = strings.ownerLockedDesc, tint = MaterialTheme.colorScheme.secondary)
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null)
        }
    }
}
