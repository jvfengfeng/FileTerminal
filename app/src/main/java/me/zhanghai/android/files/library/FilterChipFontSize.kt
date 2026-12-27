package me.zhanghai.android.files.library

/** 媒体库筛选芯片字号档位纯逻辑：小/中/大三档 sp（10/12/14），默认中档 12sp 与旧版筛选栏状态与开关芯片 labelMedium 量级一致。
 * 仅作用于筛选栏非标签芯片文案（状态筛选芯片只看 4 星以上/收藏置顶）；标签芯片字号（TagChipFontSize）与排序/密度按钮不受本档影响，本档与标签芯片独立可调。
 * 档位由调用方持久化到 library_ui 新可选键 filter_chip_font_size（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object FilterChipFontSize {
    const val PREF_KEY = "filter_chip_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(10, 12, 14)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
