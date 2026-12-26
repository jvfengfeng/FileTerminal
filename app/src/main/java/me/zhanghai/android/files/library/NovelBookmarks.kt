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
}
