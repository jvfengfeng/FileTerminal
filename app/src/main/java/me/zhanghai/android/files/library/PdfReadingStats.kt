package me.zhanghai.android.files.library

import kotlin.math.ceil
import kotlin.math.roundToLong

/** PDF 阅读统计纯逻辑（第 77 批）：用既有累计阅读时长 spentMs 与页码进度推导实测页速与预计读完，不新计时、不改手动档 PdfReadingTime。
 *  页速口径：已翻页数 = 钳后 currentPage+1（当前页已翻到、计入样本，与「current+1 / total」显示一致）；
 *  平均秒/页 = spentMs/1000 / 已翻页数，钳制 [1, 600]；无样本（spentMs<=0 或 total<=0）不可估算剩余、页速为空。
 *  剩余页数 = totalPages - currentPage - 1（当前页正在读，与 PdfReadingTime 口径一致）钳 >=0；
 *  已读完（剩余 0 且 total>0）预计剩余 0；total<=0 不可估算、页速/剩余均为空。estimatedMinutes 为剩余秒/60 四舍五入（手动档同为分钟口径拼装）。 */
object PdfReadingStats {
    const val MIN_SEC_PER_PAGE: Double = 1.0
    const val MAX_SEC_PER_PAGE: Double = 600.0

    fun clampSpentMs(spentMs: Long): Long = spentMs.coerceAtLeast(0L)

    fun clampTotal(totalPages: Int): Int = totalPages.coerceAtLeast(0)

    /** 已翻页数（页速样本页数）：钳后 currentPage+1；total<=0 时为 0。 */
    fun readPagesOf(currentPage: Int, totalPages: Int): Int {
        val total = clampTotal(totalPages)
        if (total <= 0) return 0
        return currentPage.coerceIn(0, total - 1) + 1
    }

    /** 剩余页数：total - clampedCurrent - 1；total<=0 为 0。 */
    fun remainingPages(currentPage: Int, totalPages: Int): Int {
        val total = clampTotal(totalPages)
        if (total <= 0) return 0
        val cur = currentPage.coerceIn(0, total - 1)
        return (total - cur - 1).coerceAtLeast(0)
    }

    fun isFinished(currentPage: Int, totalPages: Int): Boolean {
        val total = clampTotal(totalPages)
        if (total <= 0) return false
        return remainingPages(currentPage, total) <= 0
    }

    /** 平均页速（秒/页）：无样本 null；样本页数 = 已翻页数 readPagesOf。 */
    fun secPerPageOf(spentMs: Long, currentPage: Int, totalPages: Int): Double? {
        val spent = clampSpentMs(spentMs)
        val read = readPagesOf(currentPage, totalPages).toLong()
        if (spent <= 0L || read <= 0L) return null
        val raw = spent.toDouble() / 1000.0 / read.toDouble()
        return raw.coerceIn(MIN_SEC_PER_PAGE, MAX_SEC_PER_PAGE)
    }

    /** 预计剩余秒数：无样本 null；已读完 0；total<=0 null。 */
    fun remainingSecondsOf(spentMs: Long, currentPage: Int, totalPages: Int): Long? {
        val total = clampTotal(totalPages)
        if (total <= 0) return null
        if (isFinished(currentPage, total)) return 0L
        val sec = secPerPageOf(spentMs, currentPage, total) ?: return null
        val rem = remainingPages(currentPage, total)
        if (rem <= 0) return 0L
        return ceil(rem.toDouble() * sec).toLong().coerceAtLeast(0L)
    }

    /** 预计剩余分钟数：无剩余秒数 null；否则剩余秒/60 四舍五入（与手动档剩余分钟同为整数分钟显示口径）。 */
    fun remainingMinutesOf(spentMs: Long, currentPage: Int, totalPages: Int): Long? {
        val sec = remainingSecondsOf(spentMs, currentPage, totalPages) ?: return null
        return (sec.toDouble() / 60.0).roundToLong().coerceAtLeast(0L)
    }

    data class Stats(
        val spentMs: Long,
        val currentPage: Int,
        val totalPages: Int,
        val remainingPages: Int,
        val secPerPage: Double?,
        val remainingSeconds: Long?,
        val remainingMinutes: Long?,
        val finished: Boolean
    )

    fun statsOf(spentMs: Long, currentPage: Int, totalPages: Int): Stats {
        val total = clampTotal(totalPages)
        val cur = if (total > 0) currentPage.coerceIn(0, total - 1) else 0
        return Stats(
            spentMs = clampSpentMs(spentMs),
            currentPage = cur,
            totalPages = total,
            remainingPages = remainingPages(cur, total),
            secPerPage = secPerPageOf(spentMs, cur, total),
            remainingSeconds = remainingSecondsOf(spentMs, cur, total),
            remainingMinutes = remainingMinutesOf(spentMs, cur, total),
            finished = isFinished(cur, total)
        )
    }

    /** 已读时长文案：0 空串（仅 >0 显示，与漫画卡口径对齐）。 */
    fun spentLine(spentMs: Long): String = if (clampSpentMs(spentMs) <= 0L) "" else MediaLibraryQuery.formatSpent(clampSpentMs(spentMs))

    /** 页速文案：无样本空串；有样本「平均约 X 秒/页」（向上取整）。 */
    fun speedLine(secPerPage: Double?): String {
        if (secPerPage == null) return ""
        val s = ceil(secPerPage).toLong().coerceAtLeast(1L)
        return "平均约 " + s + " 秒/页"
    }

    // 第237批：顶栏专用口径——页码行在显时已显示手动档估算的剩余时间，本行省略预计剩余只留已读时长与平均页速，避免顶栏两处剩余分钟打架；页码行关时补回
    fun topSummaryLine(stats: Stats, hasPageLabelLine: Boolean): String {
        if (stats.totalPages <= 0) return ""
        if (stats.finished) {
            val spent = spentLine(stats.spentMs)
            return if (spent.isNotEmpty()) "已读完 · 累计 " + spent else "已读完"
        }
        val sec = stats.secPerPage ?: return ""
        val mins = stats.remainingMinutes ?: return ""
        val spent = spentLine(stats.spentMs)
        val parts = ArrayList<String>()
        if (spent.isNotEmpty()) parts.add("已读 " + spent)
        parts.add(speedLine(sec))
        if (!hasPageLabelLine) parts.add("预计剩余 " + ReadingTimeEstimate.formatMinutes(mins))
        return parts.joinToString(" · ")
    }

    /** 一行汇总：total<=0 空串；已读完优先「已读完」；无样本空串；否则已读时长 + 页速 + 预计剩余（分钟，ReadingTimeEstimate 口径）。 */
    fun summaryLine(stats: Stats): String {
        if (stats.totalPages <= 0) return ""
        if (stats.finished) {
            val spent = spentLine(stats.spentMs)
            return if (spent.isNotEmpty()) "已读完 · 累计 " + spent else "已读完"
        }
        val sec = stats.secPerPage ?: return ""
        val mins = stats.remainingMinutes ?: return ""
        val spent = spentLine(stats.spentMs)
        val parts = ArrayList<String>()
        if (spent.isNotEmpty()) parts.add("已读 " + spent)
        parts.add(speedLine(sec))
        parts.add("预计剩余 " + ReadingTimeEstimate.formatMinutes(mins))
        return parts.joinToString(" · ")
    }
}
