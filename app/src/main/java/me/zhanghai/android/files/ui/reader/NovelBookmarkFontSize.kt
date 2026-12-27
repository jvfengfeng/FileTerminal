package me.zhanghai.android.files.ui.reader

/** 小说书签行字号档位纯逻辑：小/中/大三档主行 sp（14/16/18），默认中档 16sp 与旧版书签行加粗章节行默认正文量级一致；摘录行同步 sp-2（默认 14sp，与旧版 bodySmall 量级接近），时间辅行同步 sp-5（默认 11sp 与旧版 labelSmall 量级一致），保主行大于摘录大于时间的层级。
 * 仅作用于书签弹窗行（章节主行 + 摘录/备注 + 添加时间辅行，本地与保险箱小说同内存口径，结果仍不改变筛选/定位口径）；正文字号（font_size）、目录字号、搜索结果字号（SearchResultFontSize）与底栏/顶栏字号不受本档影响。
 * 档位由调用方持久化到 reader_prefs 新可选键 bookmark_font_size，非法回退默认档，step 钳制不回绕。 */
object NovelBookmarkFontSize {
    const val PREF_KEY = "bookmark_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun excerptSp(index: Int): Int = spOf(index) - 2
    fun secondarySp(index: Int): Int = (spOf(index) - 5).coerceAtLeast(9)
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
