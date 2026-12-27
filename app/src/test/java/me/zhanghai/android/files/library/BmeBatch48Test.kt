package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.VideoBookmarkRowHeight
import me.zhanghai.android.files.ui.reader.PdfBookmarkRowHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch48Test {

    @Test fun libraryTopBarFontSizeRules() {
        assertEquals("library_top_bar_font_size", LibraryTopBarFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), LibraryTopBarFontSize.LABELS)
        assertEquals(listOf(20, 22, 24), LibraryTopBarFontSize.SP_VALUES)
        assertEquals(1, LibraryTopBarFontSize.DEFAULT_INDEX)
        assertEquals(22, LibraryTopBarFontSize.DEFAULT_SP)
        assertEquals(20, LibraryTopBarFontSize.spOf(0))
        assertEquals(22, LibraryTopBarFontSize.spOf(1))
        assertEquals(24, LibraryTopBarFontSize.spOf(2))
        assertEquals(22, LibraryTopBarFontSize.spOf(99))
        assertEquals(22, LibraryTopBarFontSize.spOf(-1))
        assertEquals(1, LibraryTopBarFontSize.restoreIndex(99))
        assertEquals(0, LibraryTopBarFontSize.step(0, -1))
        assertEquals(2, LibraryTopBarFontSize.step(2, 1))
        assertEquals(2, LibraryTopBarFontSize.step(1, 1))
        assertEquals("小", LibraryTopBarFontSize.label(0))
        assertEquals("中", LibraryTopBarFontSize.label(1))
        assertEquals("大", LibraryTopBarFontSize.label(2))
        assertTrue(LibraryTopBarFontSize.spOf(0) < LibraryTopBarFontSize.spOf(1))
        assertTrue(LibraryTopBarFontSize.spOf(1) < LibraryTopBarFontSize.spOf(2))
    }

    @Test fun pdfBookmarkRowHeightRules() {
        assertEquals("bookmark_row_height", PdfBookmarkRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), PdfBookmarkRowHeight.LABELS)
        assertEquals(listOf(44, 52, 60), PdfBookmarkRowHeight.DP_VALUES)
        assertEquals(1, PdfBookmarkRowHeight.DEFAULT_INDEX)
        assertEquals(52, PdfBookmarkRowHeight.DEFAULT_DP)
        assertEquals(44, PdfBookmarkRowHeight.dpOf(0))
        assertEquals(52, PdfBookmarkRowHeight.dpOf(1))
        assertEquals(60, PdfBookmarkRowHeight.dpOf(2))
        assertEquals(52, PdfBookmarkRowHeight.dpOf(99))
        assertEquals(52, PdfBookmarkRowHeight.dpOf(-1))
        assertEquals(1, PdfBookmarkRowHeight.restoreIndex(99))
        assertEquals(0, PdfBookmarkRowHeight.step(0, -1))
        assertEquals(2, PdfBookmarkRowHeight.step(2, 1))
        assertEquals(2, PdfBookmarkRowHeight.step(1, 1))
        assertEquals("紧凑", PdfBookmarkRowHeight.label(0))
        assertEquals("标准", PdfBookmarkRowHeight.label(1))
        assertEquals("宽松", PdfBookmarkRowHeight.label(2))
        assertTrue(PdfBookmarkRowHeight.dpOf(0) < PdfBookmarkRowHeight.dpOf(1))
        assertTrue(PdfBookmarkRowHeight.dpOf(1) < PdfBookmarkRowHeight.dpOf(2))
    }

    @Test fun videoBookmarkRowHeightRules() {
        assertEquals("__video_bookmark_row_height__", VideoBookmarkRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), VideoBookmarkRowHeight.LABELS)
        assertEquals(listOf(44, 52, 60), VideoBookmarkRowHeight.DP_VALUES)
        assertEquals(1, VideoBookmarkRowHeight.DEFAULT_INDEX)
        assertEquals(52, VideoBookmarkRowHeight.DEFAULT_DP)
        assertEquals(44, VideoBookmarkRowHeight.dpOf(0))
        assertEquals(52, VideoBookmarkRowHeight.dpOf(1))
        assertEquals(60, VideoBookmarkRowHeight.dpOf(2))
        assertEquals(52, VideoBookmarkRowHeight.dpOf(99))
        assertEquals(52, VideoBookmarkRowHeight.dpOf(-1))
        assertEquals(1, VideoBookmarkRowHeight.restoreIndex(99))
        assertEquals(0, VideoBookmarkRowHeight.step(0, -1))
        assertEquals(2, VideoBookmarkRowHeight.step(2, 1))
        assertEquals(2, VideoBookmarkRowHeight.step(1, 1))
        assertEquals("紧凑", VideoBookmarkRowHeight.label(0))
        assertEquals("标准", VideoBookmarkRowHeight.label(1))
        assertEquals("宽松", VideoBookmarkRowHeight.label(2))
        assertTrue(VideoBookmarkRowHeight.dpOf(0) < VideoBookmarkRowHeight.dpOf(1))
        assertTrue(VideoBookmarkRowHeight.dpOf(1) < VideoBookmarkRowHeight.dpOf(2))
    }
}
