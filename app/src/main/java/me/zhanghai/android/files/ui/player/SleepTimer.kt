package me.zhanghai.android.files.ui.player

/** 睡眠定时器纯逻辑（第 55 批，视频）：关/15/30/60 分钟/播完本集。判定不依赖 Android 类型。 */
object SleepTimer {
    const val OFF = 0
    const val MIN_15 = 15
    const val MIN_30 = 30
    const val MIN_60 = 60
    const val END_OF_EPISODE = -1

    val OPTIONS = listOf(OFF, MIN_15, MIN_30, MIN_60, END_OF_EPISODE)

    fun restoreIndex(stored: Int): Int {
        val i = OPTIONS.indexOf(stored)
        return if (i >= 0) i else 0
    }

    fun valueOf(index: Int): Int = OPTIONS.getOrElse(index) { OFF }

    fun nextIndex(currentIndex: Int): Int = (currentIndex.coerceIn(0, OPTIONS.size - 1) + 1) % OPTIONS.size

    fun label(value: Int): String = when (value) {
        OFF -> "定时关"
        MIN_15 -> "定时15分钟"
        MIN_30 -> "定时30分钟"
        MIN_60 -> "定时60分钟"
        END_OF_EPISODE -> "播完本集"
        else -> "定时关"
    }

    fun isTimedMinutes(value: Int): Boolean = value > 0
    fun isEndOfEpisode(value: Int): Boolean = value == END_OF_EPISODE

    /** 分钟选项换算为毫秒截止时长；关/播完本集返回 0。 */
    fun durationMs(value: Int): Long = if (value > 0) value * 60_000L else 0L

    /** 剩余毫秒（截止时刻 - 当前时刻，钳到 ≥0；无截止时返回 -1 表示未启用）。 */
    fun remainingMs(deadlineMs: Long, nowMs: Long): Long = if (deadlineMs <= 0L) -1L else (deadlineMs - nowMs).coerceAtLeast(0L)

    /** 到时判定：已启用分钟定时且当前时刻 ≥ 截止时刻。 */
    fun isExpired(deadlineMs: Long, nowMs: Long): Boolean = deadlineMs > 0L && nowMs >= deadlineMs

    /** 播完本集判定：定时为播完本集、播放器已结束（STATE_ENDED）或自动过渡到下一集时调用方据此停留本集。 */
    fun shouldStopAtEpisodeEnd(value: Int, ended: Boolean): Boolean = isEndOfEpisode(value) && ended

    /** 按钮剩余时间文案：未启用显示「定时」，分钟定时显示剩余分钟（向上取整），播完本集显示「播完本集」。 */
    fun buttonText(value: Int, remainingMs: Long): String = when {
        value == OFF -> "定时"
        isEndOfEpisode(value) -> "播完本集"
        remainingMs < 0L -> label(value)
        else -> "定时" + ((remainingMs + 59_999L) / 60_000L).toString() + "分钟"
    }
}
