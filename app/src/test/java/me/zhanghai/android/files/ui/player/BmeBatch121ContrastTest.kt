package me.zhanghai.android.files.ui.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch121ContrastTest {

    private fun round2(x: Double): Double = Math.round(x * 100.0) / 100.0

    @Test fun luminanceAndRatioBasics() {
        // WCAG 复算：黑亮度 0、白亮度 1、纯白对纯黑对比度 21；同色对比度 1
        assertEquals(0.0, ContrastGuard.luminance(0xFF000000L), 1e-9)
        assertEquals(1.0, ContrastGuard.luminance(0xFFFFFFFFL), 1e-9)
        assertEquals(21.0, ContrastGuard.contrastRatio(0xFFFFFFFFL, 0xFF000000L), 1e-9)
        assertEquals(1.0, ContrastGuard.contrastRatio(0xFF123456L, 0xFF123456L), 1e-9)
    }

    @Test fun mangaBarWhiteOnTranslucentBlack() {
        // 黑 0.6 叠白底有效灰 102(0x66)：白字对比约 5.74 达 4.5 正文标准，顶/底栏白字黑栏保持不改
        val eff = ContrastGuard.blendedArgb(0xFF000000L, 0.6, 0xFFFFFFFFL)
        assertEquals(0xFF666666L, eff)
        val r = ContrastGuard.contrastRatio(0xFFFFFFFFL, eff)
        assertEquals(5.74, round2(r), 0.0)
        assertTrue(ContrastGuard.meets(0xFFFFFFFFL, eff))
        // 深色面（黑底）同色更高；禁用浅灰 BDBDBD 在该叠加层上对比约 3.06 不达正文 4.5（既有禁用态弱化口径，仅锁定数值）
        assertEquals(3.06, round2(ContrastGuard.contrastRatio(0xFFBDBDBDL, eff)), 0.0)
        assertFalse(ContrastGuard.meets(0xFFBDBDBDL, eff))
        // 播放器黑 0.55 叠白：有效灰 115(0x73)，白字约 4.74 仍达 4.5
        val eff55 = ContrastGuard.blendedArgb(0xFF000000L, 0.55, 0xFFFFFFFFL)
        assertEquals(0xFF737373L, eff55)
        assertEquals(4.74, round2(ContrastGuard.contrastRatio(0xFFFFFFFFL, eff55)), 0.0)
    }

    @Test fun lightSurfaceUsesDarkText() {
        // 浅色面（白/纸白）用深字、深色面（黑/深灰面板）用白字：与 MangaBackground 白底 onBackground 同口径
        assertTrue(ContrastGuard.isLightSurface(0xFFFFFFFFL))
        assertFalse(ContrastGuard.isLightSurface(0xFF000000L))
        assertFalse(ContrastGuard.isLightSurface(0xFF222222L))
        assertEquals(0xFF000000L, ContrastGuard.recommendedOnColor(0xFFFFFFFFL))
        assertEquals(0xFFFFFFFFL, ContrastGuard.recommendedOnColor(0xFF222222L))
        // 弹窗浅色面上的白字对比约 1.1 不达标（PDF 缩略图旧口径复算），主题 onSurface 经 recommendedOnColor 可达
        assertFalse(ContrastGuard.meets(0xFFFFFFFFL, 0xFFF0F0F0L))
        assertTrue(ContrastGuard.meets(ContrastGuard.recommendedOnColor(0xFFF0F0F0L), 0xFFF0F0F0L))
    }

    @Test fun badgeAndCoverWhiteTextPasses() {
        // 徽章底白字对比：保险箱橙 C2520A 约 4.66、本地绿 1F7A38 约 5.39，均达 4.5 保持白字不改
        assertEquals(4.66, round2(ContrastGuard.contrastRatio(0xFFFFFFFFL, 0xFFC2520AL)), 0.0)
        assertEquals(5.39, round2(ContrastGuard.contrastRatio(0xFFFFFFFFL, 0xFF1F7A38L)), 0.0)
        assertEquals(BadgeTextColor.WHITE_ARGB, BadgeTextColor.textArgbFor(0xFFC2520AL))
        assertEquals(BadgeTextColor.WHITE_ARGB, BadgeTextColor.textArgbFor(0xFF1F7A38L))
        // 小说封面最浅渐变 6D5BD0 白字达标保持白字；浅彩底（假想浅黄 FFE082）白字不达改深字
        assertEquals(BadgeTextColor.WHITE_ARGB, BadgeTextColor.textArgbFor(0xFF6D5BD0L))
        assertEquals(BadgeTextColor.DARK_ARGB, BadgeTextColor.textArgbFor(0xFFFFE082L))
        // 选中蓝 8AB4F8 在深灰面板 222 上对比约 7.55 达标（漫画/PDF/播放器选中态口径锁定）
        assertEquals(7.55, round2(ContrastGuard.contrastRatio(0xFF8AB4F8L, 0xFF222222L)), 0.0)
    }
}
