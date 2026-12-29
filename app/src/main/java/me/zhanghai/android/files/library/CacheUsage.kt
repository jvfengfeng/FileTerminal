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

    fun totalBytes(stats: List<Stat>): Long = stats.fold(0L) { acc, st -> saturatingAdd(acc, st.bytes) }
    fun totalFiles(stats: List<Stat>): Int = stats.sumOf { it.fileCount.coerceAtLeast(0) }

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

    /** 统计单个目录（后台线程调用）：文件数/目录数超上限即停并标记 truncated，避免超大目录卡死。 */
    fun scanDir(root: File): Pair<Long, Int> {
        if (!root.exists()) return 0L to 0
        if (root.isFile) return root.length() to 1
        var bytes = 0L
        var files = 0
        var dirs = 0
        val stack = ArrayDeque<File>()
        stack.add(root)
        while (!stack.isEmpty()) {
            val dir = stack.removeLast()
            val children = dir.listFiles() ?: continue
            for (f in children) {
                if (f.isDirectory) {
                    dirs++
                    if (dirs <= MAX_DIRS_PER_CATEGORY) stack.add(f)
                } else if (f.isFile) {
                    bytes += runCatching { f.length() }.getOrDefault(0)
                    files++
                }
                if (files >= MAX_FILES_PER_CATEGORY || dirs >= MAX_DIRS_PER_CATEGORY) break
            }
            if (files >= MAX_FILES_PER_CATEGORY || dirs >= MAX_DIRS_PER_CATEGORY) break
        }
        return bytes to files
    }
}
