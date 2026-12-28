package me.zhanghai.android.files.filejob

// 第185批：低电量与后台限制纯逻辑（不作 Android 调用）：唤醒锁安全超时与通知节流单调钟口径。
object BackgroundPowerRules {

    /** 唤醒锁安全超时毫秒（十分钟）：锁异常未释放时系统自动释放防持续耗电耗尽电量，上界收敛。 */
    const val WAKE_LOCK_TIMEOUT_MS = 10 * 60 * 1000L

    /** 通知节流间隔下限毫秒：后台限制下通知更新不低于该间隔（与既有 500ms 节流同源锚点）。 */
    const val NOTIFICATION_MIN_INTERVAL_MS = 500L

    /** 唤醒锁应否持有：仅有在运行任务时持有（任务计数收敛），无任务必释放防空转耗电。 */
    fun shouldHoldWakeLock(runningJobCount: Int): Boolean = runningJobCount > 0

    /** 锁获取超时：正值原样钳到安全上界；零或负归一为安全上界（防无限期持有）。 */
    fun wakeLockTimeoutMs(timeoutMs: Long): Long =
        if (timeoutMs <= 0L) WAKE_LOCK_TIMEOUT_MS else minOf(timeoutMs, WAKE_LOCK_TIMEOUT_MS)

    /** 通知节流判定（单调钟口径）：上次时刻为 0 表示从未发过必发；间隔未满不发；时钟回绕（当前小于上次）必发纠偏。 */
    fun shouldPostNotification(lastPostElapsedMs: Long, nowElapsedMs: Long, intervalMs: Long): Boolean {
        if (lastPostElapsedMs <= 0L) return true
        if (nowElapsedMs < lastPostElapsedMs) return true
        val effectiveIntervalMs = if (intervalMs < NOTIFICATION_MIN_INTERVAL_MS) NOTIFICATION_MIN_INTERVAL_MS else intervalMs
        return nowElapsedMs - lastPostElapsedMs >= effectiveIntervalMs
    }

    /** 服务重启口径：粘性重建且无在跑任务回不粘（不空转拉起耗电）；有任务或明确启动回粘；其余不粘。 */
    fun restartedServiceMode(startRequested: Boolean, runningJobCount: Int): Int {
        // 返回常量化整型避免纯逻辑依赖 Service：1=粘性 2=不粘（与系统 START 常量数值一致）
        return if (startRequested || runningJobCount > 0) 1 else 2
    }
}
