package com.example.util

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom

object PinSecurity {
    const val PIN_LENGTH = 4
    private const val PREFS_NAME = "trust_pos_prefs"
    private const val KEY_PIN_SALT = "app_pin_salt"
    private const val KEY_PIN_HASH = "app_pin_hash"

    @Volatile
    private var suppressNextBackgroundLock = false

    fun suppressNextAutoLock() {
        suppressNextBackgroundLock = true
    }

    fun consumeSuppressAutoLock(): Boolean {
        val current = suppressNextBackgroundLock
        suppressNextBackgroundLock = false
        return current
    }

    fun isValidPin(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it.isDigit() }

    fun hasPin(context: Context): Boolean {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val salt = prefs.getString(KEY_PIN_SALT, null)
        val hash = prefs.getString(KEY_PIN_HASH, null)
        return !salt.isNullOrBlank() && !hash.isNullOrBlank()
    }

    fun savePin(context: Context, pin: String) {
        require(isValidPin(pin)) { "PIN must be $PIN_LENGTH digits." }
        val saltBytes = ByteArray(16)
        SecureRandom().nextBytes(saltBytes)
        val hashBytes = sha256WithSalt(pin, saltBytes)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_PIN_SALT, Base64.encodeToString(saltBytes, Base64.NO_WRAP))
            .putString(KEY_PIN_HASH, Base64.encodeToString(hashBytes, Base64.NO_WRAP))
            .apply()
    }

    fun verifyPin(context: Context, pin: String): Boolean {
        if (!isValidPin(pin)) return false
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val saltB64 = prefs.getString(KEY_PIN_SALT, null) ?: return false
        val hashB64 = prefs.getString(KEY_PIN_HASH, null) ?: return false
        return try {
            val saltBytes = Base64.decode(saltB64, Base64.NO_WRAP)
            val expectedHash = Base64.decode(hashB64, Base64.NO_WRAP)
            val actualHash = sha256WithSalt(pin, saltBytes)
            MessageDigest.isEqual(expectedHash, actualHash)
        } catch (_: Exception) {
            false
        }
    }

    private fun sha256WithSalt(pin: String, salt: ByteArray): ByteArray {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(salt)
        digest.update(pin.toByteArray(Charsets.UTF_8))
        return digest.digest()
    }
}
