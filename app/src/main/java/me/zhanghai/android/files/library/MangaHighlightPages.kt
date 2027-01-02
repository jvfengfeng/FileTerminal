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
        // 第135批：文件替换后总页数以当前文件为准——书签页码先按其记录总页钳自有区间，再按当前总页钳，
        // 避免旧书签(页9/共20)在新文件(共10)中误亮第10页；当前 total<=0 表示未知则仅按书签自有口径
        return list.any { clampPage(it.pageIndex, it.totalPages) == page && (totalPages <= 0 || it.pageIndex < totalPages) }
    }

    /** 第135批：书签点击恢复目标页（纯逻辑）——按当前文件总页钳制；当前总页未知(<=0)时按书签自有总页钳制。 */
    fun restorePage(b: MangaBookmark, currentTotalPages: Int): Int =
        clampPage(b.pageIndex, if (currentTotalPages > 0) currentTotalPages else b.totalPages)

    /** 第135批：书签列表「共 M 页」展示口径——当前总页优先，文件替换后不显示旧总数误导跳转预期。 */
    fun displayTotal(b: MangaBookmark, currentTotalPages: Int): Int =
        if (currentTotalPages > 0) currentTotalPages else b.totalPages.coerceAtLeast(0)

    fun add(list: List<MangaBookmark>, b: MangaBookmark): List<MangaBookmark> {
        val nb = normalize(b)
        if (list.any { clampPage(it.pageIndex, it.totalPages) == nb.pageIndex }) return list
        val merged = list.map { normalize(it) } + nb
        return merged
            .distinctBy { it.pageIndex }
            .sortedWith(compareBy({ it.pageIndex }, { it.createdAt }))
            .takeLast(MangaBookmarks.MAX_BOOKMARKS)
    }

    // 第210批：按列表内已存书签删除（书签列表点删除用）——旧书签页码在当前总页外仍可按原页删除，不同时间与总页也不影响身份；与 removePage 的当前页钳制删除分开，避免文件换版后删不掉或误删。
    fun removeBookmark(list: List<MangaBookmark>, target: MangaBookmark): List<MangaBookmark> =
        list.filterNot { it.pageIndex == target.pageIndex.coerceAtLeast(0) }

    // 第210批：磁盘恢复归一——按当前总页钳制后归一、按钳后页码去重保留首条、按页排序；当前总页未知时按各自总页钳制。
    fun restoreList(list: List<MangaBookmark>, currentTotalPages: Int): List<MangaBookmark> {
        val out = ArrayList<MangaBookmark>()
        val seen = HashSet<Int>()
        for (b in list) {
            val total = if (currentTotalPages > 0) currentTotalPages else b.totalPages.coerceAtLeast(0)
            val page = clampPage(b.pageIndex, total)
            if (!seen.add(page)) continue
            out.add(b.copy(pageIndex = page, totalPages = total))
        }
        return out.sortedWith(compareBy({ it.pageIndex }, { it.createdAt }))
    }

    fun removePage(list: List<MangaBookmark>, pageIndex: Int, totalPages: Int): List<MangaBookmark> {
        val page = clampPage(pageIndex, totalPages)
        // 第135批：与 containsPage 对称——已超出当前总页的旧书签不因钳制相等被误删他页书签
        return list.filterNot { clampPage(it.pageIndex, it.totalPages) == page && (totalPages <= 0 || it.pageIndex < totalPages) }
    }

    // 第461批：书签行删除钮读屏辨识纯逻辑——列表多行删除钮同文，读屏逐行只听删除无法定位所删页；
    // 此口径拼页码后缀供 contentDescription 消费，无删钮的保险箱备注行同样适用，负页钳零防旧数据。
    fun deleteBookmarkLabel461(pageIndex: Int): String = "删除第 " + (pageIndex.coerceAtLeast(0) + 1) + " 页书签"

    // 第461批：书签行时间副行与当前页标记合并纯逻辑——原日期单与页码同行重复显示同一当前态，
    // 与备注摘要各占一行使窄屏行尾按钮被挤；此口径当前页时间前加圆点标记、非当前原样，
    // 时间串由调用方格式化传入（年内短格式），空时间串回空串不渲染空行。
    fun bookmarkTimeText461(timeText: String, isCurrent: Boolean): String {
        val trimmed461 = timeText.trim()
        if (trimmed461.isEmpty()) return ""
        return if (isCurrent) "● " + trimmed461 else trimmed461
    }

    fun bookmarkPageText396(baseText: String, isCurrent: Boolean): String = if (isCurrent) "\u25cf " + baseText else baseText

    // B432_IS_CURRENT_BOOKMARK_PAGE
    // 第538批：书签列表打开落点纯逻辑——列表此前无 LazyListState，打开恒从首条起滚，当前页书签埋深处不可见；
    // 此口径与 isCurrentBookmarkPage432 同源：首个恢复页等于当前页（且原页在当前总页内）回其下标，无当前/空集/无总页回 -1。
    fun bookmarkScrollTarget538(list: List<MangaBookmark>, currentPage: Int, currentTotalPages: Int): Int {
        if (list.isEmpty() || currentTotalPages <= 0) return -1
        return list.indexOfFirst { isCurrentBookmarkPage432(it, currentPage, currentTotalPages) }
    }
    // 第538批：书签行读屏纯逻辑——行内页行单行省略、备注摘要与时间行单行省略，Row 仅 selected 无完整读屏；
    // 此口径读屏拼「完整页行（加当前页词）+ 备注摘要（非空时）+ 时间（非空时）」，视觉省略与圆点标记不变（与 531/537 行读屏同分工）。
    fun bookmarkRowContentDescription538(basePageText: String?, noteSummary: String?, timeText: String?, isCurrent: Boolean): String {
        val page538 = basePageText?.trim().orEmpty()
        val note538 = noteSummary?.trim().orEmpty()
        val time538 = timeText?.trim().orEmpty()
        val head538 = if (isCurrent && page538.isNotEmpty()) page538 + "，当前页" else page538
        val parts538 = ArrayList<String>()
        if (head538.isNotEmpty()) parts538.add(head538)
        if (note538.isNotEmpty()) parts538.add(note538)
        if (time538.isNotEmpty()) parts538.add(time538)
        return parts538.joinToString("，")
    }
    fun isCurrentBookmarkPage432(b: MangaBookmark, currentPage: Int, currentTotalPages: Int): Boolean {
        if (currentTotalPages <= 0) return false
        val safeCurrent432 = currentPage.coerceIn(0, currentTotalPages - 1)
        return restorePage(b, currentTotalPages) == safeCurrent432 && b.pageIndex in 0 until currentTotalPages
    }

    fun sorted(list: List<MangaBookmark>): List<MangaBookmark> =
        list.map { normalize(it) }.distinctBy { it.pageIndex }
            .sortedWith(compareBy({ it.pageIndex }, { it.createdAt }))
}
