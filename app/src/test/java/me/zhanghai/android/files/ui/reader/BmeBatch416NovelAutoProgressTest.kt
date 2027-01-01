package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.reader.ChapterProgress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch416NovelAutoProgressTest {

    @Test fun autoScrollThreeStateLabels() {
        assertEquals("开启自动滚动", AutoScrollSettings.iconDescription416(false, false))
        assertEquals("开启自动滚动", AutoScrollSettings.iconDescription416(false, true))
        assertEquals("恢复自动滚动", AutoScrollSettings.iconDescription416(true, true))
        assertEquals("暂停自动滚动", AutoScrollSettings.iconDescription416(true, false))
        assertEquals("自动滚动已关闭", AutoScrollSettings.stateDescription416(false, false))
        assertEquals("自动滚动已关闭", AutoScrollSettings.stateDescription416(false, true))
        assertEquals("自动滚动已暂停", AutoScrollSettings.stateDescription416(true, true))
        assertEquals("自动滚动已开启", AutoScrollSettings.stateDescription416(true, false))
        assertEquals("关闭", AutoScrollSettings.toggleLabel416(false, false))
        assertEquals("关闭", AutoScrollSettings.toggleLabel416(false, true))
        assertEquals("已暂停", AutoScrollSettings.toggleLabel416(true, true))
        assertEquals("开启", AutoScrollSettings.toggleLabel416(true, false))
        assertEquals("", AutoScrollSettings.bottomHint416(false, false))
        assertEquals("", AutoScrollSettings.bottomHint416(false, true))
        assertEquals("自动滚动已暂停（点按正文恢复）", AutoScrollSettings.bottomHint416(true, true))
        assertEquals("自动滚动中", AutoScrollSettings.bottomHint416(true, false))
    }

    @Test fun autoScrollStalledFrames() {
        assertEquals(30, AutoScrollSettings.ZERO_MAX_FRAMES416)
        assertFalse(AutoScrollSettings.isStalled416(0, 0))
        assertFalse(AutoScrollSettings.isStalled416(0, 29))
        assertTrue(AutoScrollSettings.isStalled416(0, 30))
        assertTrue(AutoScrollSettings.isStalled416(0, 31))
        assertTrue(AutoScrollSettings.isStalled416(-1, 30))
        assertFalse(AutoScrollSettings.isStalled416(1, 30))
        assertFalse(AutoScrollSettings.isStalled416(100, 99))
    }

    @Test fun bottomCountTextIncludesPercent416() {
        assertEquals("1 / 10 · 0%", NovelTopInfo.bottomCountText416(0, 10, 0f))
        assertEquals("3 / 10 · 25%", NovelTopInfo.bottomCountText416(2, 10, 0.5f))
        assertEquals("3 / 10 · 21%", NovelTopInfo.bottomCountText416(2, 10, 0.01f))
        assertEquals("10 / 10 · 100%", NovelTopInfo.bottomCountText416(9, 10, 1f))
        assertEquals("10 / 10 · 99%", NovelTopInfo.bottomCountText416(9, 10, 0.9f))
        assertEquals("", NovelTopInfo.bottomCountText416(0, 0, 0.5f))
        assertEquals("", NovelTopInfo.bottomCountText416(0, -3, 0.5f))
        assertEquals("10 / 10 · 90%", NovelTopInfo.bottomCountText416(99, 10, 0f))
        assertEquals("1 / 10 · 0%", NovelTopInfo.bottomCountText416(-5, 10, Float.NaN))
    }

    @Test fun regression301And370() {
        assertEquals(25, ChapterProgress.overallPercent(2, 10, 0.5f))
        assertEquals(21, ChapterProgress.overallPercent(2, 10, 0.01f))
        assertEquals(100, ChapterProgress.overallPercent(9, 10, 1f))
        assertEquals(99, ChapterProgress.overallPercent(9, 10, 0.9f))
        assertFalse(NovelTopInfo.shouldShowBottomChapterCount370(true))
        assertTrue(NovelTopInfo.shouldShowBottomChapterCount370(false))
        assertEquals(20, AutoScrollSettings.restoreSpeed(10))
        assertEquals(1, AutoScrollSettings.stepPxPerFrame(60))
        assertEquals(2, AutoScrollSettings.stepPxPerFrame(120))
    }
}
