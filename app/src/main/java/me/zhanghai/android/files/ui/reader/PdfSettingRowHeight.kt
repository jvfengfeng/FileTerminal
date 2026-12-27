package me.zhanghai.android.files.ui.reader

/** PDF 设置区行高档位纯逻辑：紧凑/标准/宽松三档最小行高 dp（36/44/52），默认标准 44dp 与旧版设置区行由内容自然撑高、按钮行约 48dp 的量级接近。
 * 仅作用于设置弹窗内各设置行（每页单独适应/滚动方向/页间距等行）的最小行高（行内按钮与文案不变）；页面适应选项行、正文、顶栏/页码栏与大纲/书签弹窗不受本档影响。
 * 档位由调用方持久化到 pdf_prefs 新可选键 setting_row_height，非法回退默认档，step 钳制不回绕。 */
object PdfSettingRowHeight {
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
