package me.zhanghai.android.files.ui.reader

/** 小说底栏字号档位纯逻辑：小/中/大三档 sp（12/14/16），默认中档 14sp 与旧版底栏 labelLarge 量级一致。调用方同步缩放底栏章节进度文案、底栏上方提示/自动滚动状态小字，以及目录弹窗头预计时长文案（预计时长不在底栏、随本档同步属同口径）。
 * 档位由调用方持久化到 reader_prefs 新可选键 bar_font_size，非法回退默认档，step 钳制不回绕。 */
object NovelBarFontSize {
    const val PREF_KEY = "bar_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(12, 14, 16)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}