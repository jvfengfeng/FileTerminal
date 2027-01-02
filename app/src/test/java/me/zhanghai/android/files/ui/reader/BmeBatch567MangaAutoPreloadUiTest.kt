
package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第567批：漫画阅读器自动翻页与预加载提示界面 UI 复查纯逻辑（手工核算）。
// 1) MangaAutoPage.intervalRowUsable567/intervalRowMismatchSuffix567：翻页间隔行可用门（开且分页才生效）。
// 2) MangaAutoPage.loadingContentDescription567：页面加载占位读屏（第 N 页加载中）。
// 既有口径回归：20 自动翻页判定与档位、59 预加载窗口、519 步进端点、560 模式门尾缀。
class BmeBatch567MangaAutoPreloadUiTest {

    @Test fun intervalGate567() {
        // 开且分页（单页 mode=0/双页 mode=1）可用、无尾缀（与 560 模式门同分工）
        assertTrue(MangaAutoPage.intervalRowUsable567(true, 0))
        assertTrue(MangaAutoPage.intervalRowUsable567(true, 1))
        assertEquals("", MangaAutoPage.intervalRowMismatchSuffix567(true, 0))
        assertEquals("", MangaAutoPage.intervalRowMismatchSuffix567(true, 1))
        // 未开启不可用（先判开启再判模式：关+条漫回未开启句不双报）
        assertFalse(MangaAutoPage.intervalRowUsable567(false, 0))
        assertEquals("（自动翻页未开启）", MangaAutoPage.intervalRowMismatchSuffix567(false, 0))
        assertEquals("（自动翻页未开启）", MangaAutoPage.intervalRowMismatchSuffix567(false, 2))
        // 开但条漫不可用（shouldAdvance 条漫恒 false 同口径）
        assertFalse(MangaAutoPage.intervalRowUsable567(true, 2))
        assertEquals("（仅分页模式可用）", MangaAutoPage.intervalRowMismatchSuffix567(true, 2))
        // 未知 mode（非 2）按分页口径与 shouldAdvance 的 mode!=2 一致
        assertTrue(MangaAutoPage.intervalRowUsable567(true, 99))
        assertEquals("", MangaAutoPage.intervalRowMismatchSuffix567(true, 99))
    }

    @Test fun loadingDesc567() {
        // 一基页码与页图「第 N 页」同源；负索引钳到第 1 页不报第 0 页
        assertEquals("第 1 页加载中", MangaAutoPage.loadingContentDescription567(0))
        assertEquals("第 5 页加载中", MangaAutoPage.loadingContentDescription567(4))
        assertEquals("第 128 页加载中", MangaAutoPage.loadingContentDescription567(127))
        assertEquals("第 1 页加载中", MangaAutoPage.loadingContentDescription567(-3))
    }

    @Test fun regression20_59_519_560() {
        // 20：自动翻页判定与档位本体不变（567 只给间隔行加门，不动推进逻辑）
        assertTrue(MangaAutoPage.shouldAdvance(true, 0, 0, 10, false))
        assertFalse(MangaAutoPage.shouldAdvance(true, 2, 0, 10, false))
        assertFalse(MangaAutoPage.shouldAdvance(false, 0, 0, 10, false))
        assertFalse(MangaAutoPage.shouldAdvance(true, 0, 9, 10, false))
        assertEquals(5, MangaAutoPage.secondsOf(MangaAutoPage.DEFAULT_INDEX))
        assertEquals("5秒", MangaAutoPage.label(MangaAutoPage.DEFAULT_INDEX))
        assertEquals("自动翻页开", MangaAutoPage.enabledLabel(true))
        assertEquals("自动翻页关", MangaAutoPage.enabledLabel(false))
        // 59：预加载窗口口径不变（567 只给占位圈补读屏，不动预加载范围）
        assertEquals(listOf(1, 2), me.zhanghai.android.files.reader.MangaPreload.pagesForPager(0, 1, 10, false))
        assertEquals(listOf(1, 2, 3), me.zhanghai.android.files.reader.MangaPreload.pagesForStrip(0, 10))
        assertEquals(emptyList<Int>(), me.zhanghai.android.files.reader.MangaPreload.missingPages(listOf(1, 2), setOf(1, 2), 10))
        // 519：间隔步进端点禁用照常（567 门与其叠加不替代：至端仍由 519 判定）
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, MangaAutoPage.INTERVALS_SEC.size))
        assertTrue(ReaderPageLine.mangaStepIsMax519(MangaAutoPage.INTERVALS_SEC.size - 1, MangaAutoPage.INTERVALS_SEC.size))
        assertFalse(ReaderPageLine.mangaStepIsMin519(MangaAutoPage.DEFAULT_INDEX, MangaAutoPage.INTERVALS_SEC.size))
        // 560：模式门尾缀本体不变（567 间隔尾缀为其同分工新增句，不改 560 三行口径）
        assertEquals("（仅对应模式可用）", MangaZoomLock.rowModeMismatchSuffix560(false))
        assertEquals("", MangaZoomLock.rowModeMismatchSuffix560(true))
        assertTrue(MangaZoomLock.spreadGapRowUsable560(1))
        assertFalse(MangaZoomLock.spreadGapRowUsable560(0))
        assertTrue(MangaZoomLock.stripRowUsable560(2))
    }
}
