package me.zhanghai.android.files.ui.reader

/** 小说书签与笔记列表行呈现的纯逻辑（第380批）。
 *  书签弹窗行与笔记弹窗行同源同一份 NovelBookmark 数据、同一批字体档位入口
 *  （NovelBookmarkFontSize 与 NovelBookmarkRowHeight、无新增偏好键），此前笔记行四行
 *  Text 均未传 fontSize（正文默认值）、时间行用短日期格式，与书签行已加书签字号档、
 *  时间辅行小字号的口径不一致；本对象只收口行文案拼装与时间行格式判定，
 *  不改变数据字段、筛选（filterByExcerpt 与 NovelHighlightNotes.filtered）、
 *  定位（restoreTarget 与 anchoredFraction）与导出导出口径。 */
object NovelBookmarkListUi380 {

    /** 书签行章节主行文案：与书签弹窗既有拼法逐字一致（章号加可选段号），不改文案。 */
    fun chapterLine380(bookmarkChapterIndex: Int, bookmarkParagraphIndex: Int): String =
        "第 " + (bookmarkChapterIndex + 1) + " 章" + if (bookmarkParagraphIndex >= 0) " · 第 " + (bookmarkParagraphIndex + 1) + " 段" else ""

    /** 笔记行章节主行文案：本批起与书签行共用上函数同一拼法，不再各自手拼后漂移。 */
    fun noteChapterLine380(bookmarkChapterIndex: Int, bookmarkParagraphIndex: Int): String =
        chapterLine380(bookmarkChapterIndex, bookmarkParagraphIndex)

    /** 笔记行与书签行共用时间辅行格式：完整日期时间模板至分、与笔记导出行时间模板同口径；
     *  时间未知（createdAt 不大于 0）时返回空串不渲染时间行，避免 1970 年时刻误读为真实创建时间。 */
    fun timeLine380(createdAt: Long): String {
        if (createdAt <= 0L) return ""
        return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).format(java.util.Date(createdAt))
    }

    /** 书签行时间辅行是否同口径：本批起书签行也走 timeLine380 全日期模板，
     *  两弹窗同一条目的创建时间在两处逐字一致可核对，不再一处只到月日一处到年。 */
    fun bookmarkTimeLine380(createdAt: Long): String = timeLine380(createdAt)

    /** 行内备注摘要前缀：书签行与笔记行共用同一前缀判定（笔记行既有批注前缀与书签行备注前缀
     *  文案不同属既有分工，本批不改前缀文案，只锁定非空才渲染的同一门禁口径）。 */
    fun hasRowNote380(rawNote: String?): Boolean = !me.zhanghai.android.files.library.EntryNotes.normalize(rawNote).isEmpty()

    // 第527批：书签/笔记弹窗打开滚动落点纯逻辑——弹窗此前无 LazyListState，书签多时当前章书签埋在列表深处不可见须手动长滚；
    // 此口径在筛选后可见集内找当前章第一条书签下标（空集/无当前章回 -1 跳过），与目录 520 同钳制口径；
    // 只定落点不改过滤（filterByExcerpt）与定位本体，打开时落点一次不随筛选词变化重滚。
    fun bookmarkScrollTarget527(visibleChapterIndices: List<Int>, currentChapterIndex: Int, chapterCount: Int): Int {
        if (chapterCount <= 0 || visibleChapterIndices.isEmpty()) return -1
        val cur527 = currentChapterIndex.coerceIn(0, chapterCount - 1)
        return visibleChapterIndices.indexOf(cur527)
    }
    // 第527批：书签/笔记行读屏纯逻辑——主行单行尾截且当前态只靠整行加粗加字色（与 364 目录行同分工缺口），读屏听不到当前章；
    // 此口径读屏回完整主行（章标题加章段拼串）加状态词，当前行另由调用方接 selected 语义（与 520 目录行同判），视觉不变。
    fun bookmarkRowContentDescription527(lineText: String, isCurrentChapter: Boolean): String =
        lineText.trim() + if (isCurrentChapter) "，当前章" else ""
    // B429_CURRENT_CHAPTER_MARK
    fun isCurrentChapter429(bookmarkChapterIndex: Int, currentChapterIndex: Int, chapterCount: Int): Boolean {
        if (chapterCount <= 0) return false
        val safeCount429 = chapterCount
        val bookmarkSafe429 = bookmarkChapterIndex.coerceIn(0, safeCount429 - 1)
        val currentSafe429 = currentChapterIndex.coerceIn(0, safeCount429 - 1)
        return bookmarkSafe429 == currentSafe429
    }

    // B429_BOOKMARK_CHAPTER_TITLE
    fun bookmarkChapterTitle429(rawTitle: String?, bookmarkChapterIndex: Int, chapterCount: Int): String {
        val safeTitle429 = rawTitle?.trim().orEmpty()
        if (safeTitle429.isNotEmpty()) return safeTitle429
        return if (chapterCount <= 0) "" else "第 " + (bookmarkChapterIndex.coerceIn(0, chapterCount - 1) + 1) + " 章"
    }
}
