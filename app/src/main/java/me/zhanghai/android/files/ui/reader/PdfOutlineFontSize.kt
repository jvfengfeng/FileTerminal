package me.zhanghai.android.files.ui.reader

/** PDF 大纲行字号档位纯逻辑：小/中/大三档标题 sp（14/16/18），默认中档 16sp 与旧版大纲行加粗标题默认正文量级一致；辅行同步 sp-5（默认 11sp 与旧版 labelSmall 量级一致），保标题大于辅行的层级。
 * 仅作用于大纲/目录弹窗行（章节标题 + 页码辅行）与书签弹窗行（页码主行 + 备注/时间辅行，共用同一行渲染口径，本地与保险箱 PDF 同适用且不改变文件名/页码口径）；顶栏字号（PdfTopBarFontSize）、页码字号与正文/设置面板不受本档影响。
 * 档位由调用方持久化到 pdf_prefs 新可选键 outline_font_size，非法回退默认档，step 钳制不回绕。 */
object PdfOutlineFontSize {
    const val PREF_KEY = "outline_font_size"
    val LABELS = listOf("小", "中", "大")
    val SP_VALUES = listOf(14, 16, 18)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SP: Int = SP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun spOf(index: Int): Int = SP_VALUES[restoreIndex(index)]
    fun secondarySp(index: Int): Int = (spOf(index) - 5).coerceAtLeast(9)
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
