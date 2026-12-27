package me.zhanghai.android.files.library

import java.util.Locale

/** 视频时间点书签：只含播放位置毫秒与创建时间，不含标题/备注等明文文本
 *  （本地与保险箱视频格式相同；保险箱条目上锁清内存、解锁从磁盘恢复，见 MediaLibrary）。 */
data class VideoBookmark(
    val positionMs: Long = 0L,
    val createdAt: Long = 0L
) {
    val positionKey: String get() = positionMs.toString()
}

object VideoBookmarks {
    const val MAX_BOOKMARKS = 200

    fun normalize(b: VideoBookmark): VideoBookmark = b.copy(
        positionMs = b.positionMs.coerceAtLeast(0L),
        createdAt = b.createdAt.coerceAtLeast(0L)
    )

    fun contains(list: List<VideoBookmark>, b: VideoBookmark): Boolean =
        list.any { it.positionMs == normalize(b).positionMs }

    fun add(list: List<VideoBookmark>, b: VideoBookmark): List<VideoBookmark> {
        val nb = normalize(b)
        if (contains(list, nb)) return list
        return (list.map { normalize(it) } + nb)
            .sortedWith(compareBy({ it.positionMs }, { it.createdAt }))
            .takeLast(MAX_BOOKMARKS)
    }

    fun remove(list: List<VideoBookmark>, b: VideoBookmark): List<VideoBookmark> =
        list.filterNot { it.positionMs == normalize(b).positionMs }

    /** 时间文案：毫秒截断到秒；<1 小时「MM:SS」，≥1 小时「H:MM:SS」；负值按 0 处理。 */
    fun formatTime(positionMs: Long): String {
        val totalSeconds = positionMs.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
        }
    }
}
