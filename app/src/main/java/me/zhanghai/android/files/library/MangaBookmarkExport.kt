package me.zhanghai.android.files.library

/** 漫画书签导出清单文本的纯逻辑。
 *  MangaBookmark 本身只含页码/总页数/时间（无标题或摘录，本地与保险箱同为纯数字）。本地导出首行含书名、
 *  逐行「第 N 页(/ 共 M 页)」；保险箱导出只含页码位置，首行恒为通用标题、绝不含书名明文。
 *  页码 1 基显示（pageIndex.coerceAtLeast(0)+1），totalPages>0 才附总页数；空清单为统计头+暂无书签。
 *  仅格式化内存中的清单，不解密、不落盘；文件由调用方经系统选择器写到用户自选 .txt。 */
object MangaBookmarkExport {
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    fun lineOf(bookmark: MangaBookmark): String {
        val page = "第 " + (bookmark.pageIndex.coerceAtLeast(0) + 1) + " 页"
        return if (bookmark.totalPages > 0) "- " + page + " / 共 " + bookmark.totalPages + " 页" else "- " + page
    }

    fun format(key: String, bookTitle: String, bookmarks: List<MangaBookmark>): String {
        val titleLine = if (isVaultKey(key)) "保险箱漫画书签清单" else "漫画书签清单：" + bookTitle.ifBlank { "未命名" }
        val lines = ArrayList<String>()
        lines.add(titleLine + "（共 " + bookmarks.size + " 项）")
        if (bookmarks.isEmpty()) lines.add("暂无书签。")
        for (b in bookmarks) lines.add(lineOf(b))
        return lines.joinToString("\n")
    }
}
