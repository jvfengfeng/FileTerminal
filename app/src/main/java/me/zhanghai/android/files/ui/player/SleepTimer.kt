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

    // 第127批：播放态冻结倒计时纯逻辑——墙钟截止在暂停期间不应流逝（旧口径暂停 10 分钟后恢复即被判到时立即暂停）。
    // 调用方在暂停瞬间以 freezeRemaining 捕获剩余、恢复播放时以 resumeDeadline 重建截止；暂停中永不到时。
    /** 暂停瞬间冻结的剩余毫秒（无截止回 -1；已到时回 0）。 */
    fun freezeRemainingMs(deadlineMs: Long, nowMs: Long): Long = remainingMs(deadlineMs, nowMs)

    /** 恢复播放时由冻结剩余重建的墙钟截止（剩余 <0 表示未启用，回 0）。 */
    fun resumeDeadlineMs(frozenRemainingMs: Long, nowMs: Long): Long =
        if (frozenRemainingMs < 0L) 0L else nowMs + frozenRemainingMs

    /** 到时是否应触发：仅启用中且（正在播放或不要求播放态的旧调用兼容）——新口径传 requiresPlaying=true 时暂停中不触发。 */
    fun shouldFireOnPoll(deadlineMs: Long, nowMs: Long, isPlaying: Boolean): Boolean =
        isPlaying && isExpired(deadlineMs, nowMs)

    /** 设定档位时的初始冻结剩余：分钟档回全额时长（暂停中设定不立即计时，恢复播放再重建截止）；关/播完本集回 -1。 */
    fun initialRemainingMs(value: Int): Long = if (isTimedMinutes(value)) durationMs(value) else -1L

    /** 剩余毫秒（截止时刻 - 当前时刻，钳到 ≥0；无截止时返回 -1 表示未启用）。 */
    fun remainingMs(deadlineMs: Long, nowMs: Long): Long = if (deadlineMs <= 0L) -1L else (deadlineMs - nowMs).coerceAtLeast(0L)

    /** 到时判定：已启用分钟定时且当前时刻 ≥ 截止时刻。 */
    fun isExpired(deadlineMs: Long, nowMs: Long): Boolean = deadlineMs > 0L && nowMs >= deadlineMs

    /** 播完本集判定：定时为播完本集、播放器已结束（STATE_ENDED）或自动过渡到下一集时调用方据此停留本集。 */
    fun shouldStopAtEpisodeEnd(value: Int, ended: Boolean): Boolean = isEndOfEpisode(value) && ended

    /** 按钮剩余时间文案：未启用显示「定时」，分钟定时显示剩余分钟（向上取整），播完本集显示「播完本集」。 */
    // 第394批：按钮剩余来源纯逻辑——暂停中按钮此前恒按墙钟截止算剩余（remainingMs(截止,现在)），与第127批暂停冻结口径不一致：
    // 暂停越久显示剩余越小、逾截止显定时0分钟，而实际恢复时按冻结剩余重建截止并未到时。暂停时改读冻结剩余（未启用回 -1 走标签口径），播放时读墙钟剩余。
    fun displayRemainingMs394(deadlineMs: Long, frozenRemainingMs: Long, isPlaying: Boolean, nowMs: Long): Long =
        if (isPlaying) remainingMs(deadlineMs, nowMs) else frozenRemainingMs

    // 第394批：菜单选中态无障碍纯逻辑（与轨道菜单第385批已选中/未选中同口径，倍速与睡眠两菜单共用）。
    fun menuStateDescription394(selected: Boolean): String = if (selected) "已选中" else "未选中"

    fun buttonText(value: Int, remainingMs: Long): String = when {
        value == OFF -> "定时"
        isEndOfEpisode(value) -> "播完本集"
        remainingMs < 0L -> label(value)
        else -> "定时" + ((remainingMs + 59_999L) / 60_000L).toString() + "分钟"
    }
}
