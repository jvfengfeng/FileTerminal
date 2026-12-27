package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.PlayerBarFontSize
import me.zhanghai.android.files.ui.reader.MangaBarFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch37Test {

    @Test fun gridTitleLinesRules() {
        assertEquals("grid_title_lines", GridTitleLines.PREF_KEY)
        assertEquals(listOf("1行", "2行", "3行"), GridTitleLines.LABELS)
        assertEquals(listOf(1, 2, 3), GridTitleLines.LINE_VALUES)
        assertEquals(1, GridTitleLines.DEFAULT_INDEX)
        assertEquals(2, GridTitleLines.DEFAULT_LINES)
        assertEquals(1, GridTitleLines.linesOf(0))
        assertEquals(2, GridTitleLines.linesOf(1))
        assertEquals(3, GridTitleLines.linesOf(2))
        assertEquals(2, GridTitleLines.linesOf(99))
        assertEquals(2, GridTitleLines.linesOf(-1))
        assertEquals(1, GridTitleLines.restoreIndex(99))
        assertEquals(0, GridTitleLines.step(0, -1))
        assertEquals(2, GridTitleLines.step(2, 1))
        assertEquals(2, GridTitleLines.step(1, 1))
        assertEquals(0, GridTitleLines.step(1, -1))
        assertEquals("1行", GridTitleLines.label(0))
        assertEquals("2行", GridTitleLines.label(1))
        assertEquals("3行", GridTitleLines.label(2))
        assertTrue(GridTitleLines.linesOf(0) < GridTitleLines.linesOf(1))
        assertTrue(GridTitleLines.linesOf(1) < GridTitleLines.linesOf(2))
    }

    @Test fun mangaBarFontSizeRules() {
        assertEquals("bar_font_size", MangaBarFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), MangaBarFontSize.LABELS)
        assertEquals(listOf(12, 14, 16), MangaBarFontSize.SP_VALUES)
        assertEquals(1, MangaBarFontSize.DEFAULT_INDEX)
        assertEquals(14, MangaBarFontSize.DEFAULT_SP)
        assertEquals(12, MangaBarFontSize.spOf(0))
        assertEquals(14, MangaBarFontSize.spOf(1))
        assertEquals(16, MangaBarFontSize.spOf(2))
        assertEquals(14, MangaBarFontSize.spOf(99))
        assertEquals(14, MangaBarFontSize.spOf(-1))
        assertEquals(1, MangaBarFontSize.restoreIndex(99))
        assertEquals(0, MangaBarFontSize.step(0, -1))
        assertEquals(2, MangaBarFontSize.step(2, 1))
        assertEquals(2, MangaBarFontSize.step(1, 1))
        assertEquals("小", MangaBarFontSize.label(0))
        assertEquals("中", MangaBarFontSize.label(1))
        assertEquals("大", MangaBarFontSize.label(2))
    }

    @Test fun playerBarFontSizeRules() {
        assertEquals("__player_bar_font_size__", PlayerBarFontSize.PREF_KEY)
        assertEquals(listOf("时间小", "时间中", "时间大"), PlayerBarFontSize.LABELS)
        assertEquals(listOf(10, 12, 14), PlayerBarFontSize.SP_VALUES)
        assertEquals(1, PlayerBarFontSize.DEFAULT_INDEX)
        assertEquals(12, PlayerBarFontSize.DEFAULT_SP)
        assertEquals(10, PlayerBarFontSize.spOf(0))
        assertEquals(12, PlayerBarFontSize.spOf(1))
        assertEquals(14, PlayerBarFontSize.spOf(2))
        assertEquals(12, PlayerBarFontSize.spOf(99))
        assertEquals(12, PlayerBarFontSize.spOf(-1))
        assertEquals(1, PlayerBarFontSize.restoreIndex(99))
        assertEquals(0, PlayerBarFontSize.step(0, -1))
        assertEquals(2, PlayerBarFontSize.step(2, 1))
        assertEquals(2, PlayerBarFontSize.step(1, 1))
        assertEquals(2, PlayerBarFontSize.next(1))
        assertEquals(2, PlayerBarFontSize.next(2))
        assertEquals("时间小", PlayerBarFontSize.label(0))
        assertEquals("时间中", PlayerBarFontSize.label(1))
        assertEquals("时间大", PlayerBarFontSize.label(2))
    }
}
