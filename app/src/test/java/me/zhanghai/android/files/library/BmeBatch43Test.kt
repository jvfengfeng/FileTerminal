package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaBookmarkFontSize
import me.zhanghai.android.files.ui.reader.NovelBookmarkFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch43Test {

    @Test fun subtitleFontSizeRules() {
        assertEquals("subtitle_font_size", SubtitleFontSize.PREF_KEY)
        assertEquals(listOf("副行小", "副行中", "副行大"), SubtitleFontSize.LABELS)
        assertEquals(listOf(9, 11, 13), SubtitleFontSize.SP_VALUES)
        assertEquals(1, SubtitleFontSize.DEFAULT_INDEX)
        assertEquals(11, SubtitleFontSize.DEFAULT_SP)
        assertEquals(9, SubtitleFontSize.spOf(0))
        assertEquals(11, SubtitleFontSize.spOf(1))
        assertEquals(13, SubtitleFontSize.spOf(2))
        assertEquals(11, SubtitleFontSize.spOf(99))
        assertEquals(11, SubtitleFontSize.spOf(-1))
        assertEquals(1, SubtitleFontSize.restoreIndex(99))
        assertEquals(0, SubtitleFontSize.step(0, -1))
        assertEquals(2, SubtitleFontSize.step(2, 1))
        assertEquals(2, SubtitleFontSize.step(1, 1))
        assertEquals("副行小", SubtitleFontSize.label(0))
        assertEquals("副行中", SubtitleFontSize.label(1))
        assertEquals("副行大", SubtitleFontSize.label(2))
        assertTrue(SubtitleFontSize.spOf(0) < SubtitleFontSize.spOf(1))
        assertTrue(SubtitleFontSize.spOf(1) < SubtitleFontSize.spOf(2))
    }

    @Test fun mangaBookmarkFontSizeRules() {
        assertEquals("bookmark_font_size", MangaBookmarkFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), MangaBookmarkFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), MangaBookmarkFontSize.SP_VALUES)
        assertEquals(1, MangaBookmarkFontSize.DEFAULT_INDEX)
        assertEquals(16, MangaBookmarkFontSize.DEFAULT_SP)
        assertEquals(14, MangaBookmarkFontSize.spOf(0))
        assertEquals(16, MangaBookmarkFontSize.spOf(1))
        assertEquals(18, MangaBookmarkFontSize.spOf(2))
        assertEquals(16, MangaBookmarkFontSize.spOf(99))
        assertEquals(16, MangaBookmarkFontSize.spOf(-1))
        assertEquals(1, MangaBookmarkFontSize.restoreIndex(99))
        assertEquals(9, MangaBookmarkFontSize.secondarySp(0))
        assertEquals(11, MangaBookmarkFontSize.secondarySp(1))
        assertEquals(13, MangaBookmarkFontSize.secondarySp(2))
        assertTrue(MangaBookmarkFontSize.spOf(0) > MangaBookmarkFontSize.secondarySp(0))
        assertTrue(MangaBookmarkFontSize.spOf(1) > MangaBookmarkFontSize.secondarySp(1))
        assertTrue(MangaBookmarkFontSize.spOf(2) > MangaBookmarkFontSize.secondarySp(2))
        assertEquals(0, MangaBookmarkFontSize.step(0, -1))
        assertEquals(2, MangaBookmarkFontSize.step(2, 1))
        assertEquals(2, MangaBookmarkFontSize.step(1, 1))
        assertEquals("小", MangaBookmarkFontSize.label(0))
        assertEquals("中", MangaBookmarkFontSize.label(1))
        assertEquals("大", MangaBookmarkFontSize.label(2))
    }

    @Test fun novelBookmarkFontSizeRules() {
        assertEquals("bookmark_font_size", NovelBookmarkFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), NovelBookmarkFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), NovelBookmarkFontSize.SP_VALUES)
        assertEquals(1, NovelBookmarkFontSize.DEFAULT_INDEX)
        assertEquals(16, NovelBookmarkFontSize.DEFAULT_SP)
        assertEquals(14, NovelBookmarkFontSize.spOf(0))
        assertEquals(16, NovelBookmarkFontSize.spOf(1))
        assertEquals(18, NovelBookmarkFontSize.spOf(2))
        assertEquals(16, NovelBookmarkFontSize.spOf(99))
        assertEquals(16, NovelBookmarkFontSize.spOf(-1))
        assertEquals(1, NovelBookmarkFontSize.restoreIndex(99))
        assertEquals(12, NovelBookmarkFontSize.excerptSp(0))
        assertEquals(14, NovelBookmarkFontSize.excerptSp(1))
        assertEquals(16, NovelBookmarkFontSize.excerptSp(2))
        assertEquals(9, NovelBookmarkFontSize.secondarySp(0))
        assertEquals(11, NovelBookmarkFontSize.secondarySp(1))
        assertEquals(13, NovelBookmarkFontSize.secondarySp(2))
        assertTrue(NovelBookmarkFontSize.spOf(0) > NovelBookmarkFontSize.excerptSp(0))
        assertTrue(NovelBookmarkFontSize.excerptSp(0) > NovelBookmarkFontSize.secondarySp(0))
        assertTrue(NovelBookmarkFontSize.spOf(1) > NovelBookmarkFontSize.excerptSp(1))
        assertTrue(NovelBookmarkFontSize.excerptSp(1) > NovelBookmarkFontSize.secondarySp(1))
        assertTrue(NovelBookmarkFontSize.spOf(2) > NovelBookmarkFontSize.excerptSp(2))
        assertTrue(NovelBookmarkFontSize.excerptSp(2) > NovelBookmarkFontSize.secondarySp(2))
        assertEquals(0, NovelBookmarkFontSize.step(0, -1))
        assertEquals(2, NovelBookmarkFontSize.step(2, 1))
        assertEquals(2, NovelBookmarkFontSize.step(1, 1))
        assertEquals("小", NovelBookmarkFontSize.label(0))
        assertEquals("中", NovelBookmarkFontSize.label(1))
        assertEquals("大", NovelBookmarkFontSize.label(2))
    }
}
