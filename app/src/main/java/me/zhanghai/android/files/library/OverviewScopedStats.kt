package me.zhanghai.android.files.library

/** 第 89 批：统计总览四项作用域统计的单次遍历聚合（纯逻辑）。
 * 此前统计弹窗每次重组都会对同一批条目各跑一遍评分分布/收藏/未分组/最近打开（各自先按作用域过滤再遍历），
 * 条目很多时重复遍历放大开销。本对象一趟遍历同时累计四项，口径逐项与既有 scoped* 函数一致：
 * 作用域隔离只计目标作用域条目（vault 只计 v: key、其余只计非 v: key）；
 * 评分口径 RatingStats.distribution（钳制 0..5、平均只计 1..5 已评分）；
 * 收藏口径 FavoriteStats.counts（finished 为收藏中已读完数，readState 口径同 MediaEntry）；
 * 未分组口径 UngroupedStats.counts（total 为作用域内总数、ungrouped 为 key 不在 groupedKeys 的数）；
 * 最近打开口径 RecentOpenStats.counts（lastOpenedAt>0 才计、dayDiff==0 计今日、0..6 计近 7 天）。
 * 纯内存计算，不解密、不落盘；groupedKeys 与 nowMs 由调用方注入便于单测固定时钟。 */
object OverviewScopedStats {
    data class Result(
        val rating: RatingStats.Distribution,
        val favorite: FavoriteStats.Count,
        val ungrouped: UngroupedStats.Count,
        val recent: RecentOpenStats.Count
    )

    fun compute(entries: List<MediaEntry>, scope: String, groupedKeys: Set<String>, nowMs: Long): Result {
        val wantVault = scope == "vault"
        val ratingCounts = IntArray(6)
        var ratedSum = 0
        var ratedCount = 0
        var favorites = 0
        var favoriteFinished = 0
        var total = 0
        var ungrouped = 0
        var today = 0
        var last7 = 0
        for (e in entries) {
            if (e.item.key.startsWith("v:") != wantVault) continue
            total++
            val r = e.item.rating.coerceIn(0, 5)
            ratingCounts[r]++
            if (r in 1..5) { ratedSum += r; ratedCount++ }
            if (e.item.favorite) {
                favorites++
                if (e.readState == MediaReadState.FINISHED) favoriteFinished++
            }
            if (e.item.key !in groupedKeys) ungrouped++
            val openedAt = e.item.lastOpenedAt
            if (openedAt > 0L) {
                val diff = RecentOpenedFormat.dayDiff(openedAt, nowMs)
                if (diff == 0L) today++
                if (diff in 0L..6L) last7++
            }
        }
        val avg = if (ratedCount == 0) 0.0 else ratedSum.toDouble() / ratedCount
        return Result(
            rating = RatingStats.Distribution(ratingCounts.toList(), ratedCount, avg),
            favorite = FavoriteStats.Count(favorites, favoriteFinished),
            ungrouped = UngroupedStats.Count(total, ungrouped),
            recent = RecentOpenStats.Count(today, last7)
        )
    }
}