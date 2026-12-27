package me.zhanghai.android.files.ui.player

/** 视频控制条字号档位纯逻辑：小/中/大三档 sp（10/12/14），默认中档 12sp 与旧版控制条时间 labelMedium 量级一致。
 * 仅同步缩放控制条时间/剩余文案（含拖动预览同一文案），字幕字号（SubtitleTextSize，独立键与倍率）不受本档影响。
 * 档位由调用方持久化到 player_progress 新可选键 __player_bar_font_size__，非法回退默认档，next/step 钳制不回绕。 */
object PlayerBarFontSize {
    const val PREF_KEY = "__player_bar_font_size__"
    val LABELS = listOf("时间小", "时间中", "时间大")
    val SP_VALUES = listOf(10, 12, 14)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun next(index: Int): Int = step(index, 1)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
