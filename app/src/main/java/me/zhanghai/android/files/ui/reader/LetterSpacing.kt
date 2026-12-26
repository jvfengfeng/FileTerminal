package me.zhanghai.android.files.ui.reader

/** 小说阅读字间距档位纯逻辑：以 em 为单位步进，钳制到合法范围，非法存量回退默认。
 *  Compose Text 的 letterSpacing 用 sp/em 语义：此处存档位序号，渲染时换算为 em 的 Float。 */
object LetterSpacing {
    const val PREF_KEY = "letter_spacing"
    val LEVELS = listOf(0f, 0.02f, 0.05f, 0.1f, 0.15f, 0.2f)
    const val DEFAULT_INDEX = 1
    val DEFAULT_EM: Float = LEVELS[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in LEVELS.indices) raw else DEFAULT_INDEX

    fun emOf(index: Int): Float = LEVELS[restoreIndex(index)]

    /** 存量 em 值恢复为最近档位序号：非有限数回退默认。 */
    fun nearestIndex(rawEm: Float): Int {
        if (!rawEm.isFinite()) return DEFAULT_INDEX
        var best = DEFAULT_INDEX
        var bestDiff = Float.MAX_VALUE
        LEVELS.forEachIndexed { i, v ->
            val d = kotlin.math.abs(v - rawEm)
            if (d < bestDiff) { bestDiff = d; best = i }
        }
        return best
    }

    fun clampEm(rawEm: Float): Float = emOf(nearestIndex(rawEm))

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LEVELS.indices)

    fun label(index: Int): String = when (restoreIndex(index)) {
        0 -> "无"
        1 -> "小"
        2 -> "适中"
        3 -> "宽"
        4 -> "更宽"
        else -> "最大"
    }
}
