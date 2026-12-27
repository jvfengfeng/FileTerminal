package me.zhanghai.android.files.library

import java.util.Locale

/**
 * 媒体库重复条目检测的纯逻辑（第 55 批）：按规范化标题在同一 scope+type 内分组找重复，
 * 并按「进度 > 收藏 > 评分 > 标签数 > 最近打开」规则给出建议保留项。绝不跨 scope 合并。
 * 规范化规则：去扩展名、trim、折叠连续空白为单个空格、全半角括号互转（（ ）→( )）、
 * 其余全角字符转半角（！～＂＃＄％＆＇（）＊＋，－。／：；＜＝＞？＠［＼］＾＿｀｛｜｝～ 及全角空格）、大小写不敏感（Locale.ROOT 小写）。
 */
object DuplicateDetection {
    fun normalizeTitle(raw: String): String {
        // 先全角转半角（全角句点 ．变成 . 后扩展名同样可去除），再 trim/去扩展名/折叠空白
        val converted = raw.map { toHalfWidth(it) }.joinToString("")
        var s = converted.trim()
        val dot = s.lastIndexOf('.')
        if (dot > 0) s = s.substring(0, dot)
        val sb = StringBuilder(s.length)
        var lastWasSpace = false
        for (c in s) {
            val isSpace = c.isWhitespace()
            if (isSpace) {
                if (!lastWasSpace && sb.isNotEmpty()) sb.append(' ')
                lastWasSpace = true
            } else {
                sb.append(c)
                lastWasSpace = false
            }
        }
        return sb.toString().trim().lowercase(Locale.ROOT)
    }

    private fun toHalfWidth(ch: Char): Char = when (ch) {
        '　' -> ' '
        in '！'..'～' -> (ch.code - 0xFEE0).toChar()
        else -> ch
    }

    /** 一条候选的最小视图（不依赖 Android 类型，便于单测）。 */
    data class EntryView(
        val key: String,
        val title: String,
        val scope: String,
        val type: String,
        val hasProgress: Boolean,
        val favorite: Boolean,
        val rating: Int,
        val tagCount: Int,
        val lastOpenedAt: Long
    )

    data class Group(
        val normalizedTitle: String,
        val entries: List<EntryView>,
        val suggestedKeepKey: String,
        val scope: String,
        val type: String
    ) {
        /** 分组唯一键（scope+type+规范化标题），同名但不同类型/作用域的组互不干扰。 */
        val groupId: String get() = scope + "\u0000" + type + "\u0000" + normalizedTitle
    }

    /** 在同 scope+type 内按规范化标题分组，返回 ≥2 条的重复组（组内按保留优先级排序，建议保留项排首）。 */
    fun findDuplicates(entries: List<EntryView>): List<Group> {
        val byKey = LinkedHashMap<String, LinkedHashMap<String, MutableList<EntryView>>>()
        for (e in entries) {
            val bucket = e.scope + "\u0000" + e.type
            val norm = normalizeTitle(e.title)
            if (norm.isEmpty()) continue
            byKey.getOrPut(bucket) { LinkedHashMap() }.getOrPut(norm) { mutableListOf() }.add(e)
        }
        val out = ArrayList<Group>()
        for ((_, groups) in byKey) {
            for ((norm, members) in groups) {
                if (members.size < 2) continue
                val sorted = members.sortedWith(compareByDescending<EntryView> { it.hasProgress }
                    .thenByDescending { it.favorite }
                    .thenByDescending { it.rating }
                    .thenByDescending { it.tagCount }
                    .thenByDescending { it.lastOpenedAt }
                    .thenBy { it.key })
                out += Group(norm, sorted, sorted.first().key, members.first().scope, members.first().type)
            }
        }
        return out.sortedWith(compareBy<Group> { it.type }.thenBy { it.scope }.thenBy { it.normalizedTitle })
    }

    /** 给定各组保留选择的 key 集合，返回应移除的 key（组内非保留项）；保留项缺失时回落建议保留项。 */
    fun removableKeys(groups: List<Group>, keptByGroupId: Map<String, String>): List<String> {
        val out = ArrayList<String>()
        for (g in groups) {
            val keep = keptByGroupId[g.groupId]?.takeIf { k -> g.entries.any { it.key == k } } ?: g.suggestedKeepKey
            for (e in g.entries) if (e.key != keep) out += e.key
        }
        return out
    }

    /** 确认文案（与单测逐字对齐）。 */
    fun confirmText(removeCount: Int): String =
        "将移除 $removeCount 条重复的媒体库记录（分组引用、进度、收藏、评分、标签等关联数据一并清除）。不会删除任何实际文件或保险箱内容，源文件仍在原位置。此操作仅影响媒体库记录，确定吗？"

    fun emptyText(): String = "没有发现重复条目"
}
