package me.zhanghai.android.files.ui.reader

/** 小说顶栏字号档位纯逻辑：小/中/大三档 sp（14/16/18），默认中档 16sp 与旧版顶栏书名 titleMedium 量级一致。
 * 调用方同步缩放顶栏书名（spOf）与章节副行（spOf-2 保层级）；正文章节标题（正文 fontSize+4）与底栏字号（NovelBarFontSize）、目录字号不受本档影响。
 * 档位由调用方持久化到 reader_prefs 新可选键 top_bar_font_size，非法回退默认档，step 钳制不回绕。 */
object NovelTopBarFontSize {
    const val PREF_KEY = "top_bar_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun secondarySp(index: Int): Int = (spOf(index) - 2).coerceAtLeast(10)
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
