package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.core.i18n.AppLanguage
import com.example.core.i18n.AppThemeMode
import com.example.core.i18n.LocalAppStrings
import com.example.core.security.BiometricStrings
import com.example.core.security.OwnerCredentialType
import com.example.core.security.VerifyPasswordResult
import com.example.ui.components.LanguageSelectorPill
import com.example.ui.components.ThemeToggleButton
import kotlinx.coroutines.launch

@Composable
fun AppPrivacyLockScreen(
    shopName: String,
    credentialType: OwnerCredentialType,
    currentLanguage: AppLanguage,
    themeMode: AppThemeMode,
    onSelectLanguage: (AppLanguage) -> Unit,
    onToggleTheme: () -> Unit,
    onVerify: suspend (String) -> VerifyPasswordResult,
    accountEmail: String = "",
    accountRoleLabel: String = "",
    biometricAvailable: Boolean = false,
    autoPromptBiometric: Boolean = true,
    hasPasswordFallback: Boolean = true,
    biometricStatusMessage: String? = null,
    onTriggerBiometric: () -> Unit = {},
    onSwitchAccount: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val bioStrings = BiometricStrings.get(currentLanguage)
    val scope = rememberCoroutineScope()
    var secret by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var isVerifying by remember { mutableStateOf(false) }
    var didAutoPrompt by remember(accountEmail) { mutableStateOf(false) }

    LaunchedEffect(biometricAvailable, autoPromptBiometric, accountEmail) {
        if (biometricAvailable && autoPromptBiometric && !didAutoPrompt) {
            didAutoPrompt = true
            onTriggerBiometric()
        }
    }

    fun submit() {
        if (secret.isBlank() || isVerifying) return
        isVerifying = true
        errorText = null
        scope.launch {
            val result = onVerify(secret)
            isVerifying = false
            when (result) {
                is VerifyPasswordResult.Success,
                is VerifyPasswordResult.NotConfigured -> {
                    secret = ""
                }
                is VerifyPasswordResult.WrongPassword -> {
                    errorText = "${strings.wrongPasswordPrefix} ${result.attemptsRemaining}"
                }
                is VerifyPasswordResult.LockedOut -> {
                    errorText = "${strings.lockedOutPrefix} ${result.remainingSeconds}s"
                }
            }
        }
    }

    Scaffold { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Card(
                shape = MaterialTheme.shapes.large,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LanguageSelectorPill(
                            currentLanguage = currentLanguage,
                            onSelectLanguage = onSelectLanguage
                        )
                        ThemeToggleButton(
                            themeMode = themeMode,
                            onToggle = onToggleTheme
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (biometricAvailable) Icons.Default.Fingerprint else Icons.Default.Lock,
                                contentDescription = if (biometricAvailable) bioStrings.sectionTitle else strings.securityTitle,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    Text(
                        text = shopName.ifBlank { strings.appName },
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (biometricAvailable) bioStrings.lockScreenSubtitle else strings.securityTitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )

                    if (accountEmail.isNotBlank() || accountRoleLabel.isNotBlank()) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (accountEmail.isNotBlank()) {
                                    Text(
                                        text = accountEmail,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center
                                    )
                                }
                                if (accountRoleLabel.isNotBlank()) {
                                    Text(
                                        text = accountRoleLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    if (!biometricStatusMessage.isNullOrBlank()) {
                        Text(
                            text = biometricStatusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("app_privacy_lock_bio_status")
                        )
                    }

                    if (biometricAvailable) {
                        Button(
                            onClick = onTriggerBiometric,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_privacy_lock_biometric_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Fingerprint,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(bioStrings.useBiometricsButton)
                        }
                    }

                    if (hasPasswordFallback) {
                        if (biometricAvailable) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 2.dp))
                        }
                        val isPin = credentialType == OwnerCredentialType.PIN
                        OutlinedTextField(
                            value = secret,
                            onValueChange = {
                                secret = if (isPin) it.filter { ch -> ch.isDigit() }.take(8) else it
                                errorText = null
                            },
                            label = {
                                Text(if (isPin) strings.enterOwnerPin else strings.enterOwnerPassword)
                            },
                            singleLine = true,
                            visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { visible = !visible }) {
                                    Icon(
                                        imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = if (visible) strings.hidePasswordDesc else strings.showPasswordDesc
                                    )
                                }
                            },
                            keyboardOptions = KeyboardOptions(
                                keyboardType = if (isPin) KeyboardType.NumberPassword else KeyboardType.Password,
                                imeAction = ImeAction.Done
                            ),
                            keyboardActions = KeyboardActions(onDone = { submit() }),
                            isError = errorText != null,
                            supportingText = errorText?.let { msg -> { Text(msg) } },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("app_privacy_lock_input")
                        )

                        Spacer(Modifier.height(2.dp))
                        if (biometricAvailable) {
                            OutlinedButton(
                                onClick = { submit() },
                                enabled = secret.isNotBlank() && !isVerifying,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("app_privacy_lock_unlock_button")
                            ) {
                                Text(strings.unlock)
                            }
                        } else {
                            Button(
                                onClick = { submit() },
                                enabled = secret.isNotBlank() && !isVerifying,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("app_privacy_lock_unlock_button")
                            ) {
                                Text(strings.unlock)
                            }
                        }
                    }

                    if (onSwitchAccount != null) {
                        TextButton(
                            onClick = onSwitchAccount,
                            modifier = Modifier.testTag("app_privacy_lock_switch_account")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(bioStrings.switchAccountButton)
                        }
                    }
                }
            }
        }
    }
}
