package me.zhanghai.android.files.library

/** 漫画书签：只含页码/总页数/时间，不含标题或任何摘录（保险箱条目同样只有数字）。 */
data class MangaBookmark(
    val pageIndex: Int,
    val totalPages: Int = 0,
    val createdAt: Long = 0L
) {
    val positionKey: String get() = pageIndex.toString()
}

object MangaBookmarks {
    const val MAX_BOOKMARKS = 200

    fun normalize(b: MangaBookmark): MangaBookmark = b.copy(
        pageIndex = b.pageIndex.coerceAtLeast(0),
        totalPages = b.totalPages.coerceAtLeast(0)
    )

    fun contains(list: List<MangaBookmark>, b: MangaBookmark): Boolean =
        list.any { it.pageIndex == b.pageIndex }

    fun add(list: List<MangaBookmark>, b: MangaBookmark): List<MangaBookmark> {
        val nb = normalize(b)
        if (contains(list, nb)) return list
        return (list.map { normalize(it) } + nb)
            .sortedWith(compareBy({ it.pageIndex }, { it.createdAt }))
            .takeLast(MAX_BOOKMARKS)
    }

    fun remove(list: List<MangaBookmark>, b: MangaBookmark): List<MangaBookmark> =
        list.filterNot { it.pageIndex == b.pageIndex }
}
