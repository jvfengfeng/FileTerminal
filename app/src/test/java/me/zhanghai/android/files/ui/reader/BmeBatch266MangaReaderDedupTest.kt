package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch266MangaReaderDedupTest {

    @Test fun modeLabelSuppressedWhileSettingsOpen() {
        assertTrue(ReaderPageLine.shouldShowModeLabel(0, false))
        assertTrue(ReaderPageLine.shouldShowModeLabel(1, false))
        assertTrue(ReaderPageLine.shouldShowModeLabel(2, false))
        assertFalse(ReaderPageLine.shouldShowModeLabel(0, true))
        assertFalse(ReaderPageLine.shouldShowModeLabel(1, true))
        assertFalse(ReaderPageLine.shouldShowModeLabel(2, true))
    }

    @Test fun modeLabelTextUnchanged() {
        assertEquals("单页", ReaderPageLine.modeLabel(-1))
        assertEquals("单页", ReaderPageLine.modeLabel(0))
        assertEquals("双页", ReaderPageLine.modeLabel(1))
        assertEquals("条漫", ReaderPageLine.modeLabel(2))
        assertEquals("单页", ReaderPageLine.modeLabel(3))
    }

    @Test fun lastPageLineStripsTailOnlyOnLastPage() {
        // 手工复算：20页第5页(索引4)剩余15页, 20秒/页 => 300秒=5分钟; 非末页保留尾巴
        assertEquals("5 / 20 · 剩余约 5 分钟", ReaderPageLine.lastPageLine(4, 20, ReaderPageLine.merged(4, 20, RemainingPages.remainingLine(4, 20), MangaReadingTime.remainingLine(4, 20, MangaReadingTime.secondsPerPageOf(1)))))
        // 末页合并行尾巴为剩余约0分钟, 收口只剩页码
        assertEquals("20 / 20", ReaderPageLine.lastPageLine(19, 20, ReaderPageLine.merged(19, 20, RemainingPages.remainingLine(19, 20), MangaReadingTime.remainingLine(19, 20, MangaReadingTime.secondsPerPageOf(1)))))
        assertEquals("20 / 20", ReaderPageLine.lastPageLine(99, 20, "20 / 20 · 剩余约 0 分钟"))
        assertEquals("1 / 20 · 剩余页", ReaderPageLine.lastPageLine(-3, 20, "1 / 20 · 剩余页"))
        assertEquals("1 / 1", ReaderPageLine.lastPageLine(0, 1, "1 / 1 · 剩余约 0 分钟"))
    }

    @Test fun lastPageLineEmptyAndZeroTotalPassThrough() {
        assertEquals("", ReaderPageLine.lastPageLine(4, 20, ""))
        assertEquals("", ReaderPageLine.lastPageLine(0, 0, ""))
        assertEquals("x", ReaderPageLine.lastPageLine(0, 0, "x"))
        assertEquals("1 / 20", ReaderPageLine.lastPageLine(0, 20, "1 / 20"))
    }
}
