package me.zhanghai.android.files.library

object ReadingWeekGoal {
    const val MAX_GOAL_MINUTES = 7 * 24 * 60

    data class Progress(
        val goalMinutes: Int,
        val weekMs: Long,
        val doneMinutes: Int,
        val percent: Int,
        val remainingMinutes: Int,
        val reached: Boolean,
        val met: Boolean
    ) {
        val hasGoal: Boolean get() = goalMinutes > 0
    }

    fun normalizeGoalMinutes(raw: Int): Int = raw.coerceIn(0, MAX_GOAL_MINUTES)

    fun progress(dailySpent: Map<String, Long>, goalMinutes: Int, todayEpochDay: Long): Progress {
        val goal = normalizeGoalMinutes(goalMinutes)
        val weekMs = ReadingCalendar.weekMs(ReadingCalendar.normalize(dailySpent), todayEpochDay).coerceAtLeast(0L)
        val doneMinutes = (weekMs / 60000L).toInt()
        if (goal <= 0) {
            return Progress(0, weekMs, doneMinutes, 0, 0, false, false)
        }
        val percent = ((doneMinutes.toLong() * 100L) / goal.toLong()).coerceAtMost(1000L).toInt()
        val remaining = (goal - doneMinutes).coerceAtLeast(0)
        val reached = doneMinutes >= goal
        return Progress(goal, weekMs, doneMinutes, percent, remaining, reached, reached)
    }

    fun summaryLine(progress: Progress): String {
        if (!progress.hasGoal) {
            return "本周阅读 " + progress.doneMinutes + " 分钟（未设周目标）"
        }
        return "本周已读 " + progress.doneMinutes + " / " + progress.goalMinutes +
            " 分钟 · " + progress.percent + "% · 还差 " + progress.remainingMinutes + " 分钟" +
            if (progress.met) " · 已达标" else ""
    }

    fun formatSpent(ms: Long): String = MediaLibraryQuery.formatSpent(ms)

    fun percentText(progress: Progress): String = if (progress.hasGoal) progress.percent.toString() + "%" else "未设目标"
}
