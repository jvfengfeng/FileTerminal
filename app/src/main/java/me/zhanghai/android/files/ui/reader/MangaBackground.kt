package me.zhanghai.android.files.ui.reader

/** 漫画阅读器背景色档位纯逻辑：黑 / 深灰 / 白三档，默认黑（保持旧版黑底行为）。
 *  颜色值以 ARGB Long 表示（0xAARRGGBB），调用方转 Compose Color；档位由调用方持久化到 manga_prefs 的 background 键，非法存量回退默认黑。 */
object MangaBackground {
    const val PREF_KEY = "background"

    const val INDEX_BLACK = 0
    const val INDEX_DARK_GRAY = 1
    const val INDEX_WHITE = 2

    val LABELS = listOf("黑", "深灰", "白")
    val COLORS_ARGB = listOf(0xFF000000L, 0xFF222222L, 0xFFFFFFFFL)

    const val DEFAULT_INDEX = INDEX_BLACK

    fun restoreIndex(raw: Int): Int = if (raw in LABELS.indices) raw else DEFAULT_INDEX

    fun next(index: Int): Int = (restoreIndex(index) + 1) % LABELS.size

    fun label(index: Int): String = LABELS[restoreIndex(index)]

    fun colorArgb(index: Int): Long = COLORS_ARGB[restoreIndex(index)]

    /** 白底时设置面板/顶底栏文字需可读：其余档位保持原白字黑栏口径。 */
    fun isLight(index: Int): Boolean = restoreIndex(index) == INDEX_WHITE
}
