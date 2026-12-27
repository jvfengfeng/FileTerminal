package me.zhanghai.android.files.ui.player

/** 视频选集行字号档位纯逻辑：小/中/大三档 sp（12/14/16），默认中档 14sp 与旧版弹窗行正文量级一致。
 * 仅作用于选集弹窗内集名行文案（点击顶栏集数计数打开的选集列表，当前集标记与切换口径不变）；顶栏标题字号（PlayerTopBarFontSize）、控制条时间字号（PlayerBarFontSize 与独立键）与字幕字号不受本档影响。
 * 档位由调用方持久化到 player_progress 新可选键 __episode_font_size__，非法回退默认档，step/next 钳制不回绕。 */
object EpisodeFontSize {
    const val PREF_KEY = "__episode_font_size__"
    val LABELS = listOf("选集小", "选集中", "选集大")
    val SP_VALUES = listOf(12, 14, 16)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun next(index: Int): Int = step(index, 1)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
