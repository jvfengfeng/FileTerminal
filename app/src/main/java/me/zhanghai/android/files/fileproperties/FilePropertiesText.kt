package me.zhanghai.android.files.fileproperties

import java.util.Locale

/** 第145批：文件属性页文本口径纯逻辑（文件大小/文件夹内容/修改时间三处与列表页、占用分析同源判定）。
 *  列表页大小走 Formatter.formatFileSize(context,value)（文件 FileSize.formatHumanReadable），
 *  占用分析走 CacheUsage.format（1024 进位、一位小数、<=0 显示 0 B）；属性页文件分支沿用 FileSize 口径不变，
 *  文件夹内容分支原先以「0 项」冒充空夹且大小格式化与占用分析不同源——此处统一纯判定，不触 Context/资源。 */
object FilePropertiesText {

    /** 文件夹内容行是否为空：计数为 0 才判空（与占用分析 fileCount/dirCount 口径同源：文件夹本身不计入内容）。
     *  修复前属性页以 count==0 显示空夹文案，但 count 由 walkFileTree 含子目录与文件——空夹与仅含空子目录夹子的
     *  显示需区分（后者 count>0 但大小 0）。本判定只收紧空夹文案范围，计数/大小本体不变。 */
    fun isEmptyContents(count: Int): Boolean = count <= 0

    /** 文件夹内容大小文本档位：与占用分析 CacheUsage.format 同口径（1024 进位、恰 1KB 显示 1.0 KB、<=0 显示 0 B）。
     *  属性页原走 FileSize.formatHumanReadable(Formatter) 与列表页同口径——列表页大小确与占用分析长期存在
     *  小数位/单位阈差异（Formatter 二进制/十进制混排），本批不改全局格式化器，仅让属性页文件夹分支与
     *  占用分析同源（两者同为「总量」语义），文件分支保持 FileSize.formatHumanReadable 不变。 */
    fun folderSizeText(bytes: Long): String {
        if (bytes <= 0L) return "0 B"
        if (bytes < 1024L) return bytes.toString() + " B"
        val units = listOf("KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var unit = "B"
        for (u in units) {
            if (v < 1024.0) break
            v /= 1024.0
            unit = u
        }
        return String.format(Locale.ROOT, "%.1f %s", v, unit)
    }

    /** 媒体元数据零值是否为已知缺失：时长 0ms / 分辨率任一维 0 均视为未知（MediaMetadataRetriever 对缺失键
     *  常返回 "0"，属性页原以非空字符串直显「0:00」「0 × 1080」为已知值，与音频页同字段空值整行省略口径不一致）。 */
    fun isZeroDurationMillis(durationMs: Long): Boolean = durationMs <= 0L

    fun isZeroDimension(width: Int, height: Int): Boolean = width <= 0 || height <= 0

    // 第219批：文件夹遍历大小饱和累加（纯逻辑）。原基本页无界累加异常属性值时回绕为负被误显零，负大小按零求和钳上限。
    fun saturatingAdd(acc: Long, size: Long): Long {
        val cur = acc.coerceAtLeast(0L)
        val addv = size.coerceAtLeast(0L)
        return if (cur > Long.MAX_VALUE - addv) Long.MAX_VALUE else cur + addv
    }

    fun sumFolderSizes(sizes: Collection<Long>): Long = sizes.fold(0L) { acc, s -> saturatingAdd(acc, s) }
}
