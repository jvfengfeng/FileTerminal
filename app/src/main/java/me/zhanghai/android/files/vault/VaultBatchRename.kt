package me.zhanghai.android.files.vault

import java.util.Locale

object VaultBatchRename {
    const val MAX_SEQ_START = 999999
    const val MAX_SEQ_WIDTH = 6
    const val MAX_NAME_LENGTH = 255

    data class Rule(
        val prefix: String = "",
        val suffix: String = "",
        val find: String = "",
        val replace: String = "",
        val seqEnabled: Boolean = false,
        val seqStart: Int = 1,
        val seqWidth: Int = 2
    )

    data class Item(
        val id: String,
        val parentId: String?,
        val oldName: String,
        val isDirectory: Boolean,
        val inTrash: Boolean = false
    )

    enum class Conflict { NONE, INVALID, BATCH_DUPLICATE, EXISTING_NAME, TRASH }

    data class PreviewItem(
        val item: Item,
        val newName: String,
        val conflict: Conflict
    ) {
        val blocked: Boolean get() = conflict != Conflict.NONE
    }

    data class Preview(
        val rule: Rule,
        val items: List<PreviewItem>
    ) {
        val hasBlock: Boolean get() = items.any { it.blocked }
        val changedCount: Int get() = items.count { it.newName != it.item.oldName && !it.blocked }
    }

    fun isValidName(name: String): Boolean {
        if (name.isBlank()) return false
        // 第314批：尾随点号拒绝与本地单名校验同口径（委托 FileNameRules.isReservedName）
        if (me.zhanghai.android.files.util.FileNameRules.isReservedName(name)) return false
        if (name.contains("/")) return false
        if (name.contains("\\")) return false
        // 第 109 批：控制字符（<0x20，与 library BatchRename 口径一致）拦截
        if (name.any { it.code < 0x20 }) return false
        // 第200批：上限按 UTF-8 字节计（与本地 FileNameRules 的 255 字节口径一致），原按字符计会放行 255 个三字节字符（765 字节）直达落盘才失败
        if (name.toByteArray(Charsets.UTF_8).size > MAX_NAME_LENGTH) return false
        return true
    }

    fun splitName(name: String, isDirectory: Boolean): Pair<String, String> {
        if (isDirectory) return Pair(name, "")
        val dot = name.lastIndexOf('.')
        if (dot <= 0) return Pair(name, "")
        if (dot == name.length - 1) return Pair(name, "")
        return Pair(name.substring(0, dot), name.substring(dot))
    }

    fun normalizeRule(rule: Rule): Rule {
        val width = rule.seqWidth.coerceIn(1, MAX_SEQ_WIDTH)
        val start = rule.seqStart.coerceIn(0, MAX_SEQ_START)
        return rule.copy(seqStart = start, seqWidth = width)
    }

    fun applyTo(oldName: String, isDirectory: Boolean, rule: Rule, seqIndex: Int): String {
        val normalized = normalizeRule(rule)
        val parts = splitName(oldName, isDirectory)
        var base = parts.first
        if (normalized.find.isNotEmpty()) {
            base = base.replace(normalized.find, normalized.replace)
        }
        val seqText = if (normalized.seqEnabled) {
            val number = normalized.seqStart + seqIndex.coerceAtLeast(0)
            number.toString().padStart(normalized.seqWidth, '0')
        } else {
            ""
        }
        val newBase = normalized.prefix + base + normalized.suffix + seqText
        return newBase + parts.second
    }

