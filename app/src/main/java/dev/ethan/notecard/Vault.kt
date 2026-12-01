package dev.ethan.notecard

import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Card crypto. Pure JVM code (no Android imports) so it can be unit tested.
 *
 * Format v3 (written by NoteCard 4.1):
 *   byte 0      0x03  format version (also fed to GCM as AAD)
 *   bytes 1-16  salt  (PBKDF2-HMAC-SHA256, 200,000 rounds, 256-bit key)
 *   bytes 17-28 iv
 *   bytes 29..  AES-256-GCM(deflate_raw(items joined by U+001E)) + 128-bit tag
 *
 * Legacy (v1/v2, read only): salt(16) | iv(12) | GCM(plain text or deflate_raw), no version byte, no AAD.
 */
object Vault {
    const val MIME = "x/n"
    const val VERSION: Byte = 3
    private const val SALT = 16
    private const val IV = 12
    private const val TAG = 16
    private const val ROUNDS = 200_000
    private const val SEP = "\u001e"

    private fun key(pw: String, salt: ByteArray): SecretKeySpec {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val k = f.generateSecret(PBEKeySpec(pw.toCharArray(), salt, ROUNDS, 256)).encoded
        return SecretKeySpec(k, "AES")
    }

    private fun join(items: List<String>): ByteArray = items.joinToString(SEP).toByteArray(Charsets.UTF_8)

    private fun split(text: String): List<String> = if (text.isEmpty()) emptyList() else text.split(SEP)

    /** Always writes format v3. */
    fun seal(items: List<String>, pw: String): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(SALT).also { rnd.nextBytes(it) }
        val iv = ByteArray(IV).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(pw, salt), GCMParameterSpec(128, iv))
        c.updateAAD(byteArrayOf(VERSION))
        return byteArrayOf(VERSION) + salt + iv + c.doFinal(deflate(join(items)))
    }

    /** Opens v3 or legacy cards. Throws on a wrong password or damaged data. */
    fun open(p: ByteArray, pw: String): List<String> {
        if (p.size > 1 + SALT + IV + TAG && p[0] == VERSION) {
            try {
                return openV3(p, pw)
            } catch (e: AEADBadTagException) {
                // Wrong password, or a legacy card whose random salt starts with 0x03. Try legacy next.
            }
        }
        return openLegacy(p, pw)
    }

    private fun openV3(p: ByteArray, pw: String): List<String> {
        val salt = p.copyOfRange(1, 1 + SALT)
        val iv = p.copyOfRange(1 + SALT, 1 + SALT + IV)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(pw, salt), GCMParameterSpec(128, iv))
        c.updateAAD(byteArrayOf(VERSION))
        val raw = c.doFinal(p.copyOfRange(1 + SALT + IV, p.size))
        return split(String(inflate(raw), Charsets.UTF_8))
    }

    private fun openLegacy(p: ByteArray, pw: String): List<String> {
        require(p.size > SALT + IV + TAG) { "too short" }
        val salt = p.copyOfRange(0, SALT)
        val iv = p.copyOfRange(SALT, SALT + IV)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(pw, salt), GCMParameterSpec(128, iv))
        val raw = c.doFinal(p.copyOfRange(SALT + IV, p.size))
        // v1 cards stored plain text; v2 stores deflated text
        val text = try { String(inflate(raw), Charsets.UTF_8) } catch (e: Exception) { String(raw, Charsets.UTF_8) }
        return split(text)
    }

    fun canOpen(p: ByteArray, pw: String): Boolean =
        try { open(p, pw); true } catch (e: Exception) { false }

    /** Size of one NDEF message holding a single MIME record ("x/n") with this payload length. */
    fun ndefSize(payloadLen: Int): Int {
        val header = 1 + 1 + (if (payloadLen < 256) 1 else 4) // flags, type length, payload length (short or long record)
        return header + MIME.length + payloadLen
    }

    /** Bytes the notes will use on the card (exact for v3, since deflate is deterministic). */
    fun estimate(items: List<String>): Int =
        ndefSize(1 + SALT + IV + TAG + deflate(join(items)).size)

    /** [raw text bytes, compressed bytes], for the "words left" hint. */
    fun sizes(items: List<String>): IntArray {
        val raw = join(items)
        return intArrayOf(raw.size, deflate(raw).size)
    }

    private fun deflate(b: ByteArray): ByteArray {
        val d = Deflater(9, true)
        d.setInput(b)
        d.finish()
        val out = ByteArrayOutputStream()
        val buf = ByteArray(256)
        while (!d.finished()) out.write(buf, 0, d.deflate(buf))
        d.end()
        return out.toByteArray()
    }

    private fun inflate(b: ByteArray): ByteArray {
        val i = Inflater(true)
        try {
            i.setInput(b + byteArrayOf(0))
            val out = ByteArrayOutputStream()
            val buf = ByteArray(256)
            while (!i.finished()) {
                val n = i.inflate(buf)
                if (n == 0 && (i.needsInput() || i.needsDictionary())) throw IllegalStateException("bad data")
                out.write(buf, 0, n)
            }
            // A real stream uses all its input (plus the 1 padding byte). Plain v1 text that happens
            // to look like a tiny deflate block leaves bytes over, so it falls back to plain text.
            if (i.remaining > 1) throw IllegalStateException("trailing data")
            return out.toByteArray()
        } finally {
            i.end()
        }
    }
}
