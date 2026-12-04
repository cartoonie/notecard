package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PrefSyncTest {
    @Test fun encodesAndDecodesEveryKind() {
        for (v in listOf<Any>(true, 7, 1733260000000L, 0.5f, "Penny Lane: a:b", setOf("1", "12", "3"), emptySet<String>(), "")) {
            assertEquals(v, PrefSync.decode(PrefSync.encode(v)!!))
        }
        assertNull(PrefSync.encode(listOf(1)))
        assertNull(PrefSync.decode("x:"))
        assertNull(PrefSync.decode("garbage"))
        assertNull(PrefSync.decode("i:notanumber"))
    }

    @Test fun diffFindsChangesAndRemovals() {
        val before = mapOf("a_first_save" to "b:false", "n_pets" to "i:2", "name_abc" to "s:Wallet")
        val after = mapOf("a_first_save" to "b:true", "n_pets" to "i:2", "saved_abc" to "l:5")
        assertEquals(mapOf("a_first_save" to "b:true", "saved_abc" to "l:5", "name_abc" to "x:"), PrefSync.diff(before, after))
        assertTrue(PrefSync.diff(after, after).isEmpty())
    }

    @Test fun neverSharesPasswordsFriendsOrFingerprintAnswers() {
        assertFalse(PrefSync.shared("vault", "ct_abc"))
        assertFalse(PrefSync.shared("friends", "key"))
        assertFalse(PrefSync.shared("cards", "fpno_abc"))
        assertTrue(PrefSync.shared("cards", "name_abc"))
        assertTrue(PrefSync.shared("app", "theme"))
    }
}
