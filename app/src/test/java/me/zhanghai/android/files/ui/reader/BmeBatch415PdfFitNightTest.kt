package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第415批：PDF 夜间反色与页面适配提示纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。 */
class BmeBatch415PdfFitNightTest {
    @Test fun nightLabelAndStateDesc415() {
        assertEquals("夜间", PdfFitNight415.nightLabel415(true))
        assertEquals("日间", PdfFitNight415.nightLabel415(false))
        assertEquals("夜间反色已开", PdfFitNight415.nightStateDesc415(true))
        assertEquals("夜间反色已关", PdfFitNight415.nightStateDesc415(false))
        assertEquals(2, PdfFitNight415.nightLabel415(true).length)
        assertEquals(2, PdfFitNight415.nightLabel415(false).length)
        assertEquals(6, PdfFitNight415.nightStateDesc415(true).length)
        assertEquals(6, PdfFitNight415.nightStateDesc415(false).length)
    }
    @Test fun fitLabelAndNormalize415() {
        assertEquals("适应宽度", PdfFitNight415.fitLabel415(0))
        assertEquals("适应高度", PdfFitNight415.fitLabel415(1))
        assertEquals("适应页面", PdfFitNight415.fitLabel415(2))
        assertEquals("适应宽度", PdfFitNight415.fitLabel415(-1))
        assertEquals("适应页面", PdfFitNight415.fitLabel415(2))
        assertEquals("适应宽度", PdfFitNight415.fitLabel415(99))
        assertEquals(0, PdfFitNight415.normalizeFit415(0))
        assertEquals(1, PdfFitNight415.normalizeFit415(1))
        assertEquals(2, PdfFitNight415.normalizeFit415(2))
        assertEquals(0, PdfFitNight415.normalizeFit415(-5))
        assertEquals(2, PdfFitNight415.normalizeFit415(9))
    }
    @Test fun fitOptionText415() {
        assertEquals("● 适应宽度", PdfFitNight415.fitOptionText415(0, true))
        assertEquals("适应宽度", PdfFitNight415.fitOptionText415(0, false))
        assertEquals("● 适应高度", PdfFitNight415.fitOptionText415(1, true))
        assertEquals("适应页面", PdfFitNight415.fitOptionText415(2, false))
        assertEquals("● 适应页面", PdfFitNight415.fitOptionText415(2, true))
        assertEquals("● 适应宽度", PdfFitNight415.fitOptionText415(99, true))
    }
    @Test fun pageAfterFitChange415() {
        // 合法页原样（LaunchedEffect 以 defaultPage(currentPage) 重载，切适配不漂移）
        assertEquals(0, PdfFitNight415.pageAfterFitChange415(0, 20))
        assertEquals(4, PdfFitNight415.pageAfterFitChange415(4, 20))
        assertEquals(19, PdfFitNight415.pageAfterFitChange415(19, 20))
        // 越界钳到末页与首页（经 displayPage 钳制后减一）
        assertEquals(19, PdfFitNight415.pageAfterFitChange415(99, 20))
        assertEquals(0, PdfFitNight415.pageAfterFitChange415(-3, 20))
        // 无总页回 0（displayPage 无总页回 1 基 1，减一为 0）
        assertEquals(0, PdfFitNight415.pageAfterFitChange415(0, 0))
        assertEquals(0, PdfFitNight415.pageAfterFitChange415(5, 0))
        assertEquals(0, PdfFitNight415.pageAfterFitChange415(5, -1))
    }
    @Test fun regression332_379_388() {
        assertTrue(PdfPageJump.canOpenJump379(10, true))
        assertFalse(PdfPageJump.canOpenJump379(0, true))
        assertFalse(PdfPageJump.canOpenJump379(10, false))
        assertEquals("页码（1..30）", PdfPageJump.jumpFieldLabel388(30))
        assertEquals("页码", PdfPageJump.jumpFieldLabel388(0))
        assertEquals("超出范围会自动钳到第一页或最后一页。", PdfPageJump.jumpHelperText388())
        assertEquals(5, PdfPageJump.displayPage(4, 20))
        assertEquals(20, PdfPageJump.displayPage(99, 20))
        assertEquals("点击打开跳页", PdfPageJump.pageLineStateDesc388(true))
        assertEquals("", PdfPageJump.pageLineStateDesc388(false))
        assertFalse(PdfPageJump.shouldShowMeasuredTopLine332(400, 96))
        assertTrue(PdfPageJump.shouldShowMeasuredTopLine332(600, 96))
    }
}
