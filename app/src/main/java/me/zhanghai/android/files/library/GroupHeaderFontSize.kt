package me.zhanghai.android.files.library

/** 媒体库分组头字号档位纯逻辑：小/中/大三档 sp（14/16/18），默认中档 16sp 与旧版分组详情页头行 titleMedium 量级一致。
 * 仅作用于分组详情页顶行标题（分组名 + 计数，titleMedium 单行省略）；总览页 SectionTitle 分组段标、卡片标题字号（GridTitleFontSize）与副行字号不受本档影响。
 * 档位由调用方持久化到 library_ui 新可选键 group_header_font_size（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object GroupHeaderFontSize {
    const val PREF_KEY = "group_header_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
