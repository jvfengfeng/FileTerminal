package me.zhanghai.android.files.ui.player

import java.util.Locale

/** 外挂字幕台词搜索定位纯逻辑（第 75 批）：对已加载外挂字幕文本（SRT/WebVTT）解析 cue，
 *  按关键词（包含、不区分大小写）搜索，点击命中跳到 cue 开始时间播放。
 *  解析边界：SRT 用序号行 + 时间行（00:00:01,000 --> 00:00:04,000）；WebVTT 跳过 WEBVTT 头，
 *  时间行支持 HH:MM:SS.t 与 MM:SS.t 两种形态；时间解析复用与 SubtitleTimeShift 相同的正则口径；
 *  无法识别的时间行跳过整块；cue 文本为时间行后非空行拼接（去标签 <...> 后比对）。
 *  本地外挂字幕内存文本由调用方注入（不落盘、不触保险箱明文）；无字幕（空文本）与无结果由界面区分提示。 */
object SubtitleSearch {
    const val MAX_TEXT_CHARS: Int = 2 * 1024 * 1024
    const val MAX_RESULTS: Int = 200

    data class Cue(
        val startMs: Long,
        val endMs: Long,
        val text: String
    )

    data class Hit(
        val cue: Cue,
        val position: Int
    )

    private val SRT_TIME = Regex("(\\d{1,3}):(\\d{2}):(\\d{2}),(\\d{1,3})")
    private val VTT_TIME = Regex("(\\d{1,3}):(\\d{2}):(\\d{2})\\.(\\d{1,3})|(\\d{2}):(\\d{2})\\.(\\d{1,3})")

    fun normalizeKeyword(raw: String?): String = (raw ?: "").trim()

    /** 从一行时间行文本解析 (startMs,endMs)；无 --> 或时间不可解析返回 null。 */
    // 第324批：分数位按十进制小数语义补齐到毫秒（1位=百毫秒、2位=十毫秒），与标准时间戳口径一致。
    fun fracMs(frac: String): Long { val v = frac.toLongOrNull() ?: return 0L; var r = v; repeat((3 - frac.length).coerceAtLeast(0)) { r *= 10L }; return r }

    fun parseTimeLine(line: String, isVtt: Boolean): LongArray? {
        if (!line.contains("-->")) return null
        return if (isVtt) parseVttTimes(line) else parseSrtTimes(line)
    }

    private fun parseSrtTimes(line: String): LongArray? {
        val matches = SRT_TIME.findAll(line).toList()
        if (matches.size < 2) return null
        val start = srtMs(matches[0])
        val end = srtMs(matches[1])
        if (end < start) return null
        return longArrayOf(start, end)
    }

    private fun parseVttTimes(line: String): LongArray? {
        val matches = VTT_TIME.findAll(line).toList()
        if (matches.size < 2) return null
        val start = vttMs(matches[0])
        val end = vttMs(matches[1])
        if (end < start) return null
        return longArrayOf(start, end)
    }

    private fun srtMs(m: MatchResult): Long {
        val g = m.groupValues
        return (g[1].toLong() * 3600 + g[2].toLong() * 60 + g[3].toLong()) * 1000 + fracMs(g[4])
    }

    private fun vttMs(m: MatchResult): Long {
        val g = m.groupValues
        return if (g[1].isNotEmpty()) {
            (g[1].toLong() * 3600 + g[2].toLong() * 60 + g[3].toLong()) * 1000 + fracMs(g[4])
        } else {
            (g[5].toLong() * 60 + g[6].toLong()) * 1000 + fracMs(g[7])
        }
    }

    /** 去除 cue 文本中的简单标签（<...> 段），用于比对与展示文本。 */
    fun stripTags(text: String): String = text.replace(Regex("<[^>]*>"), "").trim()

