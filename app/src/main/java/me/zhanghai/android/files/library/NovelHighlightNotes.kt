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
