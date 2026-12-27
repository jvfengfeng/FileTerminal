package me.zhanghai.android.files.library

/** 媒体库列表行间间距档位纯逻辑：紧凑/标准/宽松三档 dp（0/4/8），默认标准档 4dp。
 * 仅作用于弹窗候选列表行间距（添加到媒体库/添加到分组对话框行后 Spacer 高度），行高（ListRowHeight 固定行高）与网格间距（GridSpacing）不受本档影响；
 * 首行后每行追加本片段，末行不追加避免滚动区底部多余空白。
 * 档位由调用方持久化到 library_ui 新可选键 list_spacing（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object ListSpacing {
    const val PREF_KEY = "list_spacing"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val DP_VALUES = listOf(0, 4, 8)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = DP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = DP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