    /** 解析字幕文本为 cue 列表（按 startMs 升序、同 start 保持出现序）；空文本返回空列表。
     *  文本先截断到 MAX_TEXT_CHARS 防超大字幕爆内存（与调用方传入上限同口径）。 */
    fun parseCues(content: String, isVtt: Boolean): List<Cue> {
        val text = content.take(MAX_TEXT_CHARS)
        if (text.isBlank()) return emptyList()
        val lines = text.split("\n")
        val out = ArrayList<Cue>()
        var i = 0
        while (i < lines.size) {
            val raw = lines[i]
            val line = raw.trim('\r', ' ')
            if (line.isEmpty() || line == "WEBVTT" || line.startsWith("WEBVTT ")) { i++; continue }
            val times = parseTimeLine(line, isVtt)
            if (times == null) { i++; continue }
            val body = ArrayList<String>()
            i++
            while (i < lines.size) {
                val next = lines[i].trim('\r')
                if (next.isBlank()) { i++; break }
                if (parseTimeLine(next.trim(), isVtt) != null) break
                body.add(next.trim())
                i++
            }
            val cleanText = stripTags(body.joinToString(" "))
            if (cleanText.isNotEmpty()) {
                // 第 119 批：end<=start（含 0 时长损坏 cue）在此钳最小 1 秒再入列——parseTimeLine 对 end<start 丢整块、end==start 放行但定位/显示为空；就地修复而非丢条目
                val range = SubtitleTimeShift.sanitizeRange(times[0], times[1])
                out.add(Cue(range[0], range[1], cleanText))
            }
        }
        return out.sortedWith(compareBy<Cue> { it.startMs }.thenBy { it.endMs })
    }

    fun isSubtitleLoaded(content: String?): Boolean = !content.isNullOrBlank()

    /** 搜索：关键词包含匹配（不区分大小写、Locale.ROOT），空关键词返回空；命中按开始时间升序，上限 MAX_RESULTS。
     *  position 为命中在 cue 列表中的下标（0 基）。 */
    fun search(cues: List<Cue>, keyword: String?): List<Hit> {
        val kw = normalizeKeyword(keyword).lowercase(Locale.ROOT)
        if (kw.isEmpty()) return emptyList()
        val hits = ArrayList<Hit>()
        cues.forEachIndexed { idx, cue ->
            if (cue.text.lowercase(Locale.ROOT).contains(kw)) hits.add(Hit(cue, idx))
        }
        return hits.take(MAX_RESULTS)
    }

    /** 点击定位的 seek 目标：命中 cue 的开始毫秒（钳 >=0）。 */
    fun seekTargetMs(hit: Hit): Long = hit.cue.startMs.coerceAtLeast(0L)

    // 第324批：定位目标计入当前字幕延迟（正=延后显示，则须提前 seek 到 start-delay 才显示命中行）。
    fun seekTargetMs(hit: Hit, delayMs: Int): Long = (hit.cue.startMs - delayMs.toLong()).coerceAtLeast(0L)

    // 第324批：命中行在给定播放位置是否正在显示（同步判定纯逻辑）：位置落在 cue 区间 [start-delay, end-delay) 内。
    fun isShowingAt(cues: List<Cue>, positionMs: Long, delayMs: Int): Boolean {
        val pos = positionMs.coerceAtLeast(0L)
        val d = delayMs.toLong()
        return cues.any { pos >= (it.startMs - d).coerceAtLeast(0L) && pos < it.endMs - d }
    }

    /** 时间文案（与字幕时间轴口径）：mm:ss 或 h:mm:ss。 */
    fun formatTime(ms: Long): String {
        val totalSec = (ms.coerceAtLeast(0L) / 1000L)
        val h = totalSec / 3600
        val m = (totalSec % 3600) / 60
        val s = totalSec % 60
        return if (h > 0L) String.format(Locale.ROOT, "%d:%02d:%02d", h, m, s)
        else String.format(Locale.ROOT, "%d:%02d", m, s)
    }

    fun hitLine(hit: Hit): String = formatTime(hit.cue.startMs) + " · " + hit.cue.text

    // 第532批：搜索命中行读屏纯逻辑——命中钮视觉仅时间加台词（2行省略），长台词读屏只剩截断尾；
    // 此口径读屏回 hitLine 全文（含时间），视觉省略不变（与 520/527/531 行读屏同分工）。
    fun hitRowContentDescription532(hitLineText: String): String = hitLineText.trim()
    // 第532批：搜索无结果行纯逻辑——无结果时正文仅「无符合条件的台词。」不回显关键词，与计数行分工：
    // 计数行已报命中数，空态缺关键词回显使长词改字后无锚点；空词回旧整句防空引号（与全局搜索 517 同口径）。
    fun noResultLine532(keyword: String?): String {
        val kw532 = normalizeKeyword(keyword)
        return if (kw532.isEmpty()) "无符合条件的台词。" else "没有匹配「" + kw532 + "」的台词。"
    }
    /** 状态文案：无字幕/无结果在界面区分，本函数供空关键词与结果计数行使用。 */
    fun resultSummary(keyword: String?, hitCount: Int, cueCount: Int): String {
        val kw = normalizeKeyword(keyword)
        if (kw.isEmpty()) return ""
        return "「" + kw + "」命中 " + hitCount + "/" + cueCount + " 条"
    }
}
