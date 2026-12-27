package me.zhanghai.android.files.ui.player

/** 视频书签行高档位纯逻辑：紧凑/标准/宽松三档最小行高 dp（44/52/60），默认标准 52dp 与其余阅读器书签行高同口径；
 * 旧版视频书签行仅时间主行加可选备注辅行、自然撑高约 36dp，标准档 52dp 为含双行按钮的最小行高下限（行内容居中，不改变时间/备注口径）。
 * 仅作用于时间书签弹窗行最小行高；书签字号（VideoBookmarkFontSize）、选集行（EpisodeFontSize）与控制条行高（PlayerSettingRowHeight）不受本档影响。
 * 档位由调用方持久化到 player_progress 新可选键 __video_bookmark_row_height__，非法回退默认档，step 钳制不回绕。 */
object VideoBookmarkRowHeight {
    const val PREF_KEY = "__video_bookmark_row_height__"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val DP_VALUES = listOf(44, 52, 60)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = DP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = DP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
