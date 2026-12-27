package me.zhanghai.android.files.library

/** 媒体库标签清单导出纯逻辑（与既有 LibraryExportList/GroupExportList 同一脱敏口径）。
 *  标签名本身是用户录入的明文元数据：本地条目标签经 LibraryBackupJson/LibraryExportList 口径可导出，
 *  故本地作用域清单含「#标签名 · 条目数」逐行；保险箱条目的标签名绝不导出明文（与清单导出
 *  「不导出标题/备注/标签」一致），保险箱作用域只导出计数汇总（标签总数、标注项次与按条目数分布），
 *  不含任何标签名。统计数据源为 TagStats.scopedCounts（按作用域隔离，锁定时调用方不得传入保险箱条目）。
 *  纯内存格式化，不解密、不落盘；文件由调用方经系统选择器写到用户自选 .txt。 */
object TagExportList {
    fun isVaultScope(scope: String): Boolean = scope == "vault"

    private fun sanitize(name: String): String = name.replace(Regex("[\\r\\n]+"), " ").trim()

    /** 单行（本地）：#标签名 · 条目数。 */
    fun lineOf(tagCount: TagStats.TagCount): String =
        "- #" + sanitize(tagCount.name) + " · " + tagCount.count + " 项"

    /** 按条目数分布汇总行（保险箱脱敏用）：按出现次数降序「M 项 × N 个标签」；无数据为空列表。 */
    fun distributionLines(stats: List<TagStats.TagCount>): List<String> {
        val dist = stats.groupBy { it.count }.entries.sortedByDescending { it.key }
        return dist.map { "- " + it.key + " 项 × " + it.value.size + " 个标签" }
    }

    fun format(scope: String, stats: List<TagStats.TagCount>): String {
        val totalOccurrences = stats.sumOf { it.count }
        val lines = ArrayList<String>()
        if (isVaultScope(scope)) {
            lines.add("保险箱标签清单（脱敏）：共 " + stats.size + " 个标签，" + totalOccurrences + " 项次，不含标签名")
            if (stats.isEmpty()) lines.add("暂无标签标注。") else lines.addAll(distributionLines(stats))
        } else {
            lines.add("标签清单：共 " + stats.size + " 个标签，" + totalOccurrences + " 项次")
            if (stats.isEmpty()) lines.add("暂无标签标注。") else for (tc in stats) lines.add(lineOf(tc))
        }
        return lines.joinToString("\n")
    }

    /** 条目口径入口：按作用域对条目计数后生成清单（数据源 TagStats.scopedCounts）。
     *  单独命名为 formatEntries，以区别于 stats 口径的 format（两者的 List 泛型擦除后 JVM 签名相同）。 */
    fun formatEntries(scope: String, entries: List<MediaEntry>): String =
        format(scope, TagStats.scopedCounts(entries, scope))
}
