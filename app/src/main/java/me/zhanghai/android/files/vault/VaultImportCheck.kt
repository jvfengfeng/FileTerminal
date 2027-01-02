package me.zhanghai.android.files.vault

import java.util.Locale

/** 保险箱导入冲突预检纯逻辑（第 75 批）：批量导入本地文件进保险箱根目录前，对每个顶层条目判定
 *  正常/同名/空文件/超大/不支持类型，并按策略（跳过同名或自动编号）决定是否导入。
 *  纯函数不读盘：调用方注入条目名、大小、是否为目录、是否符号链接与根目录已存在名集合。
 *  超大阈值沿用常量口径：单文件 > 2GiB 239487... 文档见 MAX_FILE_BYTES；目录按其自身（大小由调用方给 0）不判超大，
 *  目录内单文件超限在导入时仍按原链路逐个处理（预检只判顶层条目）。不支持类型指符号链接（既有导入口径拒绝）
 *  与空名；空文件指普通文件 size==0。 */
object VaultImportCheck {
    /** 单文件超大阈值：2 GiB（2*1024^3）；大于此判超大、建议先压缩或单独处理。 */
    const val MAX_FILE_BYTES: Long = 2L * 1024L * 1024L * 1024L

    // 第130批：导入空间预检——密文每分块额外 nonce 12B + GCM tag 16B = 28B；总密文估算与可用空间比较，明确不足时在写入前整批拒绝（旧口径无预检，写到一半才爆仓且逐项失败要靠运行时 IOException 兜底）。
    const val CHUNK_OVERHEAD_BYTES: Long = 28L

    /** 单文件加密后密文字节估算：明文按 chunkSize 分块，块数向上取整，每块 +28B；空文件 0 块回 0。 */
    fun encryptedSizeBytes(plainBytes: Long, chunkSize: Int): Long {
        val plain = plainBytes.coerceAtLeast(0L)
        if (plain <= 0L) return 0L
        val chunk = chunkSize.coerceAtLeast(1).toLong()
        val chunks = (plain + chunk - 1L) / chunk
        return plain + chunks * CHUNK_OVERHEAD_BYTES
    }

    /** 整批导入密文估算（第308批修正）：加密按单文件分块（每文件独立 DEK、块尾不足整块亦收 28B 开销），
     *  逐文件调用 encryptedSizeBytes 后求和；旧口径以总明文当单文件估算会系统性少算
     *  （文件越多、每文件尾块开销漏越多），空间预检逼近可用空间时可能放行注定爆仓的导入。
     *  空文件贡献 0；清单参数只作计数对账（调用方当前多以总额走 encryptedSizeBytes 预检，此函数供展开清单场景与单测锁定逐文件口径）。 */
    fun encryptedTotalBytes(plainPerFileBytes: List<Long>, chunkSize: Int): Long {
        var total = 0L
        for (plain in plainPerFileBytes) total += encryptedSizeBytes(plain, chunkSize)
        return total
    }

    /** 空间是否明确不足：availableBytes<0 表示未知（不判不足）；恰等于所需不算不足。 */
    fun isSpaceInsufficient(neededBytes: Long, availableBytes: Long): Boolean =
        availableBytes >= 0L && neededBytes.coerceAtLeast(0L) > availableBytes

    enum class Issue(val label: String) {
        OK("正常"),
        SAME_NAME("同名冲突"),
        EMPTY_FILE("空文件"),
        TOO_LARGE("超大文件"),
        UNSUPPORTED("不支持")
    }

    enum class Strategy(val label: String) {
        SKIP_SAME("跳过同名"),
        AUTO_RENAME("自动编号")
    }

    data class Entry(
        val name: String,
        val sizeBytes: Long,
        val isDirectory: Boolean = false,
        val isSymlink: Boolean = false
    )

    data class Checked(
        val entry: Entry,
        val issue: Issue,
        /** 策略执行后的入库名：自动编号时为编号名；跳过同名且同名冲突时为 null（不导入）；
         *  其余正常/空/超大/不支持条目的入库名保持原名（是否导入由 shouldImport 另行决定，超大与不支持默认跳过）。 */
        val importName: String?,
        val shouldImport: Boolean
    ) {
        val displayName: String get() = importName ?: entry.name
    }

