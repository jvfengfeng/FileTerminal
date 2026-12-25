/*
 * 保险箱元数据加密桥：媒体库（library 层）需要把保险箱条目标题/进度加密写入
 * library.json，但 library 层禁止直接依赖 vault 层，因此通过这里的接口转发。
 * 实现由应用组合根在启动时注入（VaultManager），主密钥只存在于 vault 层。
 */

package me.zhanghai.android.files.core.content

import kotlinx.coroutines.flow.StateFlow

/**
 * 用保险箱主密钥对单个字符串做认证加密（AES-256-GCM，结果自带 nonce）。
 * 主密钥不可用（保险箱未解锁）时 seal 返回 null、open 返回 null。
 */
interface VaultMetadataCipher {
    /** 保险箱当前是否已解锁（主密钥可用）。 */
    val unlocked: StateFlow<Boolean>

    /** 加密明文，返回 Base64（标准编码）；主密钥不可用时返回 null。 */
    fun seal(plaintext: String): String?

    /** 解密 Base64 密文；密文损坏/主密钥不可用时返回 null。 */
    fun open(encoded: String): String?

    /**
     * 流式分块加密（保险箱漫画缓存 / 自定义封面等大文件落盘）：明文分块加密写入 [write]，
     * 返回密文总字节数；主密钥不可用或失败时返回 -1（调用方应删除已写出的密文文件）。
     * 密文格式自带 nonce 以便解密，但不要求与保险箱 blob 分块格式一致。
     */
    fun sealStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit): Long

    /** 流式分块解密；主密钥不可用或密文损坏时抛异常（调用方不得把半成品当作可用明文）。 */
    fun openStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit)

    /** 单块加密（nonce+密文+tag）；主密钥不可用返回 null。 */
    fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray?

    /** 单块解密；失败抛异常。 */
    fun openChunk(sealed: ByteArray): ByteArray
}

/**
 * 应用组合根（AppInitializers）在启动时注入唯一的实现。
 * 未注入（或注入方尚未初始化）时所有操作返回 null——调用方据此把数据保留为密文，绝不落盘明文。
 */
object VaultMetadataCiphers {
    @Volatile
    var cipher: VaultMetadataCipher? = null

    fun seal(plaintext: String): String? = cipher?.seal(plaintext)

    fun open(encoded: String): String? = cipher?.open(encoded)

    fun sealStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit): Long {
        val c = cipher ?: return -1L
        return try { c.sealStream(input, write) } catch (e: Exception) { -1L }
    }

    fun openStream(input: java.io.InputStream, write: (ByteArray, Int, Int) -> Unit) {
        val c = cipher ?: throw IllegalStateException("Vault metadata cipher not available")
        c.openStream(input, write)
    }

    fun sealChunk(data: ByteArray, offset: Int, length: Int): ByteArray? =
        cipher?.sealChunk(data, offset, length)

    fun openChunk(sealed: ByteArray): ByteArray {
        val c = cipher ?: throw IllegalStateException("Vault metadata cipher not available")
        return c.openChunk(sealed)
    }

    fun isAvailable(): Boolean = cipher != null

    /** 便捷判断：桥已注入且保险箱已解锁（可加密写入）。 */
    fun isUnlocked(): Boolean = cipher?.unlocked?.value ?: false

    // ---- 会话状态回调（媒体库注册：解锁后解密保险箱条目到内存、上锁后清内存留密文） ----
    @Volatile
    var onUnlocked: (() -> Unit)? = null
    @Volatile
    var onLocked: (() -> Unit)? = null

    fun notifyUnlocked() { runCatching { onUnlocked?.invoke() } }
    fun notifyLocked() { runCatching { onLocked?.invoke() } }
}
