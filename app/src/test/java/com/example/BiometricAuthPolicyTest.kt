package com.example

import com.example.core.i18n.AppLanguage
import com.example.core.security.BiometricAuthStrength
import com.example.core.security.BiometricAutoLockTimeout
import com.example.core.security.BiometricAvailability
import com.example.core.security.BiometricPolicy
import com.example.core.security.BiometricStrings
import com.example.core.security.BiometricUserConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BiometricAuthPolicyTest {

    @Test
    fun `keystore aliases and hashes are strictly isolated per account uid`() {
        val ownerAlias = BiometricPolicy.keystoreAlias("owner-uid-123")
        val employeeAlias = BiometricPolicy.keystoreAlias("employee-uid-456")
        assertNotEquals(ownerAlias, employeeAlias)
        assertFalse(ownerAlias.contains("owner-uid-123"))
        assertFalse(employeeAlias.contains("employee-uid-456"))
        assertEquals(ownerAlias, BiometricPolicy.keystoreAlias("  owner-uid-123  "))
    }

    @Test
    fun `expired firebase session never resolves to local fallback uid`() {
        assertEquals("", BiometricPolicy.resolveActiveAccountUid(firebaseUid = null, firebaseReady = true))
        assertEquals("", BiometricPolicy.resolveActiveAccountUid(firebaseUid = "", firebaseReady = true))
        assertEquals("uid-abc", BiometricPolicy.resolveActiveAccountUid(firebaseUid = "uid-abc", firebaseReady = true))
        assertEquals(
            BiometricPolicy.LOCAL_OWNER_UID,
            BiometricPolicy.resolveActiveAccountUid(firebaseUid = null, firebaseReady = false)
        )
    }

    @Test
    fun `enrollment offer respects availability, dismissal, auth, and restriction`() {
        assertTrue(
            BiometricPolicy.canOfferEnrollment(
                availability = BiometricAvailability.READY_STRONG,
                alreadyEnabled = false,
                dismissedForAccount = false,
                isAccountAuthenticated = true,
                isAccountRestricted = false
            )
        )
        assertTrue(
            BiometricPolicy.canOfferEnrollment(
                availability = BiometricAvailability.READY_WEAK_ONLY,
                alreadyEnabled = false,
                dismissedForAccount = false,
                isAccountAuthenticated = true,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.canOfferEnrollment(
                availability = BiometricAvailability.NONE_ENROLLED,
                alreadyEnabled = false,
                dismissedForAccount = false,
                isAccountAuthenticated = true,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.canOfferEnrollment(
                availability = BiometricAvailability.UNSUPPORTED,
                alreadyEnabled = false,
                dismissedForAccount = false,
                isAccountAuthenticated = true,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.canOfferEnrollment(
                availability = BiometricAvailability.READY_STRONG,
                alreadyEnabled = true,
                dismissedForAccount = false,
                isAccountAuthenticated = true,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.canOfferEnrollment(
                availability = BiometricAvailability.READY_STRONG,
                alreadyEnabled = false,
                dismissedForAccount = true,
                isAccountAuthenticated = true,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.canOfferEnrollment(
                availability = BiometricAvailability.READY_STRONG,
                alreadyEnabled = false,
                dismissedForAccount = false,
                isAccountAuthenticated = false,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.canOfferEnrollment(
                availability = BiometricAvailability.READY_STRONG,
                alreadyEnabled = false,
                dismissedForAccount = false,
                isAccountAuthenticated = true,
                isAccountRestricted = true
            )
        )
    }

    @Test
    fun `restricted or unauthenticated accounts cannot unlock with biometrics`() {
        val strongConfig = BiometricUserConfig(
            enabled = true,
            strength = BiometricAuthStrength.STRONG
        )
        assertTrue(
            BiometricPolicy.canUnlockWithBiometric(
                accountUid = "user-1",
                config = strongConfig,
                availability = BiometricAvailability.READY_STRONG,
                isSessionAuthenticated = true,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.canUnlockWithBiometric(
                accountUid = "user-1",
                config = strongConfig,
                availability = BiometricAvailability.READY_STRONG,
                isSessionAuthenticated = false,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.canUnlockWithBiometric(
                accountUid = "user-1",
                config = strongConfig,
                availability = BiometricAvailability.READY_STRONG,
                isSessionAuthenticated = true,
                isAccountRestricted = true
            )
        )
        assertFalse(
            BiometricPolicy.canUnlockWithBiometric(
                accountUid = "",
                config = strongConfig,
                availability = BiometricAvailability.READY_STRONG,
                isSessionAuthenticated = true,
                isAccountRestricted = false
            )
        )
    }

    @Test
    fun `weak fallback requires explicit opt in and strong strength rejects weak-only hardware`() {
        val strongConfig = BiometricUserConfig(
            enabled = true,
            strength = BiometricAuthStrength.STRONG,
            allowWeakFallback = true
        )
        assertFalse(
            BiometricPolicy.canUnlockWithBiometric(
                accountUid = "user-1",
                config = strongConfig,
                availability = BiometricAvailability.READY_WEAK_ONLY,
                isSessionAuthenticated = true,
                isAccountRestricted = false
            )
        )

        val weakWithoutOptIn = BiometricUserConfig(
            enabled = true,
            strength = BiometricAuthStrength.WEAK_FALLBACK,
            allowWeakFallback = false
        )
        assertFalse(
            BiometricPolicy.canUnlockWithBiometric(
                accountUid = "user-1",
                config = weakWithoutOptIn,
                availability = BiometricAvailability.READY_WEAK_ONLY,
                isSessionAuthenticated = true,
                isAccountRestricted = false
            )
        )

        val weakWithOptIn = weakWithoutOptIn.copy(allowWeakFallback = true)
        assertTrue(
            BiometricPolicy.canUnlockWithBiometric(
                accountUid = "user-1",
                config = weakWithOptIn,
                availability = BiometricAvailability.READY_WEAK_ONLY,
                isSessionAuthenticated = true,
                isAccountRestricted = false
            )
        )
    }

    @Test
    fun `auto lock timeout calculations match immediate, 1m, 5m, and 15m rules`() {
        val bg = 1_000_000L

        assertTrue(
            BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = bg,
                nowMs = bg,
                timeout = BiometricAutoLockTimeout.IMMEDIATE,
                isBiometricReopenLockActive = true,
                isOwnerPinLaunchLockActive = false
            )
        )
        assertFalse(
            BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = bg,
                nowMs = bg + 59_999L,
                timeout = BiometricAutoLockTimeout.ONE_MINUTE,
                isBiometricReopenLockActive = true,
                isOwnerPinLaunchLockActive = false
            )
        )
        assertTrue(
            BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = bg,
                nowMs = bg + 60_000L,
                timeout = BiometricAutoLockTimeout.ONE_MINUTE,
                isBiometricReopenLockActive = true,
                isOwnerPinLaunchLockActive = false
            )
        )
        assertFalse(
            BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = bg,
                nowMs = bg + 4 * 60_000L,
                timeout = BiometricAutoLockTimeout.FIVE_MINUTES,
                isBiometricReopenLockActive = true,
                isOwnerPinLaunchLockActive = false
            )
        )
        assertTrue(
            BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = bg,
                nowMs = bg + 5 * 60_000L,
                timeout = BiometricAutoLockTimeout.FIVE_MINUTES,
                isBiometricReopenLockActive = true,
                isOwnerPinLaunchLockActive = false
            )
        )
        assertTrue(
            BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = bg,
                nowMs = bg + 15 * 60_000L,
                timeout = BiometricAutoLockTimeout.FIFTEEN_MINUTES,
                isBiometricReopenLockActive = true,
                isOwnerPinLaunchLockActive = false
            )
        )
        // Owner PIN launch lock still locks immediately even when biometric reopen is disabled
        assertTrue(
            BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = bg,
                nowMs = bg,
                timeout = BiometricAutoLockTimeout.FIFTEEN_MINUTES,
                isBiometricReopenLockActive = false,
                isOwnerPinLaunchLockActive = true
            )
        )
        // Neither lock active -> never locks
        assertFalse(
            BiometricPolicy.shouldLockAfterBackground(
                lastBackgroundedAtMs = bg,
                nowMs = bg + 999_999_999L,
                timeout = BiometricAutoLockTimeout.IMMEDIATE,
                isBiometricReopenLockActive = false,
                isOwnerPinLaunchLockActive = false
            )
        )
    }

    @Test
    fun `sensitive operation gating obeys config toggle and restriction`() {
        val cfg = BiometricUserConfig(
            enabled = true,
            strength = BiometricAuthStrength.STRONG,
            requireForSensitiveOps = true
        )
        assertTrue(
            BiometricPolicy.shouldRequireBiometricForSensitiveOp(
                accountUid = "owner-1",
                config = cfg,
                availability = BiometricAvailability.READY_STRONG,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.shouldRequireBiometricForSensitiveOp(
                accountUid = "owner-1",
                config = cfg.copy(requireForSensitiveOps = false),
                availability = BiometricAvailability.READY_STRONG,
                isAccountRestricted = false
            )
        )
        assertFalse(
            BiometricPolicy.shouldRequireBiometricForSensitiveOp(
                accountUid = "owner-1",
                config = cfg,
                availability = BiometricAvailability.READY_STRONG,
                isAccountRestricted = true
            )
        )
    }

    @Test
    fun `localized biometric strings exist for english, amharic, and afaan oromo`() {
        AppLanguage.entries.forEach { lang ->
            val s = BiometricStrings.get(lang)
            assertTrue(s.sectionTitle.isNotBlank())
            assertTrue(s.promptUnlockTitle.isNotBlank())
            assertTrue(s.keyInvalidatedMessage.isNotBlank())
            assertTrue(s.switchAccountButton.isNotBlank())
            BiometricAutoLockTimeout.entries.forEach { timeout ->
                assertTrue(BiometricStrings.timeoutLabel(timeout, lang).isNotBlank())
            }
        }
    }

    @Test
    fun `timeout enum deserializes unknown values safely to immediate`() {
        assertEquals(BiometricAutoLockTimeout.IMMEDIATE, BiometricAutoLockTimeout.fromName(null))
        assertEquals(BiometricAutoLockTimeout.IMMEDIATE, BiometricAutoLockTimeout.fromName("UNKNOWN"))
        assertEquals(BiometricAutoLockTimeout.FIVE_MINUTES, BiometricAutoLockTimeout.fromName("FIVE_MINUTES"))
    }
}
