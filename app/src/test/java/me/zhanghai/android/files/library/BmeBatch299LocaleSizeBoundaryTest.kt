package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch299LocaleSizeBoundaryTest {

    @Test fun tbRangeExtended() {
        // 手工核算：1TB=1099511627776 B；2TB=2199023255552 B 显示 2.0 TB；TB 以下与 format 逐字一致
        val tb = 1099511627776L
        assertEquals("1.0 TB", MediaSize.formatExtended(tb))
        assertEquals("2.0 TB", MediaSize.formatExtended(2L * tb))
        assertEquals("1024.0 GB", MediaSize.format(tb))
        assertEquals("1.0 KB", MediaSize.formatExtended(1024L))
        assertEquals("", MediaSize.formatExtended(-1L))
        assertTrue(MediaSize.isTbRange(tb))
        assertEquals(false, MediaSize.isTbRange(tb - 1L))
        assertEquals(false, MediaSize.isTbRange(-1L))
    }

    @Test fun formatBytesTbRange() {
        // 手工核算：formatBytes 两位小数止于 GB，超 TB 进位一位小数；TB 以下逐字不变
        val tb = 1099511627776L
        assertEquals("1.0 TB", MediaSize.formatBytes(tb))
        assertEquals("2.0 TB", MediaSize.formatBytes(2L * tb))
        assertEquals("1.00 GB", MediaSize.formatBytes(1073741824L))
        assertEquals("1.0 KB", MediaSize.formatBytes(1024L))
        assertEquals("0 B", MediaSize.formatBytes(0L))
    }

    @Test fun relativeAndDateKeyRegression() {
        // 手工核算：相对时间按本地自然日口径既有回归（第164批 epochDay 差）
        val now = 1705320000000L // 2024-01-15 12:00 UTC 毫秒（测试机时区不影响自然日差判定断言结构）
        assertEquals("2024-01-15", ReadingCalendar.dayKeyOf(ReadingCalendar.epochDayOf(2024, 1, 15)))
        assertEquals(0L, RecentOpenedFormat.dayDiff(now, now))
        assertEquals(1L, RecentOpenedFormat.dayDiff(now, now + 86400000L))
        assertEquals("", RecentOpenedFormat.format(0L, now))
    }
}
