package me.zhanghai.android.files.library

/** 媒体库网格间距档位纯逻辑：紧凑/标准/宽松三档，横向间距 dp（6/10/14）与竖向间距 dp（10/14/18）同步映射，默认标准档横 10dp/竖 14dp 与旧版两处网格写死间距一致。
 * 仅作用于书架网格（主界面与分组详情页 LazyVerticalGrid 横竖 Arrangement 间距），弹窗行列表（ListRowHeight）与其它行内间距不受影响。
 * 档位由调用方持久化到 library_ui 新可选键 grid_spacing（全局单键，两作用域共用），非法回退默认档，step 钳制不回绕。 */
object GridSpacing {
    const val PREF_KEY = "grid_spacing"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val HORIZONTAL_VALUES_DP = listOf(6, 10, 14)
    val VERTICAL_VALUES_DP = listOf(10, 14, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_HORIZONTAL_DP: Int = HORIZONTAL_VALUES_DP[DEFAULT_INDEX]
    val DEFAULT_VERTICAL_DP: Int = VERTICAL_VALUES_DP[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun horizontalDpOf(index: Int): Int = HORIZONTAL_VALUES_DP[restoreIndex(index)]
    fun verticalDpOf(index: Int): Int = VERTICAL_VALUES_DP[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
