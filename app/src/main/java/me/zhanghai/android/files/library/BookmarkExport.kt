package me.zhanghai.android.files.library


/** 小说书签导出清单文本的纯逻辑：本地书导出章节名+段落序号+摘录；
 *  保险箱书（key 以 v: 开头）只导出章节/段落位置，摘录以占位标注、绝不导出明文
 *  （保险箱摘录落盘只写 excerptEnc 密文、内存上锁清空）。章节名由调用方传入（内存中的章节标题），
 *  保险箱书章节名同为内存明文：为避免把正文标题写出，保险箱导出章节名仅用「第 N 章」位置口径。 */
object BookmarkExport {
    const val VAULT_EXCERPT_PLACEHOLDER = "（保险箱书签摘录不导出）"

    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /** 章节位置文案：优先真实章名（本地），无章名时用「第 N 章」；段落 >=0 时附「第 M 段」。 */
    fun positionText(bookmark: NovelBookmark, chapterTitle: String?): String {
        val chapter = chapterTitle?.trim()?.takeIf { it.isNotEmpty() }
            ?: ("第 " + (bookmark.chapterIndex + 1) + " 章")
        return if (bookmark.paragraphIndex >= 0) chapter + " · 第 " + (bookmark.paragraphIndex + 1) + " 段" else chapter
    }

    /** 单条导出行：本地含摘录（空白摘录省略）、保险箱用位置+占位标注。 */
    fun lineOf(key: String, bookmark: NovelBookmark, chapterTitle: String?): String {
        val pos = if (isVaultKey(key)) positionText(bookmark, null) else positionText(bookmark, chapterTitle)
        val base = if (isVaultKey(key)) {
            "- " + pos + "：" + VAULT_EXCERPT_PLACEHOLDER
        } else if (bookmark.excerpt.isNotBlank()) {
            // 第134批：导出摘录同样截断到 EXCERPT_MAX（旧文件超长摘录不整段倾倒；新文件已由 add 截断，恒等）
            "- " + pos + "：" + NovelBookmarks.exportExcerptOf(bookmark.excerpt)
        } else {
            "- " + pos
        }
        if (isVaultKey(key)) return base
        val note = EntryNotes.normalize(bookmark.note)
        return if (note.isNotEmpty()) base + "｜批注：" + note else base
    }

    /** 整份清单：首行统计（书名/总数），逐项一行。空书签返回统计头与「暂无书签。」。 */
    fun format(key: String, bookTitle: String, bookmarks: List<NovelBookmark>, chapterTitleOf: (Int) -> String?): String {
        val titleLine = if (isVaultKey(key)) "保险箱小说书签清单" else "书签清单：" + bookTitle.ifBlank { "未命名" }
        val lines = ArrayList<String>()
        lines.add(titleLine + "（共 " + bookmarks.size + " 项）")
        if (bookmarks.isEmpty()) lines.add("暂无书签。")
        for (b in bookmarks) lines.add(lineOf(key, b, chapterTitleOf(b.chapterIndex)))
        return lines.joinToString("\n")
    }
}
