package me.zhanghai.android.files.ui.reader

/** 漫画条漫宽度档位纯逻辑：条漫图片按全宽的比例居中显示，单位为比例百分比步进。
 *  档位全宽/90%/80%/70%，默认全宽（保持旧版条漫满宽行为）；非法档位回退默认档，step 钳制不回绕，
 *  nearestIndex 与 MangaPageMargin 同口径（严格 < 更新，等距取较低档即更窄档按索引序取先出现者）。
 *  仅条漫模式（mode=2）生效：分页模式（0/1）由调用方恒按 1.0 应用（effectiveFraction 返回 1.0f），不受影响。
 *  档位由调用方持久化到 manga_prefs 的新可选键 strip_width（旧数据回退默认全宽），纯内存计算，不影响加载、
 *  翻页与进度保存。 */
object MangaStripWidth {
    const val PREF_KEY = "strip_width"
    val PERCENTS = listOf(100, 90, 80, 70)
    const val DEFAULT_INDEX = 0
    val DEFAULT_PERCENT: Int = PERCENTS[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in PERCENTS.indices) raw else DEFAULT_INDEX

    fun percentOf(index: Int): Int = PERCENTS[restoreIndex(index)]

    fun fractionOf(index: Int): Float = percentOf(index) / 100f

    /** 存量百分比恢复为最近档位序号：越界就近钳制；等距时取先出现档（索引小者，即更宽档，与 MangaPageMargin 严格 < 口径一致）。 */
    fun nearestIndex(rawPercent: Int): Int {
        var best = DEFAULT_INDEX
        var bestDiff = Int.MAX_VALUE
        PERCENTS.forEachIndexed { i, v ->
            val d = kotlin.math.abs(v - rawPercent)
            if (d < bestDiff) { bestDiff = d; best = i }
        }
        return best
    }

    fun clampPercent(rawPercent: Int): Int = percentOf(nearestIndex(rawPercent))

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(PERCENTS.indices)

    fun label(index: Int): String = if (restoreIndex(index) == 0) "全宽" else percentOf(index).toString() + "%"

    /** 条漫应用宽度比例；分页模式（0/1）恒为 1.0。 */
    fun effectiveFraction(index: Int, mode: Int): Float = if (mode == 2) fractionOf(index) else 1.0f
}
