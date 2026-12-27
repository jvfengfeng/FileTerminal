package me.zhanghai.android.files.ui.reader

/** 漫画设置面板行高档位纯逻辑：紧凑/标准/宽松三档最小行高 dp（36/44/52），默认标准 44dp 与旧版 SettingRow 由内容自然撑高、行距约 2dp 的量级接近。
 * 仅作用于设置面板 SettingRow 的最小行高（行内按钮与文案不变）；阅读正文、顶底栏与书签弹窗不受本档影响。
 * 档位由调用方持久化到 manga_prefs 新可选键 setting_row_height，非法回退默认档，step 钳制不回绕。 */
object MangaSettingRowHeight {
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
