package me.zhanghai.android.files.vault

/**
 * 保险箱完整性校验的纯逻辑部分：节点引用的完整性判定、单文件问题分类与结果汇总。
 * 无 Android 依赖（不读真实 blob、不做解密），真实流式解密在 VaultManager.verifyIntegrity 里逐个执行。
 */
object VaultIntegrity {

    /** 一条问题：文件名 + 问题类型（界面直接展示）。 */
    data class Issue(val fileName: String, val kind: Kind)

    enum class Kind { BLOB_MISSING, DECRYPT_FAILED, SIZE_MISMATCH, ORPHAN_NODE }

    /** 单个文件节点在解密校验环节的判定结果（由调用方采集后交给本对象汇总）。 */
    sealed interface FileOutcome {
        data object Ok : FileOutcome
        data object BlobMissing : FileOutcome
        data object DecryptFailed : FileOutcome
        data class SizeMismatch(val actualBytes: Long, val expectedBytes: Long) : FileOutcome
    }

    /** 校验结果汇总：全部完好 / 发现问题 / 已取消 / 未解锁-上锁中止。 */
    sealed interface Result {
        data class Complete(val checkedFiles: Int, val issues: List<Issue>) : Result
        data class Cancelled(val checkedFiles: Int, val totalFiles: Int, val issues: List<Issue>) : Result
        data object NotUnlocked : Result
    }

    /**
     * 父子引用完整性：parentId 非空但指向不存在节点（或指向文件节点而非目录）即孤儿。
     * 自引用也视为孤儿。返回按节点名排序的问题列表，供与文件问题合并。
     */
    fun orphanIssues(nodes: List<IntegrityNodeView>): List<Issue> {
        val byId = nodes.associateBy { it.id }
        // 第290批：链环守卫——沿 parentId 上溯遇环（A 指向 B、B 指向 A）即判环上节点为孤儿，
        // 与自引用同口径；正常链（根为 null 或指向目录）不误报。seen 防死循环遍历。
        fun isOrphan(node: IntegrityNodeView): Boolean {
            var pid = node.parentId ?: return false
            val seen = HashSet<String>()
            seen.add(node.id)
            while (true) {
                if (pid in seen) return true
                seen.add(pid)
                val parent = byId[pid] ?: return true
                if (!parent.isDirectory) return true
                pid = parent.parentId ?: return false
            }
        }
        return nodes.filter { isOrphan(it) }
            .map { Issue(it.name, Kind.ORPHAN_NODE) }
            .sortedBy { it.fileName }
    }

    /** 把单文件的解密判定结果转成问题项；完好返回 null。 */
    fun issueOf(fileName: String, outcome: FileOutcome): Issue? = when (outcome) {
        FileOutcome.Ok -> null
        FileOutcome.BlobMissing -> Issue(fileName, Kind.BLOB_MISSING)
        FileOutcome.DecryptFailed -> Issue(fileName, Kind.DECRYPT_FAILED)
        is FileOutcome.SizeMismatch -> Issue(fileName, Kind.SIZE_MISMATCH)
    }

    // 第290批：孤儿密文保留集纯逻辑（防误删口径）。解锁清理只删既不在索引节点集、
    // 又不在回收站保留集中的 blob 名；目录节点 id 与回收站节点 id 均在保留集，避免
    // 「索引读取时序漂移或回收站节点被误判孤儿」删掉仍可恢复的有效密文。
    // 纯函数仅以文件名集判定：以 .bin 结尾且 stem 不在 keepIds 中、或非 .bin 遗留文件才在待删集。
    fun orphanBlobNames(fileNames: Collection<String>?, keepIds: Collection<String>?): List<String> {
        if (fileNames.isNullOrEmpty()) return emptyList()
        val keep = keepIds.orEmpty().toSet()
        val out = ArrayList<String>()
        for (name in fileNames) {
            if (name.isEmpty()) continue
            val stem = if (name.endsWith(".bin")) name.removeSuffix(".bin") else ""
            if (stem.isEmpty() || stem !in keep) out.add(name)
        }
        return out.sorted()
    }

