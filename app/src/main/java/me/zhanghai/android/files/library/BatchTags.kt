package me.zhanghai.android.files.library

import java.util.Locale

/** 批量添加/移除标签的纯逻辑：复用既有规范化口径（trim、小写 Locale.ROOT、单标签 ≤24 字符、最多 8 个、去重保序）。
 *  添加为并集（已达上限时新增不入，截断保序）；移除为差集；输入解析与单条 TagEditDialog 同口径（逗号/中文逗号/顿号/空格分隔）。 */
object BatchTags {
    const val MAX_TAGS = 8
    const val MAX_TAG_LENGTH = 24

    fun parseInput(text: String?): List<String> {
        if (text.isNullOrEmpty()) return emptyList()
        return text.split(',', '，', '、', ' ', '　').filter { it.isNotBlank() }
    }

    /** 规范化单个标签；空白返回空串。 */
    fun normalizeOne(tag: String?): String {
        if (tag == null) return ""
        val unified = tag.replace('　', ' ').replace('，', ',').replace('、', ',')
        val first = unified.split(',').firstOrNull() ?: ""
        return first.trim().lowercase(Locale.ROOT).take(MAX_TAG_LENGTH)
    }

    /** 规范化标签集合：去重保序、丢空白、上限钳制。 */
    fun normalizeAll(raw: Collection<String>?): List<String> {
        val out = ArrayList<String>()
        for (t in raw.orEmpty()) {
            val n = normalizeOne(t)
            if (n.isEmpty() || n in out) continue
            out.add(n)
            if (out.size >= MAX_TAGS) break
        }
        return out
    }

    /** 在现有标签上批量添加（并集，达上限截断）；existing 先规范化。 */
    fun added(existing: Collection<String>?, toAdd: Collection<String>?): List<String> =
        normalizeAll(normalizeAll(existing) + normalizeAll(toAdd))

    // 第289批：标签重命名合并纯逻辑。把 oldTag 改名为 newTag 时两侧先规范化（小写/trim/上限），
    // 目标已存在则合并去重保序（不产生两个同义标签），源不存在原样返；源与目标规范化同名返原集合。
    // 解决「改名到已存在的规范名时并存 Tech 与 tech 两份同义标签」的冲突口径（调用方据返集计数）。
    fun renamed(existing: Collection<String>?, oldTag: String?, newTag: String?): List<String> {
        val base = normalizeAll(existing)
        val from = normalizeOne(oldTag)
        val to = normalizeOne(newTag)
        if (from.isEmpty() || to.isEmpty() || from == to) return base
        if (from !in base) return base
        val out = ArrayList<String>()
        for (t in base) {
            val mapped = if (t == from) to else t
            if (mapped !in out) out.add(mapped)
            if (out.size >= MAX_TAGS) break
        }
        return out
    }

    /** 从现有标签批量移除（差集，规范化后比较）。 */
    fun removed(existing: Collection<String>?, toRemove: Collection<String>?): List<String> {
        val drop = normalizeAll(toRemove).toSet()
        return normalizeAll(existing).filter { it !in drop }
    }
}
