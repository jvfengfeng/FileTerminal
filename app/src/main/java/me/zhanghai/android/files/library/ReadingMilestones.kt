package me.zhanghai.android.files.library

object ReadingMilestones {
    const val MINUTE_MS = 60000L
    const val HOUR_MS = 3600000L

    data class Tier(
        val label: String,
        val thresholdMinutes: Int
    )

    data class Progress(
        val totalMinutes: Int,
        val streakDays: Int,
        val achieved: List<Tier>,
        val next: Tier?,
        val minutesToNext: Int,
        val streakAchieved: List<Tier>,
        val streakNext: Tier?,
        val daysToNext: Int
    )

    val TOTAL_TIERS: List<Tier> = listOf(
        Tier("初读 1 小时", 60),
        Tier("漫游 10 小时", 600),
        Tier("沉浸 100 小时", 6000),
        Tier("星辰大海 500 小时", 30000)
    )

    val STREAK_TIERS: List<Tier> = listOf(
        Tier("连续 3 天", 3),
        Tier("连续 7 天", 7),
        Tier("连续 30 天", 30),
        Tier("连续 100 天", 100)
    )

    fun normalizeMinutes(totalMs: Long): Int {
        val minutes = totalMs.coerceAtLeast(0L) / MINUTE_MS
        return minutes.coerceAtMost(Int.MAX_VALUE.toLong()).toInt()
    }

    fun normalizeDays(days: Int): Int = days.coerceAtLeast(0)

    private fun achievedOf(tiers: List<Tier>, value: Int): List<Tier> =
        tiers.filter { value >= it.thresholdMinutes }

    private fun nextOf(tiers: List<Tier>, value: Int): Tier? =
        tiers.firstOrNull { value < it.thresholdMinutes }

    fun progress(totalMs: Long, streakDaysValue: Int): Progress {
        val minutes = normalizeMinutes(totalMs)
        val days = normalizeDays(streakDaysValue)
        val next = nextOf(TOTAL_TIERS, minutes)
        val streakNext = nextOf(STREAK_TIERS, days)
        return Progress(
            totalMinutes = minutes,
            streakDays = days,
            achieved = achievedOf(TOTAL_TIERS, minutes),
            next = next,
            minutesToNext = if (next == null) 0 else next.thresholdMinutes - minutes,
            streakAchieved = achievedOf(STREAK_TIERS, days),
            streakNext = streakNext,
            daysToNext = if (streakNext == null) 0 else streakNext.thresholdMinutes - days
        )
    }

    fun summaryLine(p: Progress): String {
        val achievedText = if (p.achieved.isEmpty()) "累计里程碑：未达成" else "累计里程碑：" + p.achieved.last().label
        val nextText = if (p.next == null) "累计已达最高档" else "下一档「" + p.next.label + "」还差 " + p.minutesToNext + " 分钟"
        val streakText = if (p.streakAchieved.isEmpty()) "连续里程碑：未达成" else "连续里程碑：" + p.streakAchieved.last().label
        val streakNextText = if (p.streakNext == null) "连续已达最高档" else "连续下一档「" + p.streakNext.label + "」还差 " + p.daysToNext + " 天"
        return achievedText + " · " + nextText + "；" + streakText + " · " + streakNextText
    }
}
