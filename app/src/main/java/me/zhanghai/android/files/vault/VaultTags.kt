package me.zhanghai.android.files.vault

import java.util.Locale

/** 保险箱节点标签/备注纯逻辑：与媒体库 BatchTags/EntryNotes 同口径（trim、小写 Locale.ROOT、单标签≤24字符、最多8个、去重保序；
 *  备注 trim+最多200字），但置于 vault 层独立实现——架构守卫禁止 vault 反向依赖 library，字段随加密索引保存、锁定时不可见。 */
object VaultTags {
    const val MAX_TAGS = 8
    const val MAX_TAG_LENGTH = 24
    const val MAX_NOTE_CHARS = 200

    fun parseInput(text: String?): List<String> {
        if (text.isNullOrEmpty()) return emptyList()
        return text.split(',', '，', '、', ' ').filter { it.isNotBlank() }
    }

    fun normalizeOne(tag: String?): String = (tag ?: "").trim().lowercase(Locale.ROOT).take(MAX_TAG_LENGTH)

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

    fun added(existing: Collection<String>?, toAdd: Collection<String>?): List<String> =
        normalizeAll(normalizeAll(existing) + normalizeAll(toAdd))

    fun removed(existing: Collection<String>?, toRemove: Collection<String>?): List<String> {
        val drop = normalizeAll(toRemove).toSet()
        return normalizeAll(existing).filter { it !in drop }
    }

    /** 批量编辑组合口径：先移除再添加（同一标签既移除又添加时保留添加结果）。 */
    fun applyEdit(existing: Collection<String>?, toAdd: Collection<String>?, toRemove: Collection<String>?): List<String> =
        added(removed(existing, toRemove), toAdd)

    fun normalizeNote(raw: String?): String = (raw ?: "").trim().take(MAX_NOTE_CHARS)

    /** 搜索用：规范化关键词是否命中任一标签（包含匹配，不区分大小写）。 */
    fun matchesKeyword(tags: Collection<String>?, keyword: String?): Boolean {
        val kw = (keyword ?: "").trim().lowercase(Locale.ROOT)
        if (kw.isEmpty()) return false
        return tags.orEmpty().any { normalizeOne(it).contains(kw) }
    }
}
