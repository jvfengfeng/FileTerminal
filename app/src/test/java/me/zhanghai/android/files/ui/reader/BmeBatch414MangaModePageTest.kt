package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 第414批：漫画阅读模式切换与页码提示纯逻辑单测（断言手工复算）。纯逻辑无需 Robolectric。 */
class BmeBatch414MangaModePageTest {
    @Test fun pageLabelAfterModeSwitch414() {
        // 单页逐页（perSpread=1）：原 merged 口径，预计时间优先于剩余页数
        assertEquals("5 / 20 · 约 10 分钟", ReaderPageLine.pageLabelAfterModeSwitch414(4, 20, 1, false, "还剩 15 页", "约 10 分钟"))
        assertEquals("5 / 20 · 还剩 15 页", ReaderPageLine.pageLabelAfterModeSwitch414(4, 20, 1, false, "还剩 15 页", ""))
        assertEquals("5 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(4, 20, 1, false, "", ""))
        // 双页跨页区间（perSpread=2 无封面单独）：切到双页后页码显区间而非仅首页（第367批口径）
        assertEquals("3-4 / 20 · 约 10 分钟", ReaderPageLine.pageLabelAfterModeSwitch414(2, 20, 2, false, "还剩 16 页", "约 10 分钟"))
        assertEquals("3-4 / 20 · 还剩 16 页", ReaderPageLine.pageLabelAfterModeSwitch414(2, 20, 2, false, "还剩 16 页", ""))
        assertEquals("1-2 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(0, 20, 2, false, "", ""))
        assertEquals("19-20 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(18, 20, 2, false, "还剩 1 页", "约 1 分钟"))
        // 封面单独一页：首跨页仅封面回落单页口径，其后双页区间
        assertEquals("1 / 5", ReaderPageLine.pageLabelAfterModeSwitch414(0, 5, 2, true, "", ""))
        assertEquals("2-3 / 5", ReaderPageLine.pageLabelAfterModeSwitch414(1, 5, 2, true, "", ""))
        // 条漫逐页与单页同基点（perSpread=1）
        assertEquals("5 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(4, 20, 1, false, "", ""))
        // 无总页恒空串、越界钳制末页
        assertEquals("", ReaderPageLine.pageLabelAfterModeSwitch414(0, 0, 2, false, "剩余", "时间"))
        assertEquals("20 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(99, 20, 1, false, "", ""))
        // 旧 spreadPageLabel367 直调口径回归不变
        assertEquals("3-4 / 20 · 约 10 分钟", ReaderPageLine.spreadPageLabel367(2, 20, 2, false, "还剩 16 页", "约 10 分钟"))
    }
    @Test fun bubbleFraction414() {
        // 非 RTL：(page+1)/total 钳 0..1（第358批既有口径）
        assertEquals(0.05f, ReaderPageLine.bubbleFraction414(0, 20, false), 0.0001f)
        assertEquals(0.5f, ReaderPageLine.bubbleFraction414(9, 20, false), 0.0001f)
        assertEquals(1f, ReaderPageLine.bubbleFraction414(19, 20, false), 0.0001f)
        // RTL 镜像：1 - 非RTL fraction（与 zoneOf 翻页镜像同口径）
        assertEquals(0.95f, ReaderPageLine.bubbleFraction414(0, 20, true), 0.0001f)
        assertEquals(0.5f, ReaderPageLine.bubbleFraction414(9, 20, true), 0.0001f)
        assertEquals(0f, ReaderPageLine.bubbleFraction414(19, 20, true), 0.0001f)
        // 无总页与越界钳制
        assertEquals(0f, ReaderPageLine.bubbleFraction414(0, 0, false), 0.0001f)
        assertEquals(0f, ReaderPageLine.bubbleFraction414(0, 0, true), 0.0001f)
        assertEquals(1f, ReaderPageLine.bubbleFraction414(99, 20, false), 0.0001f)
        assertEquals(0f, ReaderPageLine.bubbleFraction414(99, 20, true), 0.0001f)
    }
    @Test fun shouldShowModeLabel414Regression() {
        // 面板开抑制（第266批）、关保留；mode 值钳回单页与 modeLabel 同口径
        assertFalse(ReaderPageLine.shouldShowModeLabel414(0, true))
        assertFalse(ReaderPageLine.shouldShowModeLabel414(1, true))
        assertFalse(ReaderPageLine.shouldShowModeLabel414(2, true))
        assertTrue(ReaderPageLine.shouldShowModeLabel414(0, false))
        assertTrue(ReaderPageLine.shouldShowModeLabel414(1, false))
        assertTrue(ReaderPageLine.shouldShowModeLabel414(2, false))
        assertEquals("单页", ReaderPageLine.modeLabel(0))
        assertEquals("双页", ReaderPageLine.modeLabel(1))
        assertEquals("条漫", ReaderPageLine.modeLabel(2))
        assertEquals("单页", ReaderPageLine.modeLabel(9))
        // 与第266批旧判定逐档一致
        assertEquals(ReaderPageLine.shouldShowModeLabel(1, true), ReaderPageLine.shouldShowModeLabel414(1, true))
        assertEquals(ReaderPageLine.shouldShowModeLabel(1, false), ReaderPageLine.shouldShowModeLabel414(1, false))
    }
    @Test fun pageFailureAndMergedRegression331() {
        assertEquals("第 1 页加载失败", ReaderPageLine.pageFailureText(0, null))
        assertEquals("第 2 页加载失败：IO 错", ReaderPageLine.pageFailureText(1, " IO 错 "))
        assertEquals("3 / 20 · 约 10 分钟", ReaderPageLine.merged(2, 20, "还剩 17 页", "约 10 分钟"))
    }
}
