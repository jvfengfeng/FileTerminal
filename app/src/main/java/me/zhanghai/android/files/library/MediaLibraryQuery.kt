/*
 * 媒体库查询逻辑（纯逻辑，无 Android 依赖）：搜索、状态筛选、排序、继续观看与统计。
 * 数据来源由 MediaLibrary 提供（条目 + 进度），本文件只做内存内筛选/排序，
 * 不新增任何落盘字段，也不改变 library.json 格式。
 */

package me.zhanghai.android.files.library

import java.util.Locale

/** 条目已读状态：手动标记优先，否则按进度是否读完判定。 */
enum class MediaReadState { UNREAD, READING, FINISHED }

/** 状态筛选：全部 / 未开始 / 进行中 / 已读完 / 已收藏（收藏与状态正交，误选收藏时只按 favorite 过滤）。 */
enum class MediaStateFilter { ALL, UNREAD, READING, FINISHED, FAVORITES }

enum class MediaSortOrder { ADDED_DESC, TITLE_ASC, PROGRESS_RECENT, PROGRESS_PERCENT, RATING_DESC, SIZE_DESC }

data class MediaLibraryStats(
    val total: Int,
    val unread: Int,
    val reading: Int,
    val finished: Int,
    val favorites: Int,
    val percentKnown: Int,
    val avgPercent: Int,
    val totalSpentMs: Long = 0L
)

/** 媒体条目 + 其进度视图片段（查询的输入单位）。 */
data class MediaEntry(
    val item: MediaItem,
    val progress: MediaProgress?
) {
    /** 进度百分比 0..100；总量未知（total<=0）或无进度时返回 null。 */
    val percent: Int? get() {
        val p = progress ?: return null
        if (p.total <= 0) return null
        // 第120批：统一四舍五入口径（(value*100 + total/2)/total，钳 0..100），与顶部平均百分比、RecentWatched、本地卡片同口径；旧向下截断会把 99.6% 显示为 99% 且 avgPercent 系统性偏低 0~1 个百分点
        val pct = ((p.value * 100L + p.total / 2L) / p.total).toInt()
        return pct.coerceIn(0, 100)
    }

    /** 已读状态：手动标记优先（true→已读完、false→未开始），否则按百分比/进度判定。 */
    val readState: MediaReadState get() {
        item.readOverride?.let { return if (it) MediaReadState.FINISHED else MediaReadState.UNREAD }
        val p = progress ?: return MediaReadState.UNREAD
        val pct = percent
        return when {
            pct != null && pct >= 100 -> MediaReadState.FINISHED
            // 视频播完时调用方写入 value==total（见 PlayerActivity 的 STATE_ENDED 分支）；漫画读到最后一页同样
            p.value > 0 -> MediaReadState.READING
            else -> MediaReadState.UNREAD
        }
    }

    /** 是否已产生进度（继续观看专区的入选条件之一）。 */
    val hasProgress: Boolean get() = progress != null && progress.value > 0

    /** 第305批：条目累计时长纯逻辑——条目 spentMs 为准（总览/卡片同读条目）；进度行 spentMs 仅为冗余副本，自 library.json 读取时同步钳为条目值，避免旧库或备份导入后两份累计不一致让页速与总览各读一份。负值按 0 钳制，无条目时按进度原值钳非负返回。 */
    fun canonicalSpentMs(): Long = item.spentMs.coerceAtLeast(0L)
}

object MediaLibraryQuery {
    // 第305批：进度行累计时长与条目对齐纯逻辑，钳非负；无进度原样返回列表。供 library.json 读取与备份导入写回前共用口径，避免进度副本与条目双份不一致。
    fun alignProgressSpent(progresses: List<MediaProgress>, spentByKey: Map<String, Long>): List<MediaProgress> =
        progresses.map { p -> p.copy(spentMs = (spentByKey[p.key] ?: p.spentMs).coerceAtLeast(0L)) }

