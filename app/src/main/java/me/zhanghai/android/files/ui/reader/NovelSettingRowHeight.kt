package me.zhanghai.android.files.ui.reader

/** 小说设置面板行高档位纯逻辑：紧凑/标准/宽松三档最小行高 dp（36/44/52），默认标准 44dp 与旧版设置面板行由内容自然撑高、行距 6dp 的量级接近。
 * 仅作用于设置面板各设置行的最小行高（行内字号/间距档位与文案不变）；阅读正文行距、目录行高（TocRowHeight）与书签弹窗不受本档影响。
 * 档位由调用方持久化到 reader_prefs 新可选键 setting_row_height，非法回退默认档，step 钳制不回绕。 */
object NovelSettingRowHeight {
    const val PREF_KEY = "setting_row_height"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val DP_VALUES = listOf(36, 44, 52)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = DP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = DP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
