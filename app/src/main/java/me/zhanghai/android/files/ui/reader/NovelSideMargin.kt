package me.zhanghai.android.files.ui.reader

/** 小说正文左右边距档位的纯逻辑：以 dp 为单位步进，钳制到合法范围，非法存量回退默认中档。
 *  中档 22dp 与既有写死口径一致（旧版行为不变）；仅作用于章节正文列（标题与段落同列），
 *  与行距/字距/段间距/首行缩进互不影响。档位由调用方持久化到 reader_prefs 的 side_margin 键。 */
object NovelSideMargin {
    const val PREF_KEY = "side_margin"
    val LEVELS_DP = listOf(12, 22, 32, 48)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = LEVELS_DP[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in LEVELS_DP.indices) raw else DEFAULT_INDEX

    fun dpOf(index: Int): Int = LEVELS_DP[restoreIndex(index)]

    fun nearestIndex(rawDp: Int): Int {
        var best = DEFAULT_INDEX
        var bestDiff = Int.MAX_VALUE
        LEVELS_DP.forEachIndexed { i, v ->
            val d = kotlin.math.abs(v - rawDp)
            if (d < bestDiff) { bestDiff = d; best = i }
        }
        return best
    }

    fun clampDp(rawDp: Int): Int = dpOf(nearestIndex(rawDp))

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LEVELS_DP.indices)

    fun label(index: Int): String = when (restoreIndex(index)) {
        0 -> "窄"
        1 -> "中"
        2 -> "宽"
        else -> "特宽"
    }
}
