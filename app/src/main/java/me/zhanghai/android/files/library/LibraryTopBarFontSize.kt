package me.zhanghai.android.files.library

/** 媒体库顶栏标题字号档位纯逻辑：小/中/大三档 sp（20/22/24），默认中档 22sp 与旧版 CenterAlignedTopAppBar 默认 titleLarge（22sp）一致。
 * 仅作用于媒体库根 Scaffold 顶栏标题（媒体库/保险箱媒体库，本地与保险箱作用域共用）；分组详情页头、媒体库统计总览标题、类型 Tab 与卡片标题不受本档影响。
 * 档位由调用方持久化到 library_ui 新可选键 library_top_bar_font_size（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object LibraryTopBarFontSize {
    const val PREF_KEY = "library_top_bar_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(20, 22, 24)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
