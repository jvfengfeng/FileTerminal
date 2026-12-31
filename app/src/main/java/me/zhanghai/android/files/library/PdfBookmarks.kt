package me.zhanghai.android.files.library

/** PDF 书签：只含页码/总页数/时间，不含标题或任何摘录（保险箱条目同样只有数字）。 */
data class PdfBookmark(
    val pageIndex: Int,
    val totalPages: Int = 0,
    val createdAt: Long = 0L,
    /** 可选备注（仅本地 PDF 落盘；保险箱条目禁用、恒空，见 PdfBookmarkNote）；
     *  旧文件无 note 字段时为空，规范化口径见 normalize。 */
    val note: String = ""
) {
    val positionKey: String get() = pageIndex.toString()
}

object PdfBookmarks {
    const val MAX_BOOKMARKS = 200

    fun normalize(b: PdfBookmark): PdfBookmark = b.copy(
        // CI #243：页码按自有总页钳制（与 MangaHighlightPages.normalize 同口径），
        // 使 add 判重 clampPage(it)==normalize(新).pageIndex 在页99/共10 时比较 9==9 命中保留首条。
        pageIndex = clampPage(b.pageIndex, b.totalPages),
        totalPages = b.totalPages.coerceAtLeast(0),
        note = EntryNotes.normalize(b.note)
    )

    /** 按页码设置/清除备注（仅本地条目调用方保证 key 非保险箱）：
     *  未找到页码原样返回；空规范化结果=清除备注；其余字段与顺序不变。 */
    fun withNote(list: List<PdfBookmark>, target: PdfBookmark, rawNote: String?): List<PdfBookmark> {
        val page = normalize(target).pageIndex
        val note = EntryNotes.normalize(rawNote)
        if (list.none { it.pageIndex == page }) return list
        return list.map { if (it.pageIndex == page) it.copy(note = note) else it }
    }

    fun containsPage(list: List<PdfBookmark>, pageIndex: Int, totalPages: Int): Boolean {
        val target = clampPage(pageIndex, totalPages)
        // 第136批：与 MangaHighlightPages.containsPage 对称——文件替换后当前总页已知时，
        // 书签原始页须 < 当前总页才可按钳制相等命中，避免旧页码误亮当前末页。
        return list.any { clampPage(it.pageIndex, it.totalPages) == target && (totalPages <= 0 || it.pageIndex < totalPages) }
    }

    fun contains(list: List<PdfBookmark>, b: PdfBookmark): Boolean =
        // CI #242：恢复 Batch2 原始页码判重（contains(list, PdfBookmark(3,0,0)) 命中页 3）；
        // 走 containsPage 时 totalPages=0 钳到 0 会误判 false。当前总页钳制判定走 containsPage。
        list.any { it.pageIndex == b.pageIndex }

    /** 第136批：书签点击恢复目标页（纯逻辑，与 MangaHighlightPages.restorePage 同口径）——
     *  当前总页已知则按当前总页钳制，未知（<=0）回退按书签自带总页钳制。 */
    fun restorePage(b: PdfBookmark, currentTotalPages: Int): Int =
        clampPage(b.pageIndex, if (currentTotalPages > 0) currentTotalPages else b.totalPages)

    /** 第136批：书签列表「共 M 页」展示口径（与 MangaHighlightPages.displayTotal 同口径）——
     *  当前总页已知则显示当前总页，不显示文件替换前的旧总数误导跳转预期。 */
    fun displayTotal(b: PdfBookmark, currentTotalPages: Int): Int =
        if (currentTotalPages > 0) currentTotalPages else b.totalPages.coerceAtLeast(0)

    fun clampPage(pageIndex: Int, totalPages: Int): Int {
        if (totalPages <= 0) return 0
        return pageIndex.coerceIn(0, totalPages - 1)
    }

    fun add(list: List<PdfBookmark>, b: PdfBookmark): List<PdfBookmark> {
        val nb = normalize(b)
        // 第136批：新增判重与 containsPage 共用同一钳制口径（原 MediaLibrary 另行 contains 已改走 containsPage 等价判定），
        // 文件替换后页99/共10 与页9 共10 钳制相等时保留首条、不双存。
        if (list.any { clampPage(it.pageIndex, it.totalPages) == nb.pageIndex }) return list
        return (list.map { normalize(it) } + nb)
            .sortedWith(compareBy({ it.pageIndex }, { it.createdAt }))
            .takeLast(MAX_BOOKMARKS)
    }

    // 第372批：书签行是否为当前页纯逻辑（与目录 372 批 PdfOutline.isCurrent372 与缩略图 365 批同口径）——
    // 经 restorePage 钳制后比对当前页，文件替换后旧页码钳到当前页末页时同样命中，与点击跳转同口径。
    fun isCurrent372(b: PdfBookmark, currentPage: Int, currentTotalPages: Int): Boolean =
        restorePage(b, currentTotalPages) == currentPage

    fun removePage(list: List<PdfBookmark>, pageIndex: Int, totalPages: Int): List<PdfBookmark> {
        val target = clampPage(pageIndex, totalPages)
        // 第136批：与 containsPage 对称——已超出当前总页的旧书签不因钳制相等被误删他页书签。
        return list.filterNot { clampPage(it.pageIndex, it.totalPages) == target && (totalPages <= 0 || it.pageIndex < totalPages) }
    }

    fun remove(list: List<PdfBookmark>, b: PdfBookmark): List<PdfBookmark> =
        list.filterNot { it.pageIndex == b.pageIndex }
}
