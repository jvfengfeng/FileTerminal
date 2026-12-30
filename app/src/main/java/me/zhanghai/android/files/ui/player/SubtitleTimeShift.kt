package me.zhanghai.android.files.ui.player

import java.util.Locale

/** 外挂字幕文件时间偏移（shifted 副本）：只改时间戳、保留原文，生成新字幕内容供 Media3 按新时间显示。
 *  支持 SRT 与 WebVTT；无法识别的行原样保留；负偏移钳制到 0（不产生负时间戳）。
 *  偏移语义与 SubtitleDelay 一致：正=延后、负=提前。仅用于本地外挂字幕文件，不触保险箱明文。 */
object SubtitleTimeShift {
    private val SRT_TIME = Regex("(\\d{1,3}):(\\d{2}):(\\d{2}),(\\d{1,3})")
    private val VTT_TIME = Regex("(\\d{1,3}):(\\d{2}):(\\d{2})\\.(\\d{1,3})|(\\d{2}):(\\d{2})\\.(\\d{1,3})")

    /** 第 119 批：偏移前时间戳规范化——负时间戳钳 0、end<start 钳到 start、end<=0 兜底起点后 1 秒（避免 end<=start 被解析层丢弃/显示为空）；start/end 先后钳制，不把损坏时间原样写回去。 */
    // 第324批：分数位按十进制小数语义补齐到毫秒（1位=百毫秒、2位=十毫秒），与标准时间戳口径一致。
    fun fracMs(frac: String): Long { val v = frac.toLongOrNull() ?: return 0L; var r = v; repeat((3 - frac.length).coerceAtLeast(0)) { r *= 10L }; return r }

    fun sanitizeRange(startMs: Long, endMs: Long): LongArray {
        val s = startMs.coerceAtLeast(0L)
        var e = endMs.coerceAtLeast(s)
        if (e <= s) e = s + 1000L
        return longArrayOf(s, e)
    }

    fun shiftSrt(content: String, offsetMs: Int): String {
        if (offsetMs == 0) return content
        return content.split("\n").joinToString("\n") { line ->
            SRT_TIME.replace(line) { m ->
                val ms = shiftedMs(parseSrt(m), offsetMs)
                formatSrt(ms)
            }
        }
    }

    fun shiftVtt(content: String, offsetMs: Int): String {
        if (offsetMs == 0) return content
        return content.split("\n").joinToString("\n") { line ->
            if (line.startsWith("WEBVTT")) line else VTT_TIME.replace(line) { m ->
                val ms = shiftedMs(parseVtt(m), offsetMs)
                formatVtt(ms)
            }
        }
    }

    fun shift(content: String, isVtt: Boolean, offsetMs: Int): String =
        if (isVtt) shiftVtt(content, offsetMs) else shiftSrt(content, offsetMs)

    fun shiftedCue(startMs: Long, endMs: Long, offsetMs: Int): LongArray {
        val s = (startMs + offsetMs).coerceAtLeast(0L)
        val e = (endMs + offsetMs).coerceAtLeast(s)
        if (e <= s) return longArrayOf(s, s + 1000L)
        return longArrayOf(s, e)
    }

    private fun shiftedMs(ms: Long, offsetMs: Int): Long = (ms + offsetMs).coerceAtLeast(0L)

    private fun parseSrt(m: MatchResult): Long =
        (m.groupValues[1].toLong() * 3600 + m.groupValues[2].toLong() * 60 + m.groupValues[3].toLong()) * 1000 + m.groupValues[4].toLong()

    private fun parseVtt(m: MatchResult): Long {
        val g = m.groupValues
        return if (g[1].isNotEmpty()) {
            (g[1].toLong() * 3600 + g[2].toLong() * 60 + g[3].toLong()) * 1000 + fracMs(g[4])
        } else {
            (g[5].toLong() * 60 + g[6].toLong()) * 1000 + fracMs(g[7])
        }
    }

    private fun formatSrt(ms: Long): String {
        val totalSec = ms / 1000
        return String.format(Locale.ROOT, "%02d:%02d:%02d,%03d", totalSec / 3600, (totalSec % 3600) / 60, totalSec % 60, ms % 1000)
    }

    private fun formatVtt(ms: Long): String {
        val totalSec = ms / 1000
        return String.format(Locale.ROOT, "%02d:%02d.%03d", totalSec / 60, totalSec % 60, ms % 1000)
    }
}