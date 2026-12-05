package com.majantaho.easykhata.next.security

import android.util.Base64
import com.majantaho.easykhata.next.domain.usecase.SettingsService
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Local owner gate. The PIN is never stored in plaintext.
 * This protects screens inside the app; it is not full-disk/database encryption.
 */
class OwnerSecurity(private val settings: SettingsService) {
    fun isConfigured(): Boolean =
        settings.get(KEY_HASH).isNotBlank() && settings.get(KEY_SALT).isNotBlank()

    fun setInitialPin(pin: String, confirmation: String) {
        require(!isConfigured()) { "Owner PIN is already configured" }
        validatePin(pin)
        require(pin == confirmation) { "PIN confirmation does not match" }
        storePin(pin)
        clearFailures()
    }

    fun verifyPin(pin: String): Boolean {
        validatePin(pin)
        if (remainingLockSeconds() > 0) return false
        val salt = decode(settings.get(KEY_SALT))
        val expected = decode(settings.get(KEY_HASH))
        if (salt.isEmpty() || expected.isEmpty()) return false
        val actual = derive(pin, salt)
        val accepted = MessageDigest.isEqual(expected, actual)
        if (accepted) clearFailures() else registerFailure()
        return accepted
    }

    fun changePin(currentPin: String, newPin: String, confirmation: String) {
        require(isConfigured()) { "Owner PIN has not been configured" }
        require(verifyPin(currentPin)) {
            if (remainingLockSeconds() > 0) "Too many attempts. Try again in ${remainingLockSeconds()} seconds."
            else "Current PIN is incorrect"
        }
        validatePin(newPin)
        require(newPin == confirmation) { "New PIN confirmation does not match" }
        storePin(newPin)
        clearFailures()
    }

    fun remainingLockSeconds(): Long {
        val until = settings.get(KEY_LOCK_UNTIL, "0").toLongOrNull() ?: 0L
        return ((until - System.currentTimeMillis()).coerceAtLeast(0L) + 999L) / 1000L
    }

    private fun validatePin(pin: String) {
        require(pin.length in 6..12 && pin.all { it in '0'..'9' }) {
            "PIN must contain 6 to 12 digits"
        }
    }

    private fun storePin(pin: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        settings.put(KEY_SALT, Base64.encodeToString(salt, Base64.NO_WRAP))
        settings.put(KEY_HASH, Base64.encodeToString(derive(pin, salt), Base64.NO_WRAP))
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, ITERATIONS, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun decode(value: String): ByteArray =
        runCatching { Base64.decode(value, Base64.NO_WRAP) }.getOrDefault(ByteArray(0))

    private fun registerFailure() {
        val count = (settings.get(KEY_FAILURES, "0").toIntOrNull() ?: 0) + 1
        if (count >= MAX_FAILURES) {
            settings.put(KEY_FAILURES, "0")
            settings.put(KEY_LOCK_UNTIL, (System.currentTimeMillis() + LOCK_MILLIS).toString())
        } else settings.put(KEY_FAILURES, count.toString())
    }

    private fun clearFailures() {
        settings.put(KEY_FAILURES, "0")
        settings.put(KEY_LOCK_UNTIL, "0")
    }

    private companion object {
        const val ITERATIONS = 150_000
        const val MAX_FAILURES = 5
        const val LOCK_MILLIS = 60_000L
        const val KEY_HASH = "owner_pin_hash_v1"
        const val KEY_SALT = "owner_pin_salt_v1"
        const val KEY_FAILURES = "owner_pin_failures_v1"
        const val KEY_LOCK_UNTIL = "owner_pin_lock_until_v1"
    }
}
