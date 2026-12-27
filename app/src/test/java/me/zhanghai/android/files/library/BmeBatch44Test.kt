package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.VideoBookmarkFontSize
import me.zhanghai.android.files.ui.reader.PdfBookmarkFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch44Test {

    @Test fun groupHeaderFontSizeRules() {
        assertEquals("group_header_font_size", GroupHeaderFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), GroupHeaderFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), GroupHeaderFontSize.SP_VALUES)
        assertEquals(1, GroupHeaderFontSize.DEFAULT_INDEX)
        assertEquals(16, GroupHeaderFontSize.DEFAULT_SP)
        assertEquals(14, GroupHeaderFontSize.spOf(0))
        assertEquals(16, GroupHeaderFontSize.spOf(1))
        assertEquals(18, GroupHeaderFontSize.spOf(2))
        assertEquals(16, GroupHeaderFontSize.spOf(99))
        assertEquals(16, GroupHeaderFontSize.spOf(-1))
        assertEquals(1, GroupHeaderFontSize.restoreIndex(99))
        assertEquals(0, GroupHeaderFontSize.step(0, -1))
        assertEquals(2, GroupHeaderFontSize.step(2, 1))
        assertEquals(2, GroupHeaderFontSize.step(1, 1))
        assertEquals("小", GroupHeaderFontSize.label(0))
        assertEquals("中", GroupHeaderFontSize.label(1))
        assertEquals("大", GroupHeaderFontSize.label(2))
        assertTrue(GroupHeaderFontSize.spOf(0) < GroupHeaderFontSize.spOf(1))
        assertTrue(GroupHeaderFontSize.spOf(1) < GroupHeaderFontSize.spOf(2))
    }

    @Test fun pdfBookmarkFontSizeRules() {
        assertEquals("bookmark_font_size", PdfBookmarkFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), PdfBookmarkFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), PdfBookmarkFontSize.SP_VALUES)
        assertEquals(1, PdfBookmarkFontSize.DEFAULT_INDEX)
        assertEquals(16, PdfBookmarkFontSize.DEFAULT_SP)
        assertEquals(14, PdfBookmarkFontSize.spOf(0))
        assertEquals(16, PdfBookmarkFontSize.spOf(1))
        assertEquals(18, PdfBookmarkFontSize.spOf(2))
        assertEquals(16, PdfBookmarkFontSize.spOf(99))
        assertEquals(16, PdfBookmarkFontSize.spOf(-1))
        assertEquals(1, PdfBookmarkFontSize.restoreIndex(99))
        assertEquals(9, PdfBookmarkFontSize.secondarySp(0))
        assertEquals(11, PdfBookmarkFontSize.secondarySp(1))
        assertEquals(13, PdfBookmarkFontSize.secondarySp(2))
        assertTrue(PdfBookmarkFontSize.spOf(0) > PdfBookmarkFontSize.secondarySp(0))
        assertTrue(PdfBookmarkFontSize.spOf(1) > PdfBookmarkFontSize.secondarySp(1))
        assertTrue(PdfBookmarkFontSize.spOf(2) > PdfBookmarkFontSize.secondarySp(2))
        assertEquals(0, PdfBookmarkFontSize.step(0, -1))
        assertEquals(2, PdfBookmarkFontSize.step(2, 1))
        assertEquals(2, PdfBookmarkFontSize.step(1, 1))
        assertEquals("小", PdfBookmarkFontSize.label(0))
        assertEquals("中", PdfBookmarkFontSize.label(1))
        assertEquals("大", PdfBookmarkFontSize.label(2))
    }

    @Test fun videoBookmarkFontSizeRules() {
        assertEquals("__video_bookmark_font_size__", VideoBookmarkFontSize.PREF_KEY)
        assertEquals(listOf("书签小", "书签中", "书签大"), VideoBookmarkFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), VideoBookmarkFontSize.SP_VALUES)
        assertEquals(1, VideoBookmarkFontSize.DEFAULT_INDEX)
        assertEquals(16, VideoBookmarkFontSize.DEFAULT_SP)
        assertEquals(14, VideoBookmarkFontSize.spOf(0))
        assertEquals(16, VideoBookmarkFontSize.spOf(1))
        assertEquals(18, VideoBookmarkFontSize.spOf(2))
        assertEquals(16, VideoBookmarkFontSize.spOf(99))
        assertEquals(16, VideoBookmarkFontSize.spOf(-1))
        assertEquals(1, VideoBookmarkFontSize.restoreIndex(99))
        assertEquals(10, VideoBookmarkFontSize.secondarySp(0))
        assertEquals(12, VideoBookmarkFontSize.secondarySp(1))
        assertEquals(14, VideoBookmarkFontSize.secondarySp(2))
        assertTrue(VideoBookmarkFontSize.spOf(0) > VideoBookmarkFontSize.secondarySp(0))
        assertTrue(VideoBookmarkFontSize.spOf(1) > VideoBookmarkFontSize.secondarySp(1))
        assertTrue(VideoBookmarkFontSize.spOf(2) > VideoBookmarkFontSize.secondarySp(2))
        assertEquals(0, VideoBookmarkFontSize.step(0, -1))
        assertEquals(2, VideoBookmarkFontSize.step(2, 1))
        assertEquals(2, VideoBookmarkFontSize.step(1, 1))
        assertEquals("书签小", VideoBookmarkFontSize.label(0))
        assertEquals("书签中", VideoBookmarkFontSize.label(1))
        assertEquals("书签大", VideoBookmarkFontSize.label(2))
    }
}
