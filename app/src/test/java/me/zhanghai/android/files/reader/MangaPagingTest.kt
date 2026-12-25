package me.zhanghai.android.files.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MangaPagingTest {
    @Test fun sliderValueToPageClamps() {
        assertEquals(0, MangaPaging.pageFromSlider(1f, 20))
        assertEquals(19, MangaPaging.pageFromSlider(20f, 20))
        assertEquals(19, MangaPaging.pageFromSlider(999f, 20))
        assertEquals(0, MangaPaging.pageFromSlider(0f, 20))
        assertEquals(0, MangaPaging.pageFromSlider(5f, 0))
    }

    @Test fun spreadConversions() {
        assertEquals(10, MangaPaging.spreadCount(20, 2))
        assertEquals(11, MangaPaging.spreadCount(21, 2))
        assertEquals(20, MangaPaging.spreadCount(20, 1))
        assertEquals(1, MangaPaging.spreadOfPage(3, 2))
        assertEquals(18, MangaPaging.firstPageOfSpread(9, 2, 20))
        assertEquals(20 - 1, MangaPaging.firstPageOfSpread(99, 2, 20).coerceAtMost(19))
    }

    @Test fun pagerReportDuringProgrammaticJump() {
        // 拖到第15页：动画途经第5页时不能把 currentPage 拉回/停在5
        assertFalse(MangaPaging.shouldAcceptPagerReport(currentPage = 2, reportedPage = 5, programmaticTargetPage = 14))
        assertTrue(MangaPaging.shouldAcceptPagerReport(currentPage = 2, reportedPage = 14, programmaticTargetPage = 14))
        // 无程序跳转时正常采纳翻页
        assertTrue(MangaPaging.shouldAcceptPagerReport(currentPage = 2, reportedPage = 3, programmaticTargetPage = null))
        assertFalse(MangaPaging.shouldAcceptPagerReport(currentPage = 3, reportedPage = 3, programmaticTargetPage = null))
    }
}
