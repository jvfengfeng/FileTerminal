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

    // 第462批：顶栏添加书签钮已收藏态纯逻辑——与 containsPage 同口径（当前总页钳制加原始页小于当前总页守卫），
    // 供钮图标实心空心与文案切换消费；总页未知时按既有 containsPage 口径不亮，防旧总页误亮当前页。
    // CI #675：当前页越界（负值或不小于总页，界面正常不会出现）时直接回假——否则 containsPage 把当前页钳到末页会与末页已有书签碰撞误亮（例：当前页9乘总页5钳到4命中页4书签）。
    fun isCurrentPageBookmarked462(list: List<PdfBookmark>, currentPage: Int, currentTotalPages: Int): Boolean =
        currentTotalPages > 0 && currentPage in 0 until currentTotalPages && containsPage(list, currentPage, currentTotalPages)

    // 第462批：书签行删除钮读屏辨识纯逻辑——列表多行删除钮同文，读屏逐行只听删除无法定位所删页；
    // 入参为点击将跳转的恢复页（调用方以 restorePage 传入），负页钳零防旧数据，与漫画第461批同口径。
    fun deleteBookmarkLabel462(restoredPageIndex: Int): String = "删除第 " + (restoredPageIndex.coerceAtLeast(0) + 1) + " 页书签"

    // 第462批：书签行备注钮读屏辨识纯逻辑——多行备注钮同文，读屏无法定位所注页；口径同删除钮。
    fun noteBookmarkLabel462(restoredPageIndex: Int): String = "编辑第 " + (restoredPageIndex.coerceAtLeast(0) + 1) + " 页书签备注"

    // 第462批：书签行时间副行与当前页标记合并纯逻辑——原日期单与页码行当前前缀重复报同一当前态，
    // 与备注摘要各占一行使窄屏行尾按钮被挤；此口径当前页时间前加圆点、非当前原样，空串回空串不渲染空行。
    fun bookmarkTimeText462(timeText: String, isCurrent: Boolean): String {
        val trimmed462 = timeText.trim()
        if (trimmed462.isEmpty()) return ""
        return if (isCurrent) "● " + trimmed462 else trimmed462
    }

    // 第531批：书签弹窗打开滚动落点纯逻辑——与 isCurrent372 同源（恢复页钳制后比对当前页，文件替换末页钳制同口径），
    // 与 527 书签落点同钳制口径；与大纲 531 首条命中同分工（书签页码不重复，此函数天然首条），无当前/空集回 -1 跳过。
    fun bookmarkScrollTarget531(list: List<PdfBookmark>, currentPage: Int, currentTotalPages: Int): Int {
        if (currentTotalPages <= 0 || list.isEmpty()) return -1
        val cur531 = currentPage.coerceIn(0, currentTotalPages - 1)
        return list.indexOfFirst { isCurrent372(it, cur531, currentTotalPages) }
    }
    // 第531批：书签行读屏纯逻辑——主行拼串（当前前缀+页码+共总页）单行尾截且备注摘要读屏只剩截断尾，
    // 与 527/520 同分工：读屏回完整主行，不拼备注摘要（备注钮另有读屏462定位），当前行另由 selected 语义标记。
    fun bookmarkRowContentDescription531(lineText: String, isCurrent: Boolean): String =
        lineText.trim() + if (isCurrent) "，当前页" else ""
    fun removePage(list: List<PdfBookmark>, pageIndex: Int, totalPages: Int): List<PdfBookmark> {
        val target = clampPage(pageIndex, totalPages)
        // 第136批：与 containsPage 对称——已超出当前总页的旧书签不因钳制相等被误删他页书签。
        return list.filterNot { clampPage(it.pageIndex, it.totalPages) == target && (totalPages <= 0 || it.pageIndex < totalPages) }
    }

    // 第492批：与 removePage 及漫画 removeBookmark 同口径——按原页删除时先钳负页（负页目标钳零删页 0 条目），
    // 此前负页目标恒删不到页 0、与漫画侧负页钳不一致；正页原样不变。列表传整条删除与 removeMangaBookmark 同路。
    fun remove(list: List<PdfBookmark>, b: PdfBookmark): List<PdfBookmark> =
        list.filterNot { it.pageIndex == b.pageIndex.coerceAtLeast(0) }
}
