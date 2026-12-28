package me.zhanghai.android.files.library

/** 条目完整移除时的关联数据清理纯逻辑（第168批）：仅按 key 集合判定，
 *  不做 IO。移除媒体库条目时同步清掉阅读日历累计（dailySpent），避免已删源文件
 *  的阅读时长继续残留在日历统计里；收藏/标签/评分/备注随条目本身一并移除，
 *  不在此重复处理。 */
object EntryRemovalCleanup {

    /** 从日历累计表中移除指定 key 的全部日计数，返回新表（原表不被修改）。 */
    fun withoutDailySpent(
        dailySpent: Map<String, Map<String, Long>>,
        keys: Collection<String>
    ): Map<String, Map<String, Long>> {
        val target = keys.toSet()
        if (target.isEmpty()) return dailySpent
        val next = LinkedHashMap<String, Map<String, Long>>()
        for ((key, inner) in dailySpent) {
            if (key !in target) next[key] = inner
        }
        return next
    }

    /** 一批 key 中实际存在日历记录的条目数，按 key 计（一个 key 跨多天只计 1；缺失 key 计 0），供调用方判断是否需要落盘。 */
    fun dailySpentHitCount(dailySpentKeys: Collection<String>, keys: Collection<String>): Int =
        keys.toSet().count { it in dailySpentKeys.toSet() }
}
