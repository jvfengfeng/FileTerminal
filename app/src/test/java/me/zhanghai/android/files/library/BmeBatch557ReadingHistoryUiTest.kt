
package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

// 第557批：阅读历史与继续阅读界面 UI 复查纯逻辑（手工核算）。
// 1) recentReadFinishedLine557：最近卡手动已读完补段（未满百分补、满百分不复读、收藏同行）。
// 2) showBottomText557：底行渲染门（空不渲染 Text、非空同既有）。
// 既有口径回归：393 继续卡手动已读完、371 百分比收口、327 累计门控、233/269 进度摘要收口、540 标题读屏、422 近完结。
class BmeBatch557ReadingHistoryUiTest {

    @Test fun recentReadFinishedLine557() {
        assertEquals("已读完", CardInfoDedup.recentReadFinishedLine557(true, true, 42, false))
        assertEquals("已读完", CardInfoDedup.recentReadFinishedLine557(true, false, 0, false))
        assertEquals("", CardInfoDedup.recentReadFinishedLine557(true, true, 100, false))
        assertEquals("", CardInfoDedup.recentReadFinishedLine557(false, true, 42, false))
        assertEquals("", CardInfoDedup.recentReadFinishedLine557(false, false, 0, false))
        assertEquals("★ 收藏 · 已读完", CardInfoDedup.recentReadFinishedLine557(true, true, 42, true))
        assertEquals("", CardInfoDedup.recentReadFinishedLine557(true, true, 100, true))
        assertEquals("", CardInfoDedup.recentReadFinishedLine557(true, true, 150, false))
        assertEquals("已读完", CardInfoDedup.recentReadFinishedLine557(true, true, -5, false))
    }

    @Test fun showBottomText557() {
        assertTrue(CardInfoDedup.showBottomText557("已读完"))
        assertTrue(CardInfoDedup.showBottomText557("★ 收藏 · 已读完"))
        assertFalse(CardInfoDedup.showBottomText557(""))
        assertFalse(CardInfoDedup.showBottomText557(null))
    }

    @Test fun regression393_371_327_540_422() {
        assertEquals("已读完", CardInfoDedup.progressLineText393(42, true))
        assertEquals("已读完 100%", CardInfoDedup.progressLineText393(100, true))
        assertEquals("进度 42%", CardInfoDedup.progressLineText393(42, false))
        assertEquals("已读完", CardInfoDedup.bottomLineWithRead393(false, true, false, null, 0L) { "" })
        assertEquals("★ 收藏 · 已读完", CardInfoDedup.bottomLineWithRead393(true, true, false, null, 0L) { "" })
        assertEquals("", CardInfoDedup.continuePercentText371(42, true))
        assertEquals("进度 42%", CardInfoDedup.continuePercentText371(42, false))
        assertEquals("", CardInfoDedup.percentTextGatedByBottomSpent(42, true))
        assertEquals("进度 42%", CardInfoDedup.percentTextGatedByBottomSpent(42, false))
        assertEquals(null, CardInfoDedup.finishedProgressSummary("第 3 章", true))
        assertEquals("第 3 章", CardInfoDedup.finishedProgressSummary("第 3 章", false))
        assertEquals(null, CardInfoDedup.visibleProgressSummary("第 3 章", true))
        assertEquals("第 3 章", CardInfoDedup.visibleProgressSummary("第 3 章", false))
        assertEquals("长标题", CardInfoDedup.cardTitleContentDescription540("  长标题  "))
        assertEquals("", CardInfoDedup.cardTitleContentDescription540(null))
        assertEquals("接近看完", CardInfoDedup.nearFinishedText422(97))
        assertEquals("", CardInfoDedup.nearFinishedText422(42))
    }
}
