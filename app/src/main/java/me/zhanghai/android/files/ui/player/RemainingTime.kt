package me.zhanghai.android.files.ui.player

import java.util.Locale
import kotlin.math.roundToLong

/** 视频剩余时长纯逻辑：控制条显示「已播 / 总时长 · 剩余 -MM:SS（倍速换算实际剩余）」。
 *  口径：剩余原始毫秒 = 总时长 - 当前位置（两者钳制：位置钳到 0..总时长，总时长≤0 时按 0）；
 *  倍速换算实际剩余毫秒 = 剩余原始毫秒 / 当前有效倍速（2.0 倍速剩余减半、0.5 倍速剩余翻倍）；
 *  倍速钳制：非有限数或 ≤0 回退 1.0。
 *  格式化与既有 formatPlayTime 同口径：截断到秒；<1 小时「MM:SS」，≥1 小时「H:MM:SS」；剩余带「-」前缀。
 *  纯内存计算，不影响播放、进度写入与倍速记忆。 */
object RemainingTime {
    /** 有效倍速钳制：非有限数或 ≤0 回退 1.0。 */
    fun effectiveSpeed(speed: Float): Float =
        if (speed.isFinite() && speed > 0f) speed else 1.0f

    /** 剩余原始毫秒：total - position；position 钳到 0..total，total≤0 时为 0。 */
    fun remainingMs(positionMs: Long, totalMs: Long): Long {
        val total = totalMs.coerceAtLeast(0L)
        if (total <= 0L) return 0L
        val pos = positionMs.coerceIn(0L, total)
        return total - pos
    }

    /** 倍速换算实际剩余毫秒：剩余原始毫秒 / 有效倍速，四舍五入到最接近毫秒。 */
    fun remainingAtSpeedMs(positionMs: Long, totalMs: Long, speed: Float): Long =
        (remainingMs(positionMs, totalMs).toDouble() / effectiveSpeed(speed).toDouble()).roundToLong().coerceAtLeast(0L)

    /** 时间文案（与播放器 formatPlayTime 同口径）：截断到秒；负值按 0 处理。 */
    fun format(ms: Long): String {
        val totalSeconds = ms.coerceAtLeast(0L) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) String.format(Locale.ROOT, "%d:%02d:%02d", hours, minutes, seconds)
        else String.format(Locale.ROOT, "%02d:%02d", minutes, seconds)
    }

    /** 剩余文案：带「-」前缀；无总时长（total<=0）返回空串不显示（如直播流）。 */
    fun remainingLine(positionMs: Long, totalMs: Long, speed: Float): String =
        if (totalMs <= 0L) "" else "剩余 -" + format(remainingAtSpeedMs(positionMs, totalMs, speed))

    /** 控制条时间总文案：已播 / 总时长（各自格式化）；总时长>0 时附「· 剩余 -…」。 */
    fun controlLine(positionMs: Long, totalMs: Long, speed: Float): String {
        val base = format(positionMs.coerceAtLeast(0L)) + " / " + format(totalMs.coerceAtLeast(0L))
        val rem = remainingLine(positionMs, totalMs, speed)
        return if (rem.isEmpty()) base else base + " · " + rem
    }
}
