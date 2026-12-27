package me.zhanghai.android.files.ui.player

/** 视频顶栏标题字号档位纯逻辑：小/中/大三档 sp（14/16/18），默认中档 16sp 与旧版顶栏标题 titleMedium 量级一致。
 * 仅同步缩放顶栏当前视频名文案（点击标题循环切档，与控制条时间字号同控制条条式入口口径）；控制条时间字号（PlayerBarFontSize 独立键）与字幕字号不受本档影响。
 * 档位由调用方持久化到 player_progress 新可选键 __player_top_bar_font_size__，非法回退默认档，next/step 钳制不回绕。 */
object PlayerTopBarFontSize {
    const val PREF_KEY = "__player_top_bar_font_size__"
    val LABELS = listOf("标题小", "标题中", "标题大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun next(index: Int): Int = step(index, 1)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
