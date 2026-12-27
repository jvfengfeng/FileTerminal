package me.zhanghai.android.files.library

/** 媒体库导航字号档位纯逻辑：小/中/大三档 sp（12/14/16），默认中档 14sp 与旧版顶部 TabRow（Material Tab 默认 labelLarge 14sp）一致。
 * 核查：媒体库无底部导航栏，导航入口为根界面顶部 TabRow 类型标签页（LIB_TYPES 各文案），本档即作用于该处（本地与保险箱作用域共用）；顶栏标题（LibraryTopBarFontSize）、统计总览与卡片标题不受本档影响。
 * 档位由调用方持久化到 library_ui 新可选键 bottom_nav_font_size（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object BottomNavFontSize {
    const val PREF_KEY = "bottom_nav_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(12, 14, 16)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
