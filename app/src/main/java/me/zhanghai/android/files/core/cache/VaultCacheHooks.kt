/*
 * 保险箱缓存生命周期扩展点：由应用组合根注册阅读器缓存与媒体缩略图清理逻辑，
 * VaultManager 不直接依赖 reader/library 包。
 */

package me.zhanghai.android.files.core.cache

import android.content.Context

interface VaultCacheHandler {
    /** 进程启动、解锁前清理上一进程遗留的保险箱明文缓存。 */
    fun onProcessStart(context: Context)

    /**
     * 上锁时同步执行内存清理与缓存代次递增；返回的 lambda 会在后台线程执行磁盘清理。
     * 代次递增必须在返回前完成，保证重新解锁后新建缓存不会被旧清理线程误删。
     */
    fun onBeforeLock(context: Context): (() -> Unit)?

    /** 保险箱节点被删除后清理该节点对应的缓存。 */
    fun onVaultNodeDeleted(context: Context, nodeId: String)

    /** 解锁后过期回收站自动清理完成：清理成功项对应媒体库条目（组合根实现，默认空操作）。 */
    fun onExpiredTrashPurged(context: Context) {}

    /**
     * 回收站节点彻底删除并落盘成功后通知组合根清理媒体库登记（第480批）：
     * 单条/子树/清空/过期四条路径统一经此口径（VaultManager 只在 purgeSubtreeLocked
     * 落盘成功后以被删子树 id 通知），vault 层不反向依赖 library；失败/回滚绝不通知，
     * 通知异常由调用方 runCatching 包裹不反噬已成功的删除。默认空操作。
     */
    fun onVaultNodesPurged(context: Context, nodeIds: Collection<String>) {}

    /**
     * 节点成功重命名后通知组合根同步媒体库显示标题（第479批）：
     * vault 层不直接依赖 library，组合根在库内标题仍等于 [oldName]（文件名派生标题）
     * 时才跟随改名，用户自定义显示名与未登记条目不触碰。默认空操作。
     */
    fun onVaultNodeRenamed(context: Context, nodeId: String, oldName: String, newName: String) {}
}

object VaultCacheHooks {
    @Volatile
    private var handler: VaultCacheHandler? = null

    fun install(handler: VaultCacheHandler) {
        this.handler = handler
    }

    fun onProcessStart(context: Context) {
        handler?.onProcessStart(context)
    }

    fun onBeforeLock(context: Context): (() -> Unit)? =
        handler?.onBeforeLock(context)

    fun onVaultNodeDeleted(context: Context, nodeId: String) {
        handler?.onVaultNodeDeleted(context, nodeId)
    }

    // 第168批：解锁自动过期清理后通知组合根清媒体库（vault 层不反向依赖 library，架构检查禁止）
    fun onExpiredTrashPurged(context: Context) {
        handler?.onExpiredTrashPurged(context)
    }

    // 第480批：彻底删除落盘成功后通知组合根清媒体库登记（成功项子树 id；失败不通知）
    fun onVaultNodesPurged(context: Context, nodeIds: Collection<String>) {
        handler?.onVaultNodesPurged(context, nodeIds)
    }

    // 第479批：节点重命名落盘成功后通知组合根同步媒体库标题（vault 层不反向依赖 library）
    fun onVaultNodeRenamed(context: Context, nodeId: String, oldName: String, newName: String) {
        handler?.onVaultNodeRenamed(context, nodeId, oldName, newName)
    }
}
