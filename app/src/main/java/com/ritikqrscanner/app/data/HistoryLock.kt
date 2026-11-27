package com.ritikqrscanner.app.data

import android.content.Context
import android.util.Base64
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

internal object HistoryLock {
    private fun preferences(context: Context) = context.getSharedPreferences("history_lock", Context.MODE_PRIVATE)

    fun enabled(context: Context) = preferences(context).contains("credential")
    fun biometricEnabled(context: Context) = preferences(context).getBoolean("biometric", false)

    fun configure(context: Context, pin: String, biometric: Boolean) {
        require(pin.matches(Regex("[0-9]{6,12}")))
        val salt = ByteArray(16).apply { SecureRandom().nextBytes(this) }
        val digest = derive(pin, salt)
        val credential = Base64.encodeToString(salt + digest, Base64.NO_WRAP)
        check(preferences(context).edit().putString("credential", credential).putBoolean("biometric", biometric).commit())
    }

    fun disable(context: Context) {
        check(preferences(context).edit().remove("credential").remove("biometric").commit())
    }

    fun verify(context: Context, pin: String): Boolean {
        if (!pin.matches(Regex("[0-9]{6,12}"))) return false
        val encoded = preferences(context).getString("credential", null) ?: return false
        val record = Base64.decode(encoded, Base64.NO_WRAP)
        if (record.size != 48) return false
        return MessageDigest.isEqual(record.copyOfRange(16, 48), derive(pin, record.copyOfRange(0, 16)))
    }

    private fun derive(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 200_000, 256)
        return try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA1").generateSecret(spec).encoded }
        finally { spec.clearPassword() }
    }
}
