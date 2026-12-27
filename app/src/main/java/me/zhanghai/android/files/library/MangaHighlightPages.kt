package me.zhanghai.android.files.library

object MangaHighlightPages {
    fun clampPage(pageIndex: Int, totalPages: Int): Int {
        if (totalPages <= 0) return 0
        return pageIndex.coerceIn(0, totalPages - 1)
    }

    fun normalize(b: MangaBookmark): MangaBookmark {
        val page = clampPage(b.pageIndex, b.totalPages)
        return b.copy(pageIndex = page, totalPages = b.totalPages.coerceAtLeast(0))
    }

    fun containsPage(list: List<MangaBookmark>, pageIndex: Int, totalPages: Int): Boolean {
        val page = clampPage(pageIndex, totalPages)
        return list.any { clampPage(it.pageIndex, it.totalPages) == page }
    }

    fun add(list: List<MangaBookmark>, b: MangaBookmark): List<MangaBookmark> {
        val nb = normalize(b)
        if (list.any { clampPage(it.pageIndex, it.totalPages) == nb.pageIndex }) return list
        val merged = list.map { normalize(it) } + nb
        return merged
            .distinctBy { it.pageIndex }
            .sortedWith(compareBy({ it.pageIndex }, { it.createdAt }))
            .takeLast(MangaBookmarks.MAX_BOOKMARKS)
    }

    fun removePage(list: List<MangaBookmark>, pageIndex: Int, totalPages: Int): List<MangaBookmark> {
        val page = clampPage(pageIndex, totalPages)
        return list.filterNot { clampPage(it.pageIndex, it.totalPages) == page }
    }

    fun sorted(list: List<MangaBookmark>): List<MangaBookmark> =
        list.map { normalize(it) }.distinctBy { it.pageIndex }
            .sortedWith(compareBy({ it.pageIndex }, { it.createdAt }))
}
