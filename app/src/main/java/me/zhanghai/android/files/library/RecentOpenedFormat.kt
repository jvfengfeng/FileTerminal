package me.zhanghai.android.files.library

import java.util.Calendar
import java.util.Locale

/** 条目最近打开时间的相对文案纯逻辑：以本地自然日为口径——今天 / 昨天 / N 天前（N=2..6）/ 一周前（7..29 天）/ 日期。
 *  时间戳 <=0 视为未知返回空串（不显示）；入参 nowMs 便于单测固定时钟。 */
object RecentOpenedFormat {
    fun format(lastOpenedAtMs: Long, nowMs: Long): String {
        if (lastOpenedAtMs <= 0L) return ""
        val dayDiff = dayDiff(lastOpenedAtMs, nowMs)
        return when {
            dayDiff <= 0L -> "今天打开"
            dayDiff == 1L -> "昨天打开"
            dayDiff in 2L..6L -> "${dayDiff}天前打开"
            dayDiff in 7L..29L -> "一周前打开"
            else -> {
                val c = Calendar.getInstance().apply { timeInMillis = lastOpenedAtMs }
                String.format(Locale.ROOT, "%04d-%02d-%02d 打开", c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH))
            }
        }
    }

    /** 本地自然日差（now 所在日 - 时间所在日）；时间在未来回退 0（按今天）。 */
    fun dayDiff(lastOpenedAtMs: Long, nowMs: Long): Long {
        if (lastOpenedAtMs <= 0L) return 0L
        fun startOfDay(ms: Long): Long = Calendar.getInstance().apply {
            timeInMillis = ms
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }.timeInMillis
        val diff = (startOfDay(nowMs) - startOfDay(lastOpenedAtMs)) / 86_400_000L
        return if (diff < 0L) 0L else diff
    }
}
