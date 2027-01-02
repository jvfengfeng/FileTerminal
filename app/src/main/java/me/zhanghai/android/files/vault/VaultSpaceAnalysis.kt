package me.zhanghai.android.files.vault

import java.util.Locale
import me.zhanghai.android.files.core.media.MediaFileClassifier
import me.zhanghai.android.files.core.SaturatingMath

/**
 * 保险箱空间分析纯逻辑（第 68 批）：只读索引元数据（不解密内容）。
 * 类型口径与既有 MediaFileClassifier 一致（视频/漫画/小说/PDF/图片/其它），
 * 回收站子树单列不进类型统计与最大文件；空保险箱返回全零。
 */
object VaultSpaceAnalysis {
    enum class Kind(val label: String) {
        VIDEO("视频"), MANGA("漫画"), NOVEL("小说"), PDF("PDF"), IMAGE("图片"), OTHER("其它")
    }

    data class Entry(
        val id: String,
        val parentId: String?,
        val name: String,
        val isDirectory: Boolean,
        val size: Long,
        val inTrash: Boolean
    )

    fun entryOf(node: VaultNode, inTrash: Boolean): Entry =
        Entry(node.id, node.parentId, node.name, node.isDirectory, node.size.coerceAtLeast(0L), inTrash)

    fun kindOf(name: String, isDirectory: Boolean): Kind {
        if (isDirectory) return Kind.OTHER
        return when {
            MediaFileClassifier.isVideoName(name) -> Kind.VIDEO
            MediaFileClassifier.isMangaFile(name) -> Kind.MANGA
            MediaFileClassifier.isNovelFile(name) -> Kind.NOVEL
            MediaFileClassifier.isPdfFile(name) -> Kind.PDF
            MediaFileClassifier.isImageName(name) -> Kind.IMAGE
            else -> Kind.OTHER
        }
    }

    data class KindStat(val kind: Kind, val count: Int, val bytes: Long)

    data class Report(
        val totalBytes: Long,
        val activeBytes: Long,
        val trashBytes: Long,
        val fileCount: Int,
        val folderCount: Int,
        val trashFileCount: Int,
        val byKind: List<KindStat>,
        val largest: List<Entry>
    )

    fun analyze(entries: List<Entry>, topN: Int = 10): Report {
        val activeFiles = entries.filter { !it.inTrash && !it.isDirectory }
        val trashFiles = entries.filter { it.inTrash && !it.isDirectory }
        val folderCount = entries.count { !it.inTrash && it.isDirectory }
        // 第141批：字节累加饱和口径（畸形超大 size 不回绕负数，与 library CacheUsage 同源）
        val byKind = Kind.values().map { kind ->
            val matched = activeFiles.filter { kindOf(it.name, false) == kind }
            KindStat(kind, matched.size, matched.fold(0L) { acc, e -> SaturatingMath.add(acc, e.size) })
        }
        val largest = activeFiles
            .sortedWith(compareByDescending<Entry> { it.size }.thenBy { it.name.lowercase(Locale.ROOT) }.thenBy { it.id })
            .take(topN.coerceAtLeast(0))
        return Report(
            totalBytes = entries.filter { !it.isDirectory }.fold(0L) { acc, e -> SaturatingMath.add(acc, e.size) },
            activeBytes = activeFiles.fold(0L) { acc, e -> SaturatingMath.add(acc, e.size) },
            trashBytes = trashFiles.fold(0L) { acc, e -> SaturatingMath.add(acc, e.size) },
            fileCount = activeFiles.size,
            folderCount = folderCount,
            trashFileCount = trashFiles.size,
            byKind = byKind,
            largest = largest
        )
    }

    fun summaryLine(report: Report): String =
        "共 " + report.fileCount.toString() + " 个文件 · " + report.folderCount.toString() +
            " 个文件夹 · 回收站 " + report.trashFileCount.toString() + " 个文件"

    // 第251批：空间分析弹窗汇总行去重纯逻辑。弹窗正文下方另有回收站专行写明回收站文件数与占用，
    // 汇总行末段「回收站 N 个文件」与该专行同数双显；此口径汇总行只报活跃文件数与文件夹数，
    // 回收站计数交专行单处承载。空保险箱分支仍用 summaryLine 全量口径（无专行同屏），导出与外部调用不受影响。
    fun summaryLineWithoutTrash(report: Report): String =
        "共 " + report.fileCount.toString() + " 个文件 · " + report.folderCount.toString() + " 个文件夹"

    // 第463批：空间分析空态文纯逻辑——原分支只看文件与回收站文件数，纯文件夹保险箱会误报保险箱是空的
    // 而同屏汇总行又报文件夹数大于零自相矛盾；此口径三项计数全零才报空、仅文件夹单报只有文件夹、其余回空串走正常分支。
    fun emptySpaceText463(fileCount: Int, trashFileCount: Int, folderCount: Int): String = when {
        fileCount > 0 || trashFileCount > 0 -> ""
        folderCount > 0 -> "保险箱里只有文件夹，还没有文件。"
        else -> "保险箱是空的。"
    }

    fun kindLine(stat: KindStat): String =
        stat.kind.label + "：" + stat.count.toString() + " 个"

    fun parentLabel(entry: Entry, pathOf: (String?) -> List<Entry>): String {
        val chain = pathOf(entry.parentId)
        if (chain.isEmpty()) return "根目录"
        return chain.joinToString("/") { it.name }
    }
}