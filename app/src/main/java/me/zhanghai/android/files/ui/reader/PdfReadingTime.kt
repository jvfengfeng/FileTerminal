package me.zhanghai.android.files.ui.reader

import kotlin.math.ceil

/** PDF 预计阅读时长纯逻辑：按每页阅读秒数档位估算剩余时长，口径与漫画预计时长（MangaReadingTime）一致但独立实现、独立键。
 *  PDF 文字页信息量大，档位 15/30/45/60 秒每页，默认 30 秒；非法档位回退默认档，step 钳制不回绕。
 *  剩余页数口径：totalPages - currentPage - 1（当前页已读，不计在内）；页数/进度越界一律钳制。
 *  分钟数向上取整（ceil）且 ≥0；无剩余页时为 0 分钟。文案与漫画/小说侧同口径（约 X 分钟 / 约 H 小时 Y 分钟）。
 *  档位由调用方持久化到 pdf_prefs 的 reading_time_index 键（新可选键，旧数据回退默认档）；
 *  仅内存计算，不影响渲染、页码与进度存档。 */
object PdfReadingTime {
    const val PREF_KEY = "reading_time_index"
    val VALUES_SEC_PER_PAGE = listOf(15, 30, 45, 60)
    const val DEFAULT_INDEX = 1
    val DEFAULT_SEC_PER_PAGE: Int = VALUES_SEC_PER_PAGE[DEFAULT_INDEX]

    fun restoreIndex(raw: Int): Int = if (raw in VALUES_SEC_PER_PAGE.indices) raw else DEFAULT_INDEX

    fun secondsPerPageOf(index: Int): Int = VALUES_SEC_PER_PAGE[restoreIndex(index)]

    fun label(index: Int): String = secondsPerPageOf(index).toString() + " 秒/页"

    fun step(index: Int, delta: Int): Int = (restoreIndex(index) + delta).coerceIn(VALUES_SEC_PER_PAGE.indices)

    /** 剩余页数：total - current - 1；current 钳到 0..total-1，total<=0 时为 0。 */
    fun remainingPages(currentPage: Int, totalPages: Int): Int {
        if (totalPages <= 0) return 0
        val cur = currentPage.coerceIn(0, totalPages - 1)
        return (totalPages - cur - 1).coerceAtLeast(0)
    }

    /** 剩余分钟数：剩余页数 × 每页秒数 / 60，向上取整；每页秒数钳 ≥1。 */
    fun remainingMinutes(currentPage: Int, totalPages: Int, secondsPerPage: Int = DEFAULT_SEC_PER_PAGE): Long {
        val pages = remainingPages(currentPage, totalPages).toLong()
        val sec = secondsPerPage.coerceAtLeast(1).toLong()
        if (pages == 0L) return 0L
        return ceil(pages.toDouble() * sec.toDouble() / 60.0).toLong().coerceAtLeast(0L)
    }

    /** 文案：与全书预计同口径（<60「剩余约 X 分钟」；≥60「剩余约 H 小时 [Y 分钟]」）；无页数（total<=0）返回空串不显示。 */
    fun remainingLine(currentPage: Int, totalPages: Int, secondsPerPage: Int = DEFAULT_SEC_PER_PAGE): String {
        if (totalPages <= 0) return ""
        val m = remainingMinutes(currentPage, totalPages, secondsPerPage)
        return if (m < 60L) "剩余约 " + m + " 分钟" else if (m % 60L == 0L) "剩余约 " + (m / 60L) + " 小时" else "剩余约 " + (m / 60L) + " 小时 " + (m % 60L) + " 分钟"
    }
}
