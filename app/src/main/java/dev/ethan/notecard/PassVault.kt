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
 * Saves card passwords in the Android Keystore; every use needs a fingerprint.
 * One Keystore key protects them all. Each card has its own encrypted copy, keyed by the card's id
 * (a hash of its NFC chip id). Only the encrypted password and its IV are stored, never the password.
 *
 * Older versions kept a single password under "ct"/"iv". That copy is tried on cards that have
 * none of their own, and moves to the first card it opens.
 */
object PassVault {
    private const val ALIAS = "notecard_pw"
    private const val PREF = "vault"
    const val LEGACY = ""

    private fun prefs(c: Context) = c.getSharedPreferences(PREF, Context.MODE_PRIVATE)
    private fun ct(id: String) = if (id == LEGACY) "ct" else "ct_$id"
    private fun iv(id: String) = if (id == LEGACY) "iv" else "iv_$id"

    /** This card has its own saved password. */
    fun hasOwn(c: Context, id: String?) = id != null && prefs(c).contains(ct(id))

    /** The password from an older version, not tied to a card yet. */
    fun hasLegacy(c: Context) = prefs(c).contains("ct")

    /** Fingerprint can be tried on this card: its own password, or the old shared one. */
    fun has(c: Context, id: String?) = hasOwn(c, id) || hasLegacy(c)

    /** Any password saved at all (fingerprint unlock is in use). */
    fun hasAny(c: Context) = prefs(c).all.keys.any { it == "ct" || it.startsWith("ct_") }

    /** Which saved copy to use for this card: its own, else the legacy one. */
    fun slotFor(c: Context, id: String?): String? = when {
        hasOwn(c, id) -> id
        hasLegacy(c) -> LEGACY
        else -> null
    }

    fun forget(c: Context, id: String) {
        prefs(c).edit().remove(ct(id)).remove(iv(id)).apply()
        if (!hasAny(c)) dropKey()
    }

    fun forgetAll(c: Context) {
        prefs(c).edit().clear().apply()
        dropKey()
    }

    private fun dropKey() {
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

    /** Throws KeyPermanentlyInvalidatedException when fingerprints changed since passwords were saved. */
    fun decryptCipher(c: Context, slot: String): Cipher {
        val v = Base64.decode(prefs(c).getString(iv(slot), "")!!, Base64.NO_WRAP)
        return Cipher.getInstance("AES/GCM/NoPadding")
            .apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, v)) }
    }

    fun store(c: Context, id: String, cipher: Cipher, pw: String) {
        val out = cipher.doFinal(pw.toByteArray(Charsets.UTF_8))
        prefs(c).edit()
            .putString(ct(id), Base64.encodeToString(out, Base64.NO_WRAP))
            .putString(iv(id), Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .apply()
    }

    fun load(c: Context, slot: String, cipher: Cipher): String =
        String(cipher.doFinal(Base64.decode(prefs(c).getString(ct(slot), "")!!, Base64.NO_WRAP)), Charsets.UTF_8)

    /**
     * The legacy password just opened card [id]. It can't be copied without another fingerprint,
     * so the encrypted bytes move to the card's slot as they are (same key, same IV).
     */
    fun adoptLegacy(c: Context, id: String) {
        val p = prefs(c)
        val a = p.getString("ct", null) ?: return
        val b = p.getString("iv", null) ?: return
        p.edit().putString(ct(id), a).putString(iv(id), b).remove("ct").remove("iv").apply()
    }
}
