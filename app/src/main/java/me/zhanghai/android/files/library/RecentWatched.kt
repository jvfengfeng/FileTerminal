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

    // 第440批：最近观看续播钮文案纯逻辑——已看完条目点续播实际经播放器续播提示从头或尾，钮文与副行已看完矛盾；
    // 此口径已看完回重新播放、未看完回续播，进度未知（总量非正）未看完同样续播。
    fun resumeActionLabel440(entry: RecentWatchedEntry): String = if (entry.watched) "重新播放" else "续播"

    // 第440批：最近观看行标题纯逻辑——长视频名直填单行尾截无纯逻辑上限，同批书签名行已有二十八字口径；
    // 此口径 trim 后超 28 字截尾加省略号共 28 字，短名与恰界原样，空回空串。实际打开仍用原标题，播放器续播位置不变。
    fun recentTitle440(title: String?): String {
        val rawTitle440 = title?.trim().orEmpty()
        if (rawTitle440.length <= 28) return rawTitle440
        return rawTitle440.take(27) + '…'
    }

    fun lineOf(entry: RecentWatchedEntry): String = if (entry.watched) "已看完" else "进度 " + entry.percent + "%"

    // 第598批：最近观看行副行整句读屏纯逻辑——副行经 197 时间守卫拼「进度/已看完 · 时间」单行省略，
    // 长时间尾段常被截到折外、Text 无整句读屏时只听进度段。此口径与视觉拼接同源整句（时间守卫由调用方传入已拼尾段，
    // 尾段空回主体、非空拼中点分隔），供副行 contentDescription 承接，视觉行与 1970 守卫不变。
    // 第598批：最近观看行标题整值读屏纯逻辑——视觉行经 440 的 28 字截尾单行省略，长视频名尾段常被截到折外、
    // Text 无整句读屏时只听截断名。此口径回原标题 trim 全文（空回空串），供标题行 contentDescription 承接，
    // 视觉 440 截断与实际打开原标题不变。
    fun recentTitleContentDescription598(title: String?): String =
        title?.trim().orEmpty()

    fun watchedRowContentDescription598(entry: RecentWatchedEntry, timeTail: String?): String {
        val tail598 = timeTail?.trim().orEmpty()
        return if (tail598.isEmpty()) lineOf(entry) else lineOf(entry) + " · " + tail598
    }
}
