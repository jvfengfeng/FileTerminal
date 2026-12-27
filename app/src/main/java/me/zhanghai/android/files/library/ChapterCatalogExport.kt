package me.zhanghai.android.files.library

/** 小说章节清单导出的纯逻辑（与 BookmarkExport 同口径脱敏）：
 *  本地书：标题用书名（trim、空白回退「未命名」）；保险箱书（v: 开头）标题写「保险箱小说章节清单」、章节只用「第 N 章」位置口径（不写真实章名/书名/路径）；
 *  每章一行：序号+章名/「第 N 章」+「（字数）」后缀（字数缺失=null 不写后缀）。
 *  章节字数口径与 ChapterWordCount 一致（chapterText 字符数，负钳 0）。不落盘。
 */
object ChapterCatalogExport {

    data class Entry(
        /** 章节展示名（1 起始序号由导出时按下标生成）；本地用真实章名，保险箱由导出逻辑替换为「第 N 章」。 */
        val title: String,
        /** 章节字数；null=缺失（不显示），<0=钳 0。 */
        val chars: Long?
    )

    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    /** 单行章节文案：本地「序号. 章名（字数）」；字数缺失省略括号后缀。 */
    fun lineOf(index: Int, entry: Entry, vault: Boolean): String {
        val seq = (index + 1).toString() + ". "
        val name = if (vault) "第 " + (index + 1) + " 章" else entry.title.trim().ifEmpty { "第 " + (index + 1) + " 章" }
        val chars = entry.chars
        return if (chars == null) seq + name else seq + name + "（" + ChapterWordCount.format(chars) + "）"
    }

    /** 整份清单：首行统计（书名 + 章节数 + 总字数如有），逐章一行；空目录只首行与「暂无章节。」 */
    fun format(key: String, bookTitle: String, chapters: List<Entry>): String {
        val vault = isVaultKey(key)
        val titleLine = if (vault) "保险箱小说章节清单" else "章节清单：" + bookTitle.trim().ifEmpty { "未命名" }
        var total = 0L
        var anyChars = false
        for (e in chapters) {
            val c = e.chars
            if (c != null) { anyChars = true; total += ChapterWordCount.clamp(c) }
        }
        val totalPart = if (anyChars) " · 约 " + ChapterWordCount.format(total) + "）" else "）"
        val lines = ArrayList<String>()
        lines.add(titleLine + "（共 " + chapters.size + " 章" + totalPart)
        if (chapters.isEmpty()) lines.add("暂无章节。")
        for (i in chapters.indices) lines.add(lineOf(i, chapters[i], vault))
        val note = truncationNote(chapters)
        if (note.isNotEmpty()) lines.add(note)
        return lines.joinToString("\n")
    }

    /** 清单行数口径（供界面统计）：首行 + 暂无行(空) 或 每章一行 */
    fun lineCount(chapters: List<Entry>): Int = if (chapters.isEmpty()) 2 else 1 + chapters.size

    /** 与既有导出按钮文案（保险箱仅位置）一致的确认/文件命名：本地「章节清单_<书名>.txt」由调用方清洗书名，保险箱不含书名/路径。 */
    fun defaultFileName(key: String, bookTitle: String): String {
        if (isVaultKey(key)) return "保险箱小说章节清单.txt"
        val clean = bookTitle.trim().replace("/", "_").replace("\\", "_").ifEmpty { "未命名" }
        return "章节清单_" + clean + ".txt"
    }

    /** 导出行上限防误爆：本地章数超限时按上限截断并在末行标注（调用方决定是否调用）。 */
    const val MAX_CHAPTERS = 10000
    fun truncated(chapters: List<Entry>): List<Entry> =
        if (chapters.size <= MAX_CHAPTERS) chapters else chapters.subList(0, MAX_CHAPTERS)

    /** 截断标注行（size>MAX 时非空，否则空串）。 */
    fun truncationNote(chapters: List<Entry>): String =
        if (chapters.size <= MAX_CHAPTERS) "" else "……（其余 " + (chapters.size - MAX_CHAPTERS) + " 章未导出）"
}
