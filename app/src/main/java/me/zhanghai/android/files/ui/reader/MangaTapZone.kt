package me.zhanghai.android.files.ui.reader

/** 漫画点击翻页分区档位纯逻辑：窄/标准/宽三档左右热区边宽比例（0.15/0.30/0.40），默认标准档 0.30 与旧版写死 0.3/0.7 一致。
 * zoneOf 口径：fraction 为点击 x 占宽比例（钳 0..1，NaN 归中央）；LTR 时 fraction 小于 edge 为上一页、大于 1-edge 为下一页、其余中央（边界值归中央，与旧版严格不等号一致）；RTL 镜像。
 * 仅作用于分页模式（含双页共用同一 pager Box）；条漫为另一列表分支、不经此手势保持不变。档位由调用方持久化到 manga_prefs 新可选键 tap_zone。 */
object MangaTapZone {
    const val PREF_KEY = "tap_zone"
    val LABELS = listOf("窄", "标准", "宽")
    val EDGE_VALUES = listOf(0.15f, 0.30f, 0.40f)
    const val DEFAULT_INDEX = 1
    val DEFAULT_EDGE: Float = EDGE_VALUES[DEFAULT_INDEX]
    enum class Zone { PREV, NEXT, CENTER }
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun edgeOf(index: Int): Float = EDGE_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
    fun zoneOf(index: Int, fraction: Float, rtl: Boolean): Zone {
        if (fraction.isNaN()) return Zone.CENTER
        val f = fraction.coerceIn(0f, 1f)
        val e = edgeOf(index)
        return if (!rtl) {
            when {
                f < e -> Zone.PREV
                f > 1f - e -> Zone.NEXT
                else -> Zone.CENTER
            }
        } else {
            when {
                f > 1f - e -> Zone.PREV
                f < e -> Zone.NEXT
                else -> Zone.CENTER
            }
        }
    }
}