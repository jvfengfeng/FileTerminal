package me.zhanghai.android.files.library

/** 媒体库网格标题行数档位纯逻辑：一/两/三行三档（1/2/3 行），默认两行与旧版 CardTitle 固定 maxLines=2 一致。
 * 仅作用于书架网格卡片标题（CardTitle），弹窗行列表等其它标题渲染不受影响。
 * 档位由调用方持久化到 library_ui 新可选键 grid_title_lines（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object GridTitleLines {
    const val PREF_KEY = "grid_title_lines"
    val LABELS = listOf("1行", "2行", "3行")
    val LINE_VALUES = listOf(1, 2, 3)
    const val DEFAULT_INDEX = 1
    val DEFAULT_LINES: Int = LINE_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun linesOf(index: Int): Int = LINE_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
