package me.zhanghai.android.files.library

/** 媒体库搜索框字号档位纯逻辑：小/中/大三档 sp（14/16/18），默认中档 16sp 与旧版 OutlinedTextField 默认正文量级一致。
 * 仅作用于筛选栏顶部搜索输入框（输入文字与搜索标题…占位符，本地与保险箱作用域共用）；分组详情页搜索框、弹窗内搜索/编辑输入框、筛选与标签芯片字号不受本档影响。
 * 档位由调用方持久化到 library_ui 新可选键 library_search_font_size（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object LibrarySearchFontSize {
    const val PREF_KEY = "library_search_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
