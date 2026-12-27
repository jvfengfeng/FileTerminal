package me.zhanghai.android.files.library

/** 媒体库列表标题行数档位纯逻辑：一/两行两档（1/2 行），默认一行与旧版弹窗列表行标题固定 maxLines=1 一致。
 * 仅作用于弹窗候选列表行标题（添加到媒体库/添加到分组对话框行标题），书架网格卡片标题（GridTitleLines）不受本档影响，两档独立。
 * 档位由调用方持久化到 library_ui 新可选键 list_title_lines（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object ListTitleLines {
    const val PREF_KEY = "list_title_lines"
    val LABELS = listOf("1行", "2行")
    val LINE_VALUES = listOf(1, 2)
    const val DEFAULT_INDEX = 0
    val DEFAULT_LINES: Int = LINE_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun linesOf(index: Int): Int = LINE_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
