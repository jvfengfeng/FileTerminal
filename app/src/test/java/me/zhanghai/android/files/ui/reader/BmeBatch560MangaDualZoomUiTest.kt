
package me.zhanghai.android.files.ui.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第560批：漫画阅读器双页与缩放提示界面 UI 复查纯逻辑（手工核算）。
// 1) MangaZoomLock.scaleHintA11yText560：缩放短提示行级读屏「当前缩放 P%」（钳制与360同源）。
// 2) spreadGapRowUsable560/stripRowUsable560/rowModeMismatchSuffix560：模式专属行适用门与读屏尾缀。
// 既有口径回归：360 缩放倍率与平移上限、519 步进端点与钮文案、367/417 双页页码、414 切模式页码。
class BmeBatch560MangaDualZoomUiTest {

    @Test fun scaleHintA11y560() {
        // 钳制后乘100四舍五入：1.0→100%、2.0→200%、4.0顶显400%、超限钳400%、非有限回100%
        assertEquals("当前缩放 100%", MangaZoomLock.scaleHintA11yText560(1.0f))
        assertEquals("当前缩放 200%", MangaZoomLock.scaleHintA11yText560(2.0f))
        assertEquals("当前缩放 400%", MangaZoomLock.scaleHintA11yText560(4.0f))
        assertEquals("当前缩放 400%", MangaZoomLock.scaleHintA11yText560(9f))
        assertEquals("当前缩放 100%", MangaZoomLock.scaleHintA11yText560(Float.NaN))
        assertEquals("当前缩放 150%", MangaZoomLock.scaleHintA11yText560(1.5f))
        // 可见文案360口径不变（560只加读屏前缀，不改短显本体）
        assertEquals("200%", MangaZoomLock.scaleHintText(2.0f))
        assertEquals("100%", MangaZoomLock.scaleHintText(1.0f))
    }

    @Test fun modeRowUsable560() {
        // 双页中缝仅mode=1；条漫两行仅mode=2；单页与非法mode皆不适用
        assertTrue(MangaZoomLock.spreadGapRowUsable560(1))
        assertFalse(MangaZoomLock.spreadGapRowUsable560(0))
        assertFalse(MangaZoomLock.spreadGapRowUsable560(2))
        assertFalse(MangaZoomLock.spreadGapRowUsable560(9))
        assertFalse(MangaZoomLock.spreadGapRowUsable560(-1))
        assertTrue(MangaZoomLock.stripRowUsable560(2))
        assertFalse(MangaZoomLock.stripRowUsable560(0))
        assertFalse(MangaZoomLock.stripRowUsable560(1))
        assertFalse(MangaZoomLock.stripRowUsable560(9))
        // 尾缀：不适用回原因、适用回空（与519端点尾缀分开拼）
        assertEquals("（仅对应模式可用）", MangaZoomLock.rowModeMismatchSuffix560(false))
        assertEquals("", MangaZoomLock.rowModeMismatchSuffix560(true))
        // 与effectiveDp适用口径同源（双页外恒0、条漫外恒0/1.0）
        assertEquals(8, MangaSpreadGap.effectiveDp(2, 1))
        assertEquals(0, MangaSpreadGap.effectiveDp(2, 0))
        assertEquals(0, MangaSpreadGap.effectiveDp(2, 2))
        assertEquals(16, MangaStripSpacing.effectiveDp(3, 2))
        assertEquals(0, MangaStripSpacing.effectiveDp(3, 1))
    }

    @Test fun regression360_519_367_417_414() {
        // 360：双击切换与翻页倍率、平移上限口径不变
        assertEquals(2.0f, MangaZoomLock.toggleOnDoubleTap(1.0f))
        assertEquals(1.0f, MangaZoomLock.toggleOnDoubleTap(2.0f))
        assertEquals(2.0f, MangaZoomLock.scaleOnPageChange(2.0f, true))
        assertEquals(1.0f, MangaZoomLock.scaleOnPageChange(2.0f, false))
        assertEquals(0f, MangaZoomLock.maxPanPx(1000, 1.0f))
        assertEquals(500f, MangaZoomLock.maxPanPx(1000, 2.0f))
        // 519：步进端点与钮文案不变（560模式尾缀另行拼接不改519本体）
        assertTrue(ReaderPageLine.mangaStepIsMin519(0, 4))
        assertTrue(ReaderPageLine.mangaStepIsMax519(3, 4))
        assertFalse(ReaderPageLine.mangaStepIsMin519(1, 4))
        assertEquals("双页中缝（仅双页）减小，当前8dp（已是最小）", ReaderPageLine.mangaStepButtonLabel519("双页中缝（仅双页）", -1, "8dp", true, false))
        assertEquals("条漫宽度（仅条漫）增大，当前全宽", ReaderPageLine.mangaStepButtonLabel519("条漫宽度（仅条漫）", 1, "全宽", false, false))
        // 367/417/414：双页跨页区间页码与气泡口径不变
        assertEquals("3-4 / 20", ReaderPageLine.spreadPageLabel367(2, 20, 2, false, "", ""))
        assertEquals("3-4 / 20", ReaderPageLine.bubblePageText417(2, 20, 2, false))
        assertEquals("3 / 20", ReaderPageLine.bubblePageText417(2, 20, 1, false))
        assertEquals("3-4 / 20", ReaderPageLine.pageLabelAfterModeSwitch414(2, 20, 2, false, "", ""))
    }
}
