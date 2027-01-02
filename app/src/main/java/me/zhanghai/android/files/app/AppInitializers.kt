/*
 * Copyright (c) 2020 Hai Zhang <dreaming.in.code.zh@gmail.com>
 * All Rights Reserved.
 */

package me.zhanghai.android.files.app

import android.content.Context
import android.os.Build
import android.webkit.WebView
import com.jakewharton.threetenabp.AndroidThreeTen
import me.zhanghai.android.files.BuildConfig
import me.zhanghai.android.files.coil.initializeCoil
import me.zhanghai.android.files.core.cache.VaultCacheHandler
import me.zhanghai.android.files.core.cache.VaultCacheHooks
import me.zhanghai.android.files.core.content.ContentStores
import me.zhanghai.android.files.core.content.VaultMetadataCiphers
import me.zhanghai.android.files.filejob.ZipArchiveRules
import me.zhanghai.android.files.filejob.TrashStore
import me.zhanghai.android.files.filejob.fileJobNotificationTemplate
import me.zhanghai.android.files.hiddenapi.HiddenApi
import me.zhanghai.android.files.library.MediaLibrary
import me.zhanghai.android.files.provider.FileSystemProviders
import me.zhanghai.android.files.reader.MangaBooks
import me.zhanghai.android.files.settings.Settings
import me.zhanghai.android.files.storage.StorageVolumeListLiveData
import me.zhanghai.android.files.theme.custom.CustomThemeHelper
import me.zhanghai.android.files.theme.night.NightModeHelper
import me.zhanghai.android.files.ui.media.MediaThumbnails
import me.zhanghai.android.files.vault.VaultManager

val appInitializers = listOf(
    ::initializeCrashlytics, ::disableHiddenApiChecks, ::initializeThreeTen,
    ::initializeWebViewDebugging, ::initializeCoil, ::initializeFileSystemProviders, ::upgradeApp,
    ::initializeLiveDataObjects, ::initializeCustomTheme, ::initializeNightMode,
    ::createNotificationChannels, ::initializeVault
)

private var pendingVaultStaleDirs: List<java.io.File> = emptyList()

private fun initializeVault() {
    // 组合根是唯一同时知道保险箱实现、阅读器缓存与媒体缩略图的生命周期位置。
    // 必须在 VaultManager.init() 前注册，因为 init 会立即清理上一进程遗留的保险箱明文缓存。
    VaultCacheHooks.install(object : VaultCacheHandler {
        override fun onProcessStart(context: Context) {
            // 第 103 批：启动路径只同步抬升代次（单目录列举），旧明文缓存目录的递归删除
            // 放到下方 pruneCache 同一个后台线程串行执行，避免主线程冷启动被大目录删除拖慢。
            // 代次已在本函数内抬升，后台删除完成前新缓存不会使用旧代次目录名。
            val stale = MangaBooks.resetVaultCacheOnProcessStartLight(context)
            pendingVaultStaleDirs = stale
        }

        override fun onBeforeLock(context: Context): (() -> Unit)? {
            // 同步步骤：清缩略图并推进代次；后台步骤只清理小于新代次的旧缓存。
            runCatching { MediaThumbnails.clearVault() }
            val generation = MangaBooks.newVaultGeneration()
            return { MangaBooks.clearVaultCache(context, generation) }
        }

        override fun onVaultNodeDeleted(context: Context, nodeId: String) {
            MangaBooks.evictCache(context, "v:$nodeId")
            // 第202批：节点删除同步失效其媒体库封面（含自定义变体），防同 id 重建或恢复后串旧图
            runCatching { MediaThumbnails.invalidateVaultKey("v:$nodeId") }
        }

        override fun onVaultNodeRenamed(context: Context, nodeId: String, oldName: String, newName: String) {
            // 第479批：节点改名后媒体库标题跟随，仅当库内标题仍是旧文件名（派生标题）时同步；
            // 自定义显示名不覆盖、未登记条目 renameDisplayName 内部拒绝不建条目。
            val key = "v:$nodeId"
            if (MediaLibrary.titleOf(key) == oldName) {
                MediaLibrary.renameDisplayName(key, newName)
            }
        }

        override fun onVaultNodesPurged(context: Context, nodeIds: Collection<String>) {
            // 第480批：彻底删除落盘成功即清登记/进度/封面（vault 层不直连 library，组合根统一收口；
            // 含清封面文件，purgeVaultKeys 内部 deleteCoverFilesLocked 同口径）
            if (nodeIds.isNotEmpty()) MediaLibrary.purgeVaultKeys(nodeIds)
        }
    })
    VaultManager.init(application)
    ContentStores.vault = VaultManager
    // 保险箱元数据加密桥：先注入实现与回调，媒体库 init 时才能解密/加密保险箱条目。
    VaultMetadataCiphers.cipher = VaultManager
    VaultMetadataCiphers.onUnlocked = {
        MediaLibrary.onVaultUnlocked()
        // 第481批：解锁后自愈孤儿登记（节点确证不存在才清；回收站节点不算孤儿；锁定态不触发）
        runCatching { MediaLibrary.purgeOrphanVaultKeys { id -> VaultManager.existsInIndex(id) } }
    }
    VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
    MediaLibrary.init(application)
    // 启动时在后台清理过期的漫画解包/归档缓存（TTL + 容量上限）
    Thread({
        // 先删上一进程遗留的保险箱明文缓存（代次已在主线程抬升），再走常规 TTL/容量清理
        pendingVaultStaleDirs.forEach { dir -> runCatching { dir.deleteRecursively() } }
        pendingVaultStaleDirs = emptyList()
        runCatching { MangaBooks.pruneCache(application) }
        // 第219批：启动后台清理过期打开缓存副本（归档外部打开临时文件此前无生产侧清理，只靠手动清缓存）
        runCatching {
            val openCacheDir = java.io.File(application.cacheDir, me.zhanghai.android.files.library.CacheUsage.Category.OPEN_CACHE.dirName)
            val nowMs = System.currentTimeMillis()
            openCacheDir.walkBottomUp().forEach { f ->
                if (f.isFile && me.zhanghai.android.files.library.CacheUsage.isOpenCacheExpired(f.lastModified(), nowMs)) runCatching { f.delete() }
            }
        }
        // 第196批：启动后台清理本地回收站过期条目与容量超限最旧条目（此前仅打开回收站页时清理，长期不用页面会无上限累积）
        runCatching { TrashStore.purgeExpired(application) }
        runCatching { TrashStore.enforceCapacity(application) }
        // 第 162 批：进程被杀中断的本地 ZIP 压缩半成品（.tmp67.<nonce>）清理。仅删默认下载目录
        // 与应用私有目录下匹配命名者，不全盘扫描，不动用户其他 tmp 文件。
        runCatching {
            val candidateDirs = listOfNotNull(
                try { android.os.Environment.getExternalStoragePublicDirectory(android.os.Environment.DIRECTORY_DOWNLOADS) } catch (e: Exception) { null },
                android.os.Environment.getExternalStorageDirectory(),
                application.cacheDir,
                application.filesDir
            )
            for (dir in candidateDirs) {
                val children = dir.listFiles() ?: continue
                for (child in children) {
                    if (!child.isFile) continue
                    val name = child.name
                    val markerIdx = name.lastIndexOf(".tmp67.")
                    if (markerIdx < 0) continue
                    val archiveName = name.substring(0, markerIdx)
                    if (archiveName.isEmpty()) continue
                    if (ZipArchiveRules.isStaleZipTmpForTest(name, archiveName)) {
                        runCatching { child.delete() }
                    }
                }
            }
        }
    }, "MangaCachePrune").apply { isDaemon = true }.start()
}

private fun initializeCrashlytics() {
}

private fun disableHiddenApiChecks() {
    HiddenApi.disableHiddenApiChecks()
}

private fun initializeThreeTen() {
    AndroidThreeTen.init(application)
}

private fun initializeWebViewDebugging() {
    if (BuildConfig.DEBUG) {
        WebView.setWebContentsDebuggingEnabled(true)
    }
}

private fun initializeFileSystemProviders() {
    FileSystemProviders.install()
    FileSystemProviders.overflowWatchEvents = true
}

private fun initializeLiveDataObjects() {
    // Force initialization of LiveData objects so that it won't happen on a background thread.
    StorageVolumeListLiveData.value
    Settings.FILE_LIST_DEFAULT_DIRECTORY.value
}

private fun initializeCustomTheme() {
    CustomThemeHelper.initialize(application)
}

private fun initializeNightMode() {
    NightModeHelper.initialize(application)
}

private fun createNotificationChannels() {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
        notificationManager.createNotificationChannels(
            listOf(
                backgroundActivityStartNotificationTemplate.channelTemplate,
                fileJobNotificationTemplate.channelTemplate
            ).map { it.create(application) }
        )
    }
}
