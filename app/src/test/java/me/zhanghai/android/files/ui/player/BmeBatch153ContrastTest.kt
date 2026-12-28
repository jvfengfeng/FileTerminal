package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch153ContrastTest {

    @Test fun playerBarAlpha() {
        // 复算：黑 0.6 叠白最坏亮视频等价 666666（255*0.4=102=0x66）
        assertEquals(0xFF666666L, ContrastFix153.effectiveBarOverWhite(0.6))
        // 白字对有效底约 5.74 达正文 4.5；旧 0.45 约 3.36 不达（仅供对账）
        assertTrue(ContrastFix153.meetsWhiteTextOnPlayerBar(0.6))
        assertFalse(ContrastFix153.meetsWhiteTextOnPlayerBar(0.45))
        // 常量对齐（防多位字面量误写）
        assertEquals(0xFF666666L, ContrastFix153.PLAYER_BAR_EFFECTIVE_OVER_WHITE)
        assertEquals(0xFFA8C7FAL, ContrastFix153.PLAYER_SELECTED_BLUE)
        assertEquals(0xFFE0E0E0L, ContrastFix153.PLAYER_DISABLED_GRAY)
        // 选中蓝新旧对有效底复算：旧 8AB4F8 约 2.72 不达大字 3.0，新 A8C7FA 约 3.34 达标
        val eff = ContrastFix153.effectiveBarOverWhite(0.6)
        assertTrue(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_SELECTED_BLUE, eff) >= 3.0)
        assertTrue(ContrastGuard.contrastRatio(0xFF8AB4F8L, eff) < 3.0)
        // 禁用灰新旧（CI #269 复算纠正）：新 E0E0E0 对有效底约 4.35（lin224=0.74540、lin102=0.13287 之比 (0.74540+0.05)/(0.13287+0.05)=4.3496）；
        // 旧 BDBDBD 对有效底为 (0.50888+0.05)/(0.13287+0.05)=3.0562 不达正文 4.5（原断言小于 2.0 系把旧 alpha 0.45 有效底 8C8C8C 下的 1.79 误用到 0.6 有效底，断言期望错、实现无误）
        assertTrue(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_DISABLED_GRAY, eff) > 4.0)
        assertTrue(ContrastGuard.contrastRatio(0xFFBDBDBDL, eff) < 4.5)
    }

    @Test fun novelTitleFix() {
        // 三档修正值与 NovelReaderActivity READER_THEMES 对账（标题色）
        assertEquals(0xFF7A4E26L, ContrastFix153.NOVEL_TITLE_FIX["羊皮纸"])
        assertEquals(0xFFA8A8C8L, ContrastFix153.NOVEL_TITLE_FIX["夜间"])
        assertEquals(0xFF9A9AC0L, ContrastFix153.NOVEL_TITLE_FIX["纯黑"])
        assertEquals(3, ContrastFix153.NOVEL_TITLE_FIX.size)
        // 对所在底色均达正文 4.5（复算：羊皮 5.63、夜间 7.20、纯黑 7.76）
        assertTrue(ContrastGuard.meets(0xFF7A4E26L, 0xFFF2E3C6L))
        assertTrue(ContrastGuard.meets(0xFFA8A8C8L, 0xFF1E1E22L))
        assertTrue(ContrastGuard.meets(0xFF9A9AC0L, 0xFF000000L))
        // 旧值对账：羊皮旧 8B5E34 约 4.42 不达 4.5、纯黑旧 6E6E8A 约 4.26 不达 4.5（夜间旧 8E8EA8 约 5.21 本达标，改值仅统一加固）
        assertFalse(ContrastGuard.meets(0xFF8B5E34L, 0xFFF2E3C6L))
        assertFalse(ContrastGuard.meets(0xFF6E6E8AL, 0xFF000000L))
    }

    @Test fun heatmapEmptyCell() {
        assertEquals(0xFF49454FL, ContrastFix153.heatmapEmptyCellArgb(true))
        assertEquals(0xFFE8E8E8L, ContrastFix153.heatmapEmptyCellArgb(false))
        // 深面空格对 M3 深色面（近似 1C1B1F）为可见块（大于浅灰块在深面的亮白扎眼旧值 13.98 的反面）：
        // 新值约 1.83 大于 1.5 的块可辨下限、小于 3 不喧宾夺主（手工复算区间断言）
        val r = ContrastGuard.contrastRatio(0xFF49454FL, 0xFF1C1B1FL)
        assertTrue(r > 1.5 && r < 3.0)
    }
}
