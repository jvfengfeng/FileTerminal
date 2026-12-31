package me.zhanghai.android.files.vault

/** 批量删除/导出的纯逻辑汇总（第 54 批）：只做计数、分类与文案，不触文件系统。 */
object VaultBatchOps {
    enum class Outcome { SUCCESS, FAILED, SKIPPED_NOT_FOUND, SKIPPED_LOCKED, SKIPPED_CANCELLED }

    data class ItemResult(val name: String, val outcome: Outcome, val reason: String = "")

    data class Summary(
        val success: Int,
        val failed: List<ItemResult>,
        val skipped: List<ItemResult>,
        val lockedStopped: Boolean = false,
        val total: Int = 0,
        val cancelledStopped: Boolean = false
    ) {
        val failedCount: Int get() = failed.size
        val skippedCount: Int get() = skipped.size
        fun headline(action: String): String {
            val base = "${action}完成：成功 $success 项"
            val parts = mutableListOf(base)
            if (failed.isNotEmpty()) parts += "失败 ${failed.size} 项"
            if (skipped.isNotEmpty()) parts += "跳过 ${skipped.size} 项"
            if (lockedStopped) parts += "已上锁，剩余未处理"
            if (cancelledStopped) parts += "已取消，剩余未处理"
            if (total > 0) parts += "共 $total 项"
            return parts.joinToString("，")
        }
        fun detailLines(): List<String> = (failed + skipped).map { r ->
            val kind = when (r.outcome) {
                Outcome.FAILED -> "失败"
                Outcome.SKIPPED_NOT_FOUND -> "跳过（已不存在）"
                Outcome.SKIPPED_LOCKED -> "跳过（已上锁）"
                Outcome.SKIPPED_CANCELLED -> "跳过（已取消）"
                Outcome.SUCCESS -> "成功"
            }
            if (r.reason.isEmpty()) "${r.name}：$kind" else "${r.name}：$kind，${r.reason}"
        }
        // 第344批：批量结果明细展示纯逻辑——明细行此前全量拼接进 Snackbar，长文件名与失败原因可撑爆通知区且多项失败时整屏不可读；
        // 此口径每行复用第341批失败钳制（120 字首尾省略），只列前 5 行，余项以未列出计数收尾；明细原始口径 detailLines 不变供对账。
        fun detailDisplayText344(): String {
            val lines = detailLines()
            if (lines.isEmpty()) return ""
            val shown = lines.take(5).map { VaultBackupRules.displayFailure341(it) }
            val rest = lines.size - shown.size
            return if (rest > 0) (shown + ("另有 " + rest + " 项未列出")).joinToString("\n") else shown.joinToString("\n")
        }
    }

    /** 第182批：批量任务是否已请求取消（纯逻辑）：请求取消后剩余项不再执行。 */
    fun isCancelledRequested(cancelRequested: Boolean): Boolean = cancelRequested

    /** 第182批：导出文件名净化（纯逻辑）：去掉路径分隔与控制字符，空名回退默认名；原已合法名原样返回。 */
    fun sanitizeExportName(raw: String): String {
        val cleaned = raw.map { ch ->
            if (ch == '/' || ch == '\\' || ch.code < 32) '_' else ch
        }.joinToString("")
        val trimmed = cleaned.trim()
        return if (trimmed.isEmpty() || trimmed == "." || trimmed == "..") "exported" else trimmed
    }

    fun summarize(results: List<ItemResult>, total: Int = results.size, lockedStopped: Boolean = false, cancelledStopped: Boolean = false): Summary {
        val success = results.count { it.outcome == Outcome.SUCCESS }
        val failed = results.filter { it.outcome == Outcome.FAILED }
        val skipped = results.filter { it.outcome == Outcome.SKIPPED_NOT_FOUND || it.outcome == Outcome.SKIPPED_LOCKED || it.outcome == Outcome.SKIPPED_CANCELLED }
        return Summary(success, failed, skipped, lockedStopped, total, cancelledStopped)
    }

    /** 删除确认文案（第62批起进入保险箱回收站，30 天内可恢复）。 */
    fun deleteConfirmText(count: Int, folderCount: Int): String {
        val folderPart = if (folderCount > 0) "其中包含 $folderCount 个文件夹，将连同里面的全部子项一并移入回收站。" else ""
        return "确定将选中的 $count 项移入回收站吗？$folderPart 30 天内可在回收站恢复，逾期自动彻底删除。"
    }

    /** 导出确认文案：明文落盘目标目录由调用方传入（如 Download）。 */
    fun exportConfirmText(count: Int, destLabel: String): String =
        "将把选中的 $count 项导出到 $destLabel。导出文件将以明文保存到 $destLabel，请注意妥善保管；同名文件会自动编号，不会覆盖已有文件。"
}
