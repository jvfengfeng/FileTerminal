package me.zhanghai.android.files.ui.player

/** 视频时间书签行字号档位纯逻辑：小/中/大三档时间主行 sp（14/16/18），默认中档 16sp 与旧版书签行时间 labelLarge 量级接近（labelLarge 默认 14sp，本档默认 16sp 略大一级但与其它阅读器书签主行同口径）；备注辅行同步 secondarySp=spOf-4（默认 12sp 与旧版 labelMedium 量级一致），保时间行大于备注行的层级。
 * 仅作用于时间书签弹窗行（时间主行 + 备注辅行，本地与保险箱视频同内存口径，seek 与导出口径不变）；选集字号（EpisodeFontSize）、顶栏字号（PlayerTopBarFontSize）、控制条时间字号（PlayerBarFontSize）与字幕字号不受本档影响。
 * 档位由调用方持久化到 player_progress 新可选键 __video_bookmark_font_size__，非法回退默认档，step 钳制不回绕。 */
object VideoBookmarkFontSize {
    const val PREF_KEY = "__video_bookmark_font_size__"
    val LABELS = listOf("书签小", "书签中", "书签大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun secondarySp(index: Int): Int = (spOf(index) - 4).coerceAtLeast(9)
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
