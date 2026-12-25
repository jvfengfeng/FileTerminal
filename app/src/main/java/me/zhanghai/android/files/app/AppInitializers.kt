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

private fun initializeVault() {
    // 组合根是唯一同时知道保险箱实现、阅读器缓存与媒体缩略图的生命周期位置。
    // 必须在 VaultManager.init() 前注册，因为 init 会立即清理上一进程遗留的保险箱明文缓存。
    VaultCacheHooks.install(object : VaultCacheHandler {
        override fun onProcessStart(context: Context) {
            MangaBooks.resetVaultCacheOnProcessStart(context)
        }

        override fun onBeforeLock(context: Context): (() -> Unit)? {
            // 同步步骤：清缩略图并推进代次；后台步骤只清理小于新代次的旧缓存。
            runCatching { MediaThumbnails.clearVault() }
            val generation = MangaBooks.newVaultGeneration()
            return { MangaBooks.clearVaultCache(context, generation) }
        }

        override fun onVaultNodeDeleted(context: Context, nodeId: String) {
            MangaBooks.evictCache(context, "v:$nodeId")
        }
    })
    VaultManager.init(application)
    ContentStores.vault = VaultManager
    // 保险箱元数据加密桥：先注入实现与回调，媒体库 init 时才能解密/加密保险箱条目。
    VaultMetadataCiphers.cipher = VaultManager
    VaultMetadataCiphers.onUnlocked = { MediaLibrary.onVaultUnlocked() }
    VaultMetadataCiphers.onLocked = { MediaLibrary.onVaultLocked() }
    MediaLibrary.init(application)
    // 启动时在后台清理过期的漫画解包/归档缓存（TTL + 容量上限）
    Thread({
        runCatching { MangaBooks.pruneCache(application) }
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
