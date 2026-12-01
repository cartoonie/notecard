package dev.ethan.notecard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeaturesTest {

    private val board = "Board\n## To do\n- [ ] a\n- [ ] b\n## Doing\n## Done\n- [x] c"

    @Test
    fun moveAcrossThreeColumns() {
        // a: To do -> Doing (stays unticked)
        val t1 = Features.move(board, 2, 1)
        assertEquals("Board\n## To do\n- [ ] b\n## Doing\n- [ ] a\n## Done\n- [x] c", t1)
        // a: Doing -> Done (gets ticked)
        val t2 = Features.move(t1, 4, 2)
        assertEquals("Board\n## To do\n- [ ] b\n## Doing\n## Done\n- [x] c\n- [x] a", t2)
        // c: Done -> Doing (unticked when moving back)
        val t3 = Features.move(t2, 5, 1)
        assertEquals("Board\n## To do\n- [ ] b\n## Doing\n- [ ] c\n## Done\n- [x] a", t3)
        // out of range column: unchanged
        assertEquals(board, Features.move(board, 2, 7))
    }

    @Test
    fun addItemToColumns() {
        assertEquals("Board\n## To do\n- [ ] a\n- [ ] b\n- [ ] new\n## Doing\n## Done\n- [x] c", Features.addItem(board, 0, "new"))
        assertEquals("Board\n## To do\n- [ ] a\n- [ ] b\n## Doing\n- [ ] x\n## Done\n- [x] c", Features.addItem(board, 1, "x"))
        assertTrue(Features.addItem(board, 2, "y").endsWith("- [x] c\n- [x] y"))
    }

    @Test
    fun continuePrefixTable() {
        assertEquals("- [ ] ", Features.continuePrefix("- [ ] milk"))
        assertEquals("- [ ] ", Features.continuePrefix("- [x] milk"))
        assertEquals("- [ ] ", Features.continuePrefix("- [X] milk"))
        assertEquals("- ", Features.continuePrefix("- bread"))
        assertEquals("> ", Features.continuePrefix("> some text"))
        assertEquals("> ", Features.continuePrefix("> [!tip] Title"))
        assertEquals("", Features.continuePrefix("- [ ] "))
        assertEquals("", Features.continuePrefix("- "))
        assertEquals("", Features.continuePrefix("> "))
        assertNull(Features.continuePrefix("plain text"))
        assertNull(Features.continuePrefix(""))
        assertNull(Features.continuePrefix("-not a list"))
        assertEquals("  - ", Features.continuePrefix("  - nested"))
    }

    @Test
    fun markRanges() {
        assertEquals(0 until 6, Features.markRange("- [ ] milk"))
        assertEquals(0 until 2, Features.markRange("- bread"))
        assertEquals(0 until 3, Features.markRange("## Topic"))
        assertEquals(2 until 4, Features.markRange("  - x"))
        assertNull(Features.markRange("plain"))
    }

    @Test
    fun untickAndCards() {
        assertEquals("L\n- [ ] a\n- [ ] b", Features.untick("L\n- [x] a\n- [X] b"))
        val notes = listOf(Note("Q\nCapital of France :: Paris"), Note("Burn\nSecret :: Answer", burn = true))
        assertEquals(listOf("Capital of France" to "Paris"), Features.cards(notes))
    }

    @Test
    fun strengthAndWordsLeft() {
        assertEquals(0, Features.strength("short"))
        assertEquals(0, Features.strength("password"))
        assertEquals(2, Features.strength("correct horse battery staple"))
        assertEquals(1, Features.strength("Tabby-cat9"))
        assertEquals(80, Features.wordsLeft(240, 10, 5))
        assertEquals(0, Features.wordsLeft(-5, 100, 50))
    }

    @Test
    fun generatedPasswords() {
        val p = Features.password(20, true)
        assertEquals(20, p.length)
        val q = Features.password(12, false)
        assertTrue(q.all { it.isLetterOrDigit() })
    }
}
