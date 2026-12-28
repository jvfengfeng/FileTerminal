package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch120StatsConsistencyTest {

    private fun item(key: String, type: String = "video", spentMs: Long = 0L, rating: Int = 0, favorite: Boolean = false): MediaItem =
        MediaItem(key = key, type = type, title = key, addedAt = 0L, favorite = favorite, spentMs = spentMs, rating = rating)

    private fun prog(key: String, value: Long, total: Long, updatedAt: Long = 0L): MediaProgress =
        MediaProgress(key = key, type = "video", title = key, value = value, extra = null, updatedAt = updatedAt, total = total)

    @Test fun percentRoundingUnified() {
        // 四舍五入：99.6%->100；94.9%->95；94.4%->94；50.5%->51 不一律进位看上例；49.5%->50
        assertEquals(100, MediaEntry(item("f:/a"), prog("f:/a", 996L, 1000L)).percent)
        assertEquals(95, MediaEntry(item("f:/a"), prog("f:/a", 949L, 1000L)).percent)
        assertEquals(94, MediaEntry(item("f:/a"), prog("f:/a", 944L, 1000L)).percent)
        assertEquals(51, MediaEntry(item("f:/a"), prog("f:/a", 505L, 1000L)).percent)
        assertEquals(50, MediaEntry(item("f:/a"), prog("f:/a", 495L, 1000L)).percent)
        // 不可达值钳制与无进度/总量未知口径不变
        assertEquals(100, MediaEntry(item("f:/a"), prog("f:/a", 1500L, 1000L)).percent)
        assertEquals(null, MediaEntry(item("f:/a"), prog("f:/a", 5L, 0L)).percent)
        assertEquals(null, MediaEntry(item("f:/a"), null).percent)
        // RecentWatched 同口径：949/1000 由旧 94（未看完）统一为 95（已看完，阈值 >=95）
        assertEquals(95, RecentWatched.percentOf(949L, 1000L))
        assertTrue(RecentWatched.isWatched(949L, 1000L))
        assertEquals(94, RecentWatched.percentOf(944L, 1000L))
        assertFalse(RecentWatched.isWatched(944L, 1000L))
        assertEquals(0, RecentWatched.percentOf(500L, 0L))
    }

    @Test fun avgPercentRounding() {
        // [99,100] 四舍五入平均 100（旧截断 99）；[94,95] 四舍五入 95（旧 94）；单条 99.6% 统一 100
        fun e(v: Long, t: Long) = MediaEntry(item("f:/" + v), prog("f:/" + v, v, t))
        val s1 = MediaLibraryQuery.stats(listOf(e(990L, 1000L), e(1000L, 1000L)))
        assertEquals(2, s1.percentKnown)
        assertEquals(100, s1.avgPercent)
        val s2 = MediaLibraryQuery.stats(listOf(e(949L, 1000L), e(944L, 1000L)))
        assertEquals(95, MediaEntry(item("f:/x"), prog("f:/x", 949L, 1000L)).percent)
        assertEquals(95, s2.avgPercent)
        // 无已知百分比 avg=0（除零兜底不变）
        assertEquals(0, MediaLibraryQuery.stats(listOf(MediaEntry(item("f:/a"), null))).avgPercent)
        // 已读完口径与 readState 一致：996/1000 四舍五入 100 计 FINISHED；949/1000 计 READING 不进继续观看外的已读完
        assertEquals(MediaReadState.FINISHED, MediaEntry(item("f:/a"), prog("f:/a", 996L, 1000L)).readState)
        assertEquals(MediaReadState.READING, MediaEntry(item("f:/a"), prog("f:/a", 949L, 1000L)).readState)
    }

    @Test fun scopedCountsExcludeDeletedAndLockedVault() {
        // 数学/业务口径锁定：统计只基于传入条目；已删文件条目由 StaleLibraryItems 另行检测清理（见核查结论）。
        // 本地作用域不计 v: 保险箱条目（哪怕其 key 误混入列表），保险箱作用域只计 v:。
        val local = MediaEntry(item("f:/a.mp4"), prog("f:/a.mp4", 100L, 100L))
        val vault = MediaEntry(item("v:node1", "video"), prog("v:node1", 100L, 100L))
        val all = listOf(local, vault)
        assertEquals(1, GroupStats.scopedCounts(all, "local").total)
        assertEquals(1, GroupStats.scopedCounts(all, "vault").total)
        assertEquals(1, RatingStats.scopedDistribution(all, "local").counts.sum())
        val ov = MediaLibraryOverviewCalc.compute(listOf(local))
        assertEquals(1, ov.total)
        assertEquals(1, ov.byType.first { it.type == "video" }.total)
        // 未知类型条目：顶部四类条 byTypeBarText 只显示四类（设计不变），而总览 total 按 entries.size 计入（调用方仅传四类 LIB_TYPES，实际不可达）
        val unknown = MediaEntry(item("f:/x.bin", "other"), null)
        val ov2 = MediaLibraryOverviewCalc.compute(listOf(unknown))
        assertEquals(1, ov2.total)
        assertEquals(0, ov2.byType.first { it.type == "video" }.total)
    }

    @Test fun dailySpentMergeAndCrossDay() {
        // ReadingCalendar.normalize/merge 口径锁定（手工复算）：非法键/非正值丢弃、单日钳 24h、跨天各自归日不合并
        val norm = ReadingCalendar.normalize(mapOf("2026-02-30" to 1000L, "2026-01-01" to 0L, "2026-01-02" to 100_000_000L))
        assertEquals(1, norm.size)
        assertEquals(ReadingCalendar.MAX_DAY_MS, norm["2026-01-02"])
        // accumulate 跨天：23:59 的 10 秒批在落账时刻归次日（addSpentMs 以落账 dayKeyToday 归日），同日重复打开只累加增量不双计原件
        val day1 = ReadingCalendar.accumulate(emptyMap(), "2026-01-01", 10_000L)
        val day2 = ReadingCalendar.accumulate(day1, "2026-01-02", 10_000L)
        assertEquals(10_000L, day2["2026-01-01"])
        assertEquals(10_000L, day2["2026-01-02"])
        val again = ReadingCalendar.accumulate(day2, "2026-01-02", 10_000L)
        assertEquals(20_000L, again["2026-01-02"])
        // clampSpentDelta：回拖重播的负增量归 0、正增量钳 60 秒防重复打开刷爆
        assertEquals(0L, MediaLibraryQuery.clampSpentDelta(-5_000L))
        assertEquals(60_000L, MediaLibraryQuery.clampSpentDelta(999_999L))
    }

    @Test fun divideByZeroGuards() {
        // 分母为零各口径不崩：分组/收藏完成率 0、类型完成率 0 且徽标空串、文件夹占比 0%/0.0%、评分分布 avg=0
        assertEquals(0, GroupStats.percentOf(GroupStats.Count(0, 0)))
        assertEquals("共 0 项", GroupStats.summaryLine(GroupStats.Count(0, 0)))
        assertEquals(0, TypeCompletion.percentOf(0, 0))
        assertEquals("", TypeCompletion.lineOf(0, 0))
        assertEquals("0.0%", FolderUsage.percentText(0L, 0L))
        assertEquals(0f, FolderUsage.ratio(100L, 0L))
        // 四舍五入口径与一处例外并存声明：比较完成率仍向下取整（2/3=66），不与进度百分比强行统一（见 docs）
        assertEquals(66, TypeCompletion.percentOf(3, 2))
        assertEquals(66, GroupStats.percentOf(GroupStats.Count(3, 2)))
    }
}
