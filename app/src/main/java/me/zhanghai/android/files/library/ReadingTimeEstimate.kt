package me.zhanghai.android.files.library

import kotlin.math.ceil

/** 小说预计阅读时长纯逻辑：按每分钟字数档位估算全书/剩余时长。
 *  字数口径（现有可得范围）：调用方在内存中对已解析章节正文 chapterText 做字符数统计（不落盘、不新增存储），
 *  章节标题不计；EPUB 超限未完整加载时统计仅含已加载章节，估算为下限口径。TXT 全书在内存、EPUB 已加载章节同理。
 *  档位为纯函数入参（默认 DEFAULT_CPM=500 字/分钟），估算只做内存计算；进度比例钳制到 0..1，
 *  字数负值钳制为 0，分钟数向上取整（ceil）且 ≥0；无字数（0）时输出「约 0 分钟」。 */
object ReadingTimeEstimate {
    const val DEFAULT_CPM = 500

    fun clampProgress(fraction: Float): Float = if (fraction.isNaN()) 0f else fraction.coerceIn(0f, 1f)

    fun clampChars(chars: Long): Long = chars.coerceAtLeast(0L)

    /** 剩余字数：总字数 × (1-进度)，进度钳制 0..1 后向下取整（整数字符），≥0。 */
    fun remainingChars(totalChars: Long, fractionRead: Float): Long {
        val total = clampChars(totalChars)
        val remaining = total.toDouble() * (1.0 - clampProgress(fractionRead).toDouble())
        return remaining.toLong().coerceAtLeast(0L)
    }

    fun minutesOf(chars: Long, charsPerMinute: Int = DEFAULT_CPM): Long {
        val c = clampChars(chars)
        val cpm = charsPerMinute.coerceAtLeast(1)
        if (c == 0L) return 0L
        return ceil(c.toDouble() / cpm.toDouble()).toLong().coerceAtLeast(0L)
    }

    fun totalMinutes(totalChars: Long, charsPerMinute: Int = DEFAULT_CPM): Long = minutesOf(totalChars, charsPerMinute)

    fun remainingMinutes(totalChars: Long, fractionRead: Float, charsPerMinute: Int = DEFAULT_CPM): Long =
        minutesOf(remainingChars(totalChars, fractionRead), charsPerMinute)

    /** 文案：<60 分钟「约 X 分钟」；≥60 分钟「约 H 小时 Y 分钟」（Y=0 时「约 H 小时」）。 */
    fun formatMinutes(minutes: Long): String {
        val m = minutes.coerceAtLeast(0L)
        if (m < 60L) return "约 " + m + " 分钟"
        val h = m / 60L
        val rest = m % 60L
        return if (rest == 0L) "约 " + h + " 小时" else "约 " + h + " 小时 " + rest + " 分钟"
    }

    /** 单章预计时长（分钟）：本章字数按所选速度档位估算，口径与全书 totalMinutes 一致
     *  （字数负值钳 0、cpm 钳 ≥1、向上取整、0 字为 0 分钟）；章节索引越界返回 -1 表示无此章，
     *  调用方据此不显示本章行。仅内存计算，不新增落盘。 */
    fun chapterMinutes(chapterIndex: Int, chapterCount: Int, chapterChars: Long, charsPerMinute: Int = DEFAULT_CPM): Long {
        if (chapterCount <= 0 || chapterIndex !in 0 until chapterCount) return -1L
        return minutesOf(chapterChars, charsPerMinute)
    }

    /** 单章预计文案：无此章（chapterMinutes<0）返回空串，调用方不显示。 */
    fun chapterLine(chapterMinutes: Long): String =
        if (chapterMinutes < 0L) "" else "本章预计 " + formatMinutes(chapterMinutes)

    /** 一次算出「全书预计 + 剩余预计」文案所需的纯字段（调用方拼装显示）。 */
    data class Estimate(val totalChars: Long, val remainingChars: Long, val totalMinutes: Long, val remainingMinutes: Long)

    fun estimate(totalChars: Long, fractionRead: Float, charsPerMinute: Int = DEFAULT_CPM): Estimate {
        val total = clampChars(totalChars)
        val rem = remainingChars(total, fractionRead)
        return Estimate(total, rem, minutesOf(total, charsPerMinute), minutesOf(rem, charsPerMinute))
    }
}
