package me.zhanghai.android.files.reader

import java.util.Locale

/** 小说全文搜索的纯逻辑：只对内存中的章节文本做关键词查找，不落盘片段。 */
object FullTextSearch {
    const val MAX_RESULTS = 200
    const val CONTEXT_CHARS = 24

    data class Hit(
        val chapterIndex: Int,
        val chapterTitle: String,
        /** 在所属章节原文中的字符偏移（片段定位用）。 */
        val charOffset: Int,
        /** 章节内大致位置比例 0..1（供阅读器跳转滚动）。 */
        val fraction: Float,
        /** 命中上下文片段（空白已折叠为单空格）。 */
        val snippet: String
    )

    data class Result(val hits: List<Hit>, val truncated: Boolean)

    fun normalizeKeyword(raw: String?): String = (raw ?: "").trim()

    /** 把空白折叠为单空格并限长，供片段展示（纯内存，不落盘）。 */
    fun normalizeWhitespace(text: String): String = text.replace(Regex("\\s+"), " ").trim()

    fun snippetOf(text: String, offset: Int, keywordLength: Int): String {
        val flat = normalizeWhitespace(text)
        val kwLen = keywordLength.coerceAtLeast(0)
        val from = (offset - CONTEXT_CHARS).coerceAtLeast(0)
        val to = (offset + kwLen + CONTEXT_CHARS).coerceAtMost(flat.length)
        val core = flat.substring(from, to)
        val prefix = if (from > 0) "…" else ""
        val suffix = if (to < flat.length) "…" else ""
        return prefix + core + suffix
    }

    /**
     * 在全部章节中按关键词搜索（不区分大小写、包含匹配、同一位置不重叠计数）。
     * [chapter] 按下标返回（标题、正文）。结果上限 [MAX_RESULTS]，超限时 truncated=true。
     * 空关键词返回空结果。
     */
    fun search(chapterCount: Int, keyword: String, chapter: (Int) -> Pair<String, String>): Result {
        val kw = normalizeKeyword(keyword)
        if (kw.isEmpty() || chapterCount <= 0) return Result(emptyList(), false)
        val needle = kw.lowercase(Locale.ROOT)
        val hits = ArrayList<Hit>()
        var truncated = false
        for (index in 0 until chapterCount) {
            if (hits.size >= MAX_RESULTS) { truncated = true; break }
            val (title, text) = chapter(index)
            if (text.isEmpty()) continue
            val haystack = text.lowercase(Locale.ROOT)
            var from = 0
            while (from <= haystack.length - needle.length) {
                if (hits.size >= MAX_RESULTS) { truncated = true; break }
                val at = haystack.indexOf(needle, from)
                if (at < 0) break
                hits += Hit(
                    chapterIndex = index,
                    chapterTitle = title,
                    charOffset = at,
                    fraction = if (text.isEmpty()) 0f else (at.toFloat() / text.length).coerceIn(0f, 1f),
                    snippet = snippetOf(text, at, needle.length)
                )
                from = at + needle.length.coerceAtLeast(1)
            }
        }
        // 达到上限但恰好遍历完所有章节时不算截断；上限在循环内被触达（还有未扫章节/同章余下命中）才算截断，
        // 由上面两处赋值保证。若上限恰在最后一章最后一个命中处触达且无余下命中，truncated 保持 false，属精确语义。
        return Result(hits, truncated)
    }
}
