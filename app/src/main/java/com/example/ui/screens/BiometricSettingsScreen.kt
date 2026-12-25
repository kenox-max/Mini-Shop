package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.BiometricAutoLockTimeout
import com.example.core.security.BiometricSecurityUiState
import com.example.core.security.BiometricStrings
import com.example.ui.components.BiometricSecurityCard

/**
 * Employee-safe biometric security screen exposing only the signed-in user's own
 * biometric unlock preferences (no Owner PIN, backup, or admin controls).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BiometricSettingsScreen(
    state: BiometricSecurityUiState,
    language: AppLanguage,
    onToggleEnabled: (Boolean) -> Unit,
    onToggleRequireOnReopen: (Boolean) -> Unit,
    onSelectAutoLockTimeout: (BiometricAutoLockTimeout) -> Unit,
    onToggleRequireSensitiveOps: (Boolean) -> Unit,
    onToggleAllowWeakFallback: (Boolean) -> Unit,
    onOpenDeviceSettings: () -> Unit,
    onBack: () -> Unit
) {
    val strings = LocalAppStrings.current
    val bioStrings = BiometricStrings.get(language)
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(bioStrings.sectionTitle) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.close
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                BiometricSecurityCard(
                    state = state,
                    language = language,
                    onToggleEnabled = onToggleEnabled,
                    onToggleRequireOnReopen = onToggleRequireOnReopen,
                    onSelectAutoLockTimeout = onSelectAutoLockTimeout,
                    onToggleRequireSensitiveOps = onToggleRequireSensitiveOps,
                    onToggleAllowWeakFallback = onToggleAllowWeakFallback,
                    onOpenDeviceSettings = onOpenDeviceSettings
                )
            }
        }
    }
}
