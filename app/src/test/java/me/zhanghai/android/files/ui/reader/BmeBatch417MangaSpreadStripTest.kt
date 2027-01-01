package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.reader.MangaPaging
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第417批：漫画双页与条漫模式提示纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。 */
class BmeBatch417MangaSpreadStripTest {

    @Test fun bubblePageTextDualAndCover() {
        // 双页无封面：跨页区间与静止行头同口径
        assertEquals("1-2 / 20", ReaderPageLine.bubblePageText417(0, 20, 2, false))
        assertEquals("3-4 / 20", ReaderPageLine.bubblePageText417(2, 20, 2, false))
        // 跨页第二页拖动回落同跨页区间（不报第二页单页号）
        assertEquals("3-4 / 20", ReaderPageLine.bubblePageText417(3, 20, 2, false))
        // 末跨页满两页显区间
        assertEquals("19-20 / 20", ReaderPageLine.bubblePageText417(18, 20, 2, false))
        // 奇数尾跨页仅一页回落单页
        assertEquals("5 / 5", ReaderPageLine.bubblePageText417(4, 5, 2, false))
        // 封面单独一页：首跨页仅封面回落单页，其后区间
        assertEquals("1 / 5", ReaderPageLine.bubblePageText417(0, 5, 2, true))
        assertEquals("2-3 / 5", ReaderPageLine.bubblePageText417(1, 5, 2, true))
        assertEquals("2-3 / 5", ReaderPageLine.bubblePageText417(2, 5, 2, true))
        // 单页与条漫恒单页口径
        assertEquals("5 / 20", ReaderPageLine.bubblePageText417(4, 20, 1, false))
        assertEquals("5 / 20", ReaderPageLine.bubblePageText417(4, 20, 1, true))
        // 无总页与越界钳制
        assertEquals("", ReaderPageLine.bubblePageText417(0, 0, 2, false))
        // 越界双页钳到末页所在跨页 [18, 19]，显区间而非末页单页号
        assertEquals("19-20 / 20", ReaderPageLine.bubblePageText417(99, 20, 2, false))
        assertEquals("20 / 20", ReaderPageLine.bubblePageText417(99, 20, 1, false))
    }

    @Test fun stripCurrentPageMiddle() {
        // 中线在第二项内取第二项（长页已读到尾部时报当前正读页）
        assertEquals(1, ReaderPageLine.stripCurrentPage417(0, listOf(0, 1, 2), 1, 20))
        // 中线在首项内取首项
        assertEquals(0, ReaderPageLine.stripCurrentPage417(0, listOf(0, 1, 2), 0, 20))
        // 中线项不在可见集合回首可见项
        assertEquals(2, ReaderPageLine.stripCurrentPage417(2, listOf(2, 3), 9, 20))
        // 无可见项回首可见项
        assertEquals(3, ReaderPageLine.stripCurrentPage417(3, emptyList(), 7, 20))
        // 越界中线与首可见项钳制
        assertEquals(19, ReaderPageLine.stripCurrentPage417(18, listOf(18, 19), 99, 20))
        assertEquals(0, ReaderPageLine.stripCurrentPage417(-5, listOf(0, 1), -9, 20))
        // 无总页回 0、负总页回 0
        assertEquals(0, ReaderPageLine.stripCurrentPage417(0, listOf(0), 0, 0))
        assertEquals(0, ReaderPageLine.stripCurrentPage417(0, listOf(0), 0, -3))
        // 单页总页恒 0
        assertEquals(0, ReaderPageLine.stripCurrentPage417(0, listOf(0), 0, 1))
    }

    @Test fun perSpreadOfMode417() {
        assertEquals(2, ReaderPageLine.perSpreadOfMode417(1))
        assertEquals(1, ReaderPageLine.perSpreadOfMode417(0))
        assertEquals(1, ReaderPageLine.perSpreadOfMode417(2))
        assertEquals(1, ReaderPageLine.perSpreadOfMode417(-1))
        assertEquals(1, ReaderPageLine.perSpreadOfMode417(99))
    }

    @Test fun regression414And367() {
        // 底栏静止行与气泡同走 spreadPageLabel367 / pageLabelAfterModeSwitch414，区间头一致
        assertEquals("3-4 / 20 · 约 10 分钟", ReaderPageLine.pageLabelAfterModeSwitch414(2, 20, ReaderPageLine.perSpreadOfMode417(1), false, "还剩 16 页", "约 10 分钟"))
        assertEquals("5 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(4, 20, ReaderPageLine.perSpreadOfMode417(2), false, "", ""))
        assertEquals("5 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(4, 20, ReaderPageLine.perSpreadOfMode417(0), false, "", ""))
        // 步进与落点同源回归（perSpread 由 perSpreadOfMode417 喂入）
        assertEquals(4, MangaPaging.stepPage367(2, 20, ReaderPageLine.perSpreadOfMode417(1), false, 1))
        assertEquals(3, MangaPaging.stepPage367(2, 5, ReaderPageLine.perSpreadOfMode417(0), false, 1))
        assertTrue(MangaPaging.canStep367(0, 20, ReaderPageLine.perSpreadOfMode417(1), false, 1))
        assertFalse(MangaPaging.canStep367(18, 20, ReaderPageLine.perSpreadOfMode417(1), false, 1))
        // 气泡 fraction 第414批回归
        assertEquals(0.95f, ReaderPageLine.bubbleFraction414(0, 20, true), 0.0001f)
        assertEquals(0.05f, ReaderPageLine.bubbleFraction414(0, 20, false), 0.0001f)
        // 模式标签第414/266批回归
        assertEquals("双页", ReaderPageLine.modeLabel(1))
        assertEquals("条漫", ReaderPageLine.modeLabel(2))
        assertFalse(ReaderPageLine.shouldShowModeLabel414(1, true))
        assertTrue(ReaderPageLine.shouldShowModeLabel414(2, false))
    }
}
