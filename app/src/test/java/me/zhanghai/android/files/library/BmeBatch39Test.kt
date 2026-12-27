package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.MangaBarVisible
import me.zhanghai.android.files.ui.reader.NovelTopBarFontSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch39Test {

    @Test fun gridSpacingRules() {
        assertEquals("grid_spacing", GridSpacing.PREF_KEY)
        assertEquals(listOf("紧凑", "标准", "宽松"), GridSpacing.LABELS)
        assertEquals(listOf(6, 10, 14), GridSpacing.HORIZONTAL_VALUES_DP)
        assertEquals(listOf(10, 14, 18), GridSpacing.VERTICAL_VALUES_DP)
        assertEquals(1, GridSpacing.DEFAULT_INDEX)
        assertEquals(10, GridSpacing.DEFAULT_HORIZONTAL_DP)
        assertEquals(14, GridSpacing.DEFAULT_VERTICAL_DP)
        assertEquals(6, GridSpacing.horizontalDpOf(0))
        assertEquals(10, GridSpacing.horizontalDpOf(1))
        assertEquals(14, GridSpacing.horizontalDpOf(2))
        assertEquals(10, GridSpacing.verticalDpOf(0))
        assertEquals(14, GridSpacing.verticalDpOf(1))
        assertEquals(18, GridSpacing.verticalDpOf(2))
        assertEquals(10, GridSpacing.horizontalDpOf(99))
        assertEquals(14, GridSpacing.verticalDpOf(99))
        assertEquals(10, GridSpacing.horizontalDpOf(-1))
        assertEquals(1, GridSpacing.restoreIndex(99))
        assertEquals(0, GridSpacing.step(0, -1))
        assertEquals(2, GridSpacing.step(2, 1))
        assertEquals(2, GridSpacing.step(1, 1))
        assertEquals("紧凑", GridSpacing.label(0))
        assertEquals("标准", GridSpacing.label(1))
        assertEquals("宽松", GridSpacing.label(2))
        assertTrue(GridSpacing.horizontalDpOf(0) < GridSpacing.horizontalDpOf(1))
        assertTrue(GridSpacing.horizontalDpOf(1) < GridSpacing.horizontalDpOf(2))
        assertTrue(GridSpacing.verticalDpOf(0) < GridSpacing.verticalDpOf(1))
        assertTrue(GridSpacing.verticalDpOf(1) < GridSpacing.verticalDpOf(2))
    }

    @Test fun mangaBarVisibleRules() {
        assertEquals("bar_visible", MangaBarVisible.PREF_KEY)
        assertTrue(MangaBarVisible.DEFAULT_ENABLED)
        // 手算口径：缺键默认开；存量按存值恢复；next 取反；shouldShow 与开关联动
        assertTrue(MangaBarVisible.restore(false, false))
        assertTrue(MangaBarVisible.restore(false, true))
        assertFalse(MangaBarVisible.restore(true, false))
        assertTrue(MangaBarVisible.restore(true, true))
        assertFalse(MangaBarVisible.next(true))
        assertTrue(MangaBarVisible.next(false))
        assertTrue(MangaBarVisible.shouldShow(true))
        assertFalse(MangaBarVisible.shouldShow(false))
        assertEquals("底栏显示开", MangaBarVisible.label(true))
        assertEquals("底栏显示关", MangaBarVisible.label(false))
    }

    @Test fun novelTopBarFontSizeRules() {
        assertEquals("top_bar_font_size", NovelTopBarFontSize.PREF_KEY)
        assertEquals(listOf("小", "中", "大"), NovelTopBarFontSize.LABELS)
        assertEquals(listOf(14, 16, 18), NovelTopBarFontSize.SP_VALUES)
        assertEquals(1, NovelTopBarFontSize.DEFAULT_INDEX)
        assertEquals(16, NovelTopBarFontSize.DEFAULT_SP)
        assertEquals(14, NovelTopBarFontSize.spOf(0))
        assertEquals(16, NovelTopBarFontSize.spOf(1))
        assertEquals(18, NovelTopBarFontSize.spOf(2))
        assertEquals(16, NovelTopBarFontSize.spOf(99))
        assertEquals(16, NovelTopBarFontSize.spOf(-1))
        assertEquals(12, NovelTopBarFontSize.secondarySp(0))
        assertEquals(14, NovelTopBarFontSize.secondarySp(1))
        assertEquals(16, NovelTopBarFontSize.secondarySp(2))
        assertEquals(1, NovelTopBarFontSize.restoreIndex(99))
        assertEquals(0, NovelTopBarFontSize.step(0, -1))
        assertEquals(2, NovelTopBarFontSize.step(2, 1))
        assertEquals(2, NovelTopBarFontSize.step(1, 1))
        assertEquals("小", NovelTopBarFontSize.label(0))
        assertEquals("中", NovelTopBarFontSize.label(1))
        assertEquals("大", NovelTopBarFontSize.label(2))
    }
}
