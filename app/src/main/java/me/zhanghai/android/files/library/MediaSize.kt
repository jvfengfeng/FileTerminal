package me.zhanghai.android.files.library

import java.util.Locale

/** 媒体库文件大小的纯逻辑：格式化展示与排序口径。
 *  大小来源（本地 File.length / 保险箱节点 size）由调用方注入，本文件不做任何 IO；
 *  保险箱条目只使用其大小数字（节点 size），不接触标题等内容。未知大小（-1）排序垫底、展示为空。 */
object MediaSize {
    const val UNKNOWN = -1L

    /** 把字节数钳到合法值：负数与未知统一为 [UNKNOWN]。 */
    fun normalize(bytes: Long): Long = if (bytes < 0L) UNKNOWN else bytes

    fun isKnown(bytes: Long): Boolean = normalize(bytes) != UNKNOWN

    /** 人读格式化：B / KB / MB / GB，保留一位小数（1024 进制），未知返回空串。 */
    fun format(bytes: Long): String {
        val b = normalize(bytes)
        if (b == UNKNOWN) return ""
        return when {
            b < 1024L -> String.format(Locale.ROOT, "%d B", b)
            b < 1024L * 1024L -> oneDecimal(b, 1024.0) + " KB"
            b < 1024L * 1024L * 1024L -> oneDecimal(b, 1024.0 * 1024.0) + " MB"
            else -> oneDecimal(b, 1024.0 * 1024.0 * 1024.0) + " GB"
        }
    }

    // 第299批：TB 档纯逻辑补齐。原 format 与 formatBytes 均止于 GB，4TiB 文件在媒体库与保险箱
    // 进度只显示为 4096.0 GB，量级难读且与系统格式化不一致；此函数超 TB 区间进位，
    // TB 以下与 format 逐字一致（未知返空、KB 及以上一位小数），供两处格式化复用。
    fun formatExtended(bytes: Long): String {
        val b = normalize(bytes)
        if (b == UNKNOWN) return ""
        val tb = 1024L * 1024L * 1024L * 1024L
        return if (b < tb) format(b) else oneDecimal(b, tb.toDouble()) + " TB"
    }

    /** 人读格式化两断言回归口径：TB 以下与 format 一致的判定纯函数。 */
    fun isTbRange(bytes: Long): Boolean {
        val b = normalize(bytes)
        return b != UNKNOWN && b >= 1024L * 1024L * 1024L * 1024L
    }

    /** 旧副本统一口径：B 整、KB/MB 一位小数、GB 两位小数；负数钳 0。供扫描副标题/保险箱进度复用，行为与被删副本逐字一致。 */
    fun formatBytes(bytes: Long): String {
        val b = bytes.coerceAtLeast(0L)
        if (b < 1024L) return "$b B"
        val kb = b / 1024.0
        if (kb < 1024.0) return String.format(Locale.ROOT, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.ROOT, "%.1f MB", mb)
        val gb = mb / 1024.0
        if (gb < 1024.0) return String.format(Locale.ROOT, "%.2f GB", gb)
        return String.format(Locale.ROOT, "%.1f TB", gb / 1024.0)
    }

    private fun oneDecimal(bytes: Long, unit: Double): String {
        val v = bytes / unit
        return String.format(Locale.ROOT, "%.1f", v)
    }

    /** 按大小降序排序键：已知大小在前（大到小），未知垫底；同大小按加入时间倒序保持稳定感。 */
    fun compareForSort(aBytes: Long, aAddedAt: Long, bBytes: Long, bAddedAt: Long): Int {
        val aKnown = isKnown(aBytes)
        val bKnown = isKnown(bBytes)
        if (aKnown != bKnown) return if (aKnown) -1 else 1
        if (aKnown && bKnown) {
            val bySize = normalize(bBytes).compareTo(normalize(aBytes))
            if (bySize != 0) return bySize
        }
        return bAddedAt.compareTo(aAddedAt)
    }
}
