package me.zhanghai.android.files.library

import me.zhanghai.android.files.ui.reader.ReadingSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch25Test {

    // ---- 任务 1 视频时间点书签导出（本地含视频名、保险箱只时间点） ----
    @Test fun videoBookmarkExportRules() {
        val list = listOf(
            VideoBookmark(positionMs = 90_000L, createdAt = 2L),
            VideoBookmark(positionMs = 3_661_000L, createdAt = 1L)
        )
        // 单条行：时间格式化与播放器列表同源（90s=01:30，3661s=1:01:01）
        assertEquals("- 01:30", VideoBookmarkExport.lineOf(list[0]))
        assertEquals("- 1:01:01", VideoBookmarkExport.lineOf(list[1]))
        assertEquals("- 00:00", VideoBookmarkExport.lineOf(VideoBookmark(-1000L, 0L)))
        // 本地清单：首行含视频名+总数，逐行时间点（顺序即传入顺序）
        val local = VideoBookmarkExport.format("f:/sdcard/a.mp4", "a.mp4", list)
        assertEquals("视频书签清单：a.mp4（共 2 项）\n- 01:30\n- 1:01:01", local)
        // 本地空名回退「未命名」
        assertEquals("视频书签清单：未命名（共 0 项）\n暂无书签。", VideoBookmarkExport.format("f:/x", "", emptyList()))
        // 保险箱清单：首行恒为通用标题、不含视频名明文，只时间点
        val vault = VideoBookmarkExport.format("v:node1", "secret.mp4", list)
        assertEquals("保险箱视频书签清单（共 2 项）\n- 01:30\n- 1:01:01", vault)
        assertFalse(vault.contains("secret.mp4"))
        assertFalse(vault.contains("node1"))
        // 空清单口径：统计头 + 暂无书签（本地/保险箱同结构、仅首行不同）
        assertEquals("保险箱视频书签清单（共 0 项）\n暂无书签。", VideoBookmarkExport.format("v:n", "s.mp4", emptyList()))
        assertTrue(VideoBookmarkExport.isVaultKey("v:x"))
        assertFalse(VideoBookmarkExport.isVaultKey("f:/x"))
    }

    // ---- 任务 2 小说单章预计时长（复用 minutesOf 口径、越界 -1） ----
    @Test fun chapterMinutesRules() {
        // 合法章：2500 字 / 500 字每分 = 5 分钟整
        assertEquals(5L, ReadingTimeEstimate.chapterMinutes(0, 10, 2500L, 500))
        // 向上取整：2501/500 = 5.002 -> 6
        assertEquals(6L, ReadingTimeEstimate.chapterMinutes(9, 10, 2501L, 500))
        // 按所选速度档位：2500 字在 300/800/1200 档为 ceil(8.33)=9 / ceil(3.125)=4 / ceil(2.08)=3
        assertEquals(9L, ReadingTimeEstimate.chapterMinutes(0, 10, 2500L, ReadingSpeed.cpmOf(0)))
        assertEquals(4L, ReadingTimeEstimate.chapterMinutes(0, 10, 2500L, ReadingSpeed.cpmOf(2)))
        assertEquals(3L, ReadingTimeEstimate.chapterMinutes(0, 10, 2500L, ReadingSpeed.cpmOf(3)))
        // 缺省 cpm 走 DEFAULT_CPM=500：1000 字 -> 2 分钟
        assertEquals(2L, ReadingTimeEstimate.chapterMinutes(0, 10, 1000L))
        // 0 字 -> 0 分钟；负字数钳到 0
        assertEquals(0L, ReadingTimeEstimate.chapterMinutes(0, 10, 0L, 500))
        assertEquals(0L, ReadingTimeEstimate.chapterMinutes(0, 10, -100L, 500))
        // cpm 钳制最小 1：100 字 / 1 = 100 分钟
        assertEquals(100L, ReadingTimeEstimate.chapterMinutes(0, 10, 100L, 0))
        // 越界无此章 -> -1（负索引、等于总数、总数为 0/负）
        assertEquals(-1L, ReadingTimeEstimate.chapterMinutes(-1, 10, 1000L, 500))
        assertEquals(-1L, ReadingTimeEstimate.chapterMinutes(10, 10, 1000L, 500))
        assertEquals(-1L, ReadingTimeEstimate.chapterMinutes(0, 0, 1000L, 500))
        assertEquals(-1L, ReadingTimeEstimate.chapterMinutes(0, -3, 1000L, 500))
        // 文案：合法走 formatMinutes；越界空串（调用方不显示本章行）
        assertEquals("本章预计 约 5 分钟", ReadingTimeEstimate.chapterLine(5L))
        assertEquals("本章预计 约 0 分钟", ReadingTimeEstimate.chapterLine(0L))
        assertEquals("本章预计 约 1 小时 5 分钟", ReadingTimeEstimate.chapterLine(65L))
        assertEquals("", ReadingTimeEstimate.chapterLine(-1L))
    }

    // ---- 任务 3 媒体库评分分布统计（0~5 计数、仅已评分算平均、作用域隔离） ----
    private fun rated(key: String, rating: Int): MediaEntry =
        MediaEntry(MediaItem(key = key, type = "novel", title = "t", addedAt = 1L, rating = rating), null)

    @Test fun ratingStatsRules() {
        val entries = listOf(
            rated("f:/a", 5), rated("f:/b", 5), rated("f:/c", 4),
            rated("f:/d", 0), rated("f:/e", 1), rated("f:/f", 9), rated("f:/g", -2)
        )
        // 手算：钳制后 5,5,4,0,1,5(9钳),0(-2钳) -> counts=[2,1,0,0,1,3]，已评分 5 项（和=5+5+4+1+5=20），平均 4.0
        val d = RatingStats.distribution(entries)
        assertEquals(listOf(2, 1, 0, 0, 1, 3), d.counts)
        assertEquals(5, d.ratedCount)
        assertEquals(4.0, d.avgRating, 0.0001)
        assertEquals(3, d.countOf(5))
        assertEquals(0, d.countOf(3))
        assertEquals(2, d.countOf(0))
        // 越界查档位钳制：99->5 档，-1->0 档
        assertEquals(3, d.countOf(99))
        assertEquals(2, d.countOf(-1))
        // 文案：平均分 %.1f -> 4.0
        assertEquals("评分分布：5星 3 · 4星 1 · 3星 0 · 2星 0 · 1星 1 · 平均 4.0（5 项已评分）", RatingStats.summaryLine(d))
        // 无已评分：avg=0.0、文案回退「暂无已评分条目」
        val unrated = RatingStats.distribution(listOf(rated("f:/a", 0), rated("f:/b", 0)))
        assertEquals(listOf(2, 0, 0, 0, 0, 0), unrated.counts)
        assertEquals(0, unrated.ratedCount)
        assertEquals(0.0, unrated.avgRating, 0.0001)
        assertEquals("评分分布：5星 0 · 4星 0 · 3星 0 · 2星 0 · 1星 0 · 暂无已评分条目", RatingStats.summaryLine(unrated))
        // 空列表同口径
        val empty = RatingStats.distribution(emptyList())
        assertEquals(listOf(0, 0, 0, 0, 0, 0), empty.counts)
        assertEquals(0, empty.ratedCount)
        // 作用域隔离：本地只计 f:、保险箱只计 v:
        val mixed = entries + listOf(rated("v:1", 5), rated("v:2", 2))
        val localD = RatingStats.scopedDistribution(mixed, "local")
        assertEquals(d, localD)
        val vaultD = RatingStats.scopedDistribution(mixed, "vault")
        // 保险箱手算：counts 索引即星级，5星=>counts[5]=1、2星=>counts[2]=1，其余 0，故 counts=[0,0,1,0,0,1]，已评分 2 项平均 (5+2)/2=3.5
        assertEquals(listOf(0, 0, 1, 0, 0, 1), vaultD.counts)
        assertEquals(2, vaultD.ratedCount)
        assertEquals(3.5, vaultD.avgRating, 0.0001)
        // 未知作用域按本地口径
        assertEquals(localD, RatingStats.scopedDistribution(mixed, ""))
    }
}
