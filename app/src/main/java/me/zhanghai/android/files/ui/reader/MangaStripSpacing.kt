package me.zhanghai.android.files.ui.reader

/** 漫画条漫模式页间距档位纯逻辑：条漫为垂直 LazyColumn 连续图片，页间以 dp 步进档位作间隔。
 *  仅条漫(mode=2)应用（分页模式由 MangaPageMargin 负责页边距，两者互不干扰）；
 *  档位存 manga_prefs 的 strip_spacing 键，非法存量回退默认中档。 */
object MangaStripSpacing {
    const val PREF_KEY = "strip_spacing"
    val LEVELS_DP = listOf(0, 4, 8, 16, 32)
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

    fun label(index: Int): String = "${dpOf(index)}dp"

    /** 条漫应用页间距；分页模式(mode 0/1)恒为 0。 */
    fun effectiveDp(index: Int, mode: Int): Int = if (mode == 2) dpOf(index) else 0
}
