package me.zhanghai.android.files.library

/** 备份导入确认的纯逻辑（第169批）：解析成功后、真正合并前算汇总数，
 *  供界面二次确认弹窗展示「将新增/更新多少」。不做 IO，不触碰现有库数据。 */
object BackupImportPreview {

    data class Summary(
        val itemsAdded: Int,
        val itemsUpdated: Int,
        val progressesUpdated: Int,
        val groupsAdded: Int,
        val totalItems: Int,
        val totalGroups: Int,
        val totalProgresses: Int
    )

    /** 以合并结果口径预演（与 LibraryBackupMerge.merge 的计数规则一致），不修改入参。 */
    fun summarize(current: LibraryBackupData, incoming: LibraryBackupData): Summary {
        val merged = LibraryBackupMerge.merge(current, incoming)
        val result = merged.result
        return Summary(
            itemsAdded = result.itemsAdded,
            itemsUpdated = result.itemsUpdated,
            progressesUpdated = result.progressesUpdated,
            groupsAdded = result.groupsAdded,
            totalItems = incoming.items.size,
            totalGroups = incoming.groups.size,
            totalProgresses = incoming.progresses.size
        )
    }

    /** 确认框正文：新增/更新条目数、进度更新数、新增分组数。保险箱条目数单独列示（不含任何标题）。 */
    fun confirmText(summary: Summary, vaultItemCount: Int): String {
        val vaultPart = if (vaultItemCount > 0) "，其中保险箱条目 " + vaultItemCount + " 项" else ""
        return "将新增 " + summary.itemsAdded + " 项，更新 " + summary.itemsUpdated + " 项" + vaultPart + "；进度更新 " + summary.progressesUpdated + " 项，新增分组 " + summary.groupsAdded + " 个。导入为合并：同 key 以备份为准（进度取较新），现有条目不会被整表覆盖。确定导入吗？"
    }

    /** 备份内保险箱条目数（仅按 key 前缀计数，绝不读标题）。 */
    fun vaultItemCount(items: List<MediaItem>): Int = items.count { it.key.startsWith("v:") }
}