    // 第305批：小说进度落盘值纯逻辑——最后一章补存章节总量（与漫画第302批、PDF 第303批同口径），避免读完仍判未读完。中间章逐值不变，空书返回 0。
    fun novelProgressValueForSave(chapterIndex: Int, chapterCount: Int): Long {
        val t = chapterCount.toLong()
        if (t <= 0L) return 0L
        val c = chapterIndex.toLong().coerceIn(0L, t - 1L)
        return if (c >= t - 1L) t else c
    }
    /** 累计时长格式化：<1分钟显示秒，<1小时显示分，≥1小时显示时:分。 */
    fun formatSpent(ms: Long): String {
        val sec = (ms.coerceAtLeast(0L) / 1000L)
        return when {
            sec < 60 -> "${sec}秒"
            sec < 3600 -> "${sec / 60}分钟"
            else -> "${sec / 3600}小时${(sec % 3600) / 60}分"
        }
    }

    /** 单次时长增量钳制：负数→0，超过上限按上限计（防止挂机/切后台未暂停刷爆）。 */
    fun clampSpentDelta(deltaMs: Long, maxMs: Long = 60_000L): Long = deltaMs.coerceIn(0L, maxMs.coerceAtLeast(0L))

    // 第216批：视频观看墙钟增量纯逻辑——位置增量除以倍速得真实观看秒数；倍速非法（小于等于0、无穷）按1倍速；位置回拖或未前进归0
    fun wallClockSpentMs(positionDeltaMs: Long, speed: Float): Long {
        if (positionDeltaMs <= 0L) return 0L
        val s = if (speed.isNaN() || speed.isInfinite() || speed <= 0f) 1f else speed
        val wall = (positionDeltaMs.toDouble() / s.toDouble()).toLong()
        return wall.coerceAtLeast(0L)
    }

    // 第216批：清除进度回滚累计的纯逻辑——进度清除后条目累计同清为0，日历按日累计不回滚（已发生的时间不可抹）
    fun spentAfterProgressClear(): Long = 0L

    /** 批量组装条目与对应进度（按 key 关联），保持条目原顺序。 */
    fun entries(items: List<MediaItem>, progresses: List<MediaProgress>): List<MediaEntry> {
        val byKey = progresses.associateBy { it.key }
        return items.map { MediaEntry(it, byKey[it.key]) }
    }

    /** 按 key 集合取子集（保持原顺序）：供已缓存全量条目的调用方按未分组等子集过滤复用，
     *  避免每次按键都重新组装条目并重新拉取进度列表。keys 为空返回空列表。 */
    fun subsetByKeys(entries: List<MediaEntry>, keys: Set<String>): List<MediaEntry> =
        if (keys.isEmpty()) emptyList() else entries.filter { it.item.key in keys }

    /** 标题关键词搜索（不区分大小写、忽略空白切分多词 AND）；空查询返回原列表。 */
    fun search(entries: List<MediaEntry>, query: String): List<MediaEntry> {
        // 关键词分词只算一次（此前经 NoteSearch.matches 对每条目重复分词+转小写，条目多时按键全量放大）
        val tokens = NoteSearch.tokensOf(query)
        if (tokens.isEmpty()) return entries
        return entries.filter { e ->
            // 标题恒参与匹配；备注仅本地条目参与（保险箱条目备注不解密、不参与搜索，见 NoteSearch）
            NoteSearch.matchesTokens(e.item.key, e.item.title, e.item.note, tokens)
        }
    }

    /** 按已读状态/收藏筛选。 */
    fun filterByState(entries: List<MediaEntry>, filter: MediaStateFilter): List<MediaEntry> = when (filter) {
        MediaStateFilter.ALL -> entries
        MediaStateFilter.UNREAD -> entries.filter { it.readState == MediaReadState.UNREAD }
        MediaStateFilter.READING -> entries.filter { it.readState == MediaReadState.READING }
        MediaStateFilter.FINISHED -> entries.filter { it.readState == MediaReadState.FINISHED }
        MediaStateFilter.FAVORITES -> entries.filter { it.item.favorite }
    }

    /** 收藏置顶开关键（按作用域+类型分别记忆，见 UI 层调用）。 */
    fun favoriteFirstKey(scope: String, type: String): String = "fav_first_${scope}_$type"

    /** 第 118 批：排序偏好键与恢复口径（纯逻辑）。键按作用域+类型隔离防串扰；存的是枚举名，
     *  旧版本存的非法名/null/空串一律回退默认 ADDED_DESC 不崩；恢复结果与界面选中态同源（调用方以返回值驱动勾选）。 */
    fun sortPrefKey(scope: String, type: String): String = "sort_" + scope + "_" + type

    // 第254批：媒体库排序菜单当前项标记纯逻辑。工具栏排序按钮已显示当前排序名，菜单打开时当前项
    // 再拼勾号属同一「当前排序」标记双显；此口径菜单项恒不拼勾号（当前项靠按钮名与点击即切换识别），
    // 排序名本身与偏好恢复口径不变。返回是否应在菜单项尾拼当前勾号（恒 false）。
    fun sortMenuShowsCurrentMark(): Boolean = false

    // 第254批：标签筛选清空按钮文案纯逻辑。已选标签芯片本身已高亮选中态，已选个数无需在清空按钮再报一遍，
    // 原「清空（已选 N 个标签，需同时包含全部）」把计数与 AND 说明塞进按钮与芯片选中态同义叠床；
    // 此口径按钮只显「清空」动作，AND 语义由选中芯片语义（需同时包含全部）保留在说明口径外。
    fun clearTagsButtonText(selectedCount: Int): String = "清空"

    // 第273批：已选标签清除残留纯逻辑——恢复集合规范化后与现存标签集求交，失效标签(条目已删或标签已改名)剔除，空规范化丢弃；筛选芯片选中态与过滤口径同源。
    fun pruneSelectedTags(selected: Collection<String>?, availableTags: Collection<String>?): Set<String> {
        val available = TagFilter.normalizeSelection(availableTags)
        val picked = TagFilter.normalizeSelection(selected)
        val out = LinkedHashSet<String>()
        for (t in picked) {
            if (t in available) out.add(t)
        }
        return out
    }

    // 第273批：标签芯片可达计数纯逻辑——计数取未应用标签筛选时的全量计数，界面计数条与实际列表条数同源于 tagStats，不另算交集。
    fun tagChipCount(counts: Map<String, Int>, rawTag: String?): Int {
        val n = TagFilter.normalize(rawTag)
        if (n.isEmpty()) return 0
        return counts[n] ?: 0
    }

    // 第273批：全局搜索标题计数纯逻辑——标题项数恒等于各段命中之和，空段已过滤，计数与列表实际条数同源。
    fun globalSearchTitleCount(sectionSizes: List<Int>): Int {
        var total = 0
        for (s in sectionSizes) {
            if (s > 0) total += s
        }
        return total
    }

    fun restoreSortOrder(rawName: String?) : MediaSortOrder =
        enumValues<MediaSortOrder>().firstOrNull { it.name == rawName } ?: MediaSortOrder.ADDED_DESC

    // 第214批：详情页筛选状态恢复口径（进程重建后与旋转一致）——状态筛选非法名回 ALL；已选标签经 TagFilter 规范化去重丢空白；高亮仅高分开关原样布尔恢复
    fun restoreStateFilter(rawName: String?): MediaStateFilter =
        enumValues<MediaStateFilter>().firstOrNull { it.name == rawName } ?: MediaStateFilter.ALL

    fun filterStatePrefName(filter: MediaStateFilter): String = filter.name

    /** 收藏置顶排序：先收藏组，再按原排序规则；开关关时与原 sort 完全一致。稳定排序保证同组内次序不变。 */
    fun sortFavoriteFirst(entries: List<MediaEntry>, order: MediaSortOrder, favoriteFirst: Boolean): List<MediaEntry> {
        val sorted = sort(entries, order)
        if (!favoriteFirst) return sorted
        val favs = sorted.filter { it.item.favorite }
        if (favs.isEmpty() || favs.size == sorted.size) return sorted
        val rest = sorted.filter { !it.item.favorite }
        return favs + rest
    }

    /** 排序：加入时间倒序（默认）/ 标题升序 / 最近进度 / 进度百分比倒序（无百分比排最后）。 */
    fun sort(entries: List<MediaEntry>, order: MediaSortOrder): List<MediaEntry> = when (order) {
        MediaSortOrder.ADDED_DESC -> entries.sortedWith(
            compareByDescending<MediaEntry> { it.item.addedAt }
                .thenBy { it.item.title.lowercase(Locale.ROOT) }
                .thenBy { it.item.key }
        )
        MediaSortOrder.TITLE_ASC -> entries.sortedWith(
            compareBy<MediaEntry> { it.item.title.lowercase(Locale.ROOT) }
                .thenByDescending { it.item.addedAt }
                .thenBy { it.item.key }
        )
        MediaSortOrder.PROGRESS_RECENT -> entries.sortedWith(
            compareByDescending<MediaEntry> { it.progress?.updatedAt ?: 0L }
                .thenByDescending { it.item.addedAt }
                .thenBy { it.item.title.lowercase(Locale.ROOT) }
                .thenBy { it.item.key }
        )
        MediaSortOrder.PROGRESS_PERCENT -> entries.sortedWith(
            compareByDescending<MediaEntry> { it.percent ?: -1 }
                .thenByDescending { it.progress?.updatedAt ?: 0L }
                .thenByDescending { it.item.addedAt }
                .thenBy { it.item.title.lowercase(Locale.ROOT) }
                .thenBy { it.item.key }
        )
        MediaSortOrder.RATING_DESC -> entries.sortedWith(
            compareByDescending<MediaEntry> { it.item.rating }
                .thenByDescending { it.item.addedAt }
                .thenBy { it.item.title.lowercase(Locale.ROOT) }
                .thenBy { it.item.key }
        )
        MediaSortOrder.SIZE_DESC -> entries.sortedWith(Comparator { a: MediaEntry, b: MediaEntry ->
            MediaSize.compareForSort(a.item.sizeBytes, a.item.addedAt, b.item.sizeBytes, b.item.addedAt)
        }.thenBy { it.item.title.lowercase(Locale.ROOT) }.thenBy { it.item.key })
    }

    // 第257批：继续专区与最近专区同屏时按 key 去重——在读条目既是最近进度又是继续观看，会以两张同封面卡在同屏双显，优先保留靠前的继续观看卡；最近列表传入其 key 集后整表剔除重叠，顺序不变。空排除集原样返回，调用方无需判空。
    fun recentExcludingContinuing(recent: List<MediaProgress>, continuingKeys: Set<String>): List<MediaProgress> {
        if (continuingKeys.isEmpty()) return recent
        return recent.filter { it.key !in continuingKeys }
    }

    /** 「最近添加」专区：按加入媒体库时间（addedAt）倒序取前 [limit]。 */
    fun recentAdded(entries: List<MediaEntry>, limit: Int = 12): List<MediaEntry> =
        entries.sortedByDescending { it.item.addedAt }.take(limit.coerceAtLeast(0))

    // 第233批：最近添加专区与继续观看专区同屏时按 key 去重——同条目刚加入又在读会以两张同封面卡重复出现，优先保留继续观看卡，recentAdded 传入其 key 集后剔除重叠
    fun recentAddedExcluding(entries: List<MediaEntry>, limit: Int = 12, excludeKeys: Set<String> = emptySet()): List<MediaEntry> {
        if (excludeKeys.isEmpty()) return recentAdded(entries, limit)
        return entries.filter { it.item.key !in excludeKeys }.sortedByDescending { it.item.addedAt }.take(limit.coerceAtLeast(0))
    }

    /** 全部标签（去重、按条目出现计数倒序、同频按名称）；供筛选条展示。 */
    fun allTags(entries: List<MediaEntry>): List<Pair<String, Int>> {
        // 第131批：与 TagFilter/TagStats 同口径规范化计数（旧库 "SciFi"/"scifi" 合并为一档）
        val counts = HashMap<String, Int>()
        for (e in entries) for (t in e.item.tags) {
            val n = TagFilter.normalize(t)
            if (n.isNotEmpty()) counts[n] = (counts[n] ?: 0) + 1
        }
        return counts.entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).map { it.key to it.value }
    }

    fun filterByMinRating(entries: List<MediaEntry>, minRating: Int): List<MediaEntry> =
        // 第131批：条目评分先钳制 0..5 再比较——与 RatingStats 分布口径一致（脏值 9 按 5 计，不会以 9 分通过 5 星筛选）
        if (minRating <= 0) entries else entries.filter { it.item.rating.coerceIn(0, 5) >= minRating.coerceIn(1, 5) }

    /** 按多个标签筛选（AND 语义）：同时包含全部所选标签才显示；空所选不过滤。 */
    fun filterByTags(entries: List<MediaEntry>, tags: Collection<String>?): List<MediaEntry> {
        val need = TagFilter.normalizeSelection(tags)
        if (need.isEmpty()) return entries
        return entries.filter { TagFilter.matchesAll(it.item.tags, need) }
    }

    /** 按单个标签筛选（标签已规范化为小写，比较前同样规范化）。 */
    fun filterByTag(entries: List<MediaEntry>, tag: String): List<MediaEntry> {
        val n = tag.trim().lowercase(Locale.ROOT)
        if (n.isEmpty()) return entries
        return entries.filter { TagFilter.matchesAll(it.item.tags, listOf(n)) }
    }

    /**
     * 「随便看看」随机推荐：从未读完条目里随机抽 [count] 个（不足则有多少抽多少）；
     * 全部已读完时退回全量随机。[random] 注入便于单测。
     */
    fun pickRandom(entries: List<MediaEntry>, count: Int = 1, random: kotlin.random.Random = kotlin.random.Random.Default): List<MediaEntry> {
        val pool = entries.filter { it.readState != MediaReadState.FINISHED }.ifEmpty { entries }
        if (pool.isEmpty() || count <= 0) return emptyList()
        return pool.shuffled(random).take(count.coerceAtMost(pool.size))
    }

    /**
     * 「继续观看/阅读」专区：有进度且未读完的条目，按最近更新时间倒序取前 [limit]。
     * 手动标记已读完的条目不入选；无百分比但看过中间进度的也入选。
     */
    fun continueWatching(entries: List<MediaEntry>, limit: Int = 12): List<MediaEntry> =
        entries.filter { it.hasProgress && it.readState == MediaReadState.READING }
            .sortedByDescending { it.progress?.updatedAt ?: 0L }
            .take(limit.coerceAtLeast(0))

    /** 统计：总数、各状态计数、收藏数、百分比已知条目数与平均百分比（无已知百分比时为 0）。 */
    fun stats(entries: List<MediaEntry>): MediaLibraryStats {
        var unread = 0; var reading = 0; var finished = 0; var favorites = 0
        var percentKnown = 0; var percentSum = 0
        for (e in entries) {
            when (e.readState) {
                MediaReadState.UNREAD -> unread++
                MediaReadState.READING -> reading++
                MediaReadState.FINISHED -> finished++
            }
            if (e.item.favorite) favorites++
            e.percent?.let { percentKnown++; percentSum += it }
        }
        // 第120批：与 MediaEntry.percent 同口径四舍五入，避免整数截断系统性偏低（手工例：[99,100] 旧口径 99、新口径 100）
        val avg = if (percentKnown > 0) (percentSum + percentKnown / 2) / percentKnown else 0
        val totalSpent = entries.sumOf { it.item.spentMs.coerceAtLeast(0L) }
        return MediaLibraryStats(entries.size, unread, reading, finished, favorites, percentKnown, avg, totalSpent)
    }
}
