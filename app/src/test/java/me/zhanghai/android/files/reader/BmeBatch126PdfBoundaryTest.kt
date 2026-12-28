package me.zhanghai.android.files.reader

import me.zhanghai.android.files.ui.reader.PdfPageJump
import me.zhanghai.android.files.ui.reader.PdfThumbnails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第126批 PDF 阅读边界纯逻辑单测（手工复算见各断言注释）。 */
class BmeBatch126PdfBoundaryTest {

    @Test fun thumbSizePixelCap() {
        // 标准页 612x792=484704>60000 -> sqrt(60000/484704)=0.3519 -> (215,278)=59770px；旧口径仅钳最长边为 (278,360)=100080px
        assertEquals(215 to 278, PdfThumbnails.thumbSize(612, 792))
        // 正方形 360x360=129600>60000 -> sqrt(60000/129600)=0.6804 -> (244,244)=59536px（旧口径原样 360x360）
        assertEquals(244 to 244, PdfThumbnails.thumbSize(360, 360))
        // 极端宽页 10000x1000=10^7 -> sqrt(60000/10^7)=0.07746 -> (774,77) 再钳最长边 360: scale=360/774=0.4651 -> (360,35)
        assertEquals(360 to 35, PdfThumbnails.thumbSize(10000, 1000))
        // 极细长页 1x100000=100000>60000 -> sqrt(0.6)=0.7746 -> (1,77459) 再钳最长边 360 -> (1,360)
        assertEquals(1 to 360, PdfThumbnails.thumbSize(1, 100000))
        // 小页不放大、不改尺寸；非正输入回 1x1
        assertEquals(100 to 200, PdfThumbnails.thumbSize(100, 200))
        assertEquals(1 to 1, PdfThumbnails.thumbSize(0, 100))
        assertEquals(1 to 1, PdfThumbnails.thumbSize(100, -1))
        // 自定义上限：200x200=40000>10000 -> sqrt(0.25)=0.5 -> (100,100)
        assertEquals(100 to 100, PdfThumbnails.thumbSize(200, 200, maxPixels = 10_000))
    }

    @Test fun pageJumpExtremes() {
        // 1 基输入钳到 [0,total-1]：0/负数/极小 -> 0；超尾/9 位最大值 -> total-1；空/非数字/未知总页 -> null 不跳转
        assertEquals(0, PdfPageJump.targetPage("1", 10))
        assertEquals(0, PdfPageJump.targetPage("0", 10))
        assertEquals(0, PdfPageJump.targetPage("-5", 10))
        assertEquals(9, PdfPageJump.targetPage("10", 10))
        assertEquals(9, PdfPageJump.targetPage("11", 10))
        assertEquals(9, PdfPageJump.targetPage("999999999", 10))
        assertEquals(4, PdfPageJump.targetPage(" 5 ", 10))
        assertNull(PdfPageJump.targetPage("", 10))
        assertNull(PdfPageJump.targetPage("abc", 10))
        assertNull(PdfPageJump.targetPage(null, 10))
        assertNull(PdfPageJump.targetPage("3", 0))
        assertNull(PdfPageJump.targetPage("3", -1))
        // 回填展示：越界索引钳制后 +1；零页回 1（输入框占位口径）
        assertEquals(1, PdfPageJump.displayPage(-3, 10))
        assertEquals(10, PdfPageJump.displayPage(99, 10))
        assertEquals(5, PdfPageJump.displayPage(4, 10))
        assertEquals(1, PdfPageJump.displayPage(0, 0))
    }

    @Test fun zeroAndHugePageCounts() {
        // 零页/负页数：窗口空、批次 0、标签仍安全（不构造倒置区间）
        assertTrue(PdfThumbnails.loadWindow(0, 0).isEmpty())
        assertTrue(PdfThumbnails.loadWindow(5, -2).isEmpty())
        assertEquals(0, PdfThumbnails.batchCount(0))
        assertEquals(0, PdfThumbnails.batchOf(3, 0))
        assertEquals("第 1/0 批 · 共 0 页", PdfThumbnails.batchLabel(0, 0))
        // 末页窗口与批次：100 页第 99 页在批次 4（96..99）
        assertEquals(96..99, PdfThumbnails.loadWindow(99, 100).toList().let { it.first()..it.last() })
        assertEquals(4, PdfThumbnails.batchOf(99, 100))
        // 进度恢复越界钳制（ReaderBounds）：超尾钳末页、负数钳 0、零页回 0
        assertEquals(9, ReaderBounds.pageIndexClamped(99, 10))
        assertEquals(0, ReaderBounds.pageIndexClamped(-1, 10))
        assertEquals(0, ReaderBounds.pageIndexClamped(5, 0))
        assertTrue(ReaderBounds.pdfZeroPages(0))
        assertTrue(ReaderBounds.pdfZeroPages(-1))
    }
}
