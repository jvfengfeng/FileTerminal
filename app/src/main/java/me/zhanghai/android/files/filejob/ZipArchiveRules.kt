package me.zhanghai.android.files.filejob

import java.util.Locale

/** 纯逻辑：ZIP 打包清单/路径规范 + 解压冲突判定/重命名。不依赖 Android，可单测。 */
object ZipArchiveRules {
    enum class EntryKind { FILE, DIRECTORY, SYMLINK_SKIP }
    data class PlanEntry(val relativePath: String, val kind: EntryKind, val size: Long)
    data class Plan(val entries: List<PlanEntry>, val skippedSymlinks: Int, val totalBytes: Long)

    fun normalizeSeparators(raw: String): String = raw.replace('\\', '/')

    fun isSafeRelativePath(raw: String): Boolean {
        if (raw.isEmpty()) return false
        if (raw.contains('\u0000')) return false
        val normalized = normalizeSeparators(raw)
        if (normalized.startsWith('/')) return false
        if (normalized.length >= 2 && normalized[1] == ':') return false
        for (part in normalized.split('/')) {
            if (part == "..") return false
        }
        return true
    }

    fun safeExtractPath(raw: String): String? {
        if (raw.isEmpty() || raw.contains('\u0000')) return null
        val normalized = normalizeSeparators(raw)
        if (normalized.startsWith('/')) return null
        if (normalized.length >= 2 && normalized[1] == ':') return null
        val isDir = normalized.endsWith('/')
        val parts = mutableListOf<String>()
        for (part in normalized.split('/')) {
            when (part) {
                "", "." -> Unit
                ".." -> return null
                else -> parts.add(part)
            }
        }
        if (parts.isEmpty()) return null
        val joined = parts.joinToString("/")
        return if (isDir) joined + '/' else joined
    }

    fun isDirectoryEntry(raw: String): Boolean = normalizeSeparators(raw).endsWith('/')

    fun uniqueEntryName(desired: String, taken: Set<String>): String {
        val lowerTaken = taken.map { it.lowercase(Locale.ROOT) }.toSet()
        if (desired.lowercase(Locale.ROOT) !in lowerTaken) return desired
        val isDir = desired.endsWith('/')
        val core = if (isDir) desired.dropLast(1) else desired
        val slash = core.lastIndexOf('/')
        val dirPart = if (slash >= 0) core.substring(0, slash + 1) else ""
        val base = if (slash >= 0) core.substring(slash + 1) else core
        val dot = base.lastIndexOf('.')
        val stem = if (dot > 0) base.substring(0, dot) else base
        val ext = if (dot > 0) base.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = dirPart + stem + " (" + i.toString() + ")" + ext + if (isDir) '/' else ""
            if (candidate.lowercase(Locale.ROOT) !in lowerTaken) return candidate
            i++
        }
    }

    /** 第 109 批：从 desired 起依次试 desired 本身、base (1).ext、base (2).ext… 首个 isTaken 为假者返回。
     *  编号从原始 stem 计算（不累积 "(1) (1)"），无上限跳号语义：已存在 (1) 时直接取 (2)。
     *  isTaken 由调用方按磁盘存在性/已创建集提供；纯函数可测。 */
    fun firstFreeName(desired: String, isTaken: (String) -> Boolean): String {
        if (!isTaken(desired)) return desired
        val isDir = desired.endsWith('/')
        val core = if (isDir) desired.dropLast(1) else desired
        val slash = core.lastIndexOf('/')
        val dirPart = if (slash >= 0) core.substring(0, slash + 1) else ""
        val base = if (slash >= 0) core.substring(slash + 1) else core
        val dot = base.lastIndexOf('.')
        val stem = if (dot > 0) base.substring(0, dot) else base
        val ext = if (dot > 0) base.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = dirPart + stem + " (" + i.toString() + ")" + ext + if (isDir) '/' else ""
            if (!isTaken(candidate)) return candidate
            i++
        }
    }

    /** 第 111 批：压缩临时文件唯一名：原名 + ".tmp67." + nonce；不同 nonce 必不同名，避免同目标并发压缩共用同一 tmp 互相截断。 */
    fun uniqueTmpName(archiveFileName: String, nonce: Long): String = archiveFileName + ".tmp67." + nonce.toString()

    fun uniqueArchiveFileName(desired: String, exists: (String) -> Boolean): String {
        if (!exists(desired)) return desired
        val dot = desired.lastIndexOf('.')
        val stem = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = stem + " (" + i.toString() + ")" + ext
            if (!exists(candidate)) return candidate
            i++
        }
    }

    fun buildPlan(inputs: List<PlanEntry>): Plan {
        val out = mutableListOf<PlanEntry>()
        val taken = mutableSetOf<String>()
        var skipped = 0
        var total = 0L
        for (input in inputs) {
            if (input.kind == EntryKind.SYMLINK_SKIP) { skipped++; continue }
            val rel = normalizeSeparators(input.relativePath).trim('/')
            if (rel.isEmpty() || !isSafeRelativePath(rel)) { skipped++; continue }
            val desired = if (input.kind == EntryKind.DIRECTORY) rel + '/' else rel
            val unique = uniqueEntryName(desired, taken)
            taken.add(unique)
            val size = if (input.kind == EntryKind.DIRECTORY) 0L else input.size.coerceAtLeast(0L)
            out.add(PlanEntry(unique, input.kind, size))
            total += size
        }
        return Plan(out, skipped, total)
    }

    enum class ConflictAction { NONE, SKIP, REPLACE, RENAME }
    enum class ApplyAll { NONE, SKIP_ALL, REPLACE_ALL, RENAME_ALL }

    fun conflictFor(targetRelative: String, exists: (String) -> Boolean, applyAll: ApplyAll): ConflictAction {
        if (!exists(targetRelative)) return ConflictAction.NONE
        return when (applyAll) {
            ApplyAll.SKIP_ALL -> ConflictAction.SKIP
            ApplyAll.REPLACE_ALL -> ConflictAction.REPLACE
            ApplyAll.RENAME_ALL -> ConflictAction.RENAME
            ApplyAll.NONE -> ConflictAction.RENAME
        }
    }

    fun applyAllFor(action: ConflictAction, isAll: Boolean): ApplyAll {
        if (!isAll) return ApplyAll.NONE
        return when (action) {
            ConflictAction.SKIP -> ApplyAll.SKIP_ALL
            ConflictAction.REPLACE -> ApplyAll.REPLACE_ALL
            ConflictAction.RENAME -> ApplyAll.RENAME_ALL
            ConflictAction.NONE -> ApplyAll.NONE
        }
    }

    fun autoRenamedName(desired: String, taken: Set<String>): String = uniqueEntryName(desired, taken)

    fun conflictLabel(action: ConflictAction, targetName: String): String = when (action) {
        ConflictAction.NONE -> ""
        ConflictAction.SKIP -> "跳过 " + targetName
        ConflictAction.REPLACE -> "覆盖 " + targetName
        ConflictAction.RENAME -> "重命名 " + targetName
    }
}