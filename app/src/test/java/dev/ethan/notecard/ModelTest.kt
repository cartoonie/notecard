package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelTest {

    @Test
    fun codecRoundTrip() {
        val a = Note("Shopping\n- [ ] milk", pinned = true)
        val b = Note("Secret", burn = true)
        val c = Note("Chores\n- [x] dishes", repeat = 'd', reset = 20788)
        val d = Note("Plain #tag")
        val items = Codec.encode(listOf(a, b, c, d), setOf('t', 'l'))

        val notes = mutableListOf<Note>()
        val plugins = mutableSetOf<Char>()
        Codec.decode(items, notes, plugins)

        assertEquals(setOf('l', 't'), plugins)
        assertEquals(4, notes.size)
        assertEquals("Shopping\n- [ ] milk", notes[0].text)
        assertTrue(notes[0].pinned)
        assertFalse(notes[0].burn)
        assertTrue(notes[1].burn)
        assertEquals("Secret", notes[1].text)
        assertEquals('d', notes[2].repeat)
        assertEquals(20788, notes[2].reset)
        assertEquals("Chores\n- [x] dishes", notes[2].text)
        assertEquals("Plain #tag", notes[3].text)
        assertEquals(' ', notes[3].repeat)
        // isNew is never encoded
        assertFalse(notes.any { it.isNew })
    }

    @Test
    fun petRoundTripAndHunger() {
        val pet = Pet("Mochi", 20700, 496_900)
        val items = Codec.encode(listOf(Note("A")), setOf('a'), pet)
        val notes = mutableListOf<Note>()
        val plugins = mutableSetOf<Char>()
        val back = Codec.decode(items, notes, plugins)
        assertEquals("Mochi", back?.name)
        assertEquals(20700, back?.born)
        assertEquals(496_900, back?.fedHour)
        assertEquals(listOf("A"), notes.map { it.text })
        assertEquals(setOf('a'), plugins)
        // no pet item: decode returns null and the notes are unchanged
        assertEquals(null, Codec.decode(Codec.encode(listOf(Note("A")), setOf('a')), notes, plugins))
        // hunger stages by hours since the last meal
        assertEquals(0, pet.hunger(496_900 + 2))
        assertEquals(1, pet.hunger(496_900 + 10))
        assertEquals(2, pet.hunger(496_900 + 24))
        assertEquals(3, pet.hunger(496_900 + 48))
        assertEquals(4, pet.hunger(496_900 + 100))
        assertEquals(0, pet.hunger(496_900 - 5))
    }

    @Test
    fun petCostsFewBytes() {
        val notes = listOf(Note("Shopping\n- [ ] milk\n- [ ] eggs"), Note("Ideas #club"))
        val without = Vault.estimate(Codec.encode(notes, setOf('a', 't')))
        val with = Vault.estimate(Codec.encode(notes, setOf('a', 't'), Pet("Mochi", 20700, 496_900)))
        assertTrue("pet costs ${with - without} bytes", with - without in 1..24)
    }

    @Test
    fun codecThroughVault() {
        val notes = listOf(Note("A", pinned = true), Note("B", repeat = 'w', reset = 20000))
        val sealed = Vault.seal(Codec.encode(notes, setOf('p')), "password123")
        val out = mutableListOf<Note>()
        val plugs = mutableSetOf<Char>()
        Codec.decode(Vault.open(sealed, "password123"), out, plugs)
        assertEquals(setOf('p'), plugs)
        assertEquals(listOf("A", "B"), out.map { it.text })
        assertEquals('w', out[1].repeat)
        assertEquals(20000, out[1].reset)
    }

    @Test
    fun tagsSkipHexColours() {
        assertEquals(listOf("work/shifts"), tagsOf("color #fff and #work/shifts"))
        assertEquals(emptyList<String>(), tagsOf("#a1b2c3 #ABC"))
        assertEquals(listOf("cafe1"), tagsOf("#cafe1"))
        assertTrue(isHexColor("fff"))
        assertFalse(isHexColor("ffff"))
    }

    @Test
    fun titles() {
        assertEquals("Hi", titleOf("> [!tip] Hi"))
        assertEquals("Topic", titleOf("## Topic"))
        assertEquals("Tip", titleOf("> [!tip]"))
        assertEquals("Untitled", titleOf(""))
        assertEquals("Shopping", titleOf("Shopping\n- [ ] milk"))
    }

    @Test
    fun urlsSkipEmailAndTrimPunctuation() {
        assertTrue(findUrls("mail someone@example.com today").isEmpty())
        val r = findUrls("watch youtube.com.")
        assertEquals(1, r.size)
        assertEquals("youtube.com", r[0].second)
        assertEquals(6..16, r[0].first)
        assertEquals("https://x.com/a?b=1", findUrls("see https://x.com/a?b=1!").single().second)
        assertEquals("shop.co.uk/list", findUrls("at shop.co.uk/list, ok").single().second)
        assertTrue(findUrls("youtube.community").isEmpty())
    }

    @Test
    fun stripMarkdownForPreview() {
        assertEquals("Topic", stripMd("## Topic"))
        assertEquals("bold word", stripMd("**bold** word"))
        assertEquals("see Meal plan", stripMd("see [[Meal plan]]"))
        assertEquals("my list here", stripMd("[my list](shop.com) here"))
        assertEquals("Tip: Aldi", stripMd("> [!tip] Aldi"))
        assertEquals("Warning", stripMd("> [!warning]"))
        assertEquals("Aldi is cheaper", stripMd("> Aldi is cheaper"))
        assertEquals("☐ milk", stripMd("- [ ] milk"))
        assertEquals("☑ eggs", stripMd("- [x] eggs"))
        assertEquals("• bread", stripMd("- bread"))
        assertEquals("☐ milk\n☑ eggs", previewOf("Shopping\n- [ ] milk\n\n- [x] eggs\n- [ ] bread"))
    }
}
