package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.security.SecureRandom
import java.util.zip.Deflater
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

class VaultTest {

    private val items = listOf("\u0003lt", "Shopping\n- [ ] milk\n- [x] eggs", "\u0002Pinned note #work")

    @Test
    fun v4RoundTrip() {
        val sealed = Vault.seal(items, "correct horse battery")
        assertEquals(4, sealed[0].toInt())   // Purr wins on normal notes
        assertEquals(items, Vault.open(sealed, "correct horse battery"))
    }

    @Test
    fun v4EmptyRoundTrip() {
        val sealed = Vault.seal(emptyList(), "password123")
        assertEquals(emptyList<String>(), Vault.open(sealed, "password123"))
    }

    @Test
    fun v4StoresWhatDoesntCompress() {
        val odd = listOf("😺🎄✓é—")
        val sealed = Vault.seal(odd, "pw")
        assertTrue(sealed[0].toInt() in 4..6)
        assertEquals(odd, Vault.open(sealed, "pw"))
    }

    @Test
    fun v3CardsStillOpen() {
        val sealed = Vault.sealV3(items, "correct horse battery")
        assertEquals(3, sealed[0].toInt())
        assertEquals(items, Vault.open(sealed, "correct horse battery"))
        assertFalse(Vault.canOpen(sealed, "nope"))
    }

    @Test
    fun v4IsSmallerThanV3() {
        val notes = listOf("\u0003lmpt", "Todo\n- [ ] email the professor\n- [x] laundry\n#school",
            "Journal\nToday was long. Work was slow so I read for class, then made pasta and watched a movie.")
        val v3 = Vault.sealV3(notes, "pw").size
        val v4 = Vault.seal(notes, "pw").size
        assertTrue("v4 $v4 should beat v3 $v3 by a lot", v4 <= v3 * 0.75)
    }

    @Test
    fun tamperingIsCaught() {
        val sealed = Vault.seal(items, "pw")
        for (i in listOf(0, 5, sealed.size / 2, sealed.size - 1)) {
            val bad = sealed.copyOf()
            bad[i] = (bad[i].toInt() xor 0x41).toByte()
            assertFalse("byte $i", Vault.canOpen(bad, "pw"))
        }
    }

    @Test
    fun everySaveLooksDifferent() {
        // Fresh salt each time, so a fresh key: never the same bytes twice.
        assertFalse(Vault.seal(items, "pw").contentEquals(Vault.seal(items, "pw")))
    }

    @Test
    fun wrongPasswordThrows() {
        val sealed = Vault.seal(items, "right password")
        try {
            Vault.open(sealed, "wrong password")
            fail("wrong password opened the card")
        } catch (e: Exception) {
            // expected
        }
        assertFalse(Vault.canOpen(sealed, "wrong password"))
        assertTrue(Vault.canOpen(sealed, "right password"))
    }

    @Test
    fun estimateMatchesRealSize() {
        val small = listOf("hi")
        val big = listOf((1..80).joinToString(" ") { "word$it unique${it * 7919 % 1000}" })
        for (list in listOf(small, items, big)) {
            val real = Vault.ndefSize(Vault.seal(list, "password123").size)
            val est = Vault.estimate(list)
            assertTrue("estimate $est vs real $real", Math.abs(est - real) <= 2)
        }
    }

    @Test
    fun ndefSizeShortAndLongRecords() {
        // header(1) + type length(1) + payload length(1 or 4) + type "x/n"(3) + payload
        assertEquals(6 + 100, Vault.ndefSize(100))
        assertEquals(9 + 300, Vault.ndefSize(300))
    }

    // ---- legacy cards, built the old way: salt | iv | GCM(...), no version byte, no AAD

    private fun legacy(body: ByteArray, pw: String, salt0: Int? = null): ByteArray {
        val rnd = SecureRandom()
        val salt = ByteArray(16).also { rnd.nextBytes(it) }
        if (salt0 != null) salt[0] = salt0.toByte()
        val iv = ByteArray(12).also { rnd.nextBytes(it) }
        val f = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val k = SecretKeySpec(f.generateSecret(PBEKeySpec(pw.toCharArray(), salt, 200_000, 256)).encoded, "AES")
        val c = Cipher.getInstance("AES/GCM/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, k, GCMParameterSpec(128, iv))
        return salt + iv + c.doFinal(body)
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

    private fun joined() = items.joinToString("\u001e").toByteArray(Charsets.UTF_8)

    @Test
    fun opensLegacyV2Deflated() {
        val p = legacy(deflate(joined()), "old password")
        assertEquals(items, Vault.open(p, "old password"))
    }

    @Test
    fun opensLegacyV1PlainText() {
        val p = legacy(joined(), "old password")
        assertEquals(items, Vault.open(p, "old password"))
    }

    @Test
    fun opensLegacyWhoseSaltStartsWith3() {
        val p = legacy(deflate(joined()), "old password", salt0 = 3)
        assertEquals(3, p[0].toInt())
        assertEquals(items, Vault.open(p, "old password"))
        assertFalse(Vault.canOpen(p, "not it"))
    }
}
