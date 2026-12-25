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
}
