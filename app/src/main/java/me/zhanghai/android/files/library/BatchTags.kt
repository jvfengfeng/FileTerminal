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

    // 第564批：媒体库批量标签弹窗空操作门纯逻辑——弹窗此前添加/移除两钮恒可点，输入为空/纯分隔符/全空白时
    // parseInput 回空、addTagsToItems/removeTagsFromItems 对空标签集恒回 0 变更却照走 Toast「0 项变更（共 N 项）」并关窗，
    // 与保险箱批量标签弹窗（VaultTagUi377.canSaveBatch377 两侧均空禁用确认钮）同类无动作假成功；同口径到媒体库侧。
    // 单标签编辑弹窗留空=清空是真实动作，不在此门内（其保存门另行判定）；此处只管批量增/删两侧各「解析后非空才可点」。
    fun canBatchTagEdit564(parsedCount: Int): Boolean = parsedCount > 0

    // 第564批：批量标签输入钳长纯逻辑——输入框此前无长度上限，粘贴数千字时多行输入框被撑高、弹窗滚动与按钮被挤；
    // 与保险箱 VaultTagUi377.clampTagInput377 同口径（8 个标签 × 24 字 + 7 个分隔符），在此自持上限避免 library 反向依赖 vault；权威规范化仍由 parseInput/normalizeAll 再钳。
    const val MAX_TAG_INPUT_CHARS564: Int = MAX_TAGS * MAX_TAG_LENGTH + (MAX_TAGS - 1)

    fun clampTagInput564(text: String?): String = (text ?: "").take(MAX_TAG_INPUT_CHARS564)

    // 第564批：已有标签行完整读屏纯逻辑——行内文案经 VaultTags.commonTagsText341 截断（90 字加"…共 N 个"），
    // 读屏只剩截断段且"…共 N 个"尾缀被当正文读；此口径回规范化后全量井号串（至多 8 个 × 24 字+井号，长度有限），空回空不渲染；视觉截断口径不变。
    fun existingTagsContentDescription564(existing: Collection<String>?): String =
        normalizeAll(existing).joinToString(" ") { "#" + it }

    /** 从现有标签批量移除（差集，规范化后比较）。 */
    fun removed(existing: Collection<String>?, toRemove: Collection<String>?): List<String> {
        val drop = normalizeAll(toRemove).toSet()
        return normalizeAll(existing).filter { it !in drop }
    }
}
