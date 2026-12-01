package dev.ethan.notecard

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Saves the card password in the Android Keystore; every use needs a fingerprint.
 * Only the Keystore-encrypted password and its IV are stored in prefs, never the password itself.
 */
object PassVault {
    private const val ALIAS = "notecard_pw"
    private const val PREF = "vault"

    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    fun has(c: Context) = prefs(c).contains("ct")

    fun forget(c: Context) {
        prefs(c).edit().clear().apply()
        try {
            KeyStore.getInstance("AndroidKeyStore").apply { load(null) }.deleteEntry(ALIAS)
        } catch (e: Exception) { }
    }

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(
            KeyGenParameterSpec.Builder(
                ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setUserAuthenticationParameters(0, KeyProperties.AUTH_BIOMETRIC_STRONG)
                .setInvalidatedByBiometricEnrollment(true)
                .build()
        )
        return g.generateKey()
    }

    fun encryptCipher(): Cipher =
        Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }

    /** Throws KeyPermanentlyInvalidatedException when fingerprints changed since the password was saved. */
    fun decryptCipher(c: Context): Cipher {
        val iv = Base64.decode(prefs(c).getString("iv", "")!!, Base64.NO_WRAP)
        return Cipher.getInstance("AES/GCM/NoPadding")
            .apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
    }

    fun store(c: Context, cipher: Cipher, pw: String) {
        val ct = cipher.doFinal(pw.toByteArray(Charsets.UTF_8))
        prefs(c).edit()
            .putString("ct", Base64.encodeToString(ct, Base64.NO_WRAP))
            .putString("iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
    }

    fun load(c: Context, cipher: Cipher): String =
        String(cipher.doFinal(Base64.decode(prefs(c).getString("ct", "")!!, Base64.NO_WRAP)), Charsets.UTF_8)
}
