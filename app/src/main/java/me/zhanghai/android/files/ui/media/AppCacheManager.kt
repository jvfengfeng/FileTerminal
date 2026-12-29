package me.zhanghai.android.files.ui.media

import android.content.Context
import me.zhanghai.android.files.library.CacheUsage
import me.zhanghai.android.files.reader.MangaBooks
import java.io.File

/**
 * 应用缓存统计与清理（第 54 批）：仅操作 cacheDir 下的 manga / open_cache / 其它子目录，
 * 绝不触碰 filesDir 中的保险箱加密数据、library.json、阅读进度与偏好。
 * 统计在后台线程调用（带上限防卡死）；清理在后台线程逐目录删除，删失败如实计数。
 */
object AppCacheManager {
    fun scan(context: Context): List<CacheUsage.Stat> {
        val root = context.cacheDir
        val children = root.listFiles()?.toList().orEmpty()
        val entries = ArrayList<Triple<String, Long, Int>>()
        // cacheDir 根下散文件归入 OTHER（以空名占位目录计入）
        var strayBytes = 0L
        var strayFiles = 0
        for (f in children) {
            if (f.isDirectory) {
                val (b, c) = CacheUsage.scanDir(f)
                entries += Triple(f.name, b, c)
            } else if (f.isFile) {
                strayBytes += runCatching { f.length() }.getOrDefault(0)
                strayFiles++
            }
        }
        if (strayFiles > 0) entries += Triple("", strayBytes, strayFiles)
        return CacheUsage.summarize(entries)
    }

    data class ClearResult(val deletedDirs: Int, val failedDirs: Int, val freedApproxBytes: Long)

    // 第221批：清漫画类缓存前先推进保险箱缓存代次并清保险箱内存缩略图，避免删目录后正在阅读的保险箱
    // 解包书仍持有旧代次路径继续读（读不到才重解包），且防止清后迟到回填复活锁定态图；本地漫画下次重解包口径不变。
    fun prepareClear(context: Context, category: CacheUsage.Category?) {
        if (category == null || category == CacheUsage.Category.MANGA) {
            runCatching { MangaBooks.newVaultGeneration() }
            runCatching { MediaThumbnails.clearVault() }
        }
    }

    /** 清理指定分类（null=全部三类）；只删对应 cacheDir 子目录内容。漫画缓存被清后下次打开会重新解包，不崩。 */
    fun clear(context: Context, category: CacheUsage.Category?): ClearResult {
        prepareClear(context, category)
        val root = context.cacheDir
        var deleted = 0
        var failed = 0
        var freed = 0L
        val targets = mutableListOf<File>()
        val children = root.listFiles()?.toList().orEmpty()
        for (f in children) {
            val cat = when (f.name) {
                CacheUsage.Category.MANGA.dirName -> CacheUsage.Category.MANGA
                CacheUsage.Category.OPEN_CACHE.dirName -> CacheUsage.Category.OPEN_CACHE
                else -> if (f.isDirectory) CacheUsage.Category.OTHER else CacheUsage.Category.OTHER
            }
            if (category == null || cat == category) targets += f
        }
        // 漫画解包是 @Synchronized 的 prune 路径；先尽力回收缩略图内存缓存，再删磁盘目录（保险箱代次已在 prepareClear 推进）。
        runCatching { MediaThumbnails.clearAll() }
        for (dir in targets) {
            val before = if (dir.isDirectory) CacheUsage.scanDir(dir).first else runCatching { dir.length() }.getOrDefault(0)
            val ok = runCatching { if (dir.isDirectory) dir.deleteRecursively() else dir.delete() }.getOrDefault(false) && !dir.exists()
            if (ok) { deleted++; freed += before } else failed++
        }
        // 本地漫画进度/偏好不受影响；保险箱漫画缓存若被清，下次打开按现有逻辑重新解密解包。
        MangaBooks.pruneCache(context.applicationContext)
        return ClearResult(deleted, failed, freed)
    }
}
