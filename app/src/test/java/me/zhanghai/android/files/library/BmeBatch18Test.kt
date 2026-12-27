package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.player.SubtitleTextSize
import me.zhanghai.android.files.ui.reader.MangaBackground
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch18Test {

    // ---- 任务 1 漫画背景色档位纯逻辑 ----
    @Test fun mangaBackgroundRules() {
        // 默认黑；非法存量回退默认黑
        assertEquals(0, MangaBackground.DEFAULT_INDEX)
        assertEquals(MangaBackground.DEFAULT_INDEX, MangaBackground.restoreIndex(99))
        assertEquals(MangaBackground.DEFAULT_INDEX, MangaBackground.restoreIndex(-1))
        assertEquals(2, MangaBackground.restoreIndex(2))
        // 循环切换：黑->深灰->白->黑
        assertEquals(1, MangaBackground.next(0))
        assertEquals(2, MangaBackground.next(1))
        assertEquals(0, MangaBackground.next(2))
        assertEquals(1, MangaBackground.next(99))
        // 文案与颜色值
        assertEquals("黑", MangaBackground.label(0))
        assertEquals("深灰", MangaBackground.label(1))
        assertEquals("白", MangaBackground.label(2))
        assertEquals("黑", MangaBackground.label(99))
        assertEquals(0xFF000000L, MangaBackground.colorArgb(0))
        assertEquals(0xFF222222L, MangaBackground.colorArgb(1))
        assertEquals(0xFFFFFFFFL, MangaBackground.colorArgb(2))
        assertEquals(0xFF000000L, MangaBackground.colorArgb(-5))
        // 仅白底为亮色（占位文字转黑口径）
        assertFalse(MangaBackground.isLight(0))
        assertFalse(MangaBackground.isLight(1))
        assertTrue(MangaBackground.isLight(2))
        assertFalse(MangaBackground.isLight(99))
        assertEquals("background", MangaBackground.PREF_KEY)
    }

    // ---- 任务 2 视频字幕字号档位纯逻辑 ----
    @Test fun subtitleTextSizeRules() {
        // 默认中档；非法存量回退中档
        assertEquals(1, SubtitleTextSize.DEFAULT_INDEX)
        assertEquals(SubtitleTextSize.DEFAULT_INDEX, SubtitleTextSize.restoreIndex(99))
        assertEquals(SubtitleTextSize.DEFAULT_INDEX, SubtitleTextSize.restoreIndex(-1))
        // 倍率：小 0.8 / 中 1.0 / 大 1.25 / 特大 1.5（小<MASKED_PERSON_001>=大<特大）
        assertEquals(0.8f, SubtitleTextSize.scaleOf(0), 0.0001f)
        assertEquals(1.0f, SubtitleTextSize.scaleOf(1), 0.0001f)
        assertEquals(1.25f, SubtitleTextSize.scaleOf(2), 0.0001f)
        assertEquals(1.5f, SubtitleTextSize.scaleOf(3), 0.0001f)
        assertEquals(1.0f, SubtitleTextSize.scaleOf(99), 0.0001f)
        // fractional = Media3 默认 0.0533 × 倍率
        assertEquals(0.0533f, SubtitleTextSize.fractionOf(1), 0.00001f)
        assertEquals(0.0533f * 0.8f, SubtitleTextSize.fractionOf(0), 0.00001f)
        assertEquals(0.0533f * 1.5f, SubtitleTextSize.fractionOf(3), 0.00001f)
        // 步进封顶、不回绕；next 即 +1 封顶
        assertEquals(0, SubtitleTextSize.step(0, -1))
        assertEquals(3, SubtitleTextSize.step(3, 1))
        assertEquals(2, SubtitleTextSize.step(1, 1))
        assertEquals(3, SubtitleTextSize.next(2))
        assertEquals(3, SubtitleTextSize.next(3))
        // 文案
        assertEquals("字幕小", SubtitleTextSize.label(0))
        assertEquals("字幕中", SubtitleTextSize.label(1))
        assertEquals("字幕大", SubtitleTextSize.label(2))
        assertEquals("字幕特大", SubtitleTextSize.label(3))
        assertEquals("字幕中", SubtitleTextSize.label(99))
        assertEquals("__subtitle_text_size__", SubtitleTextSize.PREF_KEY)
    }

    // ---- 任务 3 批量评分钳制与变更计数纯逻辑 ----
    @Test fun batchRatingRules() {
        // 钳制与既有单条 setRating 同口径：0~5
        assertEquals(0, BatchRating.clamp(0))
        assertEquals(5, BatchRating.clamp(5))
        assertEquals(5, BatchRating.clamp(99))
        assertEquals(0, BatchRating.clamp(-3))
        assertEquals(3, BatchRating.clamp(3))
        // 0=清除；文案
        assertTrue(BatchRating.isClear(0))
        assertTrue(BatchRating.isClear(-1))
        assertFalse(BatchRating.isClear(1))
        assertEquals("清除评分", BatchRating.label(0))
        assertEquals("清除评分", BatchRating.label(-2))
        assertEquals("3 星", BatchRating.label(3))
        assertEquals("5 星", BatchRating.label(99))
        // 变更判定：当前与目标均先钳制
        assertTrue(BatchRating.wouldChange(0, 4))
        assertFalse(BatchRating.wouldChange(4, 4))
        assertFalse(BatchRating.wouldChange(5, 99))
        assertFalse(BatchRating.wouldChange(0, -1))
        assertTrue(BatchRating.wouldChange(3, 0))
        // 变更计数：仅实际变化的条目计入；空批为 0；全同分为 0
        assertEquals(0, BatchRating.changedCount(emptyList(), 5))
        assertEquals(0, BatchRating.changedCount(listOf(5, 5), 5))
        assertEquals(2, BatchRating.changedCount(listOf(0, 5, 3), 5))
        assertEquals(2, BatchRating.changedCount(listOf(4, 4, 0), 0))
        assertEquals(3, BatchRating.changedCount(listOf(0, 1, 2), 99))
    }
}
