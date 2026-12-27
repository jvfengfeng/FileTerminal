package me.zhanghai.android.files.ui.reader

/** 小说目录行高档位纯逻辑：紧凑/标准/宽松三档行最小高度 dp（40/44/52），默认标准档 44dp 与旧版目录行竖直内边距 12dp+12dp 加正文行高量级一致。
 * 仅作用于目录弹窗章节行最小高度（heightIn(min)），目录字号（TocFontSize）与正文行高不受影响；同行有字数副行时按内容自然增高。
 * 档位由调用方持久化到 reader_prefs 新可选键 toc_row_height，非法回退默认档，step 钳制不回绕。 */
object TocRowHeight {
    const val PREF_KEY = "toc_row_height"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val DP_VALUES = listOf(40, 44, 52)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = DP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = DP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
