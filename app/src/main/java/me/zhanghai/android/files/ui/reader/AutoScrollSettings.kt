package me.zhanghai.android.files.ui.reader

import kotlin.math.roundToInt

/** 小说自动滚动的持久化纯逻辑：速度档位（px/s）钳制，避免非法存量值导致滚动异常。 */
object AutoScrollSettings {
    const val PREF_ENABLED = "auto_scroll_enabled"
    const val PREF_SPEED = "auto_scroll_speed"

    const val DEFAULT_SPEED_PX_PER_SEC = 60
    const val MIN_SPEED_PX_PER_SEC = 10
    const val MAX_SPEED_PX_PER_SEC = 300

    /** 速度档位（px/s），与超出区间一律钳到端点，非有限/非正数回退默认。 */
    val SPEEDS_PX_PER_SEC: List<Int> = listOf(20, 40, 60, 90, 120, 180, 240, 300)

    fun normalize(v: Int): Int =
        if (v <= 0) DEFAULT_SPEED_PX_PER_SEC else v.coerceIn(MIN_SPEED_PX_PER_SEC, MAX_SPEED_PX_PER_SEC)

    /** 把任意存量值恢复到最近的合法档位（超界钳端点）。 */
    fun restoreSpeed(v: Int): Int {
        val c = normalize(v)
        return SPEEDS_PX_PER_SEC.minByOrNull { kotlin.math.abs(it - c) } ?: DEFAULT_SPEED_PX_PER_SEC
    }

    fun isValidSpeed(v: Int): Boolean = SPEEDS_PX_PER_SEC.contains(v)

    /** 每帧步进（px）：按 16ms 帧率四舍五入（60px/s→1px、120px/s→2px），下限 1px 保证最低速也能动。 */
    fun stepPxPerFrame(speedPxPerSec: Int): Int =
        ((normalize(speedPxPerSec) / 1000f) * 16f).roundToInt().coerceAtLeast(1)
}
