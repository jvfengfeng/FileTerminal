package me.zhanghai.android.files.library

/** 分组条目清单导出纯逻辑（与既有 LibraryExportList 同一脱敏口径、按分组定制首行）。
 *  本地条目含标题+类型+进度；保险箱条目只含类型+进度数值，绝不导出标题/备注/标签明文。
 *  逐条行复用 LibraryExportList.lineOf（同一标题清洗/进度口径），保持输入顺序；
 *  首行含分组名与计数——分组名为调用方传入的内存分组名：保险箱分组（scope=vault）首行用通用标题、
 *  不写分组名（防分组名外泄），本地分组首行含分组名。空分组只输出统计头。
 *  纯内存格式化，不解密、不落盘；文件由调用方经系统选择器写到用户自选 .txt。 */
object GroupExportList {
    fun isVaultScope(scope: String): Boolean = scope == "vault"

    fun format(scope: String, groupName: String, entries: List<MediaEntry>): String {
        val name = groupName.trim().ifEmpty { "未命名分组" }
        val vaultCount = entries.count { it.item.key.startsWith("v:") }
        val header = if (isVaultScope(scope)) {
            "保险箱分组清单：共 ${entries.size} 项（本地 ${entries.size - vaultCount} 项，保险箱 $vaultCount 项）"
        } else {
            "分组清单：$name（共 ${entries.size} 项，本地 ${entries.size - vaultCount} 项，保险箱 $vaultCount 项）"
        }
        if (entries.isEmpty()) return header
        return header + "\n" + entries.joinToString("\n") { LibraryExportList.lineOf(it) }
    }

    fun format(scope: String, groupName: String, items: List<MediaItem>, progresses: List<MediaProgress>): String =
        format(scope, groupName, MediaLibraryQuery.entries(items, progresses))
}
