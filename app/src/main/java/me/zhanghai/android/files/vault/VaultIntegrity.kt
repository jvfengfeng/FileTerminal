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
        return nodes.filter { node ->
            val pid = node.parentId
            if (pid == null) false else {
                val parent = byId[pid]
                parent == null || parent.id == node.id || !parent.isDirectory
            }
        }.map { Issue(it.name, Kind.ORPHAN_NODE) }
            .sortedBy { it.fileName }
    }

    /** 把单文件的解密判定结果转成问题项；完好返回 null。 */
    fun issueOf(fileName: String, outcome: FileOutcome): Issue? = when (outcome) {
        FileOutcome.Ok -> null
        FileOutcome.BlobMissing -> Issue(fileName, Kind.BLOB_MISSING)
        FileOutcome.DecryptFailed -> Issue(fileName, Kind.DECRYPT_FAILED)
        is FileOutcome.SizeMismatch -> Issue(fileName, Kind.SIZE_MISMATCH)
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
