package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaSettingRowHeight
import me.zhanghai.android.files.ui.reader.NovelSettingRowHeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch45Test {

    @Test fun tagChipFontSizeRules() {
        assertEquals("tag_chip_font_size", TagChipFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), TagChipFontSize.LABELS)
        assertEquals(listOf(10, 12, 14), TagChipFontSize.SP_VALUES)
        assertEquals(1, TagChipFontSize.DEFAULT_INDEX)
        assertEquals(12, TagChipFontSize.DEFAULT_SP)
        assertEquals(10, TagChipFontSize.spOf(0))
        assertEquals(12, TagChipFontSize.spOf(1))
        assertEquals(14, TagChipFontSize.spOf(2))
        assertEquals(12, TagChipFontSize.spOf(99))
        assertEquals(12, TagChipFontSize.spOf(-1))
        assertEquals(1, TagChipFontSize.restoreIndex(99))
        assertEquals(0, TagChipFontSize.step(0, -1))
        assertEquals(2, TagChipFontSize.step(2, 1))
        assertEquals(2, TagChipFontSize.step(1, 1))
        assertEquals("小", TagChipFontSize.label(0))
        assertEquals("中", TagChipFontSize.label(1))
        assertEquals("大", TagChipFontSize.label(2))
        assertTrue(TagChipFontSize.spOf(0) < TagChipFontSize.spOf(1))
        assertTrue(TagChipFontSize.spOf(1) < TagChipFontSize.spOf(2))
    }

    @Test fun mangaSettingRowHeightRules() {
        assertEquals("setting_row_height", MangaSettingRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), MangaSettingRowHeight.LABELS)
        assertEquals(listOf(36, 44, 52), MangaSettingRowHeight.DP_VALUES)
        assertEquals(1, MangaSettingRowHeight.DEFAULT_INDEX)
        assertEquals(44, MangaSettingRowHeight.DEFAULT_DP)
        assertEquals(36, MangaSettingRowHeight.dpOf(0))
        assertEquals(44, MangaSettingRowHeight.dpOf(1))
        assertEquals(52, MangaSettingRowHeight.dpOf(2))
        assertEquals(44, MangaSettingRowHeight.dpOf(99))
        assertEquals(44, MangaSettingRowHeight.dpOf(-1))
        assertEquals(1, MangaSettingRowHeight.restoreIndex(99))
        assertEquals(0, MangaSettingRowHeight.step(0, -1))
        assertEquals(2, MangaSettingRowHeight.step(2, 1))
        assertEquals(2, MangaSettingRowHeight.step(1, 1))
        assertEquals("紧凑", MangaSettingRowHeight.label(0))
        assertEquals("标准", MangaSettingRowHeight.label(1))
        assertEquals("宽松", MangaSettingRowHeight.label(2))
        assertTrue(MangaSettingRowHeight.dpOf(0) < MangaSettingRowHeight.dpOf(1))
        assertTrue(MangaSettingRowHeight.dpOf(1) < MangaSettingRowHeight.dpOf(2))
    }

    @Test fun novelSettingRowHeightRules() {
        assertEquals("setting_row_height", NovelSettingRowHeight.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), NovelSettingRowHeight.LABELS)
        assertEquals(listOf(36, 44, 52), NovelSettingRowHeight.DP_VALUES)
        assertEquals(1, NovelSettingRowHeight.DEFAULT_INDEX)
        assertEquals(44, NovelSettingRowHeight.DEFAULT_DP)
        assertEquals(36, NovelSettingRowHeight.dpOf(0))
        assertEquals(44, NovelSettingRowHeight.dpOf(1))
        assertEquals(52, NovelSettingRowHeight.dpOf(2))
        assertEquals(44, NovelSettingRowHeight.dpOf(99))
        assertEquals(44, NovelSettingRowHeight.dpOf(-1))
        assertEquals(1, NovelSettingRowHeight.restoreIndex(99))
        assertEquals(0, NovelSettingRowHeight.step(0, -1))
        assertEquals(2, NovelSettingRowHeight.step(2, 1))
        assertEquals(2, NovelSettingRowHeight.step(1, 1))
        assertEquals("紧凑", NovelSettingRowHeight.label(0))
        assertEquals("标准", NovelSettingRowHeight.label(1))
        assertEquals("宽松", NovelSettingRowHeight.label(2))
        assertTrue(NovelSettingRowHeight.dpOf(0) < NovelSettingRowHeight.dpOf(1))
        assertTrue(NovelSettingRowHeight.dpOf(1) < NovelSettingRowHeight.dpOf(2))
    }
}
