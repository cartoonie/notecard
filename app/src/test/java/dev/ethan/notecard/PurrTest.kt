package dev.ethan.notecard

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.MessageDigest
import java.util.Random

/** Purr must round-trip anything, and must never change: cards saved with it have to open forever. */
class PurrTest {
    private val purr = Purr.get()

    private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
    private fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(it * 2, it * 2 + 2).toInt(16).toByte() }

    private fun roundTrip(b: ByteArray) {
        assertArrayEquals("length ${b.size}", b, purr.decompress(purr.compress(b)))
    }

    @Test
    fun primerIsFrozen() {
        val parts = Purr::class.java.getResourceAsStream("/dev/ethan/notecard/purr.gz")!!.use { Purr.readPrimer(it) }
        val sha = MessageDigest.getInstance("SHA-256")
        assertEquals("890ca5ef4b8fe219eb5c8b9174935b3080073dc2de3523e32691a28c88dc3db8", hex(sha.digest(parts[0])))
        assertEquals("197cc2917de41b2a3e19fd66fbc46f353e4540010e7e927ca99cfddd1fcf82ec", hex(sha.digest(parts[1])))
    }

    @Test
    fun outputIsFrozen() {
        // Worked out when Purr shipped. If any of these change, old cards would stop opening.
        val vectors = mapOf(
            "53686f7070696e670a2d205b205d206d696c6b0a2d205b785d2065676773" to "1ecf6266a7",
            "036c6d70741e546f646f0a2d205b205d2063616c6c206d6f6d0a23746f646f" to "1f310fb9802113230b",
            "61" to "01f9",
            "f09f98ba206d656f77" to "09fff0f7c9ff6bff8d1ff1a664e4"
        )
        for ((plain, packed) in vectors) {
            assertEquals(packed, hex(purr.compress(unhex(plain))))
            assertArrayEquals(unhex(plain), purr.decompress(unhex(packed)))
        }
    }

    @Test
    fun edgeCasesRoundTrip() {
        roundTrip(ByteArray(0))
        for (n in listOf(1, 2, 3, 4, 5, 127, 128, 129, 255, 256, 1000, 4096, Purr.MAX_LEN)) {
            roundTrip(ByteArray(n))
            roundTrip(ByteArray(n) { 0xFF.toByte() })
            roundTrip(ByteArray(n) { 'e'.code.toByte() })
            roundTrip(ByteArray(n).also { Random(n.toLong()).nextBytes(it) })
        }
    }

    @Test
    fun randomTextRoundTrips() {
        val r = Random(7)
        val pieces = listOf("the ", "and ", "- [ ] ", "- [x] ", "#todo ", "[[Shopping]] ", "\n", "\u001e", "\u0002",
            "milk ", "Lexi ", "😺", "é", "—", "https://github.com/ ", "12:30 ", "Mon ", "meow ")
        repeat(400) {
            val sb = StringBuilder()
            repeat(r.nextInt(120)) {
                if (r.nextInt(8) == 0) sb.append((r.nextInt(0x2000) + 32).toChar()) else sb.append(pieces[r.nextInt(pieces.size)])
            }
            roundTrip(sb.toString().toByteArray(Charsets.UTF_8))
        }
    }

    @Test
    fun beatsDeflateOnNotes() {
        val note = ("\u0003lmpt\u001eTodo\n- [ ] test the game on linux\n- [ ] final programming project\n" +
            "- [x] email the professor about the lab\n#school\u001eJournal\nToday was a long day. Work was slow " +
            "so I got some reading done, then went back to the dorm and played games with my roommate.").toByteArray()
        val d = java.util.zip.Deflater(9, true).run {
            setInput(note); finish()
            val buf = ByteArray(2048); val n = deflate(buf); end(); n
        }
        val p = purr.compress(note).size
        assertTrue("purr $p vs deflate $d", p < d * 0.75)
    }
}
