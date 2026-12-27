package me.zhanghai.android.files.ui.reader

/** 漫画目录行高档位纯逻辑：紧凑/标准/宽松三档最小行高 dp（44/52/60），默认标准 52dp，与其余书签行高同口径。
 * 核查：漫画无独立章节目录列表（当前页码跳转靠页码跳转弹窗输入框与底部滑条共用同一页码；本档作用于跳转弹窗内输入行与提示行之外的整行最小行高（输入框行），不改变页码口径）；书签字号（MangaBookmarkFontSize）、书签行高（MangaBookmarkRowHeight）与设置面板行高（MangaSettingRowHeight）不受本档影响。
 * 档位由调用方持久化到 manga_prefs 新可选键 toc_row_height，非法回退默认档，step 钳制不回绕。 */
object MangaTocRowHeight {
    const val PREF_KEY = "toc_row_height"
    val LABELS = listOf("紧凑", "标准", "宽松")
    val DP_VALUES = listOf(44, 52, 60)
    const val DEFAULT_INDEX = 1
    val DEFAULT_DP: Int = DP_VALUES[DEFAULT_INDEX]
    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX
    fun dpOf(index: Int): Int = DP_VALUES[restoreIndex(index)]
    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(LABELS.indices)
    fun label(index: Int): String = LABELS[restoreIndex(index)]
}
