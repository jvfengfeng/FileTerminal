package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch364TocUiTest {

    @Test fun highlightedRowGate() {
        assertTrue(ChapterProgress.isHighlightedRow(2, 2, 10))
        assertFalse(ChapterProgress.isHighlightedRow(1, 2, 10))
        assertFalse(ChapterProgress.isHighlightedRow(3, 2, 10))
        assertFalse(ChapterProgress.isHighlightedRow(0, 0, 0))
        assertFalse(ChapterProgress.isHighlightedRow(0, 5, -1))
        assertTrue(ChapterProgress.isHighlightedRow(9, 99, 10))
        assertTrue(ChapterProgress.isHighlightedRow(0, -5, 10))
    }

    @Test fun tocIndexTextOneBased() {
        assertEquals("1/10", ChapterProgress.tocIndexText363(0, 10))
        assertEquals("3/10", ChapterProgress.tocIndexText363(2, 10))
        assertEquals("10/10", ChapterProgress.tocIndexText363(9, 10))
        assertEquals("10/10", ChapterProgress.tocIndexText363(99, 10))
        assertEquals("1/10", ChapterProgress.tocIndexText363(-3, 10))
        assertEquals("", ChapterProgress.tocIndexText363(0, 0))
        assertEquals("", ChapterProgress.tocIndexText363(0, -2))
    }
}
