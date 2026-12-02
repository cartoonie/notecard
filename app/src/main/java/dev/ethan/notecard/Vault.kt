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
 * Format v4 (written by NoteCard 4.2), 29 bytes of overhead instead of 45:
 *   byte 0      how the notes are packed, also fed to GCM as AAD:
 *               0x04 Purr (NoteCard's own compression), 0x05 deflate, 0x06 stored as is
 *   bytes 1-16  salt  (PBKDF2-HMAC-SHA256, 200,000 rounds, 256-bit key)
 *   bytes 17..  AES-256-GCM(packed notes) + 96-bit tag, nonce = 12 zero bytes
 * Every save draws a fresh random salt, so every save gets a fresh key: a fixed nonce is safe
 * because no key is ever used twice. (The same idea as the "age" file format.) The 96-bit tag is
 * the length NIST recommends as the minimum for GCM, and still catches any tampering or a wrong
 * password.
 *
 * Format v3 (NoteCard 4.1, read only):
 *   0x03 | salt(16) | iv(12) | AES-256-GCM(deflate_raw(items joined by U+001E)) + 128-bit tag
 *
 * Legacy (v1/v2, read only): salt(16) | iv(12) | GCM(plain text or deflate_raw), no version byte, no AAD.
 */
object Vault {
    const val MIME = "x/n"
    const val VERSION: Byte = 3
    private const val PURR: Byte = 4
    private const val DEFLATED: Byte = 5
    private const val STORED: Byte = 6
    private const val SALT = 16
    private const val IV = 12
    private const val TAG = 16
    private const val TAG4 = 12
    private const val ROUNDS = 200_000
    private const val SEP = "\u001e"

    private fun key(pw: String, salt: ByteArray): SecretKeySpec {
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val k = f.generateSecret(PBEKeySpec(pw.toCharArray(), salt, ROUNDS, 256)).encoded
        return SecretKeySpec(k, "AES")
    }

    private fun join(items: List<String>): ByteArray = items.joinToString(SEP).toByteArray(Charsets.UTF_8)

    private fun split(text: String): List<String> = if (text.isEmpty()) emptyList() else text.split(SEP)

    // ---------------------------------------------------------------- packing

    /** Purr, ready or not: if the model can't load, NoteCard quietly falls back to deflate. */
    private fun purr(): Purr? = try { Purr.get() } catch (e: Throwable) { null }

    /** Builds the model in the background so the first save or size check doesn't wait for it. */
    fun warmUp() { purr() }

    private class Packed(val kind: Byte, val body: ByteArray)

    /** The last text packed and its result, kept together so two threads can never mix them up. */
    private class Memo(val raw: ByteArray, val packed: Packed)
    @Volatile private var memo: Memo? = null

    /**
     * The smallest of Purr, deflate and plain. Purr's result is only used after unpacking it again
     * and getting back exactly the same bytes, so a mistake in it can never reach a card.
     */
    private fun pack(raw: ByteArray): Packed {
        val m = memo
        if (m != null && m.raw.contentEquals(raw)) return m.packed
        var best = Packed(STORED, raw)
        val d = deflate(raw)
        if (d.size < best.body.size) best = Packed(DEFLATED, d)
        val model = if (raw.size <= Purr.MAX_LEN) purr() else null
        if (model != null) {
            try {
                val c = model.compress(raw)
                if (c.size < best.body.size && model.decompress(c).contentEquals(raw)) best = Packed(PURR, c)
            } catch (e: Exception) {
                // keep deflate or plain
            }
        }
        memo = Memo(raw.copyOf(), best)
        return best
    }

    private fun unpack(kind: Byte, body: ByteArray): ByteArray = when (kind) {
        PURR -> (purr() ?: throw IllegalStateException("Purr model unavailable")).decompress(body)
        DEFLATED -> inflate(body)
        else -> body
    }

    /** Always writes format v4. */
    fun seal(items: List<String>, pw: String): ByteArray {
        val packed = pack(join(items))
        val salt = ByteArray(SALT).also { SecureRandom().nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(pw, salt), GCMParameterSpec(TAG4 * 8, ByteArray(IV)))
        c.updateAAD(byteArrayOf(packed.kind))
        return byteArrayOf(packed.kind) + salt + c.doFinal(packed.body)
    }

    /** The NoteCard 4.1 format. Only tests write it now, to prove old cards still open. */
    internal fun sealV3(items: List<String>, pw: String): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(SALT).also { rnd.nextBytes(it) }
        val iv = ByteArray(IV).also { rnd.nextBytes(it) }
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, key(pw, salt), GCMParameterSpec(128, iv))
        c.updateAAD(byteArrayOf(VERSION))
        return byteArrayOf(VERSION) + salt + iv + c.doFinal(deflate(join(items)))
    }

    /** Opens v4, v3 or legacy cards. Throws on a wrong password or damaged data. */
    fun open(p: ByteArray, pw: String): List<String> {
        val kind: Byte = if (p.isNotEmpty()) p[0] else 0
        if ((kind == PURR || kind == DEFLATED || kind == STORED) && p.size >= 1 + SALT + TAG4) {
            try {
                return openV4(p, pw)
            } catch (e: AEADBadTagException) {
                // Wrong password, or a legacy card whose random salt happens to start with 4, 5 or 6.
            }
        }
        if (p.size > 1 + SALT + IV + TAG && kind == VERSION) {
            try {
                return openV3(p, pw)
            } catch (e: AEADBadTagException) {
                // Wrong password, or a legacy card whose random salt starts with 0x03. Try legacy next.
            }
        }
        return openLegacy(p, pw)
    }

    private fun openV4(p: ByteArray, pw: String): List<String> {
        val salt = p.copyOfRange(1, 1 + SALT)
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.DECRYPT_MODE, key(pw, salt), GCMParameterSpec(TAG4 * 8, ByteArray(IV)))
        c.updateAAD(byteArrayOf(p[0]))
        val body = c.doFinal(p.copyOfRange(1 + SALT, p.size))
        return split(String(unpack(p[0], body), Charsets.UTF_8))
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

    /** Bytes the notes will use on the card (exact: packing is deterministic, and the last result is cached). */
    fun estimate(items: List<String>): Int = ndefSize(1 + SALT + pack(join(items)).body.size + TAG4)

    /** [raw text bytes, packed bytes], for the "words left" hint. */
    fun sizes(items: List<String>): IntArray {
        val raw = join(items)
        return intArrayOf(raw.size, pack(raw).body.size)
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
