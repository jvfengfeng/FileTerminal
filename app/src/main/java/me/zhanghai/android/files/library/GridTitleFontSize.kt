package me.zhanghai.android.files.library

/** 媒体库网格标题字号档位纯逻辑：小/中/大三档 sp（14/16/18），默认中档 16sp 与旧版 CardTitle bodyMedium 量级一致，行高同步 sp+2（默认 18sp 与旧版一致）。
 * 仅作用于书架网格卡片标题（CardTitle），弹窗行列表标题（ListTitleLines 行数独立口径）、卡片摘要/角标等其它文案不受影响。
 * 档位由调用方持久化到 library_ui 新可选键 grid_title_font_size（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object GridTitleFontSize {
    const val PREF_KEY = "grid_title_font_size"
    val LABELS = listOf("标题小", "标题中", "标题大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun lineHeightSpOf(index: Int): Int = spOf(index) + 2
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
