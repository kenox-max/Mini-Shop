package com.example

import android.util.Base64
import com.example.core.security.LicenseService
import com.example.core.update.AppUpdatePolicy
import net.i2p.crypto.eddsa.EdDSAEngine
import net.i2p.crypto.eddsa.KeyPairGenerator
import net.i2p.crypto.eddsa.spec.EdDSAPublicKeySpec
import net.i2p.crypto.eddsa.EdDSAPublicKey
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.security.MessageDigest

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReleaseHardeningTest {

    @Test
    fun `mandatory update enforced when below minSupportedVersionCode or marked mandatory`() {
        assertTrue(AppUpdatePolicy.isMandatoryUpdateRequired(installedVersionCode = 5, minSupportedVersionCode = 6))
        assertFalse(AppUpdatePolicy.isMandatoryUpdateRequired(installedVersionCode = 6, minSupportedVersionCode = 6))
        assertFalse(AppUpdatePolicy.isMandatoryUpdateRequired(installedVersionCode = 10, minSupportedVersionCode = 0))
        assertTrue(
            AppUpdatePolicy.isMandatoryUpdateRequired(
                installedVersionCode = 5,
                minSupportedVersionCode = 0,
                releaseMandatory = true,
                releaseVersionCode = 6
            )
        )
        assertFalse(
            AppUpdatePolicy.isMandatoryUpdateRequired(
                installedVersionCode = 6,
                minSupportedVersionCode = 0,
                releaseMandatory = true,
                releaseVersionCode = 6
            )
        )
    }

    @Test
    fun `direct update requires HTTPS and valid 64-char SHA-256`() {
        val validHash = "a".repeat(64)
        assertTrue(AppUpdatePolicy.isValidDirectUpdate("https://example.com/fen.apk", validHash))
        assertFalse(AppUpdatePolicy.isValidDirectUpdate("http://example.com/fen.apk", validHash))
        assertFalse(AppUpdatePolicy.isValidDirectUpdate("https://example.com/fen.apk", "short"))
    }

    @Test
    fun `Ed25519 release signature verification accepts valid metadata and rejects tampering`() {
        val kpg = KeyPairGenerator()
        val kp = kpg.generateKeyPair()
        val pubSpec = (kp.public as EdDSAPublicKey)
        val rawPubB64 = Base64.encodeToString(pubSpec.abyte, Base64.NO_WRAP)

        assertTrue(AppUpdatePolicy.isRealPublicKeyConfigured(rawPubB64))
        assertFalse(AppUpdatePolicy.isRealPublicKeyConfigured(LicenseService.DEFAULT_EMBEDDED_PUBLIC_KEY_B64))

        val versionCode = 12L
        val versionName = "1.12.0"
        val minSupported = 10L
        val sha256 = "0123456789abcdef".repeat(4)
        val url = "https://github.com/kenox-max/Mini-Shop/releases/download/v1.12.0/fen-shop.apk"

        val payload = AppUpdatePolicy.canonicalSigningPayload(versionCode, versionName, minSupported, sha256, url)
        val spec = pubSpec.params
        val engine = EdDSAEngine(MessageDigest.getInstance(spec.hashAlgorithm))
        engine.initSign(kp.private)
        engine.update(payload)
        val sigB64Url = Base64.encodeToString(
            engine.sign(),
            Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
        )

        assertTrue(
            AppUpdatePolicy.verifyReleaseSignature(
                versionCode = versionCode,
                versionName = versionName,
                minSupportedVersionCode = minSupported,
                sha256 = sha256,
                downloadUrl = url,
                signatureBase64Url = sigB64Url,
                publicKeyBase64 = rawPubB64
            )
        )

        // Tampering with SHA-256 must fail
        assertFalse(
            AppUpdatePolicy.verifyReleaseSignature(
                versionCode = versionCode,
                versionName = versionName,
                minSupportedVersionCode = minSupported,
                sha256 = "f".repeat(64),
                downloadUrl = url,
                signatureBase64Url = sigB64Url,
                publicKeyBase64 = rawPubB64
            )
        )

        // Tampering with minSupportedVersionCode must fail
        assertFalse(
            AppUpdatePolicy.verifyReleaseSignature(
                versionCode = versionCode,
                versionName = versionName,
                minSupportedVersionCode = 0L,
                sha256 = sha256,
                downloadUrl = url,
                signatureBase64Url = sigB64Url,
                publicKeyBase64 = rawPubB64
            )
        )

        // Wrong public key must fail
        val otherPubB64 = Base64.encodeToString((kpg.generateKeyPair().public as EdDSAPublicKey).abyte, Base64.NO_WRAP)
        assertFalse(
            AppUpdatePolicy.verifyReleaseSignature(
                versionCode = versionCode,
                versionName = versionName,
                minSupportedVersionCode = minSupported,
                sha256 = sha256,
                downloadUrl = url,
                signatureBase64Url = sigB64Url,
                publicKeyBase64 = otherPubB64
            )
        )
    }
}