    /** 与既有 VaultIndex.uniqueName 同口径的编号规则（纯逻辑版，不依赖索引）：
     *  desired 不在已用名集合中原样返回；冲突时在扩展名前追加 " (1)"、" (2)"…首个未用编号。
     *  扩展名以最后一个 '.'（位置>0）切分，无扩展名时整名作 base。 */
    // 第220批：编号名按 UTF-8 字节保上限（纯逻辑）。原追加编号后可超 255 字节，后续导出到本地才失败；超限时从 base 尾部按字节截断保留编号与扩展名，截后仍冲突继续下一编号。
    fun cappedNumberedName(base: String, ext: String, number: Int, maxBytes: Int = 255): String {
        val suffix = " (" + number + ")" + ext
        val suffixBytes = suffix.toByteArray(Charsets.UTF_8).size
        val limit = maxBytes.coerceAtLeast(0)
        if (suffixBytes >= limit) return (base + suffix).substring(0, (base + suffix).length.coerceAtMost(limit))
        val budget = limit - suffixBytes
        val sb = StringBuilder()
        var used = 0
        for (ch in base) {
            val b = ch.toString().toByteArray(Charsets.UTF_8).size
            if (used + b > budget) break
            sb.append(ch)
            used += b
        }
        return sb.toString() + suffix
    }

    fun uniqueName(desired: String, usedNames: Set<String>): String {
        if (desired !in usedNames) return desired
        val dot = desired.lastIndexOf('.')
        val base = if (dot > 0) desired.substring(0, dot) else desired
        val ext = if (dot > 0) desired.substring(dot) else ""
        var i = 1
        while (true) {
            val candidate = cappedNumberedName(base, ext, i)
            if (candidate !in usedNames) return candidate
            i++
        }
    }

    /** 判定单条问题（优先级：不支持（空名/符号链接）> 超大 > 空文件 > 同名 > 正常）。
     *  同名判定为条目名命中已存在名集合（大小写敏感，与 VaultIndex.uniqueName 口径一致）。 */
    fun issueOf(entry: Entry, existingRootNames: Set<String>): Issue {
        if (entry.name.isBlank()) return Issue.UNSUPPORTED
        if (entry.isSymlink) return Issue.UNSUPPORTED
        val size = entry.sizeBytes.coerceAtLeast(0L)
        if (!entry.isDirectory && size > MAX_FILE_BYTES) return Issue.TOO_LARGE
        if (!entry.isDirectory && size == 0L) return Issue.EMPTY_FILE
        if (entry.name in existingRootNames) return Issue.SAME_NAME
        return Issue.OK
    }

    /** 按策略预检整批：依次判定，自动编号时把已分配的入库名追加进已用集合（同批重名逐个编号）；
     *  跳过同名策略下同名冲突条目 shouldImport=false 且 importName=null、不占用新名。
     *  空文件/超大/不支持恒跳过（shouldImport=false）、importName 保留原名供列表展示。 */
    fun checkAll(entries: List<Entry>, existingRootNames: Set<String>, strategy: Strategy): List<Checked> {
        val used = existingRootNames.toMutableSet()
        val out = ArrayList<Checked>(entries.size)
        for (entry in entries) {
            val issue = issueOf(entry, used)
            when (issue) {
                Issue.SAME_NAME -> {
                    if (strategy == Strategy.AUTO_RENAME) {
                        val finalName = uniqueName(entry.name, used)
                        used.add(finalName)
                        out.add(Checked(entry, issue, finalName, true))
                    } else {
                        out.add(Checked(entry, issue, null, false))
                    }
                }
                Issue.OK -> {
                    used.add(entry.name)
                    out.add(Checked(entry, issue, entry.name, true))
                }
                else -> out.add(Checked(entry, issue, entry.name, false))
            }
        }
        return out
    }

    /** 执行结果汇总（纯逻辑）：成功数取实际导入计数，跳过/失败列表计数由调用方传入的检查结果与失败名推导。
     *  给定预检结果与执行失败名集合，汇总三段计数与一行文案（与界面 Snackbar 同口径「已移入 X 项」起头保留）。 */
    data class Summary(val imported: Int, val skipped: Int, val failed: Int, val cancelledSkipped: Int = 0) {
        fun line(): String = "已移入 " + imported + " 项" +
            (if (skipped > 0) "；跳过 " + skipped + " 项" else "") +
            (if (failed > 0) "；失败 " + failed + " 项" else "") +
            (if (cancelledSkipped > 0) "；取消未处理 " + cancelledSkipped + " 项" else "")
    }

    fun summarize(checked: List<Checked>, importedCount: Int, failedCount: Int, cancelledSkipped: Int = 0): Summary {
        val skipped = checked.count { !it.shouldImport }
        return Summary(importedCount.coerceAtLeast(0), skipped, failedCount.coerceAtLeast(0), cancelledSkipped.coerceAtLeast(0))
    }

    fun pendingAfterCancel(toImportCount: Int, importedCount: Int, failedCount: Int): Int =
        (toImportCount - importedCount.coerceAtLeast(0) - failedCount.coerceAtLeast(0)).coerceAtLeast(0)

    fun gateFailureLabel(locked: Boolean): String = if (locked) "保险箱已上锁" else "已有导入进行中"

    fun importFailureDetail(throwable: Throwable): String =
        if (throwable is OutOfMemoryError) "内存不足" else "加密失败：" + VaultExportCheck.sanitizeFailureDetail(throwable.message)

    /** 预检列表一行文案：名 + 大小口径数字 + 问题标签（保险箱内列表用，纯数字与状态词、无路径）。 */
    fun lineOf(checked: Checked): String {
        val sizeText = if (checked.entry.isDirectory) "文件夹" else checked.entry.sizeBytes.coerceAtLeast(0L).toString() + " 字节"
        val actionText = if (checked.shouldImport) {
            if (checked.importName != null && checked.importName != checked.entry.name) "编号为 " + VaultBatchRename.truncatePreviewName406(checked.importName) else "将导入"
        } else {
            when (checked.issue) {
                Issue.SAME_NAME -> "将跳过（同名）"
                Issue.EMPTY_FILE -> "将跳过（空文件）"
                Issue.TOO_LARGE -> "将跳过（超大）"
                Issue.UNSUPPORTED -> "将跳过（不支持）"
                Issue.OK -> "将跳过"
            }
        }
        return VaultBatchRename.truncatePreviewName406(displayOriginalName563(checked)) + " · " + sizeText + " · " + checked.issue.label + " · " + actionText
    }

    // 第444批：导入确认弹窗顶部此前复述前6项文件名，与下方预检全量列表重复，且长名靠 maxLines 硬裁无省略号；删此冗余面后预检列表一行成唯一准绳，此口径保留为恒空以便回归锁死去重。
    fun topNames444(names: List<String>): List<String> = emptyList()

    // 第444批：确认按钮可点门控纯逻辑——预检为空或全部跳过时无事可做（旧口径点了空过一遍 ingest），与跳过列表同源；进行中与无输入两条既有门控仍在界面层，本函数只管预检面。
    fun canConfirm444(checked: List<Checked>): Boolean = checked.any { it.shouldImport }

    // 第534批：预检行读屏纯逻辑——行内文案经 truncatePreviewName406 截断（406中段省略28字保扩展），
    // 读屏只剩截断名与编号名截断尾；此口径读屏回完整原名与完整编号名（后缀与 lineOf 同源），视觉截断不变。
    fun checkedRowContentDescription534(checked: Checked): String {
        val orig534 = checked.entry.name.trim()
        val sizeText534 = if (checked.entry.isDirectory) "文件夹" else checked.entry.sizeBytes.coerceAtLeast(0L).toString() + " 字节"
        val action534 = if (checked.shouldImport) {
            if (checked.importName != null && checked.importName != checked.entry.name) "编号为 " + checked.importName.trim() else "将导入"
        } else {
            when (checked.issue) {
                Issue.SAME_NAME -> "将跳过（同名）"
                Issue.EMPTY_FILE -> "将跳过（空文件）"
                Issue.TOO_LARGE -> "将跳过（超大）"
                Issue.UNSUPPORTED -> "将跳过（不支持）"
                Issue.OK -> "将跳过"
            }
        }
        return orig534 + " · " + sizeText534 + " · " + checked.issue.label + " · " + action534
    }
    // 第534批：策略钮选中态读屏纯逻辑——两钮靠「✓ 」前缀表选中，读屏无选中语义；此口径回标签加已选/未选状态词，
    // 视觉勾选前缀与点选本体不变（与 518 轨道勾、525 筛选选中同分工）。
    fun strategyStateDescription534(strategy: Strategy, selected: Strategy): String =
        strategy.label + if (strategy == selected) "，已选" else "，未选"
    // 第563批：导入确认弹窗问题面纯逻辑——行首改原名后，"编号为 …" 与行首在自动编号行同报编号名两次、且原名
    // 只剩问题标签；顶部署名把全部 pending 项也数作"将移入"（空/超大/不支持/同名跳过皆计入，用户被告知项数与真实移入数不一致）。
    fun importHeaderLine563(checked: List<Checked>, pendingTotal: Int): String {
        val total = pendingTotal.coerceAtLeast(0)
        val toImport = checked.count { it.shouldImport }.coerceAtMost(total)
        val skipped = (total - toImport).coerceAtLeast(0)
        return if (skipped > 0) "将以下 $toImport 项加密后移入保险箱，并删除原件；另有 $skipped 项将跳过（见下方冲突与问题列表）：" else "将以下 $toImport 项加密后移入保险箱，并删除原件："
    }

    // 第563批：预检行首名——同名自动编号行首回原始文件名（与534读屏以 original 开头同源），编号名只留"编号为"段，
    // 原名与编号后名在同一行可对照；非编号行首沿用 displayName 既有口径不变（正常/跳过行原名与入库名本就同值）。
    fun displayOriginalName563(checked: Checked): String {
        return if (checked.shouldImport && checked.importName != null && checked.importName != checked.entry.name) checked.entry.name else checked.displayName
    }

    /** 目录名是否为空白（界面层快速口径，底层判定见 issueOf）。 */
    fun isBlankName(name: String?): Boolean = name.isNullOrBlank() || name.lowercase(Locale.ROOT).isBlank()
}
