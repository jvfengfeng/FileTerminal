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
}
