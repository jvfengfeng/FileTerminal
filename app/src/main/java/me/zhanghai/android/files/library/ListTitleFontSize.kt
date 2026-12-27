package me.zhanghai.android.files.library

/** 媒体库列表标题字号档位纯逻辑：小/中/大三档 sp（14/16/18），默认中档 16sp 与旧版弹窗行标题默认正文量级一致。
 * 仅作用于弹窗候选列表行标题（添加到媒体库/添加到分组对话框行标题），行内副标题、书架网格卡片标题（GridTitleFontSize）与列表行数（ListTitleLines）不受本档影响，两档独立。
 * 档位由调用方持久化到 library_ui 新可选键 list_title_font_size（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object ListTitleFontSize {
    const val PREF_KEY = "list_title_font_size"
    val LABELS = listOf("标题小", "标题中", "标题大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
