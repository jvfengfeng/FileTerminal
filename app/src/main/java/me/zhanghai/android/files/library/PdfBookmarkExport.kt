package me.zhanghai.android.files.library

/** PDF 书签导出清单文本的纯逻辑。
 *  PdfBookmark 本身只含页码/总页数/时间（无标题/摘录字段，本地与保险箱同为纯数字），故本地导出
 *  为「文件名 + 页码(/总页数)」；保险箱 PDF 只导出页码位置，绝不导出文件名/标题明文，首行也不含书名。
 *  仅格式化内存中的清单，不解密、不落盘；导出文件由调用方经系统选择器写到用户自选 .txt。 */
object PdfBookmarkExport {
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /** 单条导出行：页码（1 起）；totalPages>0 时附「/ 共 N 页」。 */
    fun lineOf(bookmark: PdfBookmark): String {
        val page = "第 " + (bookmark.pageIndex.coerceAtLeast(0) + 1) + " 页"
        return if (bookmark.totalPages > 0) "- " + page + " / 共 " + bookmark.totalPages + " 页" else "- " + page
    }

    /** 整份清单：本地首行含文件名（空名回退「未命名」）；保险箱首行恒为通用标题、不含文件名。空书签为统计头+暂无。 */
    fun format(key: String, fileName: String, bookmarks: List<PdfBookmark>): String {
        val titleLine = if (isVaultKey(key)) "保险箱PDF书签清单" else "PDF书签清单：" + fileName.ifBlank { "未命名" }
        val lines = ArrayList<String>()
        lines.add(titleLine + "（共 " + bookmarks.size + " 项）")
        if (bookmarks.isEmpty()) lines.add("暂无书签。")
        for (b in bookmarks) lines.add(lineOf(b))
        return lines.joinToString("\n")
    }
}
