package me.zhanghai.android.files.library

/** 小说书签：章节+段落位置+滚动比例+时间+一句摘录。保险箱条目的摘录在 MediaLibrary 落盘时只写 excerptEnc 密文、内存上锁时清空。 */
data class NovelBookmark(
    val chapterIndex: Int,
    val scrollFraction: Float = 0f,
    val paragraphIndex: Int = -1,
    val createdAt: Long = 0L,
    val excerpt: String = ""
) {
    val positionKey: String get() = "$chapterIndex:$paragraphIndex"
}

object NovelBookmarks {
    const val MAX_BOOKMARKS = 200
    const val EXCERPT_MAX = 80
    fun excerptOf(text: String, limit: Int = EXCERPT_MAX): String {
        val t = text.replace(Regex("\\s+"), " ").trim()
        return if (t.length <= limit) t else t.take(limit.coerceAtLeast(0))
    }
    fun contains(list: List<NovelBookmark>, b: NovelBookmark): Boolean = list.any { it.positionKey == b.positionKey }
    fun add(list: List<NovelBookmark>, b: NovelBookmark): List<NovelBookmark> {
        if (contains(list, b)) return list
        val nb = b.copy(scrollFraction = b.scrollFraction.coerceIn(0f, 1f), excerpt = excerptOf(b.excerpt), chapterIndex = b.chapterIndex.coerceAtLeast(0))
        return (list + nb).sortedWith(compareBy({ it.chapterIndex }, { it.paragraphIndex }, { it.createdAt })).takeLast(MAX_BOOKMARKS)
    }
    fun remove(list: List<NovelBookmark>, b: NovelBookmark): List<NovelBookmark> = list.filterNot { it.positionKey == b.positionKey }

    /** 按摘录文字搜索过滤书签：归一化关键词（trim），空关键词返回全部；
     *  大小写不敏感子串匹配摘录或章节/段落位置文案。纯内存过滤，保险箱摘录只在本函数参数中出现，不落盘。 */
    fun filterByExcerpt(list: List<NovelBookmark>, query: String?): List<NovelBookmark> {
        val q = normalizeQuery(query)
        if (q.isEmpty()) return list
        return list.filter { matches(it, q) }
    }

    fun normalizeQuery(query: String?): String = query?.trim()?.lowercase(java.util.Locale.ROOT).orEmpty()

    /** 摘录是否命中归一化关键词（空关键词恒命中；摘录为空仅在空关键词时命中）。 */
    fun matches(bookmark: NovelBookmark, normalizedQuery: String): Boolean {
        if (normalizedQuery.isEmpty()) return true
        val excerpt = bookmark.excerpt.lowercase(java.util.Locale.ROOT)
        if (excerpt.contains(normalizedQuery)) return true
        val positionText = "第 " + (bookmark.chapterIndex + 1) + " 章"
        return positionText.lowercase(java.util.Locale.ROOT).contains(normalizedQuery) ||
            if (bookmark.paragraphIndex >= 0) ("第 " + (bookmark.paragraphIndex + 1) + " 段").contains(normalizedQuery) else false
    }
}
