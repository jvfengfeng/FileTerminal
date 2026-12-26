package me.zhanghai.android.files.reader

import java.util.Locale

/** 小说目录按章节标题关键词过滤的纯逻辑。 */
object ChapterFilter {
    fun normalizeKeyword(raw: String?): String = (raw ?: "").trim()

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
