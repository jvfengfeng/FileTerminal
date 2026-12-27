package me.zhanghai.android.files.library

/**
 * 小说划线笔记：现有阅读器为整章滚动的普通 Text 段落，无文本选区能力，
 * 故退而以「当前段落」为摘录做书签笔记（见 NovelBookmarks）。本对象只抽笔记的
 * 规范化/排序/导出纯逻辑，不新增落盘字段：摘录与批注复用既有 NovelBookmark.excerpt/note，
 * 保存在 MediaLibrary 的 bookmarks 表中，保险箱条目沿用 excerptEnc/noteEnc 密文口径、
 * 上锁清内存，导出见 BookmarkExport。
 */
object NovelHighlightNotes {

    const val EXCERPT_MAX = NovelBookmarks.EXCERPT_MAX

    /** 摘录规范化：复用 NovelBookmarks.excerptOf（空白折叠、trim、截断到 80 字）。 */
    fun normalizeExcerpt(raw: String?): String = NovelBookmarks.excerptOf(raw.orEmpty())

    /** 批注 = 既有书签备注（trim + 至多 200 字，空 = 清除），存储口径不新增。 */
    fun normalizeAnnotation(raw: String?): String = EntryNotes.normalize(raw)

    /** 一条笔记是否可保存：摘录非空（当前段落为摘录，空段落不落盘）。 */
    fun isSaveable(excerpt: String?): Boolean = !excerpt.isNullOrBlank()

    /** 筛选条件：关键词（命中摘录或批注，空 = 不筛）、时间下界/上界毫秒（<=0 = 该侧不限）。 */
    data class Filter(val keyword: String? = null, val fromMs: Long = 0L, val toMs: Long = 0L)

    /** 关键词规范化：复用摘录折叠口径比对（空白折叠 + trim），空转空串。 */
    fun normalizeKeyword(raw: String?): String = raw.orEmpty().replace(Regex("\\s+"), " ").trim()

    /** 一条笔记是否命中筛选：关键词（摘录/批注包含，不区分大小写）AND 时间区间（含端点）；createdAt=0 按未定时间处理，
     *  未设时间筛选时保留、设了任一界时剔除（避免 0 时刻误命中旧时间段）。 */
    fun matchesFilter(note: NovelBookmark, filter: Filter): Boolean {
        val kw = normalizeKeyword(filter.keyword).lowercase(java.util.Locale.ROOT)
        if (kw.isNotEmpty()) {
            val inExcerpt = normalizeExcerpt(note.excerpt).lowercase(java.util.Locale.ROOT).contains(kw)
            val inAnnotation = normalizeAnnotation(note.note).lowercase(java.util.Locale.ROOT).contains(kw)
            if (!inExcerpt && !inAnnotation) return false
        }
        if (filter.fromMs > 0L || filter.toMs > 0L) {
            if (note.createdAt <= 0L) return false
            if (filter.fromMs > 0L && note.createdAt < filter.fromMs) return false
            if (filter.toMs > 0L && note.createdAt > filter.toMs) return false
        }
        return true
    }

    /** 按筛选过滤（保持既有排序入参口径，调用方通常先 sorted）。 */
    fun filtered(notes: List<NovelBookmark>, filter: Filter): List<NovelBookmark> =
        notes.filter { matchesFilter(it, filter) }

