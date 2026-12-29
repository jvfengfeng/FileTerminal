package me.zhanghai.android.files.library

import java.util.Locale

/** 本地文件按类型智能清理纯逻辑（第 74 批）：在既有大文件清理助手候选之上按类别分组统计。
 *  归类口径（纯函数、不读盘）：扩展名 + 路径段（Screenshot/Screenshots/pictures/screenshots 目录、Download 目录大图）。
 *  类别：安装包（apk/xapk/apks/ipa？仅 Android 常见）、压缩包（zip/rar/7z/tar/gz/bz2/xz）、
 *  日志缓存（log/tmp/temp/cache/dump）、截图（图片且位于截图目录）、下载大图（图片且位于 Download 且 >= 大图阈值）、
 *  大文件（其余达阈值文件，沿用既有阈值门槛由调用方保证）、其他（不达任一类）。
 *  分组只统计占用与候选路径，不删除；移入本地回收站仍走 FileJobService.trash（既有链路）。 */
object TypedCleaner {
    const val LARGE_IMAGE_BYTES: Long = 2L * 1024L * 1024L

    enum class Category(val label: String) {
        INSTALLER("安装包"),
        ARCHIVE("压缩包"),
        LOG_CACHE("日志/缓存"),
        SCREENSHOT("截图"),
        LARGE_IMAGE("下载大图"),
        LARGE_FILE("大文件"),
        OTHER("其他")
    }

    data class Group(
        val category: Category,
        val candidates: List<LargeFileCleaner.Candidate>
    ) {
        // 第221批：组总大小饱和累加防回绕（与 LargeFileCleaner.selectedTotal 同口径）。
        val totalBytes: Long get() = LargeFileCleaner.saturatingTotal(candidates.map { it.size.coerceAtLeast(0L) })
        val count: Int get() = candidates.size
    }

    private val INSTALLER_EXT = setOf("apk", "xapk", "apks")
    private val ARCHIVE_EXT = setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz", "tgz")
    private val LOG_EXT = setOf("log", "tmp", "temp", "dump", "cache")
    private val IMAGE_EXT = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic", "heif")
    private val SCREENSHOT_DIRS = setOf("screenshot", "screenshots", "picture", "pictures")
    private val DOWNLOAD_DIRS = setOf("download", "downloads")

    fun extensionOf(name: String): String {
        val trimmed = name.trim().lowercase(Locale.ROOT)
        val dot = trimmed.lastIndexOf('.')
        if (dot <= 0 || dot == trimmed.length - 1) return ""
        return trimmed.substring(dot + 1)
    }

    fun isImageName(name: String): Boolean = extensionOf(name) in IMAGE_EXT

    /** 路径段（按 / 与 \\ 切分、转小写），用于截图/下载目录判定。 */
    fun pathSegments(path: String): List<String> =
        path.split('/', '\\').map { it.trim().lowercase(Locale.ROOT) }.filter { it.isNotEmpty() }

    fun isScreenshotPath(path: String): Boolean = pathSegments(path).any { it in SCREENSHOT_DIRS }

    fun isDownloadPath(path: String): Boolean = pathSegments(path).any { it in DOWNLOAD_DIRS }

    /** 单项归类（判定顺序：安装包 -> 压缩包 -> 日志缓存 -> 截图 -> 下载大图 -> OTHER；大文件类由分组层对达阈值余项标记）。 */
    fun categoryOf(candidate: LargeFileCleaner.Candidate): Category {
        val ext = extensionOf(candidate.name)
        if (ext in INSTALLER_EXT) return Category.INSTALLER
        if (ext in ARCHIVE_EXT) return Category.ARCHIVE
        if (ext in LOG_EXT) return Category.LOG_CACHE
        val size = candidate.size.coerceAtLeast(0L)
        if (isImageName(candidate.name)) {
            if (isScreenshotPath(candidate.path)) return Category.SCREENSHOT
            if (isDownloadPath(candidate.path) && size >= LARGE_IMAGE_BYTES) return Category.LARGE_IMAGE
        }
        // 路径含 cache/log 段且非图片的临时文件归日志缓存（在截图判定之后，避免截图被误吞）
        val segs = pathSegments(candidate.path)
        if (segs.any { it == "cache" || it == "log" || it == "logs" || it == "tmp" }) return Category.LOG_CACHE
        return Category.OTHER
    }

    /** 分组统计：按类别聚合（OTHER 中达阈值者改标大文件由调用方先行过滤时传入的候选决定——此处将 OTHER 且大小>=阈值者归大文件组）。
     *  空输入返回空列表；组内按大小降序、组间按总大小降序（同总大小按类别声明序）。 */
    fun groupsOf(candidates: List<LargeFileCleaner.Candidate>, thresholdBytes: Long): List<Group> {
        val t = thresholdBytes.coerceAtLeast(0L)
        val byCategory = LinkedHashMap<Category, MutableList<LargeFileCleaner.Candidate>>()
        for (c in candidates) {
            val cat = categoryOf(c).let { raw ->
                if (raw == Category.OTHER && c.size.coerceAtLeast(0L) >= t) Category.LARGE_FILE else raw
            }
            byCategory.getOrPut(cat) { ArrayList() }.add(c)
        }
        return byCategory.entries.map { (cat, list) ->
            Group(cat, list.sortedWith(compareByDescending<LargeFileCleaner.Candidate> { it.size }.thenByDescending { it.modifiedAt }.thenBy { it.path }))
        }.sortedWith(compareByDescending<Group> { it.totalBytes }.thenBy { it.category.ordinal })
    }

    /** 某组全部路径（勾选整组用）。 */
    fun groupPaths(group: Group): Set<String> = group.candidates.map { it.path }.toSet()

    /** 选中路径总大小（与 LargeFileCleaner.selectedTotal 同口径：仅统计候选内路径，负 size 钳 0；饱和累加见 LargeFileCleaner）。 */
    fun selectedTotal(candidates: List<LargeFileCleaner.Candidate>, selectedPaths: Set<String>): Long =
        LargeFileCleaner.saturatingTotal(candidates.filter { it.path in selectedPaths }.map { it.size.coerceAtLeast(0L) })

    fun groupSummary(group: Group, selectedPaths: Set<String>): String {
        val picked = group.candidates.count { it.path in selectedPaths }
        val pickedBytes = LargeFileCleaner.saturatingTotal(group.candidates.filter { it.path in selectedPaths }.map { it.size.coerceAtLeast(0L) })
        return group.category.label + "：" + group.count + " 项 · " + MediaSize.format(group.totalBytes.coerceAtLeast(0L)) +
            "（已选 " + picked + " 项，可释放 " + MediaSize.format(pickedBytes.coerceAtLeast(0L)) + "）"
    }

    fun summaryLine(groups: List<Group>, selectedPaths: Set<String>, candidates: List<LargeFileCleaner.Candidate>): String {
        val pickedBytes = selectedTotal(candidates, selectedPaths)
        val pickedCount = candidates.count { it.path in selectedPaths }
        return "已选 " + pickedCount + " 项，可释放 " + MediaSize.format(pickedBytes.coerceAtLeast(0L)) + " · 共 " + groups.size + " 组"
    }
}
