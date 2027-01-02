package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch519MangaSettingsPanelUiTest {

    @Test fun endpointDelegatesTo460() {
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, 5))
        assertFalse(ReaderPageLine.mangaStepIsMax519(0, 5))
        assertTrue(ReaderPageLine.mangaStepIsMin519(-2, 5))
        assertFalse(ReaderPageLine.mangaStepIsMin519(2, 5))
        assertFalse(ReaderPageLine.mangaStepIsMax519(2, 5))
        assertTrue(ReaderPageLine.mangaStepIsMax519(4, 5))
        assertTrue(ReaderPageLine.mangaStepIsMax519(9, 5))
        assertFalse(ReaderPageLine.mangaStepIsMin519(4, 5))
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, 1))
        assertTrue(ReaderPageLine.mangaStepIsMax519(0, 1))
        assertFalse(ReaderPageLine.mangaStepIsMin519(0, 0))
        assertFalse(ReaderPageLine.mangaStepIsMax519(0, 0))
        assertFalse(ReaderPageLine.mangaStepIsMin519(0, -3))
        assertEquals(NovelTopInfo.stepIndexIsMin460(0, 3), ReaderPageLine.mangaStepIsMin519(0, 3))
        assertEquals(NovelTopInfo.stepIndexIsMax460(2, 3), ReaderPageLine.mangaStepIsMax519(2, 3))
    }
    @Test fun stepButtonLabel519() {
        assertEquals("页边距（分页）增大，当前8dp", ReaderPageLine.mangaStepButtonLabel519("页边距（分页）", 1, "8dp", false, false))
        assertEquals("页边距（分页）减小，当前0dp（已是最小）", ReaderPageLine.mangaStepButtonLabel519("页边距（分页）", -1, "0dp", true, false))
        assertEquals("翻页间隔增大，当前20秒（已是最大）", ReaderPageLine.mangaStepButtonLabel519("翻页间隔", 1, "20秒", false, true))
        assertEquals("翻页间隔减小，当前3秒", ReaderPageLine.mangaStepButtonLabel519("翻页间隔", -1, "3秒", false, true))
        assertEquals("翻页间隔增大，当前3秒", ReaderPageLine.mangaStepButtonLabel519("翻页间隔", 1, "3秒", true, false))
        assertEquals("行高增大，当前标准", ReaderPageLine.mangaStepButtonLabel519(" 行高 ", 1, " 标准 ", false, false))
    }

    @Test fun levelCounts519() {
        assertEquals(5, MangaPageMargin.LEVELS_DP.size)
        assertEquals(4, MangaSpreadGap.LEVELS_DP.size)
        assertEquals(4, MangaStripWidth.PERCENTS.size)
        assertEquals(5, MangaStripSpacing.LEVELS_DP.size)
        assertEquals(5, MangaAutoPage.INTERVALS_SEC.size)
        assertEquals(3, MangaTapZone.LABELS.size)
        assertEquals(3, MangaTopBarFontSize.LABELS.size)
        assertEquals(3, MangaBookmarkFontSize.LABELS.size)
        assertEquals(3, MangaBookmarkRowHeight.LABELS.size)
        assertEquals(3, MangaTocRowHeight.LABELS.size)
        assertEquals(3, MangaBarFontSize.LABELS.size)
        assertEquals(4, MangaReadingTime.VALUES_SEC_PER_PAGE.size)
        assertEquals(3, MangaSettingRowHeight.LABELS.size)
    }

    @Test fun regression383_331_460_236() {
        assertEquals(false, MangaPageLabel.next(true))
        assertEquals(true, MangaPageLabel.shouldShow(true))
        assertEquals("页码显示开", MangaPageLabel.label(true))
        assertTrue(ReaderPageLine.shouldScrollSettingRow331(400, 200))
        assertFalse(ReaderPageLine.shouldScrollSettingRow331(200, 400))
        assertTrue(NovelTopInfo.stepIndexIsMin460(0, 4))
        assertFalse(NovelTopInfo.stepIndexIsMax460(0, 4))
        assertEquals("已选中", NovelTopInfo.toggleStateDescription460(true))
        assertEquals("未选中", NovelTopInfo.toggleStateDescription460(false))
        assertEquals("单页", ReaderPageLine.modeLabel(0))
        assertEquals("双页", ReaderPageLine.modeLabel(1))
        assertEquals("条漫", ReaderPageLine.modeLabel(2))
    }
}
