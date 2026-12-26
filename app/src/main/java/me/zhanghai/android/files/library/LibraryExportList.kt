package me.zhanghai.android.files.library

import me.zhanghai.android.files.core.media.MediaTypes

/** 媒体库条目清单文本导出纯逻辑（与 JSON 备份互补的人读清单）。
 *  隐私口径与 LibraryBackupJson 一致：本地条目导出标题，保险箱条目（key 以 v: 开头）只导出类型与进度数值，
 *  绝不导出标题/备注/标签等明文。进度仅含数字（value/total/百分比），不含文件名。 */
object LibraryExportList {

    fun typeLabel(type: String): String = when (type) {
        MediaTypes.TYPE_NOVEL -> "小说"
        MediaTypes.TYPE_MANGA -> "漫画"
        MediaTypes.TYPE_VIDEO -> "视频"
        MediaTypes.TYPE_PDF -> "PDF"
        else -> type.ifBlank { "其他" }
    }

    private fun sanitize(title: String): String = title.replace(Regex("[\\r\\n]+"), " ").trim()

    /** 进度文本：有总量显示 value/total 与百分比；仅有 value>0 显示 value；无进度为空串。 */
    fun progressText(entry: MediaEntry): String {
        val p = entry.progress ?: return ""
        val pct = entry.percent
        return when {
            pct != null && p.total > 0 -> "进度 ${p.value}/${p.total}（$pct%）"
            p.value > 0 -> "进度 ${p.value}"
            else -> ""
        }
    }

    fun lineOf(entry: MediaEntry): String {
        val isVault = entry.item.key.startsWith("v:")
        val progress = progressText(entry)
        val tail = if (progress.isEmpty()) "" else "，$progress"
        return if (isVault) {
            "- [${typeLabel(entry.item.type)}] 保险箱条目$tail"
        } else {
            val title = sanitize(entry.item.title).ifEmpty { "（无标题）" }
            val fav = if (entry.item.favorite) " ★" else ""
            "- [${typeLabel(entry.item.type)}] $title$fav$tail"
        }
    }

    /** 保持输入顺序逐行输出，首行统计；空列表只输出统计行。 */
    fun format(entries: List<MediaEntry>): String {
        val vaultCount = entries.count { it.item.key.startsWith("v:") }
        val header = "文件终端媒体库清单：共 ${entries.size} 项（本地 ${entries.size - vaultCount} 项，保险箱 $vaultCount 项）"
        if (entries.isEmpty()) return header
        return header + "\n" + entries.joinToString("\n") { lineOf(it) }
    }

    fun format(items: List<MediaItem>, progresses: List<MediaProgress>): String =
        format(MediaLibraryQuery.entries(items, progresses))
}
