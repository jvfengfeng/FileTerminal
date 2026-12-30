package me.zhanghai.android.files.ui.reader

/** 漫画自动翻页纯逻辑：开关缺键默认关（不改变旧版手动翻页行为）；间隔档位 3/5/8/12/20 秒，默认 5 秒。
 *  仅分页模式（单页/双页）生效，条漫模式不自动翻；到末页自动停，手动翻页后计时重置。
 *  档位由调用方持久化到 manga_prefs 的 auto_page_enabled / auto_page_interval_index 键。 */
object MangaAutoPage {
    const val PREF_KEY_ENABLED = "auto_page_enabled"
    const val PREF_KEY_INTERVAL = "auto_page_interval_index"
    val INTERVALS_SEC = listOf(3, 5, 8, 12, 20)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SEC: Int = INTERVALS_SEC[DEFAULT_INDEX]

    fun restoreEnabled(hasValue: Boolean, stored: Boolean): Boolean = hasValue && stored

    fun nextEnabled(enabled: Boolean): Boolean = !enabled

    fun enabledLabel(enabled: Boolean): String = if (enabled) "自动翻页开" else "自动翻页关"

    fun restoreIndex(raw: Int): Int = if (raw in INTERVALS_SEC.indices) raw else DEFAULT_INDEX

    fun secondsOf(index: Int): Int = INTERVALS_SEC[restoreIndex(index)]

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(INTERVALS_SEC.indices)

    fun label(index: Int): String = "${secondsOf(index)}秒"

    /** 是否应自动推进一页：开关开、分页模式（mode!=2）、非最后一页、未暂停（打开设置/弹窗时暂停）。
     *  到末页返回 false 自动停；条漫恒 false。计时重置由调用方在 currentPage 变化时重启 LaunchedEffect 实现。 */
    fun shouldAdvance(enabled: Boolean, mode: Int, currentPage: Int, totalPages: Int, paused: Boolean): Boolean =
        enabled && mode != 2 && !paused && totalPages > 0 && currentPage in 0 until totalPages - 1

    // Batch 321: spread-aware auto-advance for dual-page mode. shouldAdvance works
    // in page indices; in dual-page the pager advances by spread, so on the last
    // spread (whose first page is before total-1) auto-page must stop instead of
    // trying to scroll past the end. Callers pass the current spread and count.
    fun shouldAdvanceSpread(enabled: Boolean, mode: Int, currentSpread: Int, spreadCount: Int, paused: Boolean): Boolean =
        enabled && mode != 2 && !paused && spreadCount > 0 && currentSpread in 0 until spreadCount - 1
}
