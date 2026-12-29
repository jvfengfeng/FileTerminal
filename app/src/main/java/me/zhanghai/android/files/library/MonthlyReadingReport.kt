package me.zhanghai.android.files.library

import java.util.Locale

/** 月度阅读报告纯逻辑（第 78 批）：按既有 dailySpent（yyyy-MM-dd -> 毫秒，ReadingCalendar.normalize 口径）生成本月与上月对比。
 *  月份由 epochDay 区间界定（不用 java.time）：current 月 = [当月 1 日 epochDay, 次月 1 日)；previous 月 = 上一完整自然月。
 *  每月统计：总时长、活跃天数（毫秒大于 0 的天数）、最长连续阅读天数（连续 epochDay 且每日大于 0）、最高单日毫秒与日期（并列取最早日期）。
 *  对比：总时长差值 = 本月 - 上月（可负）；文案用 MediaLibraryQuery.formatSpent 既有口径，不新计时、不改存储。 */
object MonthlyReadingReport {

    data class MonthStats(
        val year: Int,
        val month: Int,
        val totalMs: Long,
        val activeDays: Int,
        val longestStreak: Int,
        val bestDayMs: Long,
        /** 最高单日日期（yyyy-MM-dd）；无活跃时为空串。并列取最早日期。 */
        val bestDayKey: String
    ) {
        val monthKey: String get() = String.format(Locale.ROOT, "%04d-%02d", year, month)
    }

    data class Report(
        val current: MonthStats,
        val previous: MonthStats,
        /** 本月总时长 - 上月总时长（可负）。 */
        val deltaMs: Long
    )

    /** 某 epochDay 所在自然月的 [起始 epochDay, 结束 epochDay)；月份边界经 civil 互转计算。 */
    fun monthRange(epochDay: Long): Pair<Long, Long> {
        val c = ReadingCalendar.civilOf(epochDay)
        val start = ReadingCalendar.epochDayOf(c[0], c[1], 1)
        val nextYear = if (c[1] >= 12) c[0] + 1 else c[0]
        val nextMonth = if (c[1] >= 12) 1 else c[1] + 1
        val end = ReadingCalendar.epochDayOf(nextYear, nextMonth, 1)
        return Pair(start, end)
    }

    /** 上一自然月范围：start 前一天所在月。 */
    fun previousMonthRange(currentStart: Long): Pair<Long, Long> {
        val prevEnd = currentStart
        val prevDayCivil = ReadingCalendar.civilOf(prevEnd - 1)
        val prevStart = ReadingCalendar.epochDayOf(prevDayCivil[0], prevDayCivil[1], 1)
        return Pair(prevStart, prevEnd)
    }

    /** 单月统计：输入为已 normalize 的按日表（内部再 normalize 保证口径一致、钳单日上限）。 */
    fun statsOf(map: Map<String, Long>, startEpochDay: Long, endEpochDayExclusive: Long): MonthStats {
        val norm = ReadingCalendar.normalize(map)
        val firstCivil = ReadingCalendar.civilOf(startEpochDay)
        var total = 0L
        var active = 0
        var bestMs = 0L
        var bestKey = ""
        var streak = 0
        var longest = 0
        var day = startEpochDay
        while (day < endEpochDayExclusive) {
            val ms = ReadingCalendar.msOn(norm, day)
            if (ms > 0L) {
                total += ms
                active++
                streak++
                if (streak > longest) longest = streak
                if (ms > bestMs) { bestMs = ms; bestKey = ReadingCalendar.dayKeyOf(day) }
            } else {
                streak = 0
            }
            day++
        }
        return MonthStats(firstCivil[0], firstCivil[1], total, active, longest, bestMs, bestKey)
    }

    /** 整份报告：todayEpochDay 所在月为本月，上一完整自然月为上月。 */
    fun reportOf(map: Map<String, Long>, todayEpochDay: Long): Report {
        val range = monthRange(todayEpochDay)
        val prevRange = previousMonthRange(range.first)
        val cur = statsOf(map, range.first, range.second)
        val prev = statsOf(map, prevRange.first, prevRange.second)
        return Report(cur, prev, cur.totalMs - prev.totalMs)
    }

    /** 差值文案：正「+X」、负「-X」、零「±0」（formatSpent 钳非负后拼符号，绝对值口径）。 */
    fun deltaLine(deltaMs: Long): String {
        return when {
            deltaMs > 0L -> "+" + MediaLibraryQuery.formatSpent(deltaMs)
            deltaMs < 0L -> "-" + MediaLibraryQuery.formatSpent(-deltaMs)
            else -> "±0秒"
        }
    }

    /** 单月一行：年月 + 总时长 + 活跃天数 + 最长连续 + 最高单日（无活跃时最高单日写「无」）。 */
    fun lineOf(stats: MonthStats): String {
        val best = if (stats.bestDayMs > 0L) MediaLibraryQuery.formatSpent(stats.bestDayMs) + "（" + stats.bestDayKey + "）" else "无"
        return stats.monthKey + "：总时长 " + MediaLibraryQuery.formatSpent(stats.totalMs) +
            " · 活跃 " + stats.activeDays + " 天 · 最长连续 " + stats.longestStreak + " 天 · 最高单日 " + best
    }

    // 第251批：统计弹窗同屏去重纯逻辑。弹窗已连显汇总行与本月、上月明细行三行，汇总行里的本月总时长
    // 与两月活跃天数在明细行逐字重复且差值可由两行总时长相减得到；此口径弹窗只连显两条明细行，汇总行
    // 仅在明细行不展示时单显（空数据口径由调用方在两月皆空时只显暂无行）。本函数判定是否还需汇总行：
    // 双月均无数据时汇总行即空态文案需显（true），任一月有数据时明细行已承载全部数字不另显汇总（false）。
    fun shouldShowSummaryLine(report: Report): Boolean =
        report.current.totalMs <= 0L && report.previous.totalMs <= 0L

    /** 对比汇总行：本月总时长、较上月差值与活跃天数变化。空数据（双月均为 0）返回「暂无月度阅读数据。」 */
    fun summaryLine(report: Report): String {
        if (report.current.totalMs <= 0L && report.previous.totalMs <= 0L) return "暂无月度阅读数据。"
        return "本月 " + MediaLibraryQuery.formatSpent(report.current.totalMs) +
            " · 较上月 " + deltaLine(report.deltaMs) +
            " · 活跃 " + report.current.activeDays + " 天（上月 " + report.previous.activeDays + " 天）"
    }
}
