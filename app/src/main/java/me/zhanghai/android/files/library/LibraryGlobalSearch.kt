package me.zhanghai.android.files.library

import java.util.Locale

/** 媒体库全局搜索纯逻辑（第 65 批）：跨小说/漫画/视频/分组名/标签统一搜索。
 *  输入：全类型条目 + 分组归属映射（key -> 分组名列表）+ 作用域 + 关键词。
 *  输出：按类型分段，段内同既有排序口径。本地与保险箱作用域严格隔离：
 *  只匹配 keyScope == scope 的条目；保险箱条目标题由调用方只在解锁后传入，
 *  锁定时保险箱条目不入列表（见 MediaLibraryActivity 全局搜索作用域判断）。 */
object LibraryGlobalSearch {

    /** 第143批：保险箱锁定占位标题（与 MediaLibrary.VAULT_LOCKED_TITLE 同值）。锁定态内存条目标题恒为此值，
     *  全局搜索不得凭占位标题命中保险箱条目（否则搜「保险箱」会把全部锁定条目列出并回显计数/分组，属标题侧泄露）。 */
    const val VAULT_LOCKED_PLACEHOLDER_TITLE = "保险箱文件"

    enum class Rank { TITLE, GROUP, TAG }

    data class Hit(
        val key: String,
        val type: String,
        val title: String,
        val groupName: String?,
        val tags: List<String>,
        val addedAt: Long,
        val rank: Rank,
        val matchedText: String,
        val favorite: Boolean = false,
        val rating: Int = 0
    )

    data class Section(val type: String, val label: String, val hits: List<Hit>)

    fun typeLabel(type: String): String = when (type) {
        MediaLibrary.TYPE_NOVEL -> "小说"
        MediaLibrary.TYPE_MANGA -> "漫画"
        MediaLibrary.TYPE_VIDEO -> "视频"
        MediaLibrary.TYPE_PDF -> "PDF"
        else -> type
    }

    private val TYPE_ORDER = listOf(MediaLibrary.TYPE_NOVEL, MediaLibrary.TYPE_MANGA, MediaLibrary.TYPE_VIDEO, MediaLibrary.TYPE_PDF)


    /** 全部命中：空关键词返回空（全局搜索不展示全量）；每词须在标题/分组名/任一标签中出现（AND）。 */
    fun search(
        items: List<MediaItem>,
        groupNamesByKey: Map<String, List<String>>,
        scope: String,
        query: String?
    ): List<Section> {
        val tokens = NoteSearch.tokensOf(query)
        if (tokens.isEmpty()) return emptyList()
        val hits = ArrayList<Hit>()
        // 第143批：同 key 去重——同一条目若以两种 type 出现在输入里（损坏/旧库迁移），只保留首次命中，
        // 否则同 key 会在两个类型段各出现一次：LazyColumn key=k 重复抛错、totalHits 与对话框 per-key 计数双计。
        val seenKeys = HashSet<String>()
        for (item in items) {
            if (MediaLibrary.keyScope(item.key) != scope) continue
            if (!seenKeys.add(item.key)) continue
            val groupNames = groupNamesByKey[item.key].orEmpty()
            if (!matches(item, groupNames, tokens)) continue
            hits.add(toHit(item, groupNames, tokens))
        }
        val sections = ArrayList<Section>()
        for (type in TYPE_ORDER) {
            val inType = hits.filter { it.type == type }
            if (inType.isEmpty()) continue
            sections.add(Section(type, typeLabel(type), sortHits(inType)))
        }
        // 未知类型（历史数据）追加在后，按类型名分组
        val known = TYPE_ORDER.toSet()
        val others = hits.filter { it.type !in known }.groupBy { it.type }
        for ((type, list) in others) {
            sections.add(Section(type, typeLabel(type), sortHits(list)))
        }
        return sections
    }

    private fun isVaultLockedPlaceholder(item: MediaItem): Boolean =
        MediaLibrary.keyScope(item.key) == MediaLibrary.SCOPE_VAULT &&
            item.title == VAULT_LOCKED_PLACEHOLDER_TITLE

    private fun matches(item: MediaItem, groupNames: List<String>, tokens: List<String>): Boolean {
        // 第143批：锁定占位条目不凭占位标题命中（见 VAULT_LOCKED_PLACEHOLDER_TITLE）；
        // 分组名/标签仍可命中——锁定态调用方不得传入保险箱分组名/标签明文，此为纯逻辑兜底。
        val titleHit = !isVaultLockedPlaceholder(item)
        return tokens.all { tok ->
            (titleHit && tok in item.title.lowercase(Locale.ROOT)) ||
                groupNames.any { tok in it.lowercase(Locale.ROOT) } ||
                item.tags.any { tok in it.lowercase(Locale.ROOT) }
        }
    }

    private fun toHit(item: MediaItem, groupNames: List<String>, tokens: List<String>): Hit {
        val titleLower = item.title.lowercase(Locale.ROOT)
        // toHit 仅在 matches 为真后调用；若 tokens 全靠分组/标签命中而标题恰为占位，rank 自然落 GROUP/TAG 分支。
        val firstGroup = groupNames.firstOrNull()
        val rank: Rank
        val matchedText: String
        val hitGroup = groupNames.firstOrNull { g -> tokens.any { it in g.lowercase(Locale.ROOT) } }
        val hitTag = item.tags.firstOrNull { t -> tokens.any { it in t.lowercase(Locale.ROOT) } }
        when {
            // 占位标题不算标题命中：靠分组/标签入选的占位条目 rank 落 GROUP/TAG，matchedText 不回显占位标题
            !isVaultLockedPlaceholder(item) && tokens.any { it in titleLower } -> { rank = Rank.TITLE; matchedText = item.title }
            hitGroup != null -> { rank = Rank.GROUP; matchedText = hitGroup }
            else -> { rank = Rank.TAG; matchedText = hitTag ?: item.title }
        }
        return Hit(
            key = item.key, type = item.type, title = item.title, groupName = firstGroup,
            tags = item.tags, addedAt = item.addedAt, rank = rank, matchedText = matchedText,
            favorite = item.favorite, rating = item.rating
        )
    }

    fun sortHits(hits: List<Hit>): List<Hit> = hits.sortedWith(
        compareBy<Hit> { it.rank.ordinal }
            .thenByDescending { it.favorite }
            .thenByDescending { it.addedAt }
            .thenBy { it.title.lowercase(Locale.ROOT) }
            .thenBy { it.key }
    )

    fun totalHits(sections: List<Section>): Int = sections.sumOf { it.hits.size }

    /** 分组归属映射（key -> 分组名列表），由 MediaLibrary.groups + groupItems 拼装，本函数只做去重排序。 */
    fun groupNamesByKey(groups: List<MediaGroup>, itemsByGroup: Map<String, List<String>>): Map<String, List<String>> {
        val out = HashMap<String, ArrayList<String>>()
        for (g in groups) {
            for (key in itemsByGroup[g.id].orEmpty()) {
                val list = out.getOrPut(key) { ArrayList() }
                if (g.name !in list) list.add(g.name)
            }
        }
        return out
    }
}
