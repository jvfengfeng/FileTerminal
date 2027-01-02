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
                else -> {
                    if (segmentExceedsLimit(part)) return null
                    parts.add(part)
                }
            }
        }
        if (parts.isEmpty()) return null
        val joined = parts.joinToString("/")
        return if (isDir) joined + '/' else joined
    }

        /** 第285批：解压总量超限整包中止文案（含上限数值，口径与条目数超限一致）。 */
    fun extractTotalLimitMessage(): String =
        "解压总大小超过上限（" + (MAX_EXTRACT_TOTAL_BYTES / (1024L * 1024L * 1024L)).toString() + "GB），已中止解压"

    fun isDirectoryEntry(raw: String): Boolean = normalizeSeparators(raw).endsWith('/')

    // 第212批：解压冲突弹窗改名只作单级文件名使用，净化口径与复制移动冲突改名一致：
    // 分隔符与控制符折为空格、折叠连续空白并裁剪，去掉全部双点穿越片段与首部残留点，
    // 结果为空回退兜底原名，合法单级名原样返回。
    fun safeRenameName(rawName: String?, fallbackName: String): String {
        val sb = StringBuilder()
        var pendingSpace = false
        var hasContent = false
        for (ch in rawName.orEmpty()) {
            if (ch == '/' || ch == '\\' || ch.code < 0x20) {
                if (hasContent) pendingSpace = true
                continue
            }
            if (ch.isWhitespace()) {
                if (hasContent) pendingSpace = true
                continue
            }
            if (pendingSpace) {
                sb.append(' ')
                pendingSpace = false
            }
            sb.append(ch)
            hasContent = true
        }
        var cleaned = sb.toString()
        while (cleaned.contains("..")) cleaned = cleaned.replace("..", "")
        cleaned = cleaned.trimStart('.', ' ')
        return if (cleaned.isEmpty()) fallbackName else cleaned
    }

    // ---- 第139批：解压炸弹上限 + 空/全跳过包判定（纯逻辑）----
    // 本地解压原无任何条目数/总量上限：单个条目声明为数 GB 的全零数据（或层层嵌套的
    // 高压缩比包）可把目标盘写满才靠用户取消；与保险箱备份导入的 unpackCap、漫画
    // MAX_ENTRY_COUNT 同口径补上限，并按实际写入字节流式计数（不信条目头声明值）。
    // 第200批：单条目每级文件名同样受 255 UTF-8 字节上限约束（与提取目标文件系统口径一致），
    // 超长段原样落盘会在建目录或建文件时抛无名 IOException 使整包回滚；此处按段判定跳过该条目，
    // 并经 skippedUnsafe 计数在全包皆此类时给明确路径不安全文案，其余条目照常解出。
    const val MAX_SEGMENT_NAME_BYTES: Int = 255

    /** 单级名 UTF-8 字节数是否超限：空段不判、恰 255 不超、超 255 超限。 */
    fun segmentExceedsLimit(segment: String): Boolean {
        if (segment.isEmpty()) return false
        return segment.toByteArray(Charsets.UTF_8).size > MAX_SEGMENT_NAME_BYTES
    }

    const val MAX_EXTRACT_ENTRIES: Int = 50000

    /** 第307批：单条目解压体积上限——与总量上限的八分之一（512MiB）同数量级，单条全零炸弹在写满总量前先整包中止回滚，不靠总量触发。 */
    const val MAX_EXTRACT_SINGLE_BYTES: Long = 512L * 1024L * 1024L

    /** 单条目实际写入字节是否超单条上限：恰等不超、负值不超。 */
    fun singleExceedsLimit(entryWrittenBytes: Long): Boolean = entryWrittenBytes > MAX_EXTRACT_SINGLE_BYTES

    /** 单条目超限文案（含上限数值 MB）。 */
    fun extractSingleLimitMessage(): String =
        "单个条目解压大小超过上限（" + (MAX_EXTRACT_SINGLE_BYTES / (1024L * 1024L)).toString() + "MB），已中止解压"

    /** 第307批：流中每 N 字节复查一次目标卷可用空间的间隔（4MiB）；累计写入在间隔边界内复查，写满剩余空间也不会远超才被发现。 */
    const val SPACE_CHECK_INTERVAL_BYTES: Long = 4L * 1024L * 1024L

    /** 是否在本次写入后轮到空间复查：上次复查点之后写入跨过间隔边界即复查；间隔非正恒不复查（禁用）。 */
    fun shouldCheckSpace(lastCheckedTotal: Long, writtenTotalAfter: Long, intervalBytes: Long): Boolean {
        if (intervalBytes <= 0L) return false
        val last = lastCheckedTotal.coerceAtLeast(0L)
        val now = writtenTotalAfter.coerceAtLeast(0L)
        return now / intervalBytes > last / intervalBytes
    }
    const val MAX_EXTRACT_TOTAL_BYTES: Long = 4L * 1024L * 1024L * 1024L

    fun entryCountExceeded(count: Int): Boolean = count > MAX_EXTRACT_ENTRIES

    /** 流式累计写入字节是否已超总上限（totalAfter 为本次写入后的累计实际字节）。 */
    fun totalExceedsLimit(totalAfter: Long): Boolean = totalAfter > MAX_EXTRACT_TOTAL_BYTES

    /** 空包/全被跳过包的失败文案：有任一条目实际解出返回 null（成功）；
     *  totalEntries==0 为空包；全部条目因路径不安全被跳过为穿越包；其余零解出为无可解压条目。 */
    fun extractEmptyMessage(totalEntries: Int, extracted: Int, skippedUnsafe: Int): String? {
        if (extracted > 0) return null
        if (totalEntries <= 0) return "压缩包为空，没有可解压的条目"
        if (skippedUnsafe >= totalEntries) return "压缩包内的条目路径不安全，已全部跳过"
        // 其余零解出只剩用户在冲突对话框主动选择的跳过/取消，按成功静默处理，不视为失败
        return null
    }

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

    // 第 162 批：判定文件是否为某压缩目标的半成品 tmp（进程被杀残留）。单测入口名与生产同口径。
    fun isStaleZipTmpForTest(fileName: String, archiveFileName: String): Boolean {
        val prefix = archiveFileName + ".tmp67."
        if (!fileName.startsWith(prefix)) return false
        val suffix = fileName.substring(prefix.length)
        return suffix.isNotEmpty() && suffix.all { it.isDigit() }
    }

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

    // 第391批：解压与覆盖冲突弹窗正文父目录名纯逻辑——标题文件名已走二十八字截断，正文父目录名此前全量进正文，长目录段使弹窗正文折行撑高且与改名输入框争高；此处与标题同源委托既有截断，短名与恰界原样，空回空串。
    fun conflictParentName391(name: String?): String = FileJobNotificationRules.displaySourceName(name)

    // 第407批：冲突弹窗源与目标行名纯逻辑——行名位此前绑角色标签（原始文件、替换为等 resource）而非真实文件名，
    // 源与同名目标仅靠图标与副行时间大小分辨，长同名时用户无法确认哪行是源（同径覆盖语义下两行名相同属预期，角色靠标签行区分）。
    // 此口径行名位显经既有二十八字截断保扩展名后的真实文件名，角色标签保留在行首位（见界面 RoleLabel407），
    // 短名与恰界原样，空白名回角色标签不空悬。完整名仍在标题与改名输入框可查。
    fun conflictRowName407(name: String?): String = FileJobNotificationRules.displaySourceName(name)

    // 第407批：冲突弹窗行首角色标签纯逻辑——合并与替换两态文案由调用方资源区分，此处只分档返回角色键供界面拼行首标签；
    // 非合并非替换（解压等同走替换文案）归替换档与现状一致。
    fun conflictRole407(isMerge: Boolean): String = if (isMerge) "merge" else "replace"

    // 第407批：冲突行名位拼接纯逻辑——角色标签在前、真实文件名（二十八字截断保扩展名）在后，
    // 标签空白时只显名、名空白时只显标签，两侧皆空回空串不悬空分隔；完整名在标题与改名框可查。
    fun conflictRowLabel407(roleLabel: String?, name: String?): String {
        val label = roleLabel?.trim().orEmpty()
        val shownName = conflictRowName407(name)
        return when {
            label.isEmpty() -> shownName
            shownName.isEmpty() -> label
            else -> label + " · " + shownName
        }
    }

    // 第514批：冲突改名重置图标显隐——尾部重置图标此前布局恒显，用户未改名时点了也无事可复还挤占输入末段；
    // 此口径仅已改名态（编辑名非空且与目标原名不同，与 438 hasNewName 同判）显图标，否则隐藏不占宽。
    fun conflictResetIconVisible514(typedName: String?, originalName: String?): Boolean =
        !typedName.isNullOrEmpty() && typedName != originalName

    // 第583批：冲突弹窗行读屏纯逻辑——源与目标行名经 407 二十八字截断保扩展名后，长名行读屏只剩截断形，
    // 与归档列表行长名同类缺口（此前两行均未设完整值读屏，完整名仅改名输入框可查）；副行时间与种类大小
    // 由描述行单独承载。此口径拼角色加完整名加副行已显文本（各段 trim、空段过滤、逗号连接），
    // 视觉行仍走 407 截断标签不变，两行角色在前可分辨。
    fun conflictRowContentDescription583(roleLabel: String?, fullName: String?, descriptionText: String?): String {
        val parts583 = ArrayList<String>()
        val role583 = roleLabel?.trim().orEmpty()
        if (role583.isNotEmpty()) parts583.add(role583)
        val name583 = fullName?.trim().orEmpty()
        if (name583.isNotEmpty()) parts583.add(name583)
        val desc583 = descriptionText?.trim().orEmpty()
        if (desc583.isNotEmpty()) parts583.add(desc583)
        return parts583.joinToString("，")
    }
    fun conflictLabel(action: ConflictAction, targetName: String): String = when (action) {
        ConflictAction.NONE -> ""
        ConflictAction.SKIP -> "跳过 " + targetName
        ConflictAction.REPLACE -> "覆盖 " + targetName
        ConflictAction.RENAME -> "重命名 " + targetName
    }
}