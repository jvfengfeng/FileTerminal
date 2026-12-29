package me.zhanghai.android.files.vault

/** 保险箱批量导出预检纯逻辑（第 77 批）：批量导出到本地目录前，对每个选中节点判定
 *  正常/与目标同名/空文件/空间不足/已上锁/节点已不存在，并按策略（跳过问题项或同名自动编号）决定是否导出。
 *  纯函数不读盘内容、不解密：调用方注入节点名/明文大小/是否目录、目标目录已存在名集合、可用空间与解锁态。
 *  空间口径（第130批修正）：普通文件导出占用 size 字节；目录的 sizeBytes 由调用方传入子树总大小（VaultManager.exportSubtreeBytes），
 *  目录同样参与空间预检与逐项扣减（旧口径目录恒不判不足，大文件夹必然执行到一半才爆仓）。availableBytes<0 表示未知，不判不足。
 *  优先级：已上锁 > 不存在 > 空文件（普通文件 size==0）> 空间不足（普通文件）> 同名 > 正常。导出执行仍走既有 VaultManager.exportMany/export，不新增明文落点。 */
object VaultExportCheck {

    enum class Issue(val label: String) {
        OK("正常"),
        SAME_NAME("目标同名"),
        EMPTY_FILE("空文件"),
        NO_SPACE("空间不足"),
        NOT_FOUND("节点不存在"),
        LOCKED("已上锁")
    }

    enum class Strategy(val label: String) {
        SKIP_PROBLEM("跳过问题项"),
        AUTO_RENAME("同名自动编号")
    }

    data class Entry(
        val nodeId: String,
        val name: String,
        val sizeBytes: Long,
        val isDirectory: Boolean = false,
        /** 节点是否仍在索引中（调用方以 findNode 判定）；不存在恒不导出。 */
        val existsInIndex: Boolean = true
    )

    data class Checked(
        val entry: Entry,
        val issue: Issue,
        /** 策略执行后的导出名：同名自动编号时为编号名；跳过问题项且有问题时为 null（不导出）；其余为原名。 */
        val exportName: String?,
        val shouldExport: Boolean
    ) {
        val displayName: String get() = exportName ?: entry.name
    }

    /** 与既有 VaultIndex.uniqueName 同口径编号（纯逻辑版）复用 VaultImportCheck.uniqueName。 */
    fun uniqueName(desired: String, usedNames: Set<String>): String =
        VaultImportCheck.uniqueName(desired, usedNames)

    /** 判定单条（不含同名占用推进）：locked 优先，其次不存在、空文件、空间不足；同名由调用方集合判定。
     *  第130批：目录 sizeBytes 为子树总大小时同样判空间不足（旧口径目录恒跳过空间判定）。 */
    fun issueOf(entry: Entry, existingNames: Set<String>, unlocked: Boolean, availableBytes: Long): Issue {
        if (!unlocked) return Issue.LOCKED
        if (!entry.existsInIndex) return Issue.NOT_FOUND
        val size = entry.sizeBytes.coerceAtLeast(0L)
        if (!entry.isDirectory && size == 0L) return Issue.EMPTY_FILE
        if (availableBytes >= 0L && size > availableBytes) return Issue.NO_SPACE
        if (entry.name in existingNames) return Issue.SAME_NAME
        return Issue.OK
    }

    fun sanitizeFailureDetail(message: String?): String {
        val raw = message.orEmpty().trim()
        if (raw.isEmpty()) return "未知原因"
        val lower = raw.lowercase(java.util.Locale.ROOT)
        return when {
            lower.contains("no space") || lower.contains("enospc") || raw.contains("空间不足") -> "磁盘空间不足"
            else -> raw.replace(Regex("\\s+"), " ").take(40)
        }
    }

    /** 导出失败原因文案（第130批）：空间类异常明确提示磁盘空间不足，其余带异常信息摘要，不再统一「导出失败」无信息。 */
    fun failureReason(message: String?): String {
        val m = message.orEmpty()
        val lower = m.lowercase(java.util.Locale.ROOT)
        return when {
            lower.contains("no space") || lower.contains("enospc") || m.contains("空间不足") -> "磁盘空间不足"
            m.isNotBlank() -> "导出失败：" + m.take(60)
            else -> "导出失败"
        }
    }

