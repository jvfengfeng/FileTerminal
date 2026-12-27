package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 第 98 批：漫画横滑翻页门禁（GestureSwipeGate）+ 放大口径复核（MangaZoomLock）。
 * 放大后翻页滑动关闭防拖走放大页；未放大保持原翻页体验。
 */
class BmeBatch98GestureSwipeGateTest {

    @Test fun allowPagerSwipeOnlyWhenNotZoomed() {
        // 手工核算：isZoomed = clamp(scale) > 1.0 + 0.001（epsilon）。
        // 1.0 -> clamp 1.0，不 > 1.001 -> allow=true。
        assertTrue(GestureSwipeGate.allowPagerSwipe(1.0f))
        assertTrue(GestureSwipeGate.pagerUserScrollEnabled(1.0f))
        // 2.0（双击倍率）-> 放大 -> allow=false。
        assertFalse(GestureSwipeGate.allowPagerSwipe(2.0f))
        assertFalse(GestureSwipeGate.pagerUserScrollEnabled(2.0f))
        // 4.0（上限）-> 放大 -> false。1.002 -> 1.002>1.001 -> 放大 -> false。
        assertFalse(GestureSwipeGate.allowPagerSwipe(4.0f))
        assertFalse(GestureSwipeGate.allowPagerSwipe(1.002f))
        // 低于下限 0.5 -> clamp 到 1.0 -> 非放大 -> true。非有限数 -> clamp 回退 1.0 -> true。
        assertTrue(GestureSwipeGate.allowPagerSwipe(0.5f))
        assertTrue(GestureSwipeGate.allowPagerSwipe(Float.NaN))
    }

    @Test fun zoomLockScaleRulesUnchanged() {
        // 手工核算（既有口径回归）：双击切换 1.0<->2.0；翻页保持仅锁定开时保留。
        assertEquals(2.0f, MangaZoomLock.toggleOnDoubleTap(1.0f), 0.0001f)
        assertEquals(1.0f, MangaZoomLock.toggleOnDoubleTap(2.0f), 0.0001f)
        assertEquals(2.0f, MangaZoomLock.scaleOnPageChange(2.0f, true), 0.0001f)
        assertEquals(1.0f, MangaZoomLock.scaleOnPageChange(2.0f, false), 0.0001f)
        // 钳制：5.0 -> 4.0；0.5 -> 1.0；NaN -> 1.0。
        assertEquals(4.0f, MangaZoomLock.clamp(5.0f), 0.0001f)
        assertEquals(1.0f, MangaZoomLock.clamp(0.5f), 0.0001f)
        assertEquals(1.0f, MangaZoomLock.clamp(Float.NaN), 0.0001f)
    }
}
