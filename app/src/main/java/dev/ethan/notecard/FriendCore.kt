package dev.ethan.notecard

import java.io.ByteArrayOutputStream
import java.math.BigInteger
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.MessageDigest
import java.security.PrivateKey
import java.security.PublicKey
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPublicKeySpec
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.KeyAgreement
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/*
 * Friends, the parts with no Android in them (so they're unit-tested): what sits on a card next to
 * the notes, and the cryptography for notes left by friends. Everything is sized to take as little
 * of the card as possible.
 */

/** Someone's public profile as it sits on their card. [theme] and [achievements] are [HIDDEN] when they chose not to show them. */
class Profile(val name: String, val theme: Int, val achievements: Int, val key: ByteArray) {
    companion object {
        const val HIDDEN = 255
        const val MAX_NAME = 24

        /** Trims a name to [MAX_NAME] bytes of UTF-8 without cutting a character in half. */
        fun fit(name: String): String {
            var s = name.trim().replace(Regex("\\s+"), " ")
            while (s.toByteArray(Charsets.UTF_8).size > MAX_NAME) s = s.dropLast(1)
            // don't leave half of a surrogate pair
            if (s.isNotEmpty() && Character.isHighSurrogate(s.last())) s = s.dropLast(1)
            return s
        }
    }
}

/** What a card holds besides the notes: a profile and a sealed note, each optional. */
class ExtData(val profile: Profile?, val mail: ByteArray?)

/**
 * The friends record. It goes after the notes as a single NDEF record with no type at all
 * (TNF_UNKNOWN), so its header costs 3 bytes and older versions of the app just ignore it.
 *
 *   'F' 1                   magic and version (2 bytes)
 *   'P' len  profile        theme(1) achievements(1) public key(33, compressed P-256) name(UTF-8, up to 24)
 *   'M' len  note           sender(4) salt(8) AES-256-GCM(text) with a 96-bit tag
 *
 * A profile is 39 bytes plus the name; a note is 26 bytes plus its (compressed) text.
 */
object Ext {
    const val MAGIC: Byte = 0x46
    const val VERSION: Byte = 1
    private const val P: Byte = 0x50
    private const val M: Byte = 0x4D

    fun isExt(b: ByteArray?) = b != null && b.size >= 2 && b[0] == MAGIC

    fun encode(d: ExtData?): ByteArray? {
        if (d == null || (d.profile == null && d.mail == null)) return null
        val out = ByteArrayOutputStream()
        out.write(MAGIC.toInt()); out.write(VERSION.toInt())
        d.profile?.let { p ->
            val name = Profile.fit(p.name).toByteArray(Charsets.UTF_8)
            out.write(P.toInt()); out.write(2 + 33 + name.size)
            out.write(p.theme.coerceIn(0, 255)); out.write(p.achievements.coerceIn(0, 255))
            out.write(p.key, 0, 33); out.write(name)
        }
        d.mail?.let { m ->
            require(m.size <= 255) { "note too long" }
            out.write(M.toInt()); out.write(m.size); out.write(m)
        }
        return out.toByteArray()
    }

    /** Never throws: a damaged or unknown record reads as whatever parts still make sense. */
    fun decode(b: ByteArray?): ExtData? {
        if (b == null || !isExt(b)) return null
        var profile: Profile? = null
        var mail: ByteArray? = null
        var i = 2
        while (i + 2 <= b.size) {
            val tag = b[i]; val len = b[i + 1].toInt() and 0xff
            val start = i + 2; val end = start + len
            if (end > b.size) break
            when (tag) {
                P -> if (len >= 35) profile = Profile(
                    String(b, start + 35, len - 35, Charsets.UTF_8),
                    b[start].toInt() and 0xff, b[start + 1].toInt() and 0xff, b.copyOfRange(start + 2, start + 35))
                M -> if (len > 24) mail = b.copyOfRange(start, end)
            }
            i = end
        }
        if (profile == null && mail == null) return null
        return ExtData(profile, mail)
    }
}

/**
 * Keys and sealed notes. Each person has a P-256 key pair; the public half (33 bytes, compressed)
 * goes in their profile. A note to a friend is locked with a key both of you can work out
 * (ECDH between your key and theirs), stretched with a fresh 8-byte salt (HKDF-SHA256), and
 * sealed with AES-256-GCM. Only the two of you can open it, and only the sender could have made
 * it, so there's no separate signature to store. The sender is named by a 4-byte fingerprint.
 */
object FriendCrypto {
    private val FIELD = BigInteger("ffffffff00000001000000000000000000000000ffffffffffffffffffffffff", 16)
    private val B = BigInteger("5ac635d8aa3a93e7b3ebbd55769886bc651d06b0cc53b0f63bce3c3e27d2604b", 16)
    private val THREE = BigInteger.valueOf(3)

    fun newPair(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(ECGenParameterSpec("secp256r1")) }.generateKeyPair()

    private val params: ECParameterSpec by lazy { (newPair().public as ECPublicKey).params }

    fun compress(k: PublicKey): ByteArray {
        val w = (k as ECPublicKey).w
        val out = ByteArray(33)
        out[0] = if (w.affineY.testBit(0)) 3 else 2
        val x = w.affineX.toByteArray().let { if (it.size > 32) it.copyOfRange(it.size - 32, it.size) else it }
        System.arraycopy(x, 0, out, 33 - x.size, x.size)
        return out
    }

