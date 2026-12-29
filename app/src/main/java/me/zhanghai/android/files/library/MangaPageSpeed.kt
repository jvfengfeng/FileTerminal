package me.zhanghai.android.files.library

import kotlin.math.ceil
import kotlin.math.roundToLong

/** 漫画阅读速度统计纯逻辑（第 74 批）：用既有累计阅读时长 spentMs 与页码进度推导平均页速与预计剩余，不新计时。
 *  页速口径：已读页数 = 进度 value（漫画当前页 0 基，读到第 N 页即已读 N 页；与 MediaEntry.percent 的 value/total 口径对齐），
 *  平均秒/页 = spentMs/1000 / 已读页数，钳制到 [MIN_SEC_PER_PAGE, MAX_SEC_PER_PAGE]（防首读/挂机极值）；
 *  无样本（已读 0 页或 spentMs<=0）时不可估算剩余、页速返回空（调用方不显示或回退手动档，但本对象不掺手动档）。
 *  剩余页数 = total - value 钳 >=0；已读完（剩余 0）预计剩余 0；total<=0 不可估算剩余。 */
object MangaPageSpeed {
    const val MIN_SEC_PER_PAGE: Double = 1.0
    const val MAX_SEC_PER_PAGE: Double = 600.0

    fun clampSpentMs(spentMs: Long): Long = spentMs.coerceAtLeast(0L)

    fun clampTotal(totalPages: Long): Long = totalPages.coerceAtLeast(0L)

    fun clampReadPages(readPages: Long, totalPages: Long): Long {
        val total = clampTotal(totalPages)
        return readPages.coerceIn(0L, if (total > 0L) total else Long.MAX_VALUE)
    }

    fun isFinished(readPages: Long, totalPages: Long): Boolean {
        val total = clampTotal(totalPages)
        if (total <= 0L) return false
        return clampReadPages(readPages, total) >= total
    }

    fun remainingPages(readPages: Long, totalPages: Long): Long {
        val total = clampTotal(totalPages)
        if (total <= 0L) return 0L
        return (total - clampReadPages(readPages, total)).coerceAtLeast(0L)
    }

    /** 平均页速（秒/页）：无样本返回 null；有样本按 spentMs/已读页数计算并钳制。 */
    fun secPerPageOf(spentMs: Long, readPages: Long, totalPages: Long): Double? {
        val spent = clampSpentMs(spentMs)
        val read = clampReadPages(readPages, totalPages)
        if (spent <= 0L || read <= 0L) return null
        val raw = spent.toDouble() / 1000.0 / read.toDouble()
        return raw.coerceIn(MIN_SEC_PER_PAGE, MAX_SEC_PER_PAGE)
    }

    /** 预计剩余秒数：无页速样本返回 null；已读完返回 0；total<=0 返回 null。 */
    fun remainingSecondsOf(spentMs: Long, readPages: Long, totalPages: Long): Long? {
        val total = clampTotal(totalPages)
        if (total <= 0L) return null
        if (isFinished(readPages, total)) return 0L
        val sec = secPerPageOf(spentMs, readPages, total) ?: return null
        val rem = remainingPages(readPages, total)
        if (rem <= 0L) return 0L
        return ceil(rem.toDouble() * sec).toLong().coerceAtLeast(0L)
    }

    /** 统计汇总（调用方拼装显示）：totalPages<=0 时 finished=false 且无页速/剩余。 */
    data class Stats(
        val spentMs: Long,
        val readPages: Long,
        val totalPages: Long,
        val remainingPages: Long,
        val secPerPage: Double?,
        val remainingSeconds: Long?,
        val finished: Boolean
    )

    fun statsOf(spentMs: Long, readPages: Long, totalPages: Long): Stats {
        val total = clampTotal(totalPages)
        val read = clampReadPages(readPages, total)
        return Stats(
            spentMs = clampSpentMs(spentMs),
            readPages = read,
            totalPages = total,
            remainingPages = remainingPages(read, total),
            secPerPage = secPerPageOf(spentMs, read, total),
            remainingSeconds = remainingSecondsOf(spentMs, read, total),
            finished = isFinished(read, total)
        )
    }

    /** 已读时长文案（复用既有 formatSpent 口径）：0 返回空串（与卡片「累计」仅 >0 显示对齐）。 */
    fun spentLine(spentMs: Long): String = if (clampSpentMs(spentMs) <= 0L) "" else MediaLibraryQuery.formatSpent(clampSpentMs(spentMs))

    /** 页速文案：无样本空串；有样本「约 X 秒/页」（整数秒，向上取整便于阅读）。 */
    fun speedLine(secPerPage: Double?): String {
        if (secPerPage == null) return ""
        val s = ceil(secPerPage).toLong().coerceAtLeast(1L)
        return "平均约 " + s + " 秒/页"
    }

    /** 一行汇总文案：已读完优先「已读完」；无样本返回空串（不显示本行）；否则含已读时长、页速与预计剩余。 */
    fun summaryLine(stats: Stats): String {
        if (stats.totalPages <= 0L) return ""
        if (stats.finished) {
            val spent = spentLine(stats.spentMs)
            return if (spent.isNotEmpty()) "已读完 · 累计 " + spent else "已读完"
        }
        val sec = stats.secPerPage ?: return ""
        val remSec = stats.remainingSeconds ?: return ""
        val spent = spentLine(stats.spentMs)
        val parts = ArrayList<String>()
        if (spent.isNotEmpty()) parts.add("已读 " + spent)
        parts.add(speedLine(sec))
        parts.add("预计剩余 " + ReadingTimeEstimate.formatMinutes(ceil(remSec.toDouble() / 60.0).roundToLong()))
        return parts.joinToString(" · ")
    }

    // 第236批：阅读器底栏专用口径——页码行已显示固定秒每页估算的剩余时间时，本行不再重复预计剩余，只留已读时长与平均页速，避免同一底栏两处预计剩余分钟打架
    fun barSummaryLine(stats: Stats, hasPageLabelLine: Boolean): String {
        if (stats.totalPages <= 0L) return ""
        if (stats.finished) {
            val spent = spentLine(stats.spentMs)
            return if (spent.isNotEmpty()) "已读完 · 累计 " + spent else "已读完"
        }
        val sec = stats.secPerPage ?: return ""
        val remSec = stats.remainingSeconds ?: return ""
        val spent = spentLine(stats.spentMs)
        val parts = ArrayList<String>()
        if (spent.isNotEmpty()) parts.add("已读 " + spent)
        parts.add(speedLine(sec))
        if (!hasPageLabelLine) parts.add("预计剩余 " + ReadingTimeEstimate.formatMinutes(ceil(remSec.toDouble() / 60.0).roundToLong()))
        return parts.joinToString(" · ")
    }

    // 第233批：卡片专用口径——已有进度条百分比行时已读完不再重复整行（百分比行已显示已读完 100%，累计时长改由卡片底部行承接）
    fun cardSummaryLine(stats: Stats, hasProgressPercent: Boolean): String {
        if (stats.finished && hasProgressPercent) return ""
        return summaryLine(stats)
    }
}
