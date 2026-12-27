package me.zhanghai.android.files.ui.reader

/** 漫画双页模式中缝间距档位纯逻辑：双页两页之间加 gap 以便区分页界，单位 dp 步进。
 *  档位 0/4/8/16dp，默认 0（无中缝，保持旧版双页紧贴行为）；非法档位回退默认档，step 钳制不回绕，
 *  nearestIndex 与 MangaPageMargin 同口径（严格 < 更新，等距取较低档）。
 *  仅双页模式（mode=1）生效：单页（0）/条漫（2）由调用方恒按 0 应用（effectiveDp 返回 0），
 *  避免改变单页/条漫布局。档位由调用方持久化到 manga_prefs 的新可选键 spread_gap（旧数据回退默认 0），
 *  纯内存计算，不影响加载、翻页与进度保存。 */
object MangaSpreadGap {
    const val PREF_KEY = "spread_gap"
    val LEVELS_DP = listOf(0, 4, 8, 16)
    const val DEFAULT_INDEX = 0
    val DEFAULT_DP: Int = LEVELS_DP[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in LEVELS_DP.indices) raw else DEFAULT_INDEX

    fun dpOf(index: Int): Int = LEVELS_DP[restoreIndex(index)]

    /** 存量 dp 值恢复为最近档位序号：越界就近钳制；等距时取较低档（与 MangaPageMargin 同口径）。 */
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

    /** 双页应用中缝；单页（0）/条漫（2）恒为 0。 */
    fun effectiveDp(index: Int, mode: Int): Int = if (mode == 1) dpOf(index) else 0
}
