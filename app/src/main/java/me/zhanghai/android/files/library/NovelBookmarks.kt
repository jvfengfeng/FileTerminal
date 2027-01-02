package me.zhanghai.android.files.library

/** 小说书签：章节+段落位置+滚动比例+时间+一句摘录。保险箱条目的摘录在 MediaLibrary 落盘时只写 excerptEnc 密文、内存上锁时清空。 */
data class NovelBookmark(
    val chapterIndex: Int,
    val scrollFraction: Float = 0f,
    val paragraphIndex: Int = -1,
    val createdAt: Long = 0L,
    val excerpt: String = "",
    /** 可选备注（本地条目明文 note 落盘；保险箱条目只写 noteEnc 密文，内存上锁清空，见 NovelBookmarkNote）；
     *  旧文件无 note/noteEnc 字段时为空，规范化口径见 EntryNotes。 */
    val note: String = ""
) {
    val positionKey: String get() = "$chapterIndex:$paragraphIndex"
}

object NovelBookmarks {
    const val MAX_BOOKMARKS = 200
    const val EXCERPT_MAX = 80
    fun excerptOf(text: String, limit: Int = EXCERPT_MAX): String {
        val t = text.replace(Regex("\\s+"), " ").trim()
        val lim = limit.coerceAtLeast(0)
        if (t.length <= lim) return t
        if (lim == 0) return ""
        // 第134批：UTF-16 单位截断避开代理对中点（emoji 等），避免孤高代理在 UI/导出乱码
        var cut = lim
        if (cut < t.length && t[cut - 1].isHighSurrogate() && t[cut].isLowSurrogate()) cut--
        return t.take(cut)
    }

    /** 第134批：导出行摘录展示上限——旧文件超长摘录导出时同样截断（避代理对），口径与 excerptOf 共用。 */
    fun exportExcerptOf(excerpt: String): String = excerptOf(excerpt)

    /** 第134批：恢复目标纯逻辑——书签点击恢复 (chapter, fraction) 钳制：章节越界钳到合法区间，
     *  fraction 钳 0..1；文件替换/分章变化后锚点过期时落到钳制章.top 分数，不跳错章越界崩溃。 */
    fun restoreTarget(bookmark: NovelBookmark, chapterCount: Int): Pair<Int, Float> {
        val last = (chapterCount - 1).coerceAtLeast(0)
        val ch = bookmark.chapterIndex.coerceIn(0, last)
        return ch to sanitizeFraction499(bookmark.scrollFraction)
    }

    // 第499批：滚动比例净化纯逻辑——NaN 与无穷值 coerceIn 不收口（NaN 比较全假、原样透出会污染 pendingFraction
    // 与段落锚点均值），恢复与新增持同口径：非有限值回 0，有限值钳 0..1；与 ChapterProgress.overallPercent 同判据。
    fun sanitizeFraction499(raw: Float): Float =
        if (raw.isNaN() || raw.isInfinite()) 0f else raw.coerceIn(0f, 1f)
    /** 第203批：段落锚点恢复分数：优先按段落 index/count 估分数（与字号无关），无段落信息回落原 fraction。
     *  段落序估算 frac=(para+0.5)/count 与原 fraction 取均值钳制，改字号后不整章漂移；count<=0 或 para<0 回落。 */
    fun anchoredFraction(bookmark: NovelBookmark, paragraphCount: Int): Float {
        val base = sanitizeFraction499(bookmark.scrollFraction)
        if (paragraphCount <= 0 || bookmark.paragraphIndex < 0) return base
        val para = bookmark.paragraphIndex.coerceIn(0, paragraphCount - 1)
        val paraFrac = (para.toFloat() + 0.5f) / paragraphCount.toFloat()
        val mixed = (base + paraFrac.coerceIn(0f, 1f)) * 0.5f
        return mixed.coerceIn(0f, 1f)
    }

    fun contains(list: List<NovelBookmark>, b: NovelBookmark): Boolean = list.any { it.positionKey == b.positionKey }
    fun add(list: List<NovelBookmark>, b: NovelBookmark): List<NovelBookmark> {
        // 第492批：先规范化再判重——负章节钳零后 positionKey 与已存「0:段」一致；此前先以原始负章节判重恒漏判，
        // 重复调用同位置产生双条目（已存规范化条目），与漫画页负值钳零判重口径不一致。
        val nb = b.copy(scrollFraction = sanitizeFraction499(b.scrollFraction), excerpt = excerptOf(b.excerpt), chapterIndex = b.chapterIndex.coerceAtLeast(0))
        if (contains(list, nb)) return list
        return (list + nb).sortedWith(compareBy({ it.chapterIndex }, { it.paragraphIndex }, { it.createdAt })).takeLast(MAX_BOOKMARKS)
    }
    fun remove(list: List<NovelBookmark>, b: NovelBookmark): List<NovelBookmark> = list.filterNot { it.positionKey == b.positionKey }

    /** 按章节+段落位置设置/清除备注（本地与保险箱均在内存设置，落盘口径由 MediaLibrary 决定）：
     *  未找到位置原样返回；空规范化结果=清除备注；其余字段与顺序不变。 */
    fun withNote(list: List<NovelBookmark>, target: NovelBookmark, rawNote: String?): List<NovelBookmark> {
        if (list.none { it.positionKey == target.positionKey }) return list
        val note = EntryNotes.normalize(rawNote)
        return list.map { if (it.positionKey == target.positionKey) it.copy(note = note) else it }
    }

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
