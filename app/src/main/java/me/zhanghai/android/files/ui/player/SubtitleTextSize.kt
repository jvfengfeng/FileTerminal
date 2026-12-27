package me.zhanghai.android.files.ui.player

/** 视频字幕字号档位纯逻辑：小 / 中 / 大 / 特大四档倍率，默认中档（保持旧版默认字幕大小）。
 *  倍率经 SubtitleView.setFractionalTextSize 应用（相对 Media3 默认 fractional 0.0533，见 DEFAULT_FRACTION）；
 *  与倍速/循环同存 player_progress 的 __subtitle_text_size__ 键（可选新键），非法存量回退中档。
 *  本地与保险箱视频共用同一档位记忆与应用口径。 */
object SubtitleTextSize {
    const val PREF_KEY = "__subtitle_text_size__"

    const val INDEX_SMALL = 0
    const val INDEX_MEDIUM = 1
    const val INDEX_LARGE = 2
    const val INDEX_EXTRA_LARGE = 3

    val LABELS = listOf("字幕小", "字幕中", "字幕大", "字幕特大")
    /** 相对默认倍率：小 0.8 / 中 1.0 / 大 1.25 / 特大 1.5。 */
    val SCALES = listOf(0.8f, 1.0f, 1.25f, 1.5f)
    /** Media3 SubtitleView 默认 fractional text size（getTextSizeFraction 的初始值 0.0533）。 */
    const val DEFAULT_FRACTION = 0.0533f

    const val DEFAULT_INDEX = INDEX_MEDIUM

    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX

    fun scaleOf(index: Int): Float = SCALES[restoreIndex(index)]

    /** 应用到 SubtitleView 的 fractional 字号：默认倍率 × 档位倍率。 */
    fun fractionOf(index: Int): Float = DEFAULT_FRACTION * scaleOf(index)

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)

    fun next(index: Int): Int = step(index, 1)

    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
