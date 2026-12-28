package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch105TimeRulesTest {

    private val dayMs = 24L * 60L * 60L * 1000L
    private val base = 1_700_000_000_000L

    @Test fun trashExactly30DaysExpired() {
        // 恰满 30 天与保险箱 VaultTrash.isExpired 同口径算过期（原 > 口径会多留 1 毫秒到下一刻才清）
        assertTrue(TrashRules.isExpired(base, base + 30L * dayMs))
        assertFalse(TrashRules.isExpired(base, base + 30L * dayMs - 1L))
        assertTrue(TrashRules.isExpired(base, base + 31L * dayMs))
    }

    @Test fun trashEdgeCases() {
        assertTrue(TrashRules.isExpired(0L, base)) // 孤儿元数据 deletedAt<=0 可清理（与保险箱口径不同：保险箱 <=0 不过期，本地保留清理语义）
        assertFalse(TrashRules.isExpired(base + dayMs, base)) // 时钟回拨（now<deletedAt）不误清
        assertFalse(TrashRules.isExpired(base, base)) // 刚删除未到期
    }

    @Test fun formatSpentNegativeAndOverDay() {
        assertEquals("0秒", MediaLibraryQuery.formatSpent(-5000L)) // 负数钳 0
        assertEquals("25小时0分", MediaLibraryQuery.formatSpent(25L * 3600L * 1000L)) // 超 24 小时不进位天（既有口径）
        assertEquals("1小时30分", MediaLibraryQuery.formatSpent(90L * 60L * 1000L))
    }

    @Test fun recentFutureAndEpoch() {
        val now = base
        val future = now + 5L * dayMs
        assertEquals("今天打开", RecentOpenedFormat.format(future, now)) // 未来时间按今天（dayDiff 钳 0）
        assertEquals("", RecentOpenedFormat.format(0L, now)) // 1970/未知不显示
        assertEquals("今天打开", RecentOpenedFormat.format(now, now))
    }
}
