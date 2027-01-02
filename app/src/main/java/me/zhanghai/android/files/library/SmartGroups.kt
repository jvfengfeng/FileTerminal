package me.zhanghai.android.files.library

import me.zhanghai.android.files.core.media.MediaTypes

/** 媒体库智能分组（只读自动聚合，不落盘新分组）：按评分/收藏/已读状态/加入时间自动归类，空组不显示。 */
object SmartGroups {

    enum class Kind(val label: String, val description: String) {
        HIGH_RATING("高分", "评分 4 星及以上"),

        FAVORITES("收藏", "已收藏"),

        IN_PROGRESS("进行中", "已开始但未读完"),

        NOT_STARTED("未开始", "尚未开始"),

        FINISHED("已读完", "已标记读完或进度已完成"),

        RECENT_ADDED("最近添加", "最近 7 天内加入媒体库")
    }

    data class Group(val kind: Kind, val title: String, val subtitle: String, val entries: List<MediaEntry>) {
        val count: Int get() = entries.size
    }

    const val HIGH_RATING_MIN: Int = 4
    const val RECENT_ADDED_MS: Long = 7L * 24L * 60L * 60L * 1000L

    fun isHighRating(e: MediaEntry): Boolean = e.item.rating >= HIGH_RATING_MIN
    fun isFavorite(e: MediaEntry): Boolean = e.item.favorite
    fun isInProgress(e: MediaEntry): Boolean = e.readState == MediaReadState.READING
    fun isNotStarted(e: MediaEntry): Boolean = e.readState == MediaReadState.UNREAD
    fun isFinished(e: MediaEntry): Boolean = e.readState == MediaReadState.FINISHED

    /** 最近 7 天：addedAt 在 (now-7d, now] 内；未来时间（时钟回拨）也算最近添加；addedAt<=0（旧数据无时间）不算。 */
    fun isRecentAdded(e: MediaEntry, nowMs: Long): Boolean {
        val added = e.item.addedAt
        if (added <= 0L) return false
        if (added > nowMs) return true
        return nowMs - added <= RECENT_ADDED_MS
    }

    fun matches(kind: Kind, e: MediaEntry, nowMs: Long): Boolean = when (kind) {
        Kind.HIGH_RATING -> isHighRating(e)
        Kind.FAVORITES -> isFavorite(e)
        Kind.IN_PROGRESS -> isInProgress(e)
        Kind.NOT_STARTED -> isNotStarted(e)
        Kind.FINISHED -> isFinished(e)
        Kind.RECENT_ADDED -> isRecentAdded(e, nowMs)
    }

    /**
     * 对同一作用域的条目聚合各智能分组（空组过滤）。scope 由调用方按 key 前缀保证（见 MediaTypes.keyScope），
     * 本函数再按 scope 双重过滤，避免把本地与保险箱条目混入同一总览。
     * 顺序：高分、收藏、进行中、未开始、已读完、最近添加。同一条目可同时出现在多个智能分组。
     */
    fun groups(entries: List<MediaEntry>, scope: String, nowMs: Long): List<Group> {
        val scoped = entries.filter { MediaTypes.keyScope(it.item.key) == scope }
        if (scoped.isEmpty()) return emptyList()
        val out = ArrayList<Group>()
        for (kind in Kind.values()) {
            val picked = scoped.filter { matches(kind, it, nowMs) }
            if (picked.isEmpty()) continue
            out.add(Group(kind = kind, title = kind.label, subtitle = kind.description, entries = picked))
        }
        return out
    }

    fun countOf(kind: Kind, entries: List<MediaEntry>, scope: String, nowMs: Long): Int =
        groups(entries, scope, nowMs).firstOrNull { it.kind == kind }?.count ?: 0

    /** 智能分组标题副行：条目计数 + 自动生成说明。 */
    fun headerLine(g: Group): String = g.title + "（" + g.count + "）· 自动生成"

    // 第574批：智能分组详情头读屏整句纯逻辑——可见头行 headerLine 报计数（标题（N）· 自动生成），
    // 次行 readOnlyHint 又全句报「自动生成…不能移出或改名」，读屏依次聚焦两行同报自动生成双遍；
    // 此口径读屏一条合并（头行本体 + 提示整句），可见行文与行数不变（与计数行读屏整句同分工）。
    fun detailHeadContentDescription574(g: Group): String =
        headerLine(g) + "。" + readOnlyHint()

    // 第574批：智能分组卡片副行读屏整句纯逻辑——副行报「N 项 · 条件说明」单行 maxLines=1 尾截，
    // 小宽卡片「已标记读完或进度已完成」等长条件在尾部即截，读屏经行文本只剩可见截断段（条件全句不可达）；
    // 此口径读屏回「<标题>，<计数> 项，<条件说明>」整句（与卡片标题 CardTitle 读屏 540 同分工：标题行回标题本体，副行补计数与条件），
    // 可见副行文案本体不变。
    fun cardSubtitleContentDescription574(g: Group): String =
        g.title + "，" + g.count.toString() + " 项，" + g.subtitle

    /** 只读详情顶部说明文案。 */
    fun readOnlyHint(): String = "智能分组按评分、收藏与进度自动生成，仅供查看，不能移出或改名。"
}
