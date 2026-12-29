package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BmeBatch269CardVisibleSummaryTest {

    @Test fun visibleProgressSummaryDedup() {
        assertNull(CardInfoDedup.visibleProgressSummary("读到第 5 章", true))
        assertNull(CardInfoDedup.visibleProgressSummary("第 3 / 10 页", true))
        assertNull(CardInfoDedup.visibleProgressSummary("看到 01:23", true))
        assertEquals("读到第 5 章", CardInfoDedup.visibleProgressSummary("读到第 5 章", false))
        assertNull(CardInfoDedup.visibleProgressSummary(null, true))
        assertNull(CardInfoDedup.visibleProgressSummary(null, false))
        assertEquals("", CardInfoDedup.visibleProgressSummary("", false))
    }

    @Test fun bottomLineFallsBackToSpentWhenSummarySuppressed() {
        val suppressed = CardInfoDedup.visibleProgressSummary("第 3 / 10 页", true)
        assertEquals("累计 10分钟", CardInfoDedup.bottomLine(false, suppressed, 600000L) { MediaLibraryQuery.formatSpent(it) })
        assertEquals("★ 收藏", CardInfoDedup.bottomLine(true, suppressed, 0L) { MediaLibraryQuery.formatSpent(it) })
        assertEquals("读到第 5 章", CardInfoDedup.bottomLine(false, CardInfoDedup.visibleProgressSummary("读到第 5 章", false), 600000L) { MediaLibraryQuery.formatSpent(it) })
    }
}
