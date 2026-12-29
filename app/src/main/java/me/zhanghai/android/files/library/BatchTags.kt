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

    /** 从现有标签批量移除（差集，规范化后比较）。 */
    fun removed(existing: Collection<String>?, toRemove: Collection<String>?): List<String> {
        val drop = normalizeAll(toRemove).toSet()
        return normalizeAll(existing).filter { it !in drop }
    }
}
