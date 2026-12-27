package me.zhanghai.android.files.library

import java.util.Locale

/** 视频时间点书签：只含播放位置毫秒与创建时间，不含标题/备注等明文文本
 *  （本地与保险箱视频格式相同；保险箱条目上锁清内存、解锁从磁盘恢复，见 MediaLibrary）。 */
data class VideoBookmark(
    val positionMs: Long = 0L,
    val createdAt: Long = 0L,
    /** 可选备注（仅本地视频落盘；保险箱条目禁用、恒空，见 VideoBookmarkNote）；
     *  旧文件无 note 字段时为空，规范化口径见 normalize。 */
    val note: String = ""
) {
    val positionKey: String get() = positionMs.toString()
}

object VideoBookmarks {
    const val MAX_BOOKMARKS = 200

    fun normalize(b: VideoBookmark): VideoBookmark = b.copy(
        positionMs = b.positionMs.coerceAtLeast(0L),
        createdAt = b.createdAt.coerceAtLeast(0L),
        note = EntryNotes.normalize(b.note)
    )

    /** 按时间点设置/清除备注（仅本地条目调用方保证 key 非保险箱）：
     *  未找到时间点原样返回；规范化后与原备注相同原样返回；空规范化结果=清除备注。
     *  其余字段（positionMs/createdAt）不变，顺序不变。 */
    fun withNote(list: List<VideoBookmark>, target: VideoBookmark, rawNote: String?): List<VideoBookmark> {
        val pos = normalize(target).positionMs
        val note = EntryNotes.normalize(rawNote)
        if (list.none { it.positionMs == pos }) return list
        return list.map { if (it.positionMs == pos) it.copy(note = note) else it }
    }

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
