package me.zhanghai.android.files.library

/** 媒体库列表行高档位纯逻辑：紧凑/标准/宽松三档行高 dp（56/72/88）与小封面尺寸 dp（36/44/52）同步映射，默认标准档 72dp/44dp。
 * 核查结论：媒体库主界面无独立列表模式，仅二到四列书架网格；本档仅作用于弹窗内行列表（添加到媒体库/添加到分组的候选行：行高与左侧小封面），网格不受影响。
 * 档位由调用方持久化到 library_ui 新可选键 list_row_height（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object ListRowHeight {
    const val PREF_KEY = "list_row_height"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val ROW_VALUES_DP = listOf(56, 72, 88)
    val COVER_VALUES_DP = listOf(36, 44, 52)
    const val DEFAULT_INDEX = 1
    val DEFAULT_ROW_DP: Int = ROW_VALUES_DP[DEFAULT_INDEX]
    val DEFAULT_COVER_DP: Int = COVER_VALUES_DP[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun rowDpOf(index: Int): Int = ROW_VALUES_DP[restoreIndex(index)]
    fun coverDpOf(index: Int): Int = COVER_VALUES_DP[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}