package me.zhanghai.android.files.library

/** PDF 书签：只含页码/总页数/时间，不含标题或任何摘录（保险箱条目同样只有数字）。 */
data class PdfBookmark(
    val pageIndex: Int,
    val totalPages: Int = 0,
    val createdAt: Long = 0L
) {
    val positionKey: String get() = pageIndex.toString()
}

object PdfBookmarks {
    const val MAX_BOOKMARKS = 200

    fun normalize(b: PdfBookmark): PdfBookmark = b.copy(
        pageIndex = b.pageIndex.coerceAtLeast(0),
        totalPages = b.totalPages.coerceAtLeast(0)
    )

    fun contains(list: List<PdfBookmark>, b: PdfBookmark): Boolean =
        list.any { it.pageIndex == b.pageIndex }

    fun add(list: List<PdfBookmark>, b: PdfBookmark): List<PdfBookmark> {
        val nb = normalize(b)
        if (contains(list, nb)) return list
        return (list.map { normalize(it) } + nb)
            .sortedWith(compareBy({ it.pageIndex }, { it.createdAt }))
            .takeLast(MAX_BOOKMARKS)
    }

    fun remove(list: List<PdfBookmark>, b: PdfBookmark): List<PdfBookmark> =
        list.filterNot { it.pageIndex == b.pageIndex }
}
