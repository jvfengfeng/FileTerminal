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

    // 第341批：批量标签对话框已有标签行纯逻辑——并集长串（至多 8 个标签，每个 24 字加井号共 207 字）直拼会在窄屏折成多行撑高对话框挤压输入框与按钮；
    // 此口径规范化后按行上限 90 字容纳整标签，容不下时以省略加共 N 个收尾（N 为规范化后标签总数），短串原样（单个井号前缀、空格分隔）。
    fun commonTagsText341(raw: Collection<String>?): String {
        val tags = normalizeAll(raw)
        if (tags.isEmpty()) return ""
        val limit = 90
        val suffix = " …共" + tags.size + "个"
        val sb = StringBuilder()
        for (tag in tags) {
            val piece = "#" + tag
            val cost = if (sb.isEmpty()) piece.length else piece.length + 1
            if (sb.length + cost + suffix.length > limit && sb.isNotEmpty()) break
            if (sb.isNotEmpty()) sb.append(' ')
            sb.append(piece)
        }
        val joined = tags.joinToString(" ") { "#" + it }
        return if (joined.length <= limit) joined else sb.toString() + suffix
    }

    fun normalizeNote(raw: String?): String = (raw ?: "").trim().take(MAX_NOTE_CHARS)

    /** 搜索用：规范化关键词是否命中任一标签（包含匹配，不区分大小写）。 */
    fun matchesKeyword(tags: Collection<String>?, keyword: String?): Boolean {
        // 第495批：标签侧与文件名侧同走 SearchKeywordGuard.normalizeQuery（全角转半角、截断 255、两端空白），
        // 此前仅 trim 小写，全角关键词（如全角字母组成的标签词）在文件名命中却在标签漏检，与第283批文件名口径不一致。
        val kw = SearchKeywordGuard.normalizeQuery(keyword).lowercase(Locale.ROOT)
        if (kw.isEmpty()) return false
        return tags.orEmpty().any { normalizeOne(it).contains(kw) }
    }

    // B425_TAG_OVERFLOW_SUMMARY
    fun tagOverflowSummary425(raw: Collection<String>?): String {
        val tags425 = normalizeAll(raw)
        if (tags425.size <= 3) return tagsText425(tags425)
        val head425 = tags425.take(3).joinToString(" ") { "#" + it }
        return head425 + " …共" + tags425.size + "个"
    }

    // B425_TAGS_TEXT
    fun tagsText425(tags: List<String>): String {
        if (tags.isEmpty()) return ""
        return tags.joinToString(" ") { "#" + it }
    }
}
