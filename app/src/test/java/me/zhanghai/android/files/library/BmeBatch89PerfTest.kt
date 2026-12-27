package me.zhanghai.android.files.library

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class BmeBatch89PerfTest {

    private val nowMs: Long = 1_700_000_000_000L

    private fun entry(
        key: String,
        rating: Int = 0,
        favorite: Boolean = false,
        readOverride: Boolean? = null,
        lastOpenedAt: Long = 0L,
        title: String = "t",
        note: String = ""
    ): MediaEntry = MediaEntry(
        MediaItem(
            key = key, type = "novel", title = title, addedAt = 1L,
            favorite = favorite, readOverride = readOverride,
            rating = rating, note = note, lastOpenedAt = lastOpenedAt
        ),
        null
    )

    private fun sample(): List<MediaEntry> = listOf(
        entry("f:a", rating = 5, favorite = true, readOverride = true, lastOpenedAt = nowMs),
        entry("f:b", rating = 0, lastOpenedAt = nowMs - 48L * 60L * 60L * 1000L),
        entry("f:c", rating = 3, favorite = true),
        entry("f:d", rating = 9, lastOpenedAt = nowMs - 30L * 24L * 60L * 60L * 1000L),
        entry("v:1", rating = 2, favorite = true, readOverride = true, lastOpenedAt = nowMs),
        entry("v:2", rating = 0, lastOpenedAt = nowMs + 24L * 60L * 60L * 1000L)
    )

    @Test fun scopedStatsLocalHandCalc() {
        val grouped = setOf("f:a", "v:1")
        val r = OverviewScopedStats.compute(sample(), "local", grouped, nowMs)
        // 评分手算（本地 f:a=5,f:b=0,f:c=3,f:d=9钳5）：counts=[1,0,0,1,0,2]，已评分 3 项和=13，平均 13/3
        assertEquals(listOf(1, 0, 0, 1, 0, 2), r.rating.counts)
        assertEquals(3, r.rating.ratedCount)
        assertEquals(13.0 / 3.0, r.rating.avgRating, 0.0001)
        // 收藏：f:a、f:c 收藏共2，其中 f:a 手动已读完共1
        assertEquals(FavoriteStats.Count(2, 1), r.favorite)
        // 未分组：本地共4，f:a 已分组，故未分组 3
        assertEquals(UngroupedStats.Count(4, 3), r.ungrouped)
        // 最近打开：f:a 今日+近7；f:b 两天前只近7；f:d 30天前不计；f:c 从未打开不计 -> 今日1、近7共2
        assertEquals(RecentOpenStats.Count(1, 2), r.recent)
        // 与既有四函数逐项等价（口径回归）
        val es = sample()
        assertEquals(RatingStats.scopedDistribution(es, "local"), r.rating)
        assertEquals(FavoriteStats.scopedCounts(es, "local"), r.favorite)
        assertEquals(UngroupedStats.scopedCounts(es, "local", grouped), r.ungrouped)
        assertEquals(RecentOpenStats.scopedCounts(es, "local", nowMs), r.recent)
    }

    @Test fun scopedStatsVaultAndEmpty() {
        val grouped = setOf("f:a", "v:1")
        val r = OverviewScopedStats.compute(sample(), "vault", grouped, nowMs)
        // 保险箱：v:1 rating2 已读完收藏今日打开；v:2 rating0 未来时间戳按今日口径
        assertEquals(listOf(1, 0, 1, 0, 0, 0), r.rating.counts)
        assertEquals(1, r.rating.ratedCount)
        assertEquals(2.0, r.rating.avgRating, 0.0001)
        assertEquals(FavoriteStats.Count(1, 1), r.favorite)
        assertEquals(UngroupedStats.Count(2, 1), r.ungrouped)
        assertEquals(RecentOpenStats.Count(2, 2), r.recent)
        // 空列表全零、平均 0.0
        val e = OverviewScopedStats.compute(emptyList(), "local", emptySet(), nowMs)
        assertEquals(listOf(0, 0, 0, 0, 0, 0), e.rating.counts)
        assertEquals(0, e.rating.ratedCount)
        assertEquals(0.0, e.rating.avgRating, 0.0001)
        assertEquals(FavoriteStats.Count(0, 0), e.favorite)
        assertEquals(UngroupedStats.Count(0, 0), e.ungrouped)
        assertEquals(RecentOpenStats.Count(0, 0), e.recent)
        // 未知作用域按本地口径
        assertEquals(
            OverviewScopedStats.compute(sample(), "local", grouped, nowMs),
            OverviewScopedStats.compute(sample(), "", grouped, nowMs)
        )
    }

    @Test fun subsetByKeysRules() {
        val es = listOf(entry("f:a"), entry("f:b"), entry("f:c"))
        assertEquals(listOf("f:a", "f:c"), MediaLibraryQuery.subsetByKeys(es, setOf("f:c", "f:a")).map { it.item.key })
        assertTrue(MediaLibraryQuery.subsetByKeys(es, emptySet()).isEmpty())
        assertTrue(MediaLibraryQuery.subsetByKeys(es, setOf("f:x")).isEmpty())
        assertEquals(3, MediaLibraryQuery.subsetByKeys(es, setOf("f:a", "f:b", "f:c")).size)
    }

    @Test fun searchTokensOnceBehaviour() {
        val es = listOf(
            entry("f:a", title = "Alpha Book", note = "beta note"),
            entry("f:b", title = "Gamma", note = ""),
            entry("v:1", title = "Alpha Secret", note = "beta hidden")
        )
        // 多词 AND、大小写不敏感、备注仅本地参与（与旧 matches 口径一致）
        assertEquals(listOf("f:a"), MediaLibraryQuery.search(es, "ALPHA  beta").map { it.item.key })
        assertEquals(listOf("f:a", "v:1"), MediaLibraryQuery.search(es, "alpha").map { it.item.key })
        // 空查询返回原列表同一引用语义（直接返回入参）
        assertSame(es, MediaLibraryQuery.search(es, "  "))
        assertTrue(MediaLibraryQuery.search(es, "beta hidden").isEmpty())
    }
}