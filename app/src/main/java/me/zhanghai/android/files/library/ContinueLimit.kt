package me.zhanghai.android.files.library

/** 媒体库「继续观看/阅读」与「最近添加」专区的数量档位纯逻辑：6 / 12 / 24 / 全部四档。
 *  仅截取条数，不改变既有排序（继续专区按最近进度倒序、最近添加按加入时间倒序）与进度口径。
 *  默认档为 12（与旧版 continueWatching/recentAdded 默认 limit=12 一致），非法存量回退默认档；
 *  「全部」映射为 Int.MAX_VALUE（实际不截取，take 时等价全量）。
 *  档位由调用方以全局单键持久化（library_ui/continue_limit）：两处专区共用一个入口切换，
 *  不按作用域/类型分开存——用户调一次，本地与保险箱、各类媒体库行为一致。 */
object ContinueLimit {
    const val PREF_KEY = "continue_limit"
    const val INDEX_ALL = 3
    const val DEFAULT_INDEX = 1
    val LABELS = listOf("6 条", "12 条", "24 条", "全部")
    val VALUES = listOf(6, 12, 24, Int.MAX_VALUE)

    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX

    fun label(index: Int): String = LABELS[restoreIndex(index)]

    /** 实际传给 continueWatching/recentAdded 的 limit；「全部」= Int.MAX_VALUE。 */
    fun limitOf(index: Int): Int = VALUES[restoreIndex(index)]

    fun isAll(index: Int): Boolean = restoreIndex(index) == INDEX_ALL

    fun next(index: Int): Int = (restoreIndex(index) + 1) % LABELS.size

    /** 对已排序列表截取：limit 为档位值；与既有 take(limit.coerceAtLeast(0)) 同口径的子集。 */
    fun <T> take(entries: List<T>, index: Int): List<T> = entries.take(limitOf(index))
}
