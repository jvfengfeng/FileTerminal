package me.zhanghai.android.files.ui.reader

import me.zhanghai.android.files.reader.MangaPaging
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第528批：漫画阅读器页码跳转弹窗 UI 复查纯逻辑（手工核算）。
// 1) jumpCanSubmit528：以 MangaPaging.pageFromInput 权威解析同源判定——可解析才可跳转（空输入恒禁用）。
// 2) jumpCurrentLine528：弹窗内当前页/总页说明行（与底栏页码行 displayPage 同源钳制）。
// 既有口径回归：432 跳转标签与越界钳制说明、351 滑杆读屏、358/417 双页气泡、\n// 367 双页区间页码、414 切模式页码、519 步进端点、PDF 388 跳页标签分工。
class BmeBatch528MangaPageJumpUiTest {

    @Test fun jumpCanSubmit528Gate() {
        // 合法输入（含越界钳制档）真：与 pageFromInput 同判
        assertTrue(ReaderPageLine.jumpCanSubmit528("1", 20))
        assertTrue(ReaderPageLine.jumpCanSubmit528("20", 20))
        assertTrue(ReaderPageLine.jumpCanSubmit528("999", 20)) // 钳到末页，432 说明口径
        assertTrue(ReaderPageLine.jumpCanSubmit528("0", 20)) // 钳到首页
        assertTrue(ReaderPageLine.jumpCanSubmit528(" 5 ", 20))
        // 空/空白/非法/无总页恒假（防静默关窗假报）
        assertFalse(ReaderPageLine.jumpCanSubmit528("", 20))
        assertFalse(ReaderPageLine.jumpCanSubmit528("   ", 20))
        assertFalse(ReaderPageLine.jumpCanSubmit528(null, 20))
        assertFalse(ReaderPageLine.jumpCanSubmit528("abc", 20))
        assertFalse(ReaderPageLine.jumpCanSubmit528("5", 0))
        assertFalse(ReaderPageLine.jumpCanSubmit528("5", -3))
        // 与权威解析逐值同判 + 回填值恒可提交（弹窗打开即回填当前页）
        assertEquals(MangaPaging.pageFromInput("7", 20) != null, ReaderPageLine.jumpCanSubmit528("7", 20))
        assertTrue(ReaderPageLine.jumpCanSubmit528(MangaPaging.displayPage(4, 20).toString(), 20))
    }

    @Test fun jumpCurrentLine528Text() {
        assertEquals("当前第 5 / 20 页", ReaderPageLine.jumpCurrentLine528(4, 20))
        assertEquals("当前第 1 / 20 页", ReaderPageLine.jumpCurrentLine528(0, 20))
        assertEquals("当前第 20 / 20 页", ReaderPageLine.jumpCurrentLine528(19, 20))
        // 越界钳制与 displayPage 同源
        assertEquals("当前第 1 / 20 页", ReaderPageLine.jumpCurrentLine528(-5, 20))
        assertEquals("当前第 20 / 20 页", ReaderPageLine.jumpCurrentLine528(99, 20))
        // 无总页回空串不占行
        assertEquals("", ReaderPageLine.jumpCurrentLine528(0, 0))
        assertEquals("", ReaderPageLine.jumpCurrentLine528(3, -2))
    }

    @Test fun regression432_351_367_414_417_519() {
        // 432：跳转标签与钳制说明逐字不变
        assertEquals("页码（1..20）", ReaderPageLine.jumpFieldLabel432(20))
        assertEquals("页码", ReaderPageLine.jumpFieldLabel432(0))
        assertEquals("超出范围会自动钳到第一页或最后一页。", ReaderPageLine.jumpHelperText432())
        // 底栏页码合并口径（84 既有）：剩余时间优先于剩余页数、无总页空串
        assertEquals("5 / 20", ReaderPageLine.merged(4, 20, "", ""))
        assertEquals("5 / 20 · 约2分钟", ReaderPageLine.merged(4, 20, "还剩15页", "约2分钟"))
        assertEquals("", ReaderPageLine.merged(0, 0, "", ""))
        // 367/414/417：双页区间与气泡口径不变
        assertEquals("3-4 / 20", ReaderPageLine.bubblePageText417(2, 20, 2, false))
        assertEquals("3-4 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(2, 20, 2, false, "", ""))
        assertEquals("5 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(4, 20, 1, false, "", ""))
        // 519：步进端点与读屏文案不变
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, 3))
        assertFalse(ReaderPageLine.mangaStepIsMin519(1, 3))
        assertTrue(ReaderPageLine.mangaStepIsMax519(2, 3))
        assertEquals("页码显示增大，当前开", ReaderPageLine.mangaStepButtonLabel519("页码显示", 1, "开", false, false))
        // 解析与回填同源回归（13 既有口径摘录）
        assertEquals(9, MangaPaging.pageFromInput("10", 20) ?: -1)
        assertEquals(0, MangaPaging.pageFromInput("0", 20) ?: -1)
        assertEquals(19, MangaPaging.pageFromInput("999", 20) ?: -1)
        assertEquals(5, MangaPaging.displayPage(4, 20))
        assertEquals(1, MangaPaging.displayPage(0, 0))
    }
}
