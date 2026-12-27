package me.zhanghai.android.files.library

/** 媒体库副行字号档位纯逻辑：小/中/大三档 sp（9/11/13），默认中档 11sp 与旧版卡片/列表副行 labelSmall 量级一致。
 * 仅作用于书架卡片副行（进度/类型/备注摘要/大小/最近打开/评分/标签/进度百分比等 labelSmall 文案）与弹窗列表行副标题；卡片标题字号（GridTitleFontSize/ListTitleFontSize）、统计行与对话框内错误/计数小字不受本档影响。
 * 档位由调用方持久化到 library_ui 新可选键 subtitle_font_size（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object SubtitleFontSize {
    const val PREF_KEY = "subtitle_font_size"
    val LABELS = listOf("副行小", "副行中", "副行大")
    val SP_VALUES = listOf(9, 11, 13)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
