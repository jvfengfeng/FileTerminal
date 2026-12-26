package me.zhanghai.android.files.ui.reader

/** 小说段间距档位的纯逻辑：段落切分口径与 ParagraphCopy/书签一致（空行切分），
 *  段间距以 dp 步进档位渲染（段落间 Spacer 高度），章内首段与标题间距不计入段间距。
 *  存档位序号到 reader_prefs 的 paragraph_spacing 键；非法存量回退默认中档。 */
object ParagraphSpacing {
    const val PREF_KEY = "paragraph_spacing"
    val LEVELS_DP = listOf(0, 4, 8, 12, 20)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = LEVELS_DP[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in LEVELS_DP.indices) raw else DEFAULT_INDEX

    fun dpOf(index: Int): Int = LEVELS_DP[restoreIndex(index)]

    /** 存量 dp 就近恢复档位序号（越界钳到端点）。 */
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
        0 -> "紧凑"
        1 -> "默认"
        2 -> "适中"
        3 -> "宽松"
        else -> "最大"
    }

    /** 章节正文按空行切段（与 ParagraphCopy.paragraphsOf 同口径）；空正文返回空列表。 */
    fun paragraphsOf(chapterText: String): List<String> = ParagraphCopy.paragraphsOf(chapterText)
}