    // 第290批：校验问题展示上限纯逻辑。问题列表全量渲染长列表时对话框滚动区需遍历全部行，
    // 此口径仅展示前 MAX，无问题时返回原集不附加截断行；total 仍由调用方以 Complete/Cancelled
    // 的 issues.size 呈现摘要行计数，不以展示集替代真实计数。纯函数不修改入参。
    const val MAX_DISPLAY_ISSUES: Int = 200

    fun displayIssues(issues: List<Issue>?): List<Issue> {
        val all = issues.orEmpty()
        if (all.size <= MAX_DISPLAY_ISSUES) return all
        return all.take(MAX_DISPLAY_ISSUES)
    }

    fun truncatedIssueCount(issues: List<Issue>?): Int {
        val all = issues.orEmpty()
        return if (all.size > MAX_DISPLAY_ISSUES) all.size - MAX_DISPLAY_ISSUES else 0
    }

    /** 截断提示行（纯文案），无截断返空串供调用方判空不渲染。 */
    fun truncatedIssueLine(issues: List<Issue>?): String {
        val extra = truncatedIssueCount(issues)
        return if (extra > 0) "…另有 " + extra + " 个问题未逐一显示" else ""
    }

    /** 大小比对判定：实际解密字节数与节点记录 size 不一致即大小不一致。 */
    fun sizeOutcome(actualBytes: Long, expectedBytes: Long): FileOutcome =
        if (actualBytes == expectedBytes) FileOutcome.Ok else FileOutcome.SizeMismatch(actualBytes, expectedBytes)

    /** 汇总：文件问题 + 孤儿问题合并后全部完好返回 Complete（issues 空）。 */
    fun summarize(checkedFiles: Int, fileIssues: List<Issue>, orphanIssues: List<Issue>): Result.Complete =
        Result.Complete(checkedFiles, fileIssues + orphanIssues)

    /** 全部完好时的肯定文案口径：检查了多少个文件、发现 0 个问题。 */
    fun completeSummary(checkedFiles: Int): String = "全部完好：已校验 $checkedFiles 个文件，未发现问题"

    // 第271批：问题行单行展示口径——文件名+标签拼行后长名截断须带省略号，与界面 maxLines 1 加 Ellipsis 同源
    fun issueLine(issue: Issue): String = "· " + issue.fileName + "：" + kindLabel(issue.kind)

    // 第463批：校验运行中进度行纯逻辑——当前文件名可为长名，格式只拼本函数一处供界面单行省略消费；
    // 文件名为空时以省略号占位，与界面原口径一致（正在开始校验由调用方在进度为 null 时单独承载）。
    fun verifyProgressLine463(progress: VaultVerifyProgress): String =
        "已校验 " + progress.checkedFiles.toString() + "/" + progress.totalFiles.toString() + " · " + progress.currentName.ifEmpty { "…" }

    // 第463批：校验取消摘要纯逻辑——完成态摘要报问题计数、取消态原只报已检数，问题列表截断后总数无处可查；
    // 此口径问题数大于零时在同行尾附发现 N 个问题，零时保持原短句，负数钳零防畸形计数。
    fun cancelledSummary463(checkedFiles: Int, totalFiles: Int, issueCount: Int): String {
        val base463 = "已取消：检了 " + checkedFiles.toString() + "/" + totalFiles.toString()
        val issues463 = issueCount.coerceAtLeast(0)
        return if (issues463 > 0) base463 + " · 发现 " + issues463.toString() + " 个问题" else base463
    }

    /** 问题类型中文标签（与界面列表展示一致）。 */
    fun kindLabel(kind: Kind): String = when (kind) {
        Kind.BLOB_MISSING -> "加密数据缺失"
        Kind.DECRYPT_FAILED -> "解密失败（数据损坏）"
        Kind.SIZE_MISMATCH -> "大小不一致"
        Kind.ORPHAN_NODE -> "孤儿节点（父引用缺失）"
    }
}

/** 完整性校验用的最小节点视图（纯逻辑层不依赖 VaultNode 的 Android 类型）。 */
data class IntegrityNodeView(val id: String, val parentId: String?, val name: String, val isDirectory: Boolean)

/** 校验进度：已检文件数 / 文件总数 / 当前文件名。 */
data class VaultVerifyProgress(val checkedFiles: Int, val totalFiles: Int, val currentName: String)
