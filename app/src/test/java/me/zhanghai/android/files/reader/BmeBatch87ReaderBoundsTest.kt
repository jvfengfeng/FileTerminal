package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch87ReaderBoundsTest {

    @Test fun chapterClamp() {
        assertEquals(0, ReaderBounds.chapterIndexClamped(0, 5))
        assertEquals(4, ReaderBounds.chapterIndexClamped(4, 5))
        assertEquals(4, ReaderBounds.chapterIndexClamped(99, 5))
        assertEquals(0, ReaderBounds.chapterIndexClamped(-3, 5))
        assertEquals(0, ReaderBounds.chapterIndexClamped(2, 0))
        assertEquals(0, ReaderBounds.chapterIndexClamped(0, 1))
        assertEquals(0, ReaderBounds.safeChapterIndex(-1, 3))
        assertEquals(2, ReaderBounds.safeChapterIndex(10, 3))
    }

    @Test fun pageClampAndEmpty() {
        assertEquals(0, ReaderBounds.pageIndexClamped(0, 20))
        assertEquals(19, ReaderBounds.pageIndexClamped(19, 20))
        assertEquals(19, ReaderBounds.pageIndexClamped(999, 20))
        assertEquals(0, ReaderBounds.pageIndexClamped(-1, 20))
        assertEquals(0, ReaderBounds.pageIndexClamped(5, 0))
        assertEquals(0, ReaderBounds.pageIndexClamped(0, 1))
        assertTrue(ReaderBounds.pdfZeroPages(0))
        assertTrue(ReaderBounds.pdfZeroPages(-1))
        assertFalse(ReaderBounds.pdfZeroPages(1))
        assertTrue(ReaderBounds.mangaEmpty(0))
        assertFalse(ReaderBounds.mangaEmpty(1))
    }

    @Test fun videoZeroAndResume() {
        assertTrue(ReaderBounds.videoZeroDuration(0L))
        assertTrue(ReaderBounds.videoZeroDuration(-5L))
        assertFalse(ReaderBounds.videoZeroDuration(1L))
        assertEquals(5000L, ReaderBounds.resumeMsClamped(5000L, 0L))
        assertEquals(0L, ReaderBounds.resumeMsClamped(-100L, 8000L))
        assertEquals(8000L, ReaderBounds.resumeMsClamped(99999L, 8000L))
        assertEquals(3000L, ReaderBounds.resumeMsClamped(3000L, 8000L))
    }

    @Test fun txtBookOutOfRangeDegrades() {
        // 空文本：TxtBook 兜底一章「正文」空正文；越界索引钳到该章不抛
        val empty = TxtBook("空书", ByteArray(0))
        assertEquals(1, empty.chapterCount)
        assertEquals("正文", empty.chapterTitle(0))
        assertEquals("正文", empty.chapterTitle(99))
        assertEquals("", empty.chapterText(-1))
        assertEquals("", empty.chapterText(99))
        // 首/末章正常路径
        val text = "第一章 开始\n正文一\n第二章 继续\n正文二".toByteArray(Charsets.UTF_8)
        val book = TxtBook("示例", text)
        assertEquals(2, book.chapterCount)
        assertEquals("第一章 开始", book.chapterTitle(0))
        assertEquals("第二章 继续", book.chapterTitle(1))
        assertEquals("第一章 开始", book.chapterTitle(-5))
        assertEquals("第二章 继续", book.chapterTitle(99))
        assertEquals("正文二", book.chapterText(1))
        assertEquals("正文二", book.chapterText(99))
    }
}