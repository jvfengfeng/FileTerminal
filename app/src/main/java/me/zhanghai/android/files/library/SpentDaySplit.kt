package me.zhanghai.android.files.library

import java.util.Calendar
import java.util.Locale

/** 第164批：按日记账跨天拆分纯逻辑（无 Android 依赖除 Calendar）。
 *  ViewerForegroundTime 每10秒批记账、播放器每秒记账；若记账时刻已跨午夜，整批增量全记次日，
 *  前一天少记与实际时段不符（深夜长读跨天最明显）。拆分口径：增量视为紧接在记账时刻之前发生，
 *  按本地自然日边界切成至多两日（增量上限钳制后远小于一天，两日足够；循环切分任意长增量亦可）。
 *  返回 epochDay -> 毫秒（按回溯切分序，今天在前）；delta<=0 或 nowMs<=0 返回空。 */
object SpentDaySplit {

    fun splitByDay(nowMs: Long, deltaMs: Long): Map<Long, Long> {
        if (deltaMs <= 0L || nowMs <= 0L) return emptyMap()
        val out = LinkedHashMap<Long, Long>()
        var cursorMs = nowMs
        var remainingMs = deltaMs
        while (remainingMs > 0L) {
            val dayStartMs = startOfDayMs(cursorMs)
            val epochDay = ReadingCalendar.todayEpochDay(cursorMs)
            val intoDayMs = cursorMs - dayStartMs
            // 本日已过毫秒数即本批在今天能容纳的部分（恰在0点时今天容纳0，整批归昨天）。
            val takeMs = if (intoDayMs <= 0L) 0L else minOf(remainingMs, intoDayMs)
            if (takeMs > 0L) {
                out[epochDay] = (out[epochDay] ?: 0L) + takeMs
                remainingMs -= takeMs
                cursorMs -= takeMs
            }
            if (remainingMs <= 0L) break
            // 走到前一天同一时刻：退到前一日最后一毫秒所在日继续切分
            if (cursorMs == dayStartMs) {
                cursorMs -= 1L
            }
        }
        return out
    }

    fun startOfDayMs(ms: Long): Long = Calendar.getInstance(Locale.ROOT).apply {
        timeInMillis = ms
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
