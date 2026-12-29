package me.zhanghai.android.files.coil

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

// 第206批：PDF 页面取数边界纯逻辑单测（断言手工复算）。
class BmeBatch206PdfPageBoundsTest {

    @Test fun pageIndexClampsToTotal() {
        // 手工复算：总页 10 -> 合法区间 [0,9]；负数钳 0、超限钳 9、恰末页原样
        assertEquals(0, PdfPageBounds.pageIndex(-5, 10))
        assertEquals(0, PdfPageBounds.pageIndex(0, 10))
        assertEquals(9, PdfPageBounds.pageIndex(9, 10))
        assertEquals(9, PdfPageBounds.pageIndex(99, 10))
        assertEquals(4, PdfPageBounds.pageIndex(4, 10))
        // 总页未知或为 0 时返回 null，调用方显式失败而非越界抛异常
        assertNull(PdfPageBounds.pageIndex(0, 0))
        assertNull(PdfPageBounds.pageIndex(3, -2))
    }

    @Test fun srcSizeRequiresPositive() {
        assertEquals(612 to 792, PdfPageBounds.srcSize(612, 792))
        // 任一边非正返回 null（旧口径只校验宽度且误查了两次宽度，高度为 0 会漏过）
        assertNull(PdfPageBounds.srcSize(0, 792))
        assertNull(PdfPageBounds.srcSize(612, 0))
        assertNull(PdfPageBounds.srcSize(-1, 792))
        assertNull(PdfPageBounds.srcSize(612, -3))
    }

    @Test fun dstSizeRequiresPositiveResult() {
        // 612x792 缩放 0.5 -> (306,396)
        assertEquals(306 to 396, PdfPageBounds.dstSize(612, 792, 0.5))
        // 未缩放原样
        assertEquals(612 to 792, PdfPageBounds.dstSize(612, 792, 1.0))
        // 极小缩放 1x1 页缩放 0.4 -> 0.4 舍入为 0，按调用方口径返回 null 表示显式失败（旧断言误写 (1,1)）
        assertNull(PdfPageBounds.dstSize(1, 1, 0.4))
        // 真正舍入到 1px 的合法情形：2x2 页缩放 0.4 -> 0.8 舍入为 1，返回 (1,1)
        assertEquals(1 to 1, PdfPageBounds.dstSize(2, 2, 0.4))
        // 缩放后任一边为 0 返回 null（旧口径直接 createBitmap(0) 抛错），如 1x100 页缩放 0.004 -> (0,0)
        assertNull(PdfPageBounds.dstSize(1, 100, 0.004))
        // 源尺寸非法或缩放非正/非有限返回 null
        assertNull(PdfPageBounds.dstSize(0, 100, 1.0))
        assertNull(PdfPageBounds.dstSize(100, 0, 1.0))
        assertNull(PdfPageBounds.dstSize(100, 100, 0.0))
        assertNull(PdfPageBounds.dstSize(100, 100, -1.0))
        assertNull(PdfPageBounds.dstSize(100, 100, Double.NaN))
        assertNull(PdfPageBounds.dstSize(100, 100, Double.POSITIVE_INFINITY))
        // 钳制后仍为正尺寸：区间检查与非法标记一致
        assertTrue(PdfPageBounds.pageIndex(50, 10) == 9)
    }
}
