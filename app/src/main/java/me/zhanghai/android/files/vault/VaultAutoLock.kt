package me.zhanghai.android.files.vault

/** 保险箱自动上锁延迟（纯逻辑）：可选档位秒数，0 表示不自动上锁，默认 60 秒（保持既有行为）。 */
object VaultAutoLock {
    const val PREF_KEY = "key_vault_auto_lock_delay_sec"
    const val DEFAULT_SEC = 60L
    val OPTIONS_SEC = listOf(60L, 300L, 900L, 0L)

    /** 第284批：归一口径——合法档位原样（0 不自动除外）；2 分钟档（120）等档间旧值向下取最近启用档（不静默变快）；负值与 1 秒级过小值回默认 60；超过最大档钳最大档。 */
    fun normalize(rawSec: Long): Long {
        if (rawSec == 0L) return 0L
        if (rawSec < 0L) return DEFAULT_SEC
        if (rawSec in OPTIONS_SEC) return rawSec
        if (rawSec < DEFAULT_SEC) return DEFAULT_SEC
        val enabled = OPTIONS_SEC.filter { it > 0L }.sorted()
        if (rawSec >= enabled.last()) return enabled.last()
        return enabled.lastOrNull { it <= rawSec } ?: DEFAULT_SEC
    }

    /** 返回毫秒延迟；不自动上锁（0）返回 null。 */
    fun delayMsFor(rawSec: Long): Long? {
        val sec = normalize(rawSec)
        return if (sec <= 0L) null else sec * 1000L
    }

    fun shouldAutoLock(rawSec: Long): Boolean = delayMsFor(rawSec) != null

    // 第222批：自动上锁是否应启动倒计时（纯判定，与 VaultManager.scheduleLockLocked 同口径）：
    // 已解锁、无导入、保险箱界面计数为零三者同时满足才计；任一界面在屏（含阅读器与媒体库保险箱作用域）
    // 或导入进行中均不计，息屏或切后台使计数归零后才开始，选 0 档永不启动。
    fun shouldScheduleLock(rawSec: Long, unlocked: Boolean, ingestRunning: Boolean, vaultUiCount: Int): Boolean =
        unlocked && !ingestRunning && vaultUiCount == 0 && delayMsFor(rawSec) != null

    // 第275批：快速进出界面计数竞态纯逻辑——界面数归零前已排倒计时后又进入再退出，第二次退出须以最新代次重排，不得沿用旧倒计时提前上锁。代次单调递增，未归零不排，归零且代次未被更新才排。
    fun shouldFireScheduledLock(scheduledGeneration: Long, currentGeneration: Long, unlocked: Boolean, ingestRunning: Boolean, vaultUiCount: Int): Boolean =
        scheduledGeneration == currentGeneration && unlocked && !ingestRunning && vaultUiCount == 0

    fun nextGenerationAfterStart(current: Long): Long = (current + 1L).coerceAtLeast(1L)

    fun nextGenerationAfterStop(current: Long): Long = (current + 1L).coerceAtLeast(1L)
}
