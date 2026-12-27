package me.zhanghai.android.files.ui.reader

/** 漫画书签行高档位纯逻辑：紧凑/标准/宽松三档最小行高 dp（44/52/60），默认标准 52dp 与旧版书签行内容（页码主行加两行辅行）自然撑高约 48dp 的量级接近。
 * 仅作用于书签弹窗行最小行高（本地与保险箱漫画同适用，不改变页码口径）；书签字号（MangaBookmarkFontSize）、设置面板行高（MangaSettingRowHeight）与正文不受本档影响；与设置行高数值不同档（书签行含多行辅行需更高基线）。
 * 档位由调用方持久化到 manga_prefs 新可选键 bookmark_row_height，非法回退默认档，step 钳制不回绕。 */
object MangaBookmarkRowHeight {
    const val PREF_KEY = "bookmark_row_height"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val DP_VALUES = listOf(44, 52, 60)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = DP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = DP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
