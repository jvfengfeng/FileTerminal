package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第128批 漫画阅读模式边界纯逻辑单测（条漫到底完整可见 + 条漫像素预算采样；手工复算）。 */
class BmeBatch128MangaBoundaryTest {

    @Test fun stripFullyVisibleRequiresLastItemComplete() {
        // 手工复算：total=20、视口高 800。末页刚露头（lastIdx=19、底边 1600>800）旧 firstVisible 口径误判，
        // 新口径须底边<=视口高才算到底；底边恰等视口高算完整可见；非末页可见不算；空书/视口高<=0 不算。
        assertFalse(MangaNextChapter.isStripFullyVisible(19, 1600, 800, 20))
        assertTrue(MangaNextChapter.isStripFullyVisible(19, 750, 800, 20))
        assertFalse(MangaNextChapter.isStripFullyVisible(18, 200, 800, 20))
        assertTrue(MangaNextChapter.isStripFullyVisible(19, 800, 800, 20))
        assertFalse(MangaNextChapter.isStripFullyVisible(0, 100, 800, 0))
        assertFalse(MangaNextChapter.isStripFullyVisible(4, 100, 0, 5))
        assertTrue(MangaNextChapter.isStripFullyVisible(0, 500, 800, 1))
        // 视口高度纯逻辑：end-start>0 取跨度；否则回退可见底边；负回退钳 0
        assertEquals(800, MangaNextChapter.stripViewportHeightPx(-20, 780, 1600))
        assertEquals(1600, MangaNextChapter.stripViewportHeightPx(0, 0, 1600))
        assertEquals(0, MangaNextChapter.stripViewportHeightPx(10, 5, -30))
        // 旧口径保留兼容（Batch66 锁定值不变）
        assertTrue(MangaNextChapter.isStripAtBottom(4, 5))
        assertFalse(MangaNextChapter.isStripAtBottom(3, 5))
    }

    @Test fun stripDecodeUsesPixelBudget() {
        // 手工复算（预算 8_000_000 像素）：1200x20000=24MP -> sample2（600x10000=6MP）；
        // 旧最长边 2400 对该图回 16（75x1250 不可读）。800x3000=2.4MP sample1；612x792 sample1；
        // 3000x4000=12MP ->2（3MP）；8000x6000=48MP ->4（3MP）。尺寸<=0 回退 1
        assertEquals(8_000_000L, ImageDecodeRules.MAX_STRIP_PIXELS)
        assertEquals(2, ImageDecodeRules.sampleSizeForStripPixels(1200, 20000))
        assertEquals(1, ImageDecodeRules.sampleSizeForStripPixels(800, 3000))
        assertEquals(1, ImageDecodeRules.sampleSizeForStripPixels(612, 792))
        assertEquals(2, ImageDecodeRules.sampleSizeForStripPixels(3000, 4000))
        assertEquals(4, ImageDecodeRules.sampleSizeForStripPixels(8000, 6000))
        assertEquals(16, ImageDecodeRules.sampleSize(1200, 20000, 2400))
        assertEquals(1, ImageDecodeRules.sampleSizeForStripPixels(0, 100))
        assertEquals(1, ImageDecodeRules.sampleSizeForStripPixels(100, 0))
        assertEquals(600 to 10000, ImageDecodeRules.sampledSize(1200, 20000, 2))
        assertEquals(24_000_000L, ImageDecodeRules.decodedBytes(1200, 20000, 2))
    }
}
