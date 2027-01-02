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
