package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// 第 172 批：统计口径一致性手工复算（完成率四舍五入唯一口径、评分钳制统一、备份日历对账）。
// 经 LibraryBackupJson 使用 org.json，需要 Robolectric。
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class BmeBatch172StatsConsistencyTest {

    private fun item(key: String, type: String = "novel", rating: Int = 0, spentMs: Long = 0L): MediaItem =
        MediaItem(key = key, type = type, title = key, addedAt = 1L, rating = rating, spentMs = spentMs)

    private fun prog(key: String, v: Long, t: Long): MediaProgress =
        MediaProgress(key = key, type = "novel", title = key, value = v, extra = null, updatedAt = 1L, total = t)

    @Test fun completionPercentRoundingUnified() {
        // 手算（四舍五入公式 (done*100 + total/2)/total）：1/3=(100+1)/3=33；2/3=(200+1)/3=67；
        // 1/2=(100+1)/2=50；3/4=(300+2)/4=75；1/6=(100+3)/6=17；5/6=(500+3)/6=83
        assertEquals(33, StatsPercent.percentOf(3, 1))
        assertEquals(67, StatsPercent.percentOf(3, 2))
        assertEquals(50, StatsPercent.percentOf(2, 1))
        assertEquals(75, StatsPercent.percentOf(4, 3))
        assertEquals(17, StatsPercent.percentOf(6, 1))
        assertEquals(83, StatsPercent.percentOf(6, 5))
        // 三处完成率同口径（类型/分组/收藏）
        assertEquals(67, TypeCompletion.percentOf(3, 2))
        assertEquals(67, GroupStats.percentOf(GroupStats.Count(3, 2)))
        assertEquals("共 3 项 · 已读完 2 · 67%", GroupStats.summaryLine(GroupStats.Count(3, 2)))
        assertEquals(67, FavoriteStats.percentOf(FavoriteStats.Count(3, 2)))
        // 防呆不变：总数非正为 0、finished 钳 0..total
        assertEquals(0, StatsPercent.percentOf(0, 0))
        assertEquals(0, StatsPercent.percentOf(-1, 3))
        assertEquals(100, StatsPercent.percentOf(2, 99))
        assertEquals(0, StatsPercent.percentOf(2, -1))
    }

    @Test fun ratingClampUnifiedBetweenOverviewAndDistribution() {
        // 脏值 9：分布钳 5 计入 5 星档；总览此前按原始值过滤 1..5 把 9 静默排除（ratedCount 少 1、平均偏低），现统一钳制
        val entries = listOf(
            MediaEntry(item("f:/a", rating = 9), null),
            MediaEntry(item("f:/b", rating = 3), null),
            MediaEntry(item("f:/c", rating = -2), null),
            MediaEntry(item("f:/d", rating = 0), null)
        )
        val dist = RatingStats.distribution(entries)
        // 钳制后：a=5、b=3、c=0（未评分）、d=0；counts[0]=2、counts[3]=1、counts[5]=1；已评分 2 项 avg=(5+3)/2=4.0
        assertEquals(2, dist.counts[0])
        assertEquals(1, dist.counts[3])
        assertEquals(1, dist.counts[5])
        assertEquals(2, dist.ratedCount)
        assertEquals(4.0, dist.avgRating, 0.0)
        val ov = MediaLibraryOverviewCalc.compute(entries)
        // 总数仍按条目计 4（含未评分），平均与分布一致
        assertEquals(4, ov.total)
        assertEquals(2, ov.ratedCount)
        assertEquals(4.0, ov.avgRating, 0.0)
        val novelStats = ov.byType.first { it.type == "novel" }
        assertEquals(4, novelStats.total)
        assertEquals(2, novelStats.ratedCount)
        assertEquals(4.0, novelStats.avgRating, 0.0)
    }

    @Test fun backupDailySpentRoundTripAndMerge() {
        // 导出含 dailySpent（仅日期数字）、解析回读同值；旧备份缺字段按空表兼容
        val data = LibraryBackupData(
            items = listOf(item("f:/a.txt", spentMs = 20_000L), item("v:n1", spentMs = 5_000L)),
            groups = emptyList(),
            progresses = emptyList(),
            dailySpent = mapOf(
                "f:/a.txt" to mapOf("2026-01-01" to 10_000L, "2026-01-02" to 10_000L),
                "v:n1" to mapOf("2026-01-01" to 5_000L)
            )
        )
        val json = LibraryBackupJson.toJson(data, 1L)
        assertTrue(json.contains("dailySpent"))
        val parsed = LibraryBackupJson.parse(json)
        assertEquals(2, parsed.dailySpent.size)
        assertEquals(10_000L, parsed.dailySpent["f:/a.txt"]?.get("2026-01-01"))
        assertEquals(10_000L, parsed.dailySpent["f:/a.txt"]?.get("2026-01-02"))
        assertEquals(5_000L, parsed.dailySpent["v:n1"]?.get("2026-01-01"))
        // 合并：同 key 同日取较大；新日期并入；幽灵 key（无条目）丢弃
        val cur = LibraryBackupData(
            items = listOf(item("f:/a.txt", spentMs = 12_000L)),
            groups = emptyList(),
            progresses = emptyList(),
            dailySpent = mapOf("f:/a.txt" to mapOf("2026-01-01" to 12_000L))
        )
        val inc = LibraryBackupData(
            items = listOf(item("f:/a.txt", spentMs = 20_000L)),
            groups = emptyList(),
            progresses = emptyList(),
            dailySpent = mapOf(
                "f:/a.txt" to mapOf("2026-01-01" to 10_000L, "2026-01-03" to 8_000L),
                "f:/ghost.txt" to mapOf("2026-01-01" to 99_000L)
            )
        )
        val merged = LibraryBackupMerge.merge(cur, inc)
        assertEquals(12_000L, merged.dailySpent["f:/a.txt"]?.get("2026-01-01"))
        assertEquals(8_000L, merged.dailySpent["f:/a.txt"]?.get("2026-01-03"))
        assertEquals(null, merged.dailySpent["f:/ghost.txt"])
        assertEquals(1, merged.dailySpent.size)
        // 对账：合并后按日汇总 == 条目累计取较大者时，日历合计与累计一致（本例累计 20_000 = 12_000+8_000）
        val daySum = merged.dailySpent["f:/a.txt"]!!.values.sum()
        assertEquals(20_000L, daySum)
    }

    @Test fun legacyBackupWithoutDailySpentKeepsCalendarOnMerge() {
        // 旧备份（无 dailySpent 字段）导入：合并保留现库日历，不清空（整库累计不回退的根源修复）
        val cur = LibraryBackupData(
            items = listOf(item("f:/a.txt", spentMs = 6_000L)),
            groups = emptyList(),
            progresses = emptyList(),
            dailySpent = mapOf("f:/a.txt" to mapOf("2026-01-01" to 6_000L))
        )
        val inc = LibraryBackupData(
            items = listOf(item("f:/b.txt", spentMs = 4_000L)),
            groups = emptyList(),
            progresses = emptyList()
        )
        val merged = LibraryBackupMerge.merge(cur, inc)
        assertEquals(6_000L, merged.dailySpent["f:/a.txt"]?.get("2026-01-01"))
    }
}
