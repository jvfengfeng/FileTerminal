package me.zhanghai.android.files.ui.reader

/** PDF 页边距档位纯逻辑：0/8/16/24dp 四档，默认 0（保持旧版行为）。仅作用于容器左右横向内边距，
 *  上下既有留白不变，不改 PDFView 内部适应策略；背景色由容器自身背景（黑底）口径决定，不在此。
 *  档位由调用方持久化到 pdf_prefs 的新可选键 page_margin，非法档位回退默认档，step 钳制不回绕。 */
object PdfPageMargin {
    const val PREF_KEY_CHIP = "page_margin"
    val LEVELS_DP = listOf(0, 8, 16, 24)
    const val DEFAULT_INDEX = 0
    val DEFAULT_DP: Int = LEVELS_DP[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LEVELS_DP.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = LEVELS_DP[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LEVELS_DP.indices)
    fun label(index: Int): String = dpOf(index).toString() + "dp"
    fun nearestIndex(rawDp: Int): Int { var best = DEFAULT_INDEX; var bestDiff = Int.MAX_VALUE; LEVELS_DP.forEachIndexed { i, v -> val d = kotlin.math.abs(v - rawDp); if (d < bestDiff) { bestDiff = d; best = i } }; return best }
    fun clampDp(rawDp: Int): Int = dpOf(nearestIndex(rawDp))
}
