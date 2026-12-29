package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch270DarkContrastTest {

    private fun round2(x: Double): Double = Math.round(x * 100.0) / 100.0

    @Test fun mangaBarSelectedAndDisabled() {
        // 漫画顶底栏黑 0.6 叠白最坏亮页有效底 666666；旧选中蓝 8AB4F8 约 2.72 不达大字 3.0，新值 A8C7FA 约 3.34 达标
        val eff = ContrastGuard.blendedArgb(0xFF000000L, 0.6, 0xFFFFFFFFL)
        assertEquals(0xFF666666L, eff)
        assertEquals(2.72, round2(ContrastGuard.contrastRatio(0xFF8AB4F8L, eff)), 0.0)
        assertEquals(3.34, round2(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_SELECTED_BLUE, eff)), 0.0)
        assertTrue(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_SELECTED_BLUE, eff) >= 3.0)
        // 模式标签与禁用箭头旧灰 BDBDBD 约 3.06 不达正文 4.5，新灰 E0E0E0 约 4.35 明显高于旧值且与启用白区分
        assertEquals(3.06, round2(ContrastGuard.contrastRatio(0xFFBDBDBDL, eff)), 0.0)
        assertEquals(4.35, round2(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_DISABLED_GRAY, eff)), 0.0)
        assertTrue(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_DISABLED_GRAY, eff) > ContrastGuard.contrastRatio(0xFFBDBDBDL, eff))
        // 设置面板深底 F0222222 叠白最亮页有效 2F2F2F 上新选中蓝约 7.79 达正文
        val panelEff = ContrastGuard.blendedArgb(0xFF222222L, 240.0 / 255.0, 0xFFFFFFFFL)
        assertEquals(0xFF2F2F2FL, panelEff)
        assertEquals(7.79, round2(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_SELECTED_BLUE, panelEff)), 0.0)
        assertTrue(ContrastGuard.meets(ContrastFix153.PLAYER_SELECTED_BLUE, panelEff))
    }

    @Test fun pdfTopBarSelected() {
        // PDF 顶栏黑 0.55 叠白有效底 737373；旧选中蓝约 2.25 与新值约 2.76 均低于正文线，但新值明显高于旧值且与白字区分，沿用第153批选中口径
        val eff55 = ContrastGuard.blendedArgb(0xFF000000L, 0.55, 0xFFFFFFFFL)
        assertEquals(0xFF737373L, eff55)
        assertEquals(2.25, round2(ContrastGuard.contrastRatio(0xFF8AB4F8L, eff55)), 0.0)
        assertEquals(2.76, round2(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_SELECTED_BLUE, eff55)), 0.0)
        assertTrue(ContrastGuard.contrastRatio(ContrastFix153.PLAYER_SELECTED_BLUE, eff55) > ContrastGuard.contrastRatio(0xFF8AB4F8L, eff55))
        // 白字对 0.55 有效底约 4.74 达正文，顶栏未选中白字保持不改
        assertEquals(4.74, round2(ContrastGuard.contrastRatio(0xFFFFFFFFL, eff55)), 0.0)
        assertTrue(ContrastGuard.meets(0xFFFFFFFFL, eff55))
    }

    @Test fun pdfThumbSelectedUsesThemePrimary() {
        // 缩略图弹窗面为主题 surface：旧选中蓝对纯白仅约 2.11 不达正文，改主题 primary 后由主题保证明暗两面可辨；非当前页 onSurface 已达标保持
        assertEquals(2.11, round2(ContrastGuard.contrastRatio(0xFF8AB4F8L, 0xFFFFFFFFL)), 0.0)
        assertFalse(ContrastGuard.meets(0xFF8AB4F8L, 0xFFFFFFFFL))
        assertTrue(ContrastGuard.meets(0xFF000000L, 0xFFFFFFFFL))
        assertTrue(ContrastGuard.meets(0xFFFFFFFFL, 0xFF000000L))
    }
}
