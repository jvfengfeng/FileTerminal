package me.zhanghai.android.files.library

import java.util.Locale

/** 小说目录章节字数显示的纯逻辑：字数与预计时长同口径（内存 chapterText 字符数、标题不计），不落盘。
 *  文案：<1000 字原样「N 字」；≥1000 字按千字一位小数「X.X 千字」；空章（0 字）「0 字」。
 *  负字数钳到 0；四舍五入到一位小数（千分位 50 进位），与 String.format(Locale.ROOT) 口径一致。 */
object ChapterWordCount {
    /** 字数口径：调用方统计的 chapterText 长度（负值钳 0）。 */
    fun clamp(chars: Long): Long = chars.coerceAtLeast(0L)

    fun format(chars: Long): String {
        val c = clamp(chars)
        if (c < 1000L) return c.toString() + " 字"
        return String.format(Locale.ROOT, "%.1f", c / 1000.0) + " 千字"
    }

    /** 章节行后缀：合法章返回「（N 字）」/「（X.X 千字）」，total<=0 或索引越界返回空串不显示。 */
    fun suffix(chapterIndex: Int, chapterCount: Int, chars: Long): String {
        if (chapterCount <= 0 || chapterIndex !in 0 until chapterCount) return ""
        return "（" + format(chars) + "）"
    }
}
