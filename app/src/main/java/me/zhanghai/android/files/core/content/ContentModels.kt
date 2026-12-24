/*
 * 核心内容访问契约：领域层（阅读器、媒体扫描器、播放器）只依赖这些抽象，
 * 不直接依赖保险箱实现，避免 vault/library/reader 之间形成循环依赖。
 */

package me.zhanghai.android.files.core.content

import kotlinx.coroutines.flow.StateFlow
import java.io.Closeable
import java.io.InputStream

interface ContentNode {
    val id: String
    val parentId: String?
    val name: String
    val isDirectory: Boolean
    val size: Long
    val lastModified: Long
}

interface ContentReader : Closeable {
    val size: Long
    fun read(position: Long, buffer: ByteArray, offset: Int, length: Int): Int
    fun inputStream(): InputStream
}

interface ContentStore {
    val unlocked: StateFlow<Boolean>

    fun findNode(id: String): ContentNode?
    fun listChildren(parentId: String?): List<ContentNode>
    fun listAllNodes(): List<ContentNode>
    fun openReader(nodeId: String): ContentReader?

    fun onVaultUiStarted()
    fun onVaultUiStopped()
}

/**
 * 应用组合根（AppInitializers）在启动时注入唯一的内容存储实现。
 * 领域层只读取该注册表，不反向引用具体实现包。
 */
object ContentStores {
    @Volatile
    var vault: ContentStore? = null

    /** 应用完成初始化后使用；若在组合根完成注册前访问会立即暴露初始化顺序错误。 */
    val vaultOrThrow: ContentStore
        get() = checkNotNull(vault) { "ContentStores.vault is not initialized" }
}
