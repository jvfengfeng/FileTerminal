/*
 * 解锁失败节流策略：连续暗码错误达到阈值后指数退避，封顶 60 秒。
 * 纯逻辑（无 Android 依赖），退避计数/下次允许时间由 VaultManager 持久化，
 * 进程重启或应用重启后仍生效，避免“重启清零”绕过在线爆破节流。
 */

package me.zhanghai.android.files.vault

internal object UnlockThrottle {
    /** 连续失败达到此次数后开始退避（此前允许快速试错，兼顾输错手抖的正常体验）。 */
    const val FREE_FAILURES = 3
    const val BASE_DELAY_MS = 1_000L
    const val MAX_DELAY_MS = 60_000L

    /** 第 [consecutiveFailures] 次连续失败后应等待的毫秒数。 */
    fun delayAfterFailure(consecutiveFailures: Int): Long {
        if (consecutiveFailures <= FREE_FAILURES) return 0L
        val shift = (consecutiveFailures - FREE_FAILURES - 1).coerceAtMost(10)
        return minOf(MAX_DELAY_MS, BASE_DELAY_MS shl shift)
    }

    /** 距下次允许尝试的剩余毫秒数（[nextAllowedAtMs] 未到期时为正，否则 0）。 */
    fun remainingMs(nextAllowedAtMs: Long, nowMs: Long): Long =
        (nextAllowedAtMs - nowMs).coerceAtLeast(0L)

    /** 第 116 批：墙钟高水位。系统时间被往回调（改系统时间绕过节流）时用历史最高墙钟代替当前值，
     *  nextAllowedAtMs 不因回拨而提前到期；只前进的墙钟跳变（往前调）无法靠墙钟单独区分，
     *  由调用方进程内的单调钟（elapsedRealtime）剩余时间兜底取 max。 */
    fun highWaterMs(previousHighWaterMs: Long, nowMs: Long): Long = maxOf(previousHighWaterMs, nowMs)

    /** 有效当前时刻 = 高水位与当前墙钟取大者。 */
    fun effectiveNowMs(highWaterMs: Long, nowMs: Long): Long = maxOf(highWaterMs, nowMs)

    /** 高水位口径剩余时间：回拨后仍按高水位计，与时钟回拨前的剩余一致。 */
    fun remainingMs(nextAllowedAtMs: Long, nowMs: Long, highWaterMs: Long): Long =
        (nextAllowedAtMs - effectiveNowMs(highWaterMs, nowMs)).coerceAtLeast(0L)

    /** 文案算秒口径：向上取整到整秒（剩余 1ms 显示 1 秒、整秒不虚增），与实际等待一致。 */
    fun remainingSecondsCeil(remainingMs: Long): Long =
        if (remainingMs <= 0L) 0L else (remainingMs + 999L) / 1000L

    // 第222批：单调钟剩余兜底。墙钟口径之外再以进程内单调钟（elapsedRealtime 差值）保底：
    // 记失败时单调时刻锚点，重启锚点归零（进程内单调钟随重启重置、不可跨进程比较）时单调剩余为 0，
    // 此时靠落盘墙钟加高水位持久化继续生效，不因重启归零误放行；进程内回拨墙钟时单调差仍前进取大者。
    fun monotonicRemainingMs(anchorElapsedMs: Long, nowElapsedMs: Long, delayMs: Long): Long {
        if (anchorElapsedMs <= 0L || delayMs <= 0L) return 0L
        val elapsed = (nowElapsedMs - anchorElapsedMs).coerceAtLeast(0L)
        return (delayMs - elapsed).coerceAtLeast(0L)
    }

    /** 有效剩余 = 墙钟口径与单调口径取大者（纯逻辑，供 VaultManager 节流检查与文案共用同一口径）。 */
    fun effectiveRemainingMs(
        nextAllowedAtMs: Long,
        nowMs: Long,
        highWaterMs: Long,
        anchorElapsedMs: Long,
        nowElapsedMs: Long,
        delayMs: Long
    ): Long {
        val wallRemaining = remainingMs(nextAllowedAtMs, nowMs, highWaterMs)
        val monoRemaining = monotonicRemainingMs(anchorElapsedMs, nowElapsedMs, delayMs)
        return maxOf(wallRemaining, monoRemaining)
    }

    /** 失败后单调锚点是否应记录：仅有实际退避（delay 大于 0）时记，自由试错期锚点清零避免误保底。 */
    fun shouldAnchorMonotonic(delayMs: Long): Boolean = delayMs > 0L

    /** 第304批：正常时钟下到期时间单调前进纯逻辑。回拨期间到期取大已在第180批收口；正常时钟时新到期为高水位加退避、须与上次到期取大，避免节流文件被手工改小 nextAllowedAtMs 时把退避缩短。墙钟前跳合法到期不被旧值钳制（candidate 更大时取 candidate）。 */
    fun nextAllowedAfterFailure(previousNextAllowedAtMs: Long, highWaterMs: Long, delayMs: Long): Long {
        if (delayMs <= 0L) return 0L
        val candidate = highWaterMs + delayMs
        return maxOf(candidate, previousNextAllowedAtMs.coerceAtLeast(0L))
    }

    /** 第304批：节流文件高水位自愈纯逻辑。加载时高水位须至少覆盖到期时间减最大退避下界，避免损坏或手工改小的节流文件把高水位拉低后回拨可提前到期；合法文件（高水位已不低于到期减封顶退避）原样返回，旧文件缺字段按 0 兼容时不虚抬。 */
    fun recoveredHighWaterMs(loadedHighWaterMs: Long, loadedNextAllowedAtMs: Long): Long {
        val hw = loadedHighWaterMs.coerceAtLeast(0L)
        val na = loadedNextAllowedAtMs.coerceAtLeast(0L)
        if (na <= 0L) return hw
        val floor = na - MAX_DELAY_MS
        return if (floor > hw) floor else hw
    }
}
