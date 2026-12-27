package me.zhanghai.android.files.library

/** 漫画书签：只含页码/总页数/时间，不含标题或任何摘录（保险箱条目同样只有数字）。 */
data class MangaBookmark(
    val pageIndex: Int,
    val totalPages: Int = 0,
    val createdAt: Long = 0L,
    /** 可选备注（仅本地漫画落盘；保险箱条目禁用、恒空，见 MangaBookmarkNote）；
     *  旧文件无 note 字段时为空，规范化口径见 normalize。 */
    val note: String = ""
) {
    val positionKey: String get() = pageIndex.toString()
}

object MangaBookmarks {
    const val MAX_BOOKMARKS = 200

    fun normalize(b: MangaBookmark): MangaBookmark = b.copy(
        pageIndex = b.pageIndex.coerceAtLeast(0),
        totalPages = b.totalPages.coerceAtLeast(0),
        note = EntryNotes.normalize(b.note)
    )

    /** 按页码设置/清除备注（仅本地条目调用方保证 key 非保险箱）：
     *  未找到页码原样返回；空规范化结果=清除备注；其余字段与顺序不变。 */
    fun withNote(list: List<MangaBookmark>, target: MangaBookmark, rawNote: String?): List<MangaBookmark> {
        val page = normalize(target).pageIndex
        val note = EntryNotes.normalize(rawNote)
        if (list.none { it.pageIndex == page }) return list
        return list.map { if (it.pageIndex == page) it.copy(note = note) else it }
    }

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