    /** 筛选摘要行：无筛选为空串（导出头沿用既有口径），有筛选说明条件与命中/总数。 */
    fun filterSummary(total: Int, matched: Int, filter: Filter): String {
        val kw = normalizeKeyword(filter.keyword)
        val hasKw = kw.isNotEmpty()
        val hasRange = filter.fromMs > 0L || filter.toMs > 0L
        if (!hasKw && !hasRange) return ""
        val parts = ArrayList<String>()
        if (hasKw) parts.add("关键词「" + kw + "」")
        if (hasRange) {
            val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.ROOT)
            val fromTxt = if (filter.fromMs > 0L) fmt.format(java.util.Date(filter.fromMs)) else "不限"
            val toTxt = if (filter.toMs > 0L) fmt.format(java.util.Date(filter.toMs)) else "不限"
            parts.add("时间 " + fromTxt + " ~ " + toTxt)
        }
        return "筛选：" + parts.joinToString("；") + "（命中 " + matched + "/" + total + " 项）"
    }

    /** 按筛选导出的整份笔记清单：先筛选再复用既有 exportText 脱敏口径，头行追加筛选摘要（无筛选时与 exportText 逐字一致）。
     *  空结果本地头 + 「无符合筛选条件的笔记。」；保险箱沿用统计头口径、「暂无笔记。」。 */
    fun exportFiltered(key: String, bookTitle: String, notes: List<NovelBookmark>, chapterTitleOf: (Int) -> String?, filter: Filter): String {
        val matched = filtered(notes, filter)
        val summary = filterSummary(notes.size, matched.size, filter)
        if (summary.isEmpty()) return exportText(key, bookTitle, notes, chapterTitleOf)
        if (BookmarkExport.isVaultKey(key)) {
            val lines = ArrayList<String>()
            lines.add("保险箱笔记清单（共 " + matched.size + " 项）")
            lines.add(summary)
            if (matched.isEmpty()) lines.add("暂无笔记。")
            for (b in sorted(matched)) lines.add(BookmarkExport.lineOf(key, b, null))
            return lines.joinToString("\n")
        }
        val lines = ArrayList<String>()
        lines.add("笔记清单：" + bookTitle.ifBlank { "未命名" } + "（共 " + matched.size + " 项）")
        lines.add(summary)
        if (matched.isEmpty()) lines.add("无符合筛选条件的笔记。")
        for (b in sorted(matched)) lines.add(exportLine(key, b, chapterTitleOf(b.chapterIndex)))
        return lines.joinToString("\n")
    }

    /** 笔记列表排序：按章节、段落、时间升序（与 NovelBookmarks.add 的落盘顺序一致）。 */
    fun sorted(notes: List<NovelBookmark>): List<NovelBookmark> =
        notes.sortedWith(compareBy({ it.chapterIndex }, { it.paragraphIndex }, { it.createdAt }))

    /** 导出行：本地含时间与批注；保险箱仅位置 + 既有占位，绝不导出摘录/批注明文。 */
    fun exportLine(key: String, bookmark: NovelBookmark, chapterTitle: String?): String {
        if (BookmarkExport.isVaultKey(key)) return BookmarkExport.lineOf(key, bookmark, null)
        val base = BookmarkExport.lineOf(key, bookmark, chapterTitle)
        val note = normalizeAnnotation(bookmark.note)
        val time = if (bookmark.createdAt > 0L) {
            "（" + java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).format(java.util.Date(bookmark.createdAt)) + "）"
        } else {
            ""
        }
        return base + time + if (note.isNotEmpty()) "｜批注：" + note else ""
    }

    /** 导出整份笔记清单：本地含书名/总数与逐项行；保险箱仅统计与位置行。空笔记返回统计头与「暂无笔记。」 */
    fun exportText(key: String, bookTitle: String, notes: List<NovelBookmark>, chapterTitleOf: (Int) -> String?): String {
        if (BookmarkExport.isVaultKey(key)) {
            val lines = ArrayList<String>()
            lines.add("保险箱笔记清单（共 " + notes.size + " 项）")
            if (notes.isEmpty()) lines.add("暂无笔记。")
            for (b in sorted(notes)) lines.add(BookmarkExport.lineOf(key, b, null))
            return lines.joinToString("\n")
        }
        val lines = ArrayList<String>()
        lines.add("笔记清单：" + bookTitle.ifBlank { "未命名" } + "（共 " + notes.size + " 项）")
        if (notes.isEmpty()) lines.add("暂无笔记。")
        for (b in sorted(notes)) lines.add(exportLine(key, b, chapterTitleOf(b.chapterIndex)))
        return lines.joinToString("\n")
    }
}
