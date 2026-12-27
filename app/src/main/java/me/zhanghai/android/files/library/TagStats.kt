package me.zhanghai.android.files.library

/** 媒体库标签使用统计纯逻辑：按条目标签计数，数量降序、同数名称升序（与 MediaLibraryQuery.allTags 同排序口径）。
 *  scopedCounts 按作用域隔离计数：scope="vault" 只计保险箱条目（v: key），其余（含本地）只计非保险箱条目；
 *  调用方在保险箱锁定时不得传入保险箱条目（界面既有作用域/解锁可见性口径），故锁定状态不会显示保险箱标签数。
 *  纯内存计算，不解密、不落盘；标签名本身为既有已落盘的规范化文本（小写去重）。 */
object TagStats {
    data class TagCount(val name: String, val count: Int)

    fun counts(entries: List<MediaEntry>): List<TagCount> {
        val counts = HashMap<String, Int>()
        for (e in entries) for (t in e.item.tags) counts[t] = (counts[t] ?: 0) + 1
        return counts.entries
            .sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key })
            .map { TagCount(it.key, it.value) }
    }

    fun scopedCounts(entries: List<MediaEntry>, scope: String): List<TagCount> {
        val wantVault = scope == "vault"
        return counts(entries.filter { it.item.key.startsWith("v:") == wantVault })
    }

    /** 供筛选条查单个标签数量；不存在返回 0。 */
    fun countOf(stats: List<TagCount>, name: String): Int =
        stats.firstOrNull { it.name == name }?.count ?: 0
}
