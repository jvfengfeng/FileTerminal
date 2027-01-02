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

    // 第567批：翻页间隔行可用门纯逻辑——与 560 双页中缝/条漫行模式门同源：间隔档位仅在自动翻页开启且非条漫
    // （mode!=2，与 shouldAdvance 的分页门同口径）时生效；关闭/条漫下两钮此前恒可点、存档却永不生效（开自动翻页后
    // 才发现间隔被先前误触改过）。此处只定可用性，禁用渲染与读屏尾缀由调用方消费，端点门（519）照常叠加。
    fun intervalRowUsable567(enabled: Boolean, mode: Int): Boolean = enabled && mode != 2

    // 第567批：间隔行模式门读屏尾缀纯逻辑（560 rowModeMismatchSuffix 同分工，避免两处文案漂移）：
    // 未开启回自动翻页未开启、条漫回仅分页模式可用；开启且分页回空不加尾缀（步进钮讲解与 519 端点尾缀照常）。
    fun intervalRowMismatchSuffix567(enabled: Boolean, mode: Int): String = when {
        intervalRowUsable567(enabled, mode) -> ""
        !enabled -> "（自动翻页未开启）"
        else -> "（仅分页模式可用）"
    }

    // 第567批：页面加载占位读屏纯逻辑——加载中状态仅为 CircularProgressIndicator（32dp 小圈居中），
    // 此前无 contentDescription/语义，读屏聚焦该页不知在加载预计页、也无加载完成播报钩子；此口径回「第 N 页加载中」
    // （N 为一基页码，与页图 contentDescription「第 N 页」同源、一基钳 1 起），调用方给占位圈补同源讲解，预加载本身静默不变。
    fun loadingContentDescription567(pageIndex: Int): String =
        "第 " + (pageIndex.coerceAtLeast(0) + 1) + " 页加载中"

    // Batch 321: spread-aware auto-advance for dual-page mode. shouldAdvance works
    // in page indices; in dual-page the pager advances by spread, so on the last
    // spread (whose first page is before total-1) auto-page must stop instead of
    // trying to scroll past the end. Callers pass the current spread and count.
    fun shouldAdvanceSpread(enabled: Boolean, mode: Int, currentSpread: Int, spreadCount: Int, paused: Boolean): Boolean =
        enabled && mode != 2 && !paused && spreadCount > 0 && currentSpread in 0 until spreadCount - 1
}
