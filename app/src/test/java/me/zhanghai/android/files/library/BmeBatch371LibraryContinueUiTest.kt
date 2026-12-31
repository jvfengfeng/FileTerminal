package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch371LibraryContinueUiTest {

    @Test fun continuePercentGate() {
        assertEquals("", CardInfoDedup.continuePercentText371(55, true))
        assertEquals("进度 55%", CardInfoDedup.continuePercentText371(55, false))
        assertEquals("已读完 100%", CardInfoDedup.continuePercentText371(100, false))
        assertEquals("", CardInfoDedup.continuePercentText371(100, true))
        assertEquals("进度 0%", CardInfoDedup.continuePercentText371(0, false))
        assertEquals("已读完 100%", CardInfoDedup.continuePercentText371(150, false))
    }

    @Test fun visibleSummaryDedupRegression() {
        assertEquals(null, CardInfoDedup.visibleProgressSummary("读到第 3 章", true))
        assertEquals("读到第 3 章", CardInfoDedup.visibleProgressSummary("读到第 3 章", false))
        assertEquals(null, CardInfoDedup.finishedProgressSummary("读到第 3 章", true))
        assertEquals("第 3 / 20 页", CardInfoDedup.finishedProgressSummary("第 3 / 20 页", false))
        assertFalse(CardInfoDedup.hasBottomLine(false, null, 0L))
        assertTrue(CardInfoDedup.hasBottomLine(true, null, 0L))
    }

    @Test fun sectionExclusionRegression() {
        val continuing = listOf(
            MediaProgress(key = "f:/a.mp4", type = MediaLibrary.TYPE_VIDEO, title = "A", value = 12000L, extra = null, updatedAt = 200L, total = 60000L, spentMs = 0L),
            MediaProgress(key = "f:/b.mp4", type = MediaLibrary.TYPE_VIDEO, title = "B", value = 30000L, extra = null, updatedAt = 100L, total = 60000L, spentMs = 0L)
        )
        val recent = listOf(
            continuing[1],
            MediaProgress(key = "f:/c.mp4", type = MediaLibrary.TYPE_VIDEO, title = "C", value = 5000L, extra = null, updatedAt = 50L, total = 60000L, spentMs = 0L)
        )
        val excluded = MediaLibraryQuery.recentExcludingContinuing(recent, continuing.map { it.key }.toSet())
        assertEquals(1, excluded.size)
        assertEquals("f:/c.mp4", excluded[0].key)
        assertEquals(2, MediaLibraryQuery.recentExcludingContinuing(recent, emptySet()).size)
    }
}
