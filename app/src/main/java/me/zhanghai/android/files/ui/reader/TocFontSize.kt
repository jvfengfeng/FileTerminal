package me.zhanghai.android.files.ui.reader

/** 小说目录字号档位纯逻辑：小/中/大/特大四档映射目录行字号 sp（14/16/18/20），默认中档（Material 默认 16sp 左右口径，首次打开与旧版最接近）。纯内存映射，Title 与字数副行由调用方分别 sp 运算（副行 spOf-2）。是否持久化由调用方决定。 */
object TocFontSize {
    val LABELS = listOf("小", "中", "大", "特大")
    val SP_VALUES = listOf(14, 16, 18, 20)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun secondarySp(index: Int): Int = (spOf(index) - 2).coerceAtLeast(10)
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
