package me.zhanghai.android.files.reader

import java.util.Locale

/** 小说目录按章节标题关键词过滤的纯逻辑。 */
object ChapterFilter {
    // 第499批：目录关键词与全仓搜索同口径归一（trim + 全角转半角），否则搜全角「第１章」恒无命中而正文搜索可命中。
    // reader 层禁止反向依赖 vault 的 SearchKeywordGuard，故层内自带同源折叠（U+FF01..FF5E 减 0xFEE0、全角空格转半角空格）。
    fun normalizeKeyword(raw: String?): String {
        val trimmedText = (raw ?: "").trim()
        val folded = StringBuilder(trimmedText.length)
        for (ch in trimmedText) {
            val code = ch.code
            val out = when {
                code == 0x3000 -> ' '
                code in 0xFF01..0xFF5E -> (code - 0xFEE0).toChar()
                else -> ch
            }
            folded.append(out)
        }
        return folded.toString().trim()
    }

    /** 标题是否命中关键词：不区分大小写、包含匹配；空关键词视为“不过滤”（全部章节）。 */
    // 第547批：目录空命中行纯逻辑——空命中行此前直拼归一化关键词全文无上限，长词（粘贴长串）会撑高对话框，
    // 且无整句读屏时截断后完整词无回声。此口径视觉沿 436 全文无命中同口径 40 字上限截断（完整词仍在搜索框内），
    // 读屏回完整归一化词整句；关键词空回无括号句（空筛选不走此行，仅防御）。
    fun tocNoHitText547(keyword: String?): String {
        val kw547 = normalizeKeyword(keyword)
        if (kw547.isEmpty()) return "没有匹配的章节"
        val shown547 = if (kw547.length > 40) kw547.substring(0, 39) + "…" else kw547
        return "没有匹配「" + shown547 + "」的章节"
    }
    fun tocNoHitContentDescription547(keyword: String?): String {
        val kw547 = normalizeKeyword(keyword)
        return if (kw547.isEmpty()) "没有匹配的章节" else "没有匹配「" + kw547 + "」的章节"
    }
    fun matches(title: String, keyword: String): Boolean {
        val kw = normalizeKeyword(keyword)
        if (kw.isEmpty()) return true
        return title.lowercase(Locale.ROOT).contains(kw.lowercase(Locale.ROOT))
    }

    /**
     * 返回命中章节的下标（保持原目录顺序）。关键词为空返回全部下标；
     * 无匹配返回空列表，由界面显示空状态提示。
     */
    fun filteredIndices(titles: List<String>, keyword: String): List<Int> {
        val kw = normalizeKeyword(keyword)
        if (kw.isEmpty()) return titles.indices.toList()
        return titles.indices.filter { matches(titles[it], kw) }
    }
}
