package me.zhanghai.android.files.library

import java.util.Locale

/** 媒体库多标签筛选纯逻辑：AND 语义——同时包含全部所选标签才显示。
 *  标签与条目标签均按既有规范化（去空格、转小写 Locale.ROOT）比较；空所选表示不过滤。 */
object TagFilter {
    // 第217批：全角空白兼容——全角空格（U+3000）与半角空格等价，最后统一 trim 转小写
    fun normalize(tag: String?): String {
        val raw = tag ?: return ""
        return raw.replace('　', ' ').trim().lowercase(Locale.ROOT)
    }

    /** 规范化并去重所选标签集合（空白标签丢弃）。 */
    fun normalizeSelection(selected: Collection<String?>?): Set<String> {
        if (selected.isNullOrEmpty()) return emptySet()
        val out = LinkedHashSet<String>()
        for (t in selected) {
            val n = normalize(t)
            if (n.isNotEmpty()) out.add(n)
        }
        return out
    }

    /** 条目标签是否包含全部所选标签。 */
    fun matchesAll(itemTags: Collection<String>?, selected: Collection<String?>?): Boolean {
        val need = normalizeSelection(selected)
        if (need.isEmpty()) return true
        val have = itemTags.orEmpty().map { normalize(it) }.toSet()
        return have.containsAll(need)
    }

    /** 过滤条目列表：仅保留同时包含全部所选标签的条目。 */
    fun <T> filter(items: List<T>, tagsOf: (T) -> Collection<String>?, selected: Collection<String?>?): List<T> {
        val need = normalizeSelection(selected)
        if (need.isEmpty()) return items
        return items.filter { matchesAll(tagsOf(it), need) }
    }

    /** 在已选集合中切换某标签（已选则移除，未选则加入；标签空白则原样）。 */
    fun toggle(selected: Set<String>, tag: String): Set<String> {
        val n = normalize(tag)
        if (n.isEmpty()) return selected
        return if (n in selected) selected - n else selected + n
    }

    /** 已选标签数提示文案用：是否处于筛选激活态。 */
    fun isActive(selected: Collection<String?>?): Boolean = normalizeSelection(selected).isNotEmpty()
}
