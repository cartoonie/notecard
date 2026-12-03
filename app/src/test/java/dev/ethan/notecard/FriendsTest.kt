package dev.ethan.notecard

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.SecureRandom

/** The offline friends format and its cryptography. */
class FriendsTest {
    private val alice = FriendCrypto.newPair()
    private val bob = FriendCrypto.newPair()
    private val eve = FriendCrypto.newPair()
    private val aKey = FriendCrypto.compress(alice.public)
    private val bKey = FriendCrypto.compress(bob.public)
    private val eKey = FriendCrypto.compress(eve.public)

    @Test
    fun keysCompressToThirtyThreeBytesAndBack() {
        repeat(20) {
            val kp = FriendCrypto.newPair()
            val c = FriendCrypto.compress(kp.public)
            assertEquals(33, c.size)
            assertEquals((kp.public as java.security.interfaces.ECPublicKey).w, (FriendCrypto.decompress(c) as java.security.interfaces.ECPublicKey).w)
        }
        assertNull(FriendCrypto.decompress(ByteArray(33)))
        assertNull(FriendCrypto.decompress(byteArrayOf(2) + ByteArray(32) { 0xff.toByte() }))
    }

    @Test
    fun onlyTheRecipientOpensANoteAndKnowsWhoSentIt() {
        val box = FriendCrypto.seal(alice.private, aKey, bKey, "Meet at the makerspace at 3?")!!
        assertEquals("Meet at the makerspace at 3?", FriendCrypto.open(bob.private, bKey, aKey, box))
        assertArrayEquals(FriendCrypto.fp(aKey), FriendCrypto.sender(box))
        // someone else can't open it, or pretend it came from them
        assertNull(FriendCrypto.open(eve.private, eKey, aKey, box))
        assertNull(FriendCrypto.open(bob.private, bKey, eKey, box))
        // and any change to it is caught
        for (i in box.indices) { val t = box.copyOf(); t[i] = (t[i].toInt() xor 1).toByte(); assertNull("byte $i", FriendCrypto.open(bob.private, bKey, aKey, t)) }
    }

    @Test
    fun notesAreSmall() {
        val box = FriendCrypto.seal(alice.private, aKey, bKey, "hi")!!
        // sender 4 + salt 8 + flag 1 + text 2 + tag 12
        assertEquals(27, box.size)
        val long = "ha".repeat(70)
        val packed = FriendCrypto.seal(alice.private, aKey, bKey, long)!!
        assertTrue("repetitive text should compress", packed.size < 4 + 8 + 1 + long.length + 12)
        assertEquals(long, FriendCrypto.open(bob.private, bKey, aKey, packed))
        assertEquals(FriendCrypto.noteSize("hi"), box.size + 2)
        // two notes with the same text never look alike
        val r = SecureRandom()
        assertTrue(!FriendCrypto.seal(alice.private, aKey, bKey, "hi", r)!!.contentEquals(FriendCrypto.seal(alice.private, aKey, bKey, "hi", r)!!))
    }

    @Test
    fun theRecordRoundTripsAndStaysTiny() {
        val p = Profile("Ethan", 36, 120, aKey)
        val box = FriendCrypto.seal(bob.private, bKey, aKey, "Nice card!")!!
        val enc = Ext.encode(ExtData(p, box))!!
        assertEquals(2 + 2 + 35 + 5 + 2 + box.size, enc.size)
        val d = Ext.decode(enc)!!
        assertEquals("Ethan", d.profile!!.name)
        assertEquals(36, d.profile!!.theme)
        assertEquals(120, d.profile!!.achievements)
        assertArrayEquals(aKey, d.profile!!.key)
        assertArrayEquals(box, d.mail)
        // a profile on its own: 44 bytes for a five-letter name
        assertEquals(44, Ext.encode(ExtData(p, null))!!.size)
        assertNull(Ext.encode(ExtData(null, null)))
    }

    @Test
    fun damagedRecordsNeverThrow() {
        assertNull(Ext.decode(null))
        assertNull(Ext.decode(byteArrayOf()))
        assertNull(Ext.decode(byteArrayOf(0x46)))
        assertNull(Ext.decode(byteArrayOf(0x41, 1, 0x50, 2, 0, 0)))
        val good = Ext.encode(ExtData(Profile("Lexi", Profile.HIDDEN, Profile.HIDDEN, bKey), null))!!
        for (n in good.indices) Ext.decode(good.copyOf(n))          // truncated anywhere
        val extra = good + byteArrayOf(0x5A, 3, 1, 2, 3)               // a section from a future version
        assertEquals("Lexi", Ext.decode(extra)!!.profile!!.name)
    }

    @Test
    fun namesAreTrimmedToTwentyFourBytesWithoutBreakingCharacters() {
        assertEquals("abc", Profile.fit("  abc  "))
        assertTrue(Profile.fit("x".repeat(40)).length == 24)
        val emoji = Profile.fit("😺".repeat(10))
        assertTrue(emoji.toByteArray(Charsets.UTF_8).size <= 24)
        assertEquals(emoji, String(emoji.toByteArray(Charsets.UTF_8), Charsets.UTF_8))
        assertNotNull(Ext.decode(Ext.encode(ExtData(Profile("😺".repeat(10), 0, 0, aKey), null))))
    }

    @Test
    fun hkdfMatchesTheRfc() {
        // RFC 5869 test case 1, first 32 bytes of OKM
        fun h(s: String) = s.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        val okm = FriendCrypto.hkdf(h("0b".repeat(22)), h("000102030405060708090a0b0c"), h("f0f1f2f3f4f5f6f7f8f9"))
        assertArrayEquals(h("3cb25f25faacd57a90434f64d0362f2a2d2d0a90cf1a5a4c5db02d56ecc4c5bf"), okm)
    }
}
