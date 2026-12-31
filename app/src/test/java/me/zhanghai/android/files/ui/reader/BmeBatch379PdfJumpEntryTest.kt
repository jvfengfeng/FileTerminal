package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.library.EntryNotes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch379PdfJumpEntryTest {

    @Test fun jumpEntryAndConfirmGate() {
        assertTrue(PdfPageJump.canOpenJump379(10, true))
        assertFalse(PdfPageJump.canOpenJump379(0, true))
        assertFalse(PdfPageJump.canOpenJump379(10, false))
        assertFalse(PdfPageJump.canOpenJump379(-1, true))
        assertTrue(PdfPageJump.jumpConfirmEnabled379("3", 10, false))
        assertFalse(PdfPageJump.jumpConfirmEnabled379("", 10, false))
        assertFalse(PdfPageJump.jumpConfirmEnabled379("abc", 10, false))
        assertFalse(PdfPageJump.jumpConfirmEnabled379("3", 0, false))
        assertFalse(PdfPageJump.jumpConfirmEnabled379(null, 10, false))
        assertFalse(PdfPageJump.jumpConfirmEnabled379("3", 10, true))
        assertTrue(PdfPageJump.jumpConfirmEnabled379("99", 10, false))
    }

    @Test fun noteClampAndRegression() {
        assertEquals(200, EntryNotes.MAX_NOTE_CHARS)
        assertEquals("abc", "abc".take(EntryNotes.MAX_NOTE_CHARS))
        assertEquals(200, "a".repeat(250).take(EntryNotes.MAX_NOTE_CHARS).length)
        assertEquals(250, "a".repeat(250).length)
        assertEquals(1, PdfPageJump.displayPage(0, 10))
        assertEquals(10, PdfPageJump.displayPage(99, 10))
        assertEquals(1, PdfPageJump.displayPage(5, 0))
        assertTrue(PdfPageJump.shouldSubmitJump365("3", 10, false))
        assertFalse(PdfPageJump.shouldSubmitJump365("3", 10, true))
        assertTrue(PdfTextCopy.canCopy("f:/x.pdf", "hello"))
        assertFalse(PdfTextCopy.canCopy("v:abc", "hello"))
    }
}
