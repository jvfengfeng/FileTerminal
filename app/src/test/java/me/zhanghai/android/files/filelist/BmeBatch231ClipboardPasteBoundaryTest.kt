package me.zhanghai.android.files.filelist

import me.zhanghai.android.files.util.ClipboardPasteRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch231ClipboardPasteBoundaryTest {

    @Test fun pasteTargetReadOnlyBlocked() {
        assertTrue(PastePrecheck.isPasteTargetReadOnlyBlocked(true))
        assertFalse(PastePrecheck.isPasteTargetReadOnlyBlocked(false))
    }

    @Test fun staleCutSourceOnlyForCutLocalMissing() {
        assertTrue(PastePrecheck.isStaleCutSource(true, true, false))
        assertFalse(PastePrecheck.isStaleCutSource(false, true, false))
        assertFalse(PastePrecheck.isStaleCutSource(true, false, false))
        assertFalse(PastePrecheck.isStaleCutSource(true, true, true))
        assertFalse(PastePrecheck.isStaleCutSource(false, true, true))
    }

    @Test fun hashSensitiveMirrorsVault() {
        assertTrue(ClipboardPasteRules.shouldMarkHashSensitive(true))
        assertFalse(ClipboardPasteRules.shouldMarkHashSensitive(false))
        assertEquals(ClipboardPasteRules.shouldMarkSensitive(true), ClipboardPasteRules.shouldMarkHashSensitive(true))
        assertTrue(ClipboardPasteRules.shouldWriteSensitiveExtra(33, ClipboardPasteRules.shouldMarkHashSensitive(true)))
        assertFalse(ClipboardPasteRules.shouldWriteSensitiveExtra(32, ClipboardPasteRules.shouldMarkHashSensitive(true)))
    }

    @Test fun localSourceMissingUnchanged() {
        assertTrue(PastePrecheck.isLocalSourceMissing(true, false))
        assertFalse(PastePrecheck.isLocalSourceMissing(true, true))
        assertFalse(PastePrecheck.isLocalSourceMissing(false, false))
    }
}
