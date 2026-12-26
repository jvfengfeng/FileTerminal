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
