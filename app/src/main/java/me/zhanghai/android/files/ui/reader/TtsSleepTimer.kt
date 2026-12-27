package me.zhanghai.android.files.ui.reader

/** 小说朗读睡眠定时纯逻辑（第 55 批）：关/15/30/60 分钟，与 TtsSettings 语速/音调独立共存。 */
object TtsSleepTimer {
    const val PREF_KEY = "tts_sleep_timer"
    const val OFF = 0
    const val MIN_15 = 15
    const val MIN_30 = 30
    const val MIN_60 = 60

    val OPTIONS = listOf(OFF, MIN_15, MIN_30, MIN_60)

    fun restoreIndex(stored: Int): Int {
        val i = OPTIONS.indexOf(stored)
        return if (i >= 0) i else 0
    }

    fun valueOf(index: Int): Int = OPTIONS.getOrElse(index) { OFF }

    fun nextIndex(currentIndex: Int): Int = (currentIndex.coerceIn(0, OPTIONS.size - 1) + 1) % OPTIONS.size

    fun label(value: Int): String = when (value) {
        OFF -> "朗读定时关"
        MIN_15 -> "朗读15分钟"
        MIN_30 -> "朗读30分钟"
        MIN_60 -> "朗读60分钟"
        else -> "朗读定时关"
    }

    fun isEnabled(value: Int): Boolean = value > 0
    fun durationMs(value: Int): Long = if (value > 0) value * 60_000L else 0L
    fun remainingMs(deadlineMs: Long, nowMs: Long): Long = if (deadlineMs <= 0L) -1L else (deadlineMs - nowMs).coerceAtLeast(0L)
    fun isExpired(deadlineMs: Long, nowMs: Long): Boolean = deadlineMs > 0L && nowMs >= deadlineMs
}
