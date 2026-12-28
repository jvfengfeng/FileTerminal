package me.zhanghai.android.files.library

/** 媒体库标签使用统计纯逻辑：按条目标签计数，数量降序、同数名称升序（与 MediaLibraryQuery.allTags 同排序口径）。
 *  scopedCounts 按作用域隔离计数：scope="vault" 只计保险箱条目（v: key），其余（含本地）只计非保险箱条目；
 *  调用方在保险箱锁定时不得传入保险箱条目（界面既有作用域/解锁可见性口径），故锁定状态不会显示保险箱标签数。
 *  第131批修正：计数前按 TagFilter 口径（trim+小写）规范化，countOf 同口径查找——旧库脏标签（" SciFi "/"scifi"）不再双份计数与筛选对不上。
 *  纯内存计算，不解密、不落盘。 */
object TagStats {
    data class TagCount(val name: String, val count: Int)

    fun counts(entries: List<MediaEntry>): List<TagCount> {
        val counts = HashMap<String, Int>()
        for (e in entries) for (t in e.item.tags) {
            val n = TagFilter.normalize(t)
            if (n.isNotEmpty()) counts[n] = (counts[n] ?: 0) + 1
        }
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { TagCount(it.key, it.value) }
    }

    fun scopedCounts(entries: List<MediaEntry>, scope: String): List<TagCount> {
        val wantVault = scope == "vault"
        return counts(entries.filter { it.item.key.startsWith("v:") == wantVault })
    }

    /** 供筛选条查单个标签数量；按规范化后名查找，不存在返回 0。 */
    fun countOf(stats: List<TagCount>, name: String): Int {
        val n = TagFilter.normalize(name)
        return stats.firstOrNull { TagFilter.normalize(it.name) == n }?.count ?: 0
    }
}
