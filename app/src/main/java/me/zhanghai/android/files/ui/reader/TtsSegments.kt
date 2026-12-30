package me.zhanghai.android.files.ui.reader

/**
 * 小说听书分段纯逻辑（第323批）：整章切成队列段落、暂停续读段索引与完成判定。
 * 分段口径：超限优先窗口后段换行，其次句末标点（含英文句号，小数点不算句末），
 * 断点只在窗口后半段选取；拼接后clamped等于原文。句末后的收尾引号归入本段。
 */
object TtsSegments {
    const val DEFAULT_LIMIT = 2800
    private const val SENT_END = "。！？；?!;"
    private const val SENT_TAIL = "”’」』】》"

    fun split(text: String, limit: Int = DEFAULT_LIMIT): List<String> {
        if (text.isEmpty()) return emptyList()
        val lim = if (limit <= 0) DEFAULT_LIMIT else limit
        val chunks = ArrayList<String>()
        var start = 0
        while (start < text.length) {
            var end = minOf(text.length, start + lim)
            if (end < text.length) end = breakEnd(text, start, end, lim)
            chunks.add(text.substring(start, end))
            start = end
        }
        return chunks
    }

    private fun breakEnd(text: String, start: Int, roughEnd: Int, lim: Int): Int {
        val halfStart = start + lim / 2
        val nl = 10.toChar()
        val newline = text.lastIndexOf(nl, roughEnd - 1)
        if (newline > halfStart) return newline + 1
        val punct = lastSentenceBreak(text, halfStart, roughEnd)
        if (punct > start) return punct
        if (newline > start) return newline + 1
        return roughEnd
    }

    fun isSentenceEnd(text: String, i: Int): Boolean {
        if (i < 0 || i >= text.length) return false
        val c = text[i]
        if (SENT_END.indexOf(c) >= 0) return true
        if (c != '.') return false
        val nextDigit = i + 1 < text.length && text[i + 1].isDigit()
        val prevDigit = i > 0 && text[i - 1].isDigit()
        return !(nextDigit && prevDigit)
    }

    fun lastSentenceBreak(text: String, from: Int, until: Int): Int {
        var i = minOf(until, text.length) - 1
        val lo = from.coerceIn(0, text.length)
        while (i >= lo) {
            if (isSentenceEnd(text, i)) {
                var j = i + 1
                while (j < text.length && SENT_TAIL.indexOf(text[j]) >= 0) j++
                return j
            }
            i--
        }
        return -1
    }

    fun segmentIndexAt(chunks: List<String>, charPos: Int): Int {
        if (chunks.isEmpty()) return -1
        if (charPos <= 0) return 0
        var pos = 0
        for (i in chunks.indices) {
            val next = pos + chunks[i].length
            if (charPos < next) return i
            pos = next
        }
        return chunks.size - 1
    }

    fun resumeCharPos(chunks: List<String>, segmentIndex: Int): Int {
        if (chunks.isEmpty()) return 0
        val idx = segmentIndex.coerceIn(0, chunks.size - 1)
        var pos = 0
        for (i in 0 until idx) pos += chunks[i].length
        return pos
    }

    fun segmentIndexOfUtterance(utteranceId: String?): Int {
        if (utteranceId.isNullOrEmpty()) return -1
        val tail = utteranceId.substringAfterLast('-')
        return tail.toIntOrNull() ?: -1
    }

    fun isFinalUtterance(utteranceId: String?, lastUtteranceId: String?): Boolean =
        utteranceId != null && utteranceId == lastUtteranceId

    fun spokenFraction(completedSegments: Int, totalSegments: Int): Float {
        if (totalSegments <= 0) return 0f
        return completedSegments.coerceIn(0, totalSegments).toFloat() / totalSegments.toFloat()
    }

    fun shouldAutoContinueNextChapter(lastSegmentDone: Boolean, autoContinue: Boolean, hasNextChapter: Boolean): Boolean =
        lastSegmentDone && autoContinue && hasNextChapter
}
