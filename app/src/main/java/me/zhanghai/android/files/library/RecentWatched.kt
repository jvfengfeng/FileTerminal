package me.zhanghai.android.files.library

data class RecentWatchedEntry(
    val key: String,
    val title: String,
    val valueMs: Long,
    val totalMs: Long,
    val updatedAt: Long
) {
    val percent: Int get() = RecentWatched.percentOf(valueMs, totalMs)
    val watched: Boolean get() = RecentWatched.isWatched(valueMs, totalMs)
}

object RecentWatched {
    const val MAX_ENTRIES = 30
    const val WATCHED_PERCENT = 95

    fun percentOf(valueMs: Long, totalMs: Long): Int {
        if (totalMs <= 0L) return 0
        // 第120批：与 MediaEntry.percent 同口径四舍五入（(value*100 + total/2)/total）；旧截断例：949/1000=94.9% 旧 94 未看完、新 95 已看完（边界统一）
        val pct = ((valueMs.coerceAtLeast(0L) * 100L + totalMs / 2L) / totalMs).toInt()
        return pct.coerceIn(0, 100)
    }

    fun isWatched(valueMs: Long, totalMs: Long): Boolean =
        totalMs > 0L && percentOf(valueMs, totalMs) >= WATCHED_PERCENT

    fun normalize(entry: RecentWatchedEntry): RecentWatchedEntry = entry.copy(
        valueMs = entry.valueMs.coerceAtLeast(0L),
        totalMs = entry.totalMs.coerceAtLeast(0L)
    )

    fun record(list: List<RecentWatchedEntry>, entry: RecentWatchedEntry): List<RecentWatchedEntry> {
        val n = normalize(entry)
        val rest = list.filterNot { it.key == n.key }
        return (listOf(n) + rest.map { normalize(it) })
            .sortedByDescending { it.updatedAt }
            .take(MAX_ENTRIES)
    }

    fun remove(list: List<RecentWatchedEntry>, key: String): List<RecentWatchedEntry> =
        list.filterNot { it.key == key }

    fun sorted(list: List<RecentWatchedEntry>): List<RecentWatchedEntry> =
        list.map { normalize(it) }.sortedByDescending { it.updatedAt }.take(MAX_ENTRIES)

    fun forScope(entries: List<RecentWatchedEntry>, scope: String): List<RecentWatchedEntry> =
        entries.filter { MediaLibrary.keyScope(it.key) == scope }

    // 第339批：视频最近观看清空确认文案纯逻辑——条数与进度一并清空的后果在执行前一次说清，避免误触无确认全清（分组与文件本身不受影响与清除最近浏览同口径）。
    fun clearConfirmText339(count: Int): String =
        "确定清空全部 " + count.coerceAtLeast(0) + " 条观看记录吗？每条的播放进度会一并清空回到未开始，分组和视频文件本身不受影响。"

    fun lineOf(entry: RecentWatchedEntry): String = if (entry.watched) "已看完" else "进度 " + entry.percent + "%"
}
