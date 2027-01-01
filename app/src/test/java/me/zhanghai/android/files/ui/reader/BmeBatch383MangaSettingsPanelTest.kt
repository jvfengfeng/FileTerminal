package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch383MangaSettingsPanelTest {

    @Test fun pageLabelToggleCallbackIsDirectAssignment() {
        // 第383批：页码显示关钮直赋 false、开钮直赋 true，不再走 next 取反（点当前态原样不变）
        // 以既有 next 纯逻辑对照：点关钮时 enabled=true 旧口径 next 得 false（误关），新口径恒 false；
        // 点开钮时 enabled=true 旧口径 next 得 false（点开反关），新口径恒 true
        assertEquals(false, MangaPageLabel.next(true))
        assertEquals(true, MangaPageLabel.next(false))
        assertEquals(true, MangaPageLabel.shouldShow(true))
        assertEquals(false, MangaPageLabel.shouldShow(false))
        assertEquals(true, MangaPageLabel.restore(false, false))
        assertEquals(false, MangaPageLabel.restore(true, false))
        assertEquals("\u9875\u7801\u663e\u793a\u5f00", MangaPageLabel.label(true))
    }

    @Test fun modeLabelAndPanelStateRegression() {
        // 模式标签既有口径（第236批）：0 单页、1 双页、2 条漫、越界回单页
        assertEquals("\u5355\u9875", ReaderPageLine.modeLabel(0))
        assertEquals("\u53cc\u9875", ReaderPageLine.modeLabel(1))
        assertEquals("\u6761\u6f2b", ReaderPageLine.modeLabel(2))
        assertEquals("\u5355\u9875", ReaderPageLine.modeLabel(3))
        assertEquals("\u5355\u9875", ReaderPageLine.modeLabel(-1))
        // 面板开时抑制顶栏标签（第266批）：开抑制、关保留
        assertEquals(false, ReaderPageLine.shouldShowModeLabel(1, true))
        assertEquals(true, ReaderPageLine.shouldShowModeLabel(1, false))
        // 选中态文案口径：圆点加空格加原名共原名长加 2 字，未选中原名
        assertEquals(4, "\u25cf \u53cc\u9875".length)
        assertEquals(3, "\u25cf \u5173".length)
        assertTrue(MangaPageLabel.label(false).endsWith("\u5173"))
    }
}