    fun preview(items: List<Item>, existingNamesByParent: Map<String?, Set<String>>, rule: Rule): Preview {
        val normalized = normalizeRule(rule)
        val draft = ArrayList<Pair<Item, String>>()
        for ((index, item) in items.withIndex()) {
            draft.add(Pair(item, applyTo(item.oldName, item.isDirectory, normalized, index)))
        }
        // 批内重名只统计「会改名」的条目（新名 != 旧名）；未改名条目不参与批内互撞统计，
        // 避免其与改名后同名的另一条目自相矛盾（改名条目对未改名条目的占用由 EXISTING_NAME 覆盖）。
        val batchIdsByKey = HashMap<Pair<String?, String>, MutableSet<String>>()
        for ((item, newName) in draft) {
            if (newName == item.oldName) continue
            val key = Pair(item.parentId, newName.lowercase(Locale.ROOT))
            val ids = batchIdsByKey.getOrPut(key) { mutableSetOf() }
            ids.add(item.id)
        }
        val previews = ArrayList<PreviewItem>()
        for ((item, newName) in draft) {
            val conflict = when {
                item.inTrash -> Conflict.TRASH
                !isValidName(newName) -> Conflict.INVALID
                newName != item.oldName && (batchIdsByKey[Pair(item.parentId, newName.lowercase(Locale.ROOT))]?.size ?: 0) > 1 -> Conflict.BATCH_DUPLICATE
                existingNameConflict(item, newName, existingNamesByParent, batchIdsByKey) -> Conflict.EXISTING_NAME
                else -> Conflict.NONE
            }
            previews.add(PreviewItem(item, newName, conflict))
        }
        return Preview(normalized, previews)
    }

    private fun existingNameConflict(
        item: Item,
        newName: String,
        existingNamesByParent: Map<String?, Set<String>>,
        batchIdsByKey: Map<Pair<String?, String>, MutableSet<String>>
    ): Boolean {
        if (newName == item.oldName) return false
        val existing = existingNamesByParent[item.parentId] ?: return false
        val lower = newName.lowercase(Locale.ROOT)
        if (existing.any { it.lowercase(Locale.ROOT) == lower && it != item.oldName }) return true
        val batchIds = batchIdsByKey[Pair(item.parentId, lower)] ?: return false
        return batchIds.size > 1 && batchIds.any { it != item.id }
    }

    // 第253批：保险箱批量预览新名行纯逻辑。未改名行新名与上一行旧名逐字相同再拼不变属同名双显，
    // 此口径未改名且未阻塞时新名行只显不变标记不重复新名；阻塞行仍显新名加具体原因，已改名行显箭头加新名。
    // 第406批：新名在行内经 truncatePreviewName406 截断（长名保短扩展名可分），原因与箭头不变；完整新名仍由执行计划承载。
    // 注：本对象属 vault 包不可反向依赖 library 的 DialogText，故在此自带同口径截断，两侧 28 字阈值须同步维护。
    fun previewNewLineText(oldName: String, newName: String, conflict: Conflict): String = when {
        conflict != Conflict.NONE -> "\u2192 " + truncatePreviewName406(newName) + "\uff08" + blockedReason(conflict) + "\uff09"
        newName == oldName -> "\uff08\u4e0d\u53d8\uff09"
        else -> "\u2192 " + truncatePreviewName406(newName)
    }

    // 第406批：保险箱批量预览长名截断纯逻辑（与 library DialogText.previewNameText 同口径 28 字保短扩展名）。
    fun truncatePreviewName406(name: String): String {
        val raw = name.trim()
        val limit = 28
        if (raw.length <= limit) return raw
        val dot = raw.lastIndexOf('.')
        val extLength = if (dot > 0) raw.length - dot - 1 else 0
        if (extLength in 1..8) {
            val ext = raw.substring(dot)
            val headLength = limit - ext.length - 1
            if (headLength >= 1) return "\u2026" + raw.substring(0, dot).takeLast(headLength) + ext
        }
        return "\u2026" + raw.takeLast(limit - 1)
    }

    fun blockedReason(conflict: Conflict): String = when (conflict) {
        Conflict.NONE -> ""
        Conflict.INVALID -> "新名称无效"
        Conflict.BATCH_DUPLICATE -> "批内重名"
        Conflict.EXISTING_NAME -> "与同目录现有名称冲突"
        Conflict.TRASH -> "回收站条目不参与批量重命名"
    }
}
