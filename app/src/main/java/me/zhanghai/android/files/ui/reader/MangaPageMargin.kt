package me.zhanghai.android.files.ui.reader

/** 漫画分页模式（单页/双页）页边距档位的纯逻辑：以 dp 为单位步进，钳制到合法范围，非法存量回退默认。
 *  仅作用于分页模式（HorizontalPager），条漫模式不应用。档位由调用方持久化到 manga_prefs 的 page_margin 键。 */
object MangaPageMargin {
    const val PREF_KEY = "page_margin"
    val LEVELS_DP = listOf(0, 4, 8, 16, 24)
    const val DEFAULT_INDEX = 2
    val DEFAULT_DP: Int = LEVELS_DP[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in LEVELS_DP.indices) raw else DEFAULT_INDEX

    fun dpOf(index: Int): Int = LEVELS_DP[restoreIndex(index)]

    /** 存量 dp 值恢复为最近档位序号：非有限数无意义，传 Int 故仅越界就近钳制。 */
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

    fun label(index: Int): String = "${dpOf(index)}dp"

    /** 分页模式应用边距；条漫(mode=2)恒为 0，避免改变条漫布局。 */
    fun effectiveDp(index: Int, mode: Int): Int = if (mode == 2) 0 else dpOf(index)
}
