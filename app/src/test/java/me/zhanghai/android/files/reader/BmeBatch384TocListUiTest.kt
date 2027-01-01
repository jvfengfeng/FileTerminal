package me.zhanghai.android.files.reader

import me.zhanghai.android.files.library.ChapterWordCount
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch384TocListUiTest {

    @Test fun tocIndex384OnlyOneBased() {
        assertEquals("1", ChapterProgress.tocIndexText384(0, 10))
        assertEquals("3", ChapterProgress.tocIndexText384(2, 10))
        assertEquals("10", ChapterProgress.tocIndexText384(9, 10))
        assertEquals("10", ChapterProgress.tocIndexText384(99, 10))
        assertEquals("1", ChapterProgress.tocIndexText384(-3, 10))
        assertEquals("", ChapterProgress.tocIndexText384(0, 0))
        assertEquals("", ChapterProgress.tocIndexText384(0, -2))
    }

    @Test fun wordSuffixVariantGate() {
        assertTrue(ChapterProgress.wordSuffixUsesVariant384(ChapterProgress.State.READ))
        assertFalse(ChapterProgress.wordSuffixUsesVariant384(ChapterProgress.State.CURRENT))
        assertFalse(ChapterProgress.wordSuffixUsesVariant384(ChapterProgress.State.UNREAD))
    }

    @Test fun tocLineRegression363AndSuffix() {
        assertEquals("1/10", ChapterProgress.tocIndexText363(0, 10))
        assertEquals("10/10", ChapterProgress.tocIndexText363(9, 10))
        assertEquals("\uFF08\u5DF2\u8BFB\uFF09", ChapterProgress.suffixText(ChapterProgress.State.READ))
        assertEquals("\uFF08\u5F53\u524D\uFF09", ChapterProgress.suffixText(ChapterProgress.State.CURRENT))
        assertEquals("", ChapterProgress.suffixText(ChapterProgress.State.UNREAD))
        assertTrue(ChapterProgress.isHighlightedRow(2, 2, 10))
        assertFalse(ChapterProgress.isHighlightedRow(1, 2, 10))
        assertEquals("\uFF081.5 \u5343\u5B57\uFF09", ChapterWordCount.suffix(1, 10, 1500L))
        assertEquals("", ChapterWordCount.suffix(10, 10, 1500L))
        assertEquals("", ChapterWordCount.suffix(0, 0, 1500L))
        val line384 = ChapterProgress.marker(ChapterProgress.State.READ) + ChapterProgress.tocIndexText384(0, 10) + " " + "\u7B2C\u4E00\u7AE0" + ChapterProgress.suffixText(ChapterProgress.State.READ)
        assertEquals(11, line384.length)
        assertEquals("\u2713 1 \u7B2C\u4E00\u7AE0\uFF08\u5DF2\u8BFB\uFF09", line384)
    }
}
