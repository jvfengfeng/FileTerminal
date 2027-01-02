package me.zhanghai.android.files.library

import java.util.Locale

/** PDF 书签导出清单文本的纯逻辑。
 *  PdfBookmark 本身只含页码/总页数/时间（无标题/摘录字段，本地与保险箱同为纯数字），故本地导出
 *  为「文件名 + 页码(/总页数)」；保险箱 PDF 只导出页码位置，绝不导出文件名/标题明文，首行也不含书名。
 *  仅格式化内存中的清单，不解密、不落盘；导出文件由调用方经系统选择器写到用户自选 .txt。 */
object PdfBookmarkExport {
    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    // 第548批：导出建议文件名纯逻辑——此前本地/保险箱同用固定名「PDF书签导出.txt」，多本书导出在系统选择器里同名不可分辨，
    // 且用户在选择器改名前看不出是哪本书的书签；本地沿小说书签同口径走 EntryNotes.normalizeExportFileName
    // （斜杠/控制符/空白折叠、60 字上限）拼「<书名>_PDF书签导出.txt」（去 .pdf 后缀不叠后缀），
    // 空名回退固定名本身不双拼；保险箱恒回通用名绝不带真实文件名/路径（与 format 首行脱敏同口径）。
    fun defaultFileName548(key: String, fileName: String?): String {
        if (isVaultKey(key)) return "保险箱PDF书签导出.txt"
        val trimmed548 = fileName?.trim().orEmpty()
        val base548 = if (trimmed548.lowercase(Locale.ROOT).endsWith(".pdf")) trimmed548.dropLast(4) else trimmed548
        val clean548 = EntryNotes.normalizeExportFileName(base548, "PDF书签导出")
        return if (clean548 == "PDF书签导出") clean548 + ".txt" else clean548 + "_PDF书签导出.txt"
    }

    // 第548批：导出钮读屏纯逻辑——钮文「导出书签文本/导出（仅页码）」短句无作用域与计数，
    // 读屏只听动作不知含不含文件名、共几项；此口径回「动作，作用域，共 N 项」整句（计数负钳零），
    // 调用方以当前列表 size 传入与 format 首行「共 N 项」同源，视觉钮文不变。
    fun exportButtonContentDescription548(key: String, count: Int): String =
        if (isVaultKey(key)) "导出书签，仅页码不含文件名，共 " + count.coerceAtLeast(0) + " 项"
        else "导出书签文本，含文件名和页码，共 " + count.coerceAtLeast(0) + " 项"

    // 第548批：导出成功提示纯逻辑——原裸句「书签已导出」不报项数，选错文件/空清单时无法对账；
    // 此口径回「书签已导出，共 N 项」（负钳零），项数由调用方以实际写入的清单列表 size 传入同源。
    fun successMessage548(count: Int): String = "书签已导出，共 " + count.coerceAtLeast(0) + " 项"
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