    /** 按策略预检整批：依次判定并维护已用名集合与剩余可用空间。
     *  AUTO_RENAME：同名编号导出（占名）；空/空间不足/不存在/上锁恒跳过不占名（成功预检后按 sizeBytes 扣空间，目录按子树总大小扣）。
     *  SKIP_PROBLEM：同名也跳过（exportName=null）。顺序保持输入顺序，节点 id 原样返回供执行层按 id 调 exportMany。 */
    fun checkAll(
        entries: List<Entry>,
        existingNames: Set<String>,
        unlocked: Boolean,
        availableBytes: Long,
        strategy: Strategy
    ): List<Checked> {
        val used = existingNames.toMutableSet()
        var remaining = availableBytes
        val out = ArrayList<Checked>(entries.size)
        for (entry in entries) {
            val issue = issueOf(entry, used, unlocked, remaining)
            when (issue) {
                Issue.SAME_NAME -> {
                    if (strategy == Strategy.AUTO_RENAME) {
                        val finalName = uniqueName(entry.name, used)
                        used.add(finalName)
                        out.add(Checked(entry, issue, finalName, true))
                        if (remaining >= 0L) remaining -= entry.sizeBytes.coerceAtLeast(0L)
                    } else {
                        out.add(Checked(entry, issue, null, false))
                    }
                }
                Issue.OK -> {
                    used.add(entry.name)
                    out.add(Checked(entry, issue, entry.name, true))
                    if (remaining >= 0L) remaining -= entry.sizeBytes.coerceAtLeast(0L)
                }
                else -> out.add(Checked(entry, issue, null, false))
            }
        }
        return out
    }

    /** 执行汇总（纯逻辑）：跳过数取预检未导出项数，成功/失败取执行层实际计数。 */
    data class Summary(val exported: Int, val skipped: Int, val failed: Int) {
        fun line(): String = "成功 " + exported + " 项" +
            (if (skipped > 0) "；跳过 " + skipped + " 项" else "") +
            (if (failed > 0) "；失败 " + failed + " 项" else "")
    }

    fun summarize(checked: List<Checked>, exportedCount: Int, failedCount: Int): Summary {
        val skipped = checked.count { !it.shouldExport }
        return Summary(exportedCount.coerceAtLeast(0), skipped, failedCount.coerceAtLeast(0))
    }

    /** 预检列表一行：名 + 大小/文件夹 + 问题标签 + 动作（保险箱内列表，文件名即界面既有展示口径）。 */
    fun lineOf(checked: Checked): String {
        // 第130批：目录展示子树总大小（调用方已传入子树字节），与空间预检口径一致
        val sizeText = if (checked.entry.isDirectory) "文件夹 " + checked.entry.sizeBytes.coerceAtLeast(0L).toString() + " 字节" else checked.entry.sizeBytes.coerceAtLeast(0L).toString() + " 字节"
        val actionText = if (checked.shouldExport) {
            if (checked.exportName != null && checked.exportName != checked.entry.name) "编号为 " + checked.exportName else "将导出"
        } else "跳过"
        return checked.entry.name + " · " + sizeText + " · " + checked.issue.label + " · " + actionText
    }

    /** 预检汇总行文案（对话框顶部）：含可导出数与跳过数；空选返回空串。 */
    fun summaryLine(checked: List<Checked>): String {
        if (checked.isEmpty()) return ""
        val ok = checked.count { it.shouldExport }
        val skipped = checked.size - ok
        return "将导出 " + ok + " 项" + (if (skipped > 0) "；跳过 " + skipped + " 项（同名/空文件/空间不足/不存在/已上锁）" else "")
    }

    /** 可用执行节点 id 列表（按预检 shouldExport 过滤、保持输入顺序）。 */
    fun exportIds(checked: List<Checked>): List<String> = checked.filter { it.shouldExport }.map { it.entry.nodeId }

    /** 目录导出成败判定（第 91 批纯逻辑，执行层 VaultManager.export/exportNodeLocked 共用）：
     *  任一子项返回 null（解密/写盘失败）即整棵本次新建目录判失败，执行层须删除半成品并向上
     *  返回 null，禁止把缺文件的目录当成功。空目录（无子项）恒成功。 */
    fun dirExportSucceeded(childResults: List<Boolean>): Boolean = childResults.all { it }

    /** 上锁清理顺序判定（第 91 批纯逻辑）：备份导入替换前与正常上锁都必须先推进缓存代次并
     *  通知元数据层清内存明文，再清主密钥引用——返回各步是否都已执行，供执行层口径自检与单测锁定顺序意图。
     *  本函数只做布尔口径判定，不触密钥/文件。 */
    fun lockCleanupComplete(cacheGenAdvanced: Boolean, metadataNotified: Boolean, keyCleared: Boolean): Boolean =
        cacheGenAdvanced && metadataNotified && keyCleared
}
