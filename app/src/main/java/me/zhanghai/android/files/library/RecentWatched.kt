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
        val pct = (valueMs.coerceAtLeast(0L) * 100L / totalMs).toInt()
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

    fun lineOf(entry: RecentWatchedEntry): String = if (entry.watched) "已看完" else "进度 " + entry.percent + "%"
}
