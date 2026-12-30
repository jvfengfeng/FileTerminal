package me.zhanghai.android.files.viewer.image

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch286ImageViewerBoundaryTest {

    @Test fun clampDoubleTapZoomScaleBounds() {
        // 手工核算：上限 3，下限 1；贴边 cropScale 小于 1 时回 1，非正与非有限回 1
        assertEquals(3f, ImageViewerRules.MAX_DOUBLE_TAP_ZOOM, 0f)
        assertEquals(1f, ImageViewerRules.clampDoubleTapZoomScale(0f), 0f)
        assertEquals(1f, ImageViewerRules.clampDoubleTapZoomScale(-2f), 0f)
        assertEquals(1f, ImageViewerRules.clampDoubleTapZoomScale(Float.NaN), 0f)
        assertEquals(1f, ImageViewerRules.clampDoubleTapZoomScale(Float.POSITIVE_INFINITY), 0f)
        assertEquals(1f, ImageViewerRules.clampDoubleTapZoomScale(0.25f), 0f)
        assertEquals(1f, ImageViewerRules.clampDoubleTapZoomScale(1f), 0f)
        assertEquals(2f, ImageViewerRules.clampDoubleTapZoomScale(2f), 0f)
        assertEquals(3f, ImageViewerRules.clampDoubleTapZoomScale(3f), 0f)
        assertEquals(3f, ImageViewerRules.clampDoubleTapZoomScale(9f), 0f)
    }

    @Test fun boundaryPagerHintEdges() {
        // 手工核算：单页与空列表恒空；未落回同页恒空；首页与末页分别提示；中间页空
        assertEquals("", ImageViewerRules.boundaryPagerHint(0, 0, true))
        assertEquals("", ImageViewerRules.boundaryPagerHint(0, 1, true))
        assertEquals("", ImageViewerRules.boundaryPagerHint(0, 5, false))
        assertEquals("", ImageViewerRules.boundaryPagerHint(4, 5, false))
        assertEquals("已经是第一张", ImageViewerRules.boundaryPagerHint(0, 5, true))
        assertEquals("已经是最后一张", ImageViewerRules.boundaryPagerHint(4, 5, true))
        assertEquals("", ImageViewerRules.boundaryPagerHint(2, 5, true))
        assertEquals("已经是第一张", ImageViewerRules.boundaryPagerHint(-1, 5, true))
        assertEquals("已经是最后一张", ImageViewerRules.boundaryPagerHint(9, 5, true))
        assertTrue(ImageViewerRules.BOUNDARY_NOTICE_FIRST.isNotEmpty())
        assertTrue(ImageViewerRules.BOUNDARY_NOTICE_LAST.isNotEmpty())
    }

    @Test fun boundaryPagerHintKeepsExistingRulesUnchanged() {
        // 既有口径回归：大图判定与删除钳制与第150批一致，不被本次新增影响
        assertEquals(4, ImageViewerRules.clampIndexAfterDelete(5, 5))
        assertEquals(-1, ImageViewerRules.clampIndexAfterDelete(3, 0))
        assertEquals(false, ImageViewerRules.shouldUseLargeImageView(1000, 1000, false))
        assertEquals(true, ImageViewerRules.shouldUseLargeImageView(3000, 1000, false))
    }
}
