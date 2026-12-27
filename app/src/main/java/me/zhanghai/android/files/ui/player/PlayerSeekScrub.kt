package me.zhanghai.android.files.ui.player

/**
 * 播放器横滑进度（第 98 批纯逻辑）：原内联式
 * deltaMs = (accumulatedPx / widthPx * 120_000f).toLong() 与目标钳制
 * 抽为纯函数，口径不变——满屏横滑 = 120 秒，目标钳到 [0, total]。
 * total<=0（时长未知）时目标钳到 0，长按/拖动不产生负位置。
 */
object PlayerSeekScrub {
    /** 满屏横滑对应的毫秒数（既有口径）。 */
    const val FULL_WIDTH_MS = 120_000f

    /** 累计像素 -> 毫秒增量（整数除法向下截断，与原 .toLong() 一致）。 */
    fun deltaMs(accumulatedPx: Float, widthPx: Int): Long =
        if (widthPx <= 0 || !accumulatedPx.isFinite()) 0L
        else (accumulatedPx / widthPx * FULL_WIDTH_MS).toLong()

    /** 起始位置 + 增量，钳到 [0, total]（total<=0 钳到 0）。 */
    fun targetMs(startMs: Long, accumulatedPx: Float, widthPx: Int, totalMs: Long): Long {
        val total = if (totalMs > 0L) totalMs else 0L
        val start = if (startMs > 0L) startMs else 0L
        return (start + deltaMs(accumulatedPx, widthPx)).coerceIn(0L, total)
    }

    /** 竖滑增量：上滑（dragAmount<0）增大档位，满屏高 = 1.5 倍档位（既有口径）。 */
    fun verticalDelta(dragAmountPx: Float, heightPx: Int): Float =
        if (heightPx <= 0 || !dragAmountPx.isFinite()) 0f else -dragAmountPx / heightPx * 1.5f
}
