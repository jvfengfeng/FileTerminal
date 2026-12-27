package me.zhanghai.android.files.ui.reader

/** PDF 书签行字号档位纯逻辑：小/中/大三档主行 sp（14/16/18），默认中档 16sp 与旧版书签行加粗页码默认正文量级一致；辅行同步 secondarySp=spOf-5（默认 11sp 与旧版 labelSmall 量级一致），保主行大于辅行的层级。
 * 仅作用于书签弹窗行（页码主行 + 备注/添加时间辅行，本地与保险箱 PDF 同适用且不改变页码口径）；大纲字号（PdfOutlineFontSize 已独立作用于大纲与本行原口径，本批后书签行改读本档）、顶栏字号（PdfTopBarFontSize）与正文不受本档影响。
 * 档位由调用方持久化到 pdf_prefs 新可选键 bookmark_font_size，非法回退默认档，step 钳制不回绕。 */
object PdfBookmarkFontSize {
    const val PREF_KEY = "bookmark_font_size"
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
