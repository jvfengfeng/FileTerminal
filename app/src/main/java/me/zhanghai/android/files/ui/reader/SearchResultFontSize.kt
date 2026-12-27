package me.zhanghai.android.files.ui.reader

/** 小说全文搜索结果字号档位纯逻辑：小/中/大三档摘录 sp（12/14/16），默认中档 14sp；章节行同步 sp+2（默认 16sp，与旧版 labelLarge 量级接近），保章节行大于摘录的层级。
 * 仅作用于全文搜索弹窗命中行（章节标题 + 命中摘录，共用同一 hits 渲染口径，保险箱小说仅内存搜索结果同样适用）；正文（font_size）、目录字号与书签摘录不受本档影响。
 * 档位由调用方持久化到 reader_prefs 新可选键 search_result_font_size，非法回退默认档，step 钳制不回绕。 */
object SearchResultFontSize {
    const val PREF_KEY = "search_result_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(12, 14, 16)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun titleSpOf(index: Int): Int = spOf(index) + 2
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
