package me.zhanghai.android.files.library

import me.zhanghai.android.files.core.SaturatingMath
import java.io.File
import java.util.Locale

/** 缓存占用统计的纯逻辑（第 54 批）：格式化与分类汇总，不触 Android 类型。 */
object CacheUsage {
    const val MAX_FILES_PER_CATEGORY = 200_000
    const val MAX_DIRS_PER_CATEGORY = 20_000

    enum class Category(val label: String, val dirName: String?) {
        MANGA("漫画解包缓存", "manga"),
        OPEN_CACHE("打开文件缓存", "open_cache"),
        OTHER("其它缓存", null);
    }

    // ---- 第141批：字节累加饱和口径委托 core.SaturatingMath（三层共用，防 vault→library 反向依赖）----
    fun saturatingAdd(a: Long, b: Long): Long = SaturatingMath.add(a, b)

    data class Stat(val category: Category, val bytes: Long, val fileCount: Int, val truncated: Boolean = false)

    fun totalLine399(stats: List<Stat>): String = "合计 " + format(totalBytes(stats)) + " · " + totalFiles(stats) + " 个文件"

    fun statusLine399(busy: Boolean, hasStats: Boolean): String = when {
        busy && !hasStats -> "正在统计缓存…"
        busy -> "正在清理缓存…"
        else -> ""
    }

    fun allClearEnabled399(busy: Boolean, stats: List<Stat>): Boolean = !busy && totalBytes(stats) > 0L

    fun totalBytes(stats: List<Stat>): Long = stats.fold(0L) { acc, st -> saturatingAdd(acc, st.bytes) }
    // 第221批：文件数合计饱和到 Int.MAX_VALUE，畸形大计数不回绕负数（与字节口径一致）。
    fun totalFiles(stats: List<Stat>): Int =
        stats.fold(0) { acc, st -> val n = st.fileCount.coerceAtLeast(0); if (acc > Int.MAX_VALUE - n) Int.MAX_VALUE else acc + n }

    /** 格式化：0 -> "0 B"；1023 -> "1023 B"；恰好 1KB -> "1.0 KB"；1MB 边界同理；超大值进位到 GB/TB。 */
    fun format(bytes: Long): String {
        if (bytes <= 0) return "0 B"
        if (bytes < 1024) return "$bytes B"
        val units = listOf("KB", "MB", "GB", "TB")
        var v = bytes.toDouble()
        var unit = "B"
        for (u in units) {
            if (v < 1024.0) break
            v /= 1024.0
            unit = u
        }
        return String.format(Locale.ROOT, "%.1f %s", v, unit)
    }

    /** 把 cacheDir 下各子目录的 (名称, 字节, 文件数) 归入分类并汇总（纯逻辑，IO 在调用方）。 */
    // 第219批：打开文件缓存过期判定（纯逻辑）。归档外部打开的临时副本落在 open_cache 且无生产侧清理，长期只增；按最近修改时间超期才删，避免误删正被外部查看器持有的副本。
    const val OPEN_CACHE_MAX_AGE_MS: Long = 7L * 24L * 60L * 60L * 1000L

    fun isOpenCacheExpired(lastModified: Long, now: Long): Boolean {
        if (lastModified <= 0L) return false
        if (now < lastModified) return false
        return now - lastModified > OPEN_CACHE_MAX_AGE_MS
    }

    fun summarize(entries: List<Triple<String, Long, Int>>): List<Stat> {
        val byCat = LinkedHashMap<Category, Pair<Long, Int>>()
        for ((name, bytes, count) in entries) {
            val cat = when (name) {
                Category.MANGA.dirName -> Category.MANGA
                Category.OPEN_CACHE.dirName -> Category.OPEN_CACHE
                else -> Category.OTHER
            }
            val cur = byCat[cat] ?: (0L to 0)
            byCat[cat] = saturatingAdd(cur.first, bytes) to (cur.second + count.coerceAtLeast(0))
        }
        val out = mutableListOf<Stat>()
        for (cat in Category.values()) {
            val (b, c) = byCat[cat] ?: (0L to 0)
            out += Stat(cat, b, c)
        }
        return out
    }

    // 第221批：符号链接判定（纯 IO 辅助）：指向别处的条目不跟随，避免环与重复计量；读取失败按非链接保守处理走既有口径。
    fun isSymbolicLink(file: File): Boolean =
        runCatching { java.nio.file.Files.isSymbolicLink(file.toPath()) }.getOrDefault(false)

    /** 统计单个目录（后台线程调用）：文件数/目录数超上限即停，避免超大目录卡死。
     *  第221批：符号链接不跟随（链向目录不下钻、链向文件不计量，与 FolderUsage 口径一致，原实现跟随链接会重复计量甚至成环打满上限）；
     *  字节累加走饱和口径防回绕；根本身为链接时按 0 计不跟随。 */
    fun scanDir(root: File): Pair<Long, Int> {
        val full = scanDirFull(root)
        return full.bytes to full.fileCount
    }

    data class DirScan(val bytes: Long, val fileCount: Int, val truncated: Boolean)

    /** 同 scanDir，但回传是否因上限截断（供上层汇总标记部分统计，避免把截断值当精确占用展示）。 */
    fun scanDirFull(root: File): DirScan {
        if (!root.exists()) return DirScan(0L, 0, false)
        if (isSymbolicLink(root)) return DirScan(0L, 0, false)
        if (root.isFile) return DirScan(runCatching { root.length() }.getOrDefault(0L).coerceAtLeast(0L), 1, false)
        var bytes = 0L
        var files = 0
        var dirs = 0
        var truncated = false
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (!stack.isEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (f in children) {
                if (isSymbolicLink(f)) continue
                if (f.isDirectory) {
                    dirs++
                    if (dirs <= MAX_DIRS_PER_CATEGORY) stack.add(f)
                } else if (f.isFile) {
                    bytes = saturatingAdd(bytes, runCatching { f.length() }.getOrDefault(0L))
                    files++
                }
                if (files >= MAX_FILES_PER_CATEGORY || dirs >= MAX_DIRS_PER_CATEGORY) { truncated = true; break }
            }
            if (truncated) break
        }
        return DirScan(bytes, files, truncated)
    }
}
