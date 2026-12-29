package me.zhanghai.android.files.vault

/** 保险箱自动上锁延迟（纯逻辑）：可选档位秒数，0 表示不自动上锁，默认 60 秒（保持既有行为）。 */
object VaultAutoLock {
    const val PREF_KEY = "key_vault_auto_lock_delay_sec"
    const val DEFAULT_SEC = 60L
    val OPTIONS_SEC = listOf(60L, 300L, 900L, 0L)

    /** 未知/非法值回退默认 60 秒。 */
    fun normalize(rawSec: Long): Long = if (rawSec in OPTIONS_SEC) rawSec else DEFAULT_SEC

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
}