    fun decompress(b: ByteArray): PublicKey? {
        if (b.size != 33 || (b[0].toInt() != 2 && b[0].toInt() != 3)) return null
        return try {
            val x = BigInteger(1, b.copyOfRange(1, 33))
            if (x >= FIELD) return null
            val rhs = x.modPow(THREE, FIELD).subtract(x.multiply(THREE)).add(B).mod(FIELD)
            var y = rhs.modPow(FIELD.add(BigInteger.ONE).shiftRight(2), FIELD)
            if (y.multiply(y).mod(FIELD) != rhs) return null
            if (y.testBit(0) != (b[0].toInt() == 3)) y = FIELD.subtract(y)
            KeyFactory.getInstance("EC").generatePublic(ECPublicKeySpec(ECPoint(x, y), params))
        } catch (e: Exception) { null }
    }

    /** The first 4 bytes of the key's SHA-256: how a note says who it's from. */
    fun fp(key: ByteArray): ByteArray = MessageDigest.getInstance("SHA-256").digest(key).copyOf(4)

    /** A short code to read aloud and compare, like "3fa9-c041". */
    fun code(key: ByteArray): String = fp(key).joinToString("") { "%02x".format(it) }.let { it.substring(0, 4) + "-" + it.substring(4) }

    private fun hmac(key: ByteArray, data: ByteArray): ByteArray =
        Mac.getInstance("HmacSHA256").run { init(SecretKeySpec(if (key.isEmpty()) ByteArray(32) else key, "HmacSHA256")); doFinal(data) }

    /** HKDF-SHA256 (RFC 5869) for a single 32-byte block. */
    internal fun hkdf(ikm: ByteArray, salt: ByteArray, info: ByteArray): ByteArray = hmac(hmac(salt, ikm), info + byteArrayOf(1))

    private fun shared(mine: PrivateKey, theirs: PublicKey): ByteArray =
        KeyAgreement.getInstance("ECDH").run { init(mine); doPhase(theirs, true); generateSecret() }

    private fun info(from: ByteArray, to: ByteArray) = "notecard note v1".toByteArray() + from + to

    /** Plain UTF-8 or raw deflate, whichever is shorter, behind a one-byte flag. */
    internal fun pack(text: String): ByteArray {
        val raw = text.toByteArray(Charsets.UTF_8)
        val d = Deflater(Deflater.BEST_COMPRESSION, true)
        d.setInput(raw); d.finish()
        val buf = ByteArray(raw.size + 64)
        val n = d.deflate(buf); d.end()
        return if (n in 1 until raw.size) byteArrayOf(1) + buf.copyOf(n) else byteArrayOf(0) + raw
    }

    internal fun unpack(b: ByteArray): String? {
        if (b.isEmpty()) return null
        val body = b.copyOfRange(1, b.size)
        return when (b[0].toInt()) {
            0 -> String(body, Charsets.UTF_8)
            1 -> try {
                val inf = Inflater(true); inf.setInput(body)
                val out = ByteArrayOutputStream(); val buf = ByteArray(256)
                var guard = 0
                while (!inf.finished() && guard++ < 64) { val k = inf.inflate(buf); if (k == 0 && (inf.needsInput() || inf.needsDictionary())) break; out.write(buf, 0, k) }
                inf.end(); String(out.toByteArray(), Charsets.UTF_8)
            } catch (e: Exception) { null }
            else -> null
        }
    }

    /** Seals [text] from me to them. Returns sender(4) | salt(8) | ciphertext+tag, or null if their key is bad. */
    fun seal(mine: PrivateKey, myKey: ByteArray, theirKey: ByteArray, text: String, rnd: SecureRandom = SecureRandom()): ByteArray? {
        val theirs = decompress(theirKey) ?: return null
        val from = fp(myKey)
        val salt = ByteArray(8).also { rnd.nextBytes(it) }
        val k = hkdf(shared(mine, theirs), salt, info(from, fp(theirKey)))
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        // Every note gets its own key (from the fresh salt), so a fixed nonce is safe.
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(k, "AES"), GCMParameterSpec(96, ByteArray(12)))
        c.updateAAD(from)
        return from + salt + c.doFinal(pack(text))
    }

    fun sender(box: ByteArray): ByteArray = box.copyOf(4)

    /** Opens a note on my card from [senderKey]. Null if it wasn't from them, was meant for someone else, or was damaged. */
    fun open(mine: PrivateKey, myKey: ByteArray, senderKey: ByteArray, box: ByteArray): String? = try {
        val theirs = decompress(senderKey)
        if (theirs == null || box.size < 4 + 8 + 12 + 1) null
        else {
            val from = box.copyOf(4)
            if (!from.contentEquals(fp(senderKey))) null
            else {
                val k = hkdf(shared(mine, theirs), box.copyOfRange(4, 12), info(from, fp(myKey)))
                val c = Cipher.getInstance("AES/GCM/NoPadding")
                c.init(Cipher.DECRYPT_MODE, SecretKeySpec(k, "AES"), GCMParameterSpec(96, ByteArray(12)))
                c.updateAAD(from)
                unpack(c.doFinal(box, 12, box.size - 12))
            }
        }
    } catch (e: Exception) { null }

    /** Bytes a note of [text] would take inside the friends record, including its 2-byte header. */
    fun noteSize(text: String) = 2 + 4 + 8 + pack(text).size + 12
}
