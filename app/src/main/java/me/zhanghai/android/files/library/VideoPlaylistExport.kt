package me.zhanghai.android.files.library

import java.util.Locale

/** 视频播放列表导出/导入纯逻辑（第 79 批）：当前媒体库视频清单的文本形态，与既有 LibraryExportList 人读清单互补（后者不可回导）。
 *  导出格式（逐行，首行头）：
 *    # 文件终端视频播放列表 v1（本地 N 项，保险箱 M 项）
 *    L\t<绝对路径>\t<标题>     本地条目（key=f:<路径>，路径原样导出）
 *    V\t<集号>\t<进度值>/<总量> 保险箱条目（key=v:<nodeId>，只导出集号与进度数字，不含 nodeId/标题/路径）
 *  导入只接受本地行（L 行）：逐行解析路径与标题、校验存在性（由调用方注入 exists 谓词，纯逻辑不读盘），
 *  失效行（空行/注释/未知前缀/字段不全/不存在）计入 invalidCount 并保留原始行号，不静默丢弃。
 *  保险箱导出行序号即集号（从 1 起按导出顺序），不回导为可用条目（无 nodeId 无法对应）。 */
object VideoPlaylistExport {

    const val HEADER_PREFIX = "# 文件终端视频播放列表 v1"

    data class Entry(
        val key: String,
        val title: String,
        val progressValue: Long = 0L,
        val progressTotal: Long = 0L
    )

    fun isVaultKey(key: String): Boolean = key.startsWith("v:")

    private fun sanitize(text: String): String = text.replace(Regex("[\\r\\n\\t]+"), " ").trim()

    /** 本地路径：key 去掉 f: 前缀后的绝对路径；非 f: 本地 key 返回空串。 */
    fun localPathOf(key: String): String = if (key.startsWith("f:")) key.removePrefix("f:") else ""

    /** diffMs 式进度文本：总量大于 0 显示 value/total，否则仅 value 大于 0 显示 value，否则空串。 */
    fun progressText(progressValue: Long, progressTotal: Long): String {
        return when {
            progressTotal > 0L -> progressValue.coerceAtLeast(0L).toString() + "/" + progressTotal.toString()
            progressValue > 0L -> progressValue.toString()
            else -> ""
        }
    }

    /** 导出整份清单文本（保持输入顺序）：首行头 + 逐行条目；空列表只输出头行。 */
    fun format(entries: List<Entry>): String {
        var localCount = 0
        var vaultCount = 0
        for (entry in entries) {
            if (isVaultKey(entry.key)) vaultCount++ else localCount++
        }
        val header = HEADER_PREFIX + "（本地 " + localCount + " 项，保险箱 " + vaultCount + " 项）"
        if (entries.isEmpty()) return header
        val lines = ArrayList<String>()
        var episode = 0
        for (entry in entries) {
            if (isVaultKey(entry.key)) {
                episode++
                val progress = progressText(entry.progressValue, entry.progressTotal)
                val tail = if (progress.isEmpty()) "" else "\t" + progress
                lines.add("V\t" + episode + tail)
            } else {
                val path = localPathOf(entry.key)
                val title = sanitize(entry.title).ifEmpty { path.substringAfterLast('/') }
                lines.add("L\t" + path + "\t" + title)
            }
        }
        return header + "\n" + lines.joinToString("\n")
    }

    data class Imported(val path: String, val title: String, val lineNumber: Int)

    data class Invalid(val lineNumber: Int, val raw: String, val reason: String)

    data class ImportResult(
        val imported: List<Imported>,
        val invalid: List<Invalid>
    ) {
        val invalidCount: Int get() = invalid.size
    }

    /** 导入解析：逐行按 1 起行号处理。头行（# 开头）、空行、纯空白行跳过不计失效；
     *  L 行须恰 3 段（前缀/路径/标题）且路径非空、标题可空时回退路径末段，再经 exists 校验；
     *  V 行（保险箱导出行）不可回导，记失效 reason=vault_line；
     *  其余行记失效 reason=bad_format；不存在记 reason=not_found。 */
    fun parse(text: String, exists: (String) -> Boolean): ImportResult {
        val imported = ArrayList<Imported>()
        val invalid = ArrayList<Invalid>()
        val rawLines = text.split("\n")
        for (index in rawLines.indices) {
            val lineNumber = index + 1
            val raw = rawLines[index].trimEnd('\r')
            val trimmed = raw.trim()
            if (trimmed.isEmpty() || trimmed.startsWith("#")) {
                continue
            }
            if (trimmed.startsWith("V\t") || trimmed == "V") {
                invalid.add(Invalid(lineNumber, raw, "vault_line"))
                continue
            }
            if (!trimmed.startsWith("L\t")) {
                invalid.add(Invalid(lineNumber, raw, "bad_format"))
                continue
            }
            // 切分须用未 trim 尾部的原文：整行 trim() 会吞掉行尾制表符旁的空标题字段，
            // 使「L 制表符 路径 制表符（空标题）」被误判为字段不足。仅去行首空白与行尾回车。
            val content = raw.trimStart()
            val parts = content.split("\t")
            if (parts.size != 3) {
                invalid.add(Invalid(lineNumber, raw, "bad_format"))
                continue
            }
            val path = parts[1].trim()
            if (path.isEmpty()) {
                invalid.add(Invalid(lineNumber, raw, "bad_format"))
                continue
            }
            val title = parts[2].trim().ifEmpty { path.substringAfterLast('/') }
            if (!exists(path)) {
                invalid.add(Invalid(lineNumber, raw, "not_found"))
                continue
            }
            imported.add(Imported(path, title, lineNumber))
        }
        return ImportResult(imported, invalid)
    }

    /** 导入汇总行：新增数 + 失效数（无失效不拼失效段）。 */
    fun importSummary(result: ImportResult): String {
        return if (result.invalidCount > 0) {
            "导入 " + result.imported.size + " 项，失效 " + result.invalidCount + " 行"
        } else {
            "导入 " + result.imported.size + " 项"
        }
    }

    /** 单行格式化（供逐行预览/测试）：与 format 的本地行口径一致。 */
    fun localLine(path: String, title: String): String = "L\t" + path + "\t" + sanitize(title)

    /** Locale.ROOT 归一化标题比较键（去首尾空白、小写），供导入去重复用。 */
    fun titleKey(title: String): String = title.trim().lowercase(Locale.ROOT)
}