package me.zhanghai.android.files.library

import java.io.File
import java.util.Locale

/**
 * 文件夹占用分析纯逻辑（第 57 批）：统计聚合、子项排行、占总比例；大小格式化复用 CacheUsage.format，不重复实现。
 * 扫描在后台线程进行：符号链接不跟随（本身按 0 字节列入直属子项、不计入文件数，避免环与重复计量）；
 * 无权访问的子目录跳过并计数，不中断整体扫描。
 */
object FolderUsage {
    const val MAX_VISITED_ENTRIES = 1_000_000

    data class ChildStat(
        val name: String,
        val absolutePath: String,
        val isDirectory: Boolean,
        val bytes: Long,
        val fileCount: Int,
        val dirCount: Int,
        val skippedDirs: Int
    )

    data class Totals(val bytes: Long, val fileCount: Int, val dirCount: Int, val skippedDirs: Int)

    data class Analysis(
        val rootPath: String,
        val rootName: String,
        val totalBytes: Long,
        val fileCount: Int,
        val dirCount: Int,
        val skippedDirs: Int,
        val truncated: Boolean,
        val children: List<ChildStat>
    )

    fun aggregate(children: List<ChildStat>): Totals {
        var bytes = 0L
        var files = 0
        var dirs = 0
        var skipped = 0
        for (c in children) {
            // 第141批：饱和累加（畸形超大条目不回绕负数）
            bytes = CacheUsage.saturatingAdd(bytes, c.bytes)
            files += c.fileCount.coerceAtLeast(0)
            dirs += c.dirCount.coerceAtLeast(0)
            skipped += c.skippedDirs.coerceAtLeast(0)
        }
        return Totals(bytes, files, dirs, skipped)
    }

    fun rankChildren(children: List<ChildStat>): List<ChildStat> =
        children.sortedWith(
            compareByDescending<ChildStat> { it.bytes.coerceAtLeast(0L) }
                .thenBy { it.name.lowercase(Locale.ROOT) }
        )

    fun ratio(childBytes: Long, totalBytes: Long): Float {
        if (totalBytes <= 0L || childBytes <= 0L) return 0f
        return (childBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
    }

    fun percentText(childBytes: Long, totalBytes: Long): String =
        String.format(Locale.ROOT, "%.1f%%", ratio(childBytes, totalBytes) * 100f)

    /** 第141批：百分比合计口径——每项以 %.1f 独立四舍五入，合计可能为 99.9/100.1 等非 100 属预期舍入差；
     *  本函数仅供界面在极端合计偏差时的一句说明，不改既有逐项显示口径（Batch55 锁）。 */
    fun percentNote(): String = "百分比为各项独立计算，合计可能因四舍五入略有偏差"

    // 第545批：子项整行读屏纯逻辑——行名单行省略长名只剩可见尾、前缀目录/文件与条目数当前不可见，
    // 行 TextView 无整句读屏时同名不可分辨。此口径拼一行整句「完整名，大小，占比」（有直属条目数时加「，含 N 个文件、M 个文件夹」段），
    // 空名回大小占比段；视觉省略与 percentText 舍入口径不变（141 独立四舍五入）。
    fun childLineContentDescription545(name: String?, bytes: Long, totalBytes: Long, fileCount: Int, dirCount: Int): String {
        val name545 = name?.trim().orEmpty()
        val parts545 = ArrayList<String>()
        if (name545.isNotEmpty()) parts545.add(name545)
        parts545.add(sizeText(bytes))
        parts545.add(percentText(bytes, totalBytes))
        val files545 = fileCount.coerceAtLeast(0)
        val dirs545 = dirCount.coerceAtLeast(0)
        if (files545 + dirs545 > 0) parts545.add("含 " + files545 + " 个文件、" + dirs545 + " 个文件夹")
        return parts545.joinToString("，")
    }
    fun sizeText(bytes: Long): String = CacheUsage.format(bytes.coerceAtLeast(0L))

    fun summaryText(totalBytes: Long, fileCount: Int, dirCount: Int, skippedDirs: Int): String {
        val base = "共 " + sizeText(totalBytes) + "，" + fileCount.coerceAtLeast(0) +
            " 个文件，" + dirCount.coerceAtLeast(0) + " 个文件夹"
        return if (skippedDirs > 0) base + "（跳过 " + skippedDirs + " 个无权访问的子目录）" else base
    }

    // 第545批：总览行整句读屏纯逻辑——summaryText 拼「共 X，N 个文件，M 个文件夹（跳过 …）」为视觉行、
    // TextView 无整句读屏时省略长尾折外；此口径与 summaryText 同源（仅文件名类无，空计数钳零同口径），
    // 供总览行 contentDescription 承接，视觉长行不变。
    fun summaryContentDescription545(totalBytes: Long, fileCount: Int, dirCount: Int, skippedDirs: Int): String =
        summaryText(totalBytes, fileCount, dirCount, skippedDirs)
    // 第545批：扫描中行整句读屏纯逻辑——「正在统计，已扫描 N 项…」 + 取消中态；Count 负钳零、空回动词句，
    // 供 scanning 行 Text 的 contentDescription 承接（行内数字 TextView 逐行读不全句时同源整句）。
    fun scanningContentDescription545(visited: Int): String = "正在统计，已扫描 " + visited.coerceAtLeast(0) + " 项…"
    private class ChildAcc(val name: String, val path: String, val isDir: Boolean) {
        var bytes = 0L
        var files = 0
        var dirs = 0
        var skipped = 0
    }

    private data class Frame(val dir: File, val topIndex: Int)

    /**
     * 后台递归统计：迭代栈遍历（避免深层目录递归溢出），按直属子项聚合子树大小。
     * onProgress 每 200 个条目回调已扫条目数；取消时立即返回 null（调用方按已取消处理，不展示半成品）。
     */
    fun scan(
        rootPath: String,
        rootName: String,
        onProgress: ((visited: Int) -> Unit)? = null,
        isCancelled: () -> Boolean = { false }
    ): Analysis? {
        val root = File(rootPath)
        if (!root.exists()) {
            return Analysis(rootPath, rootName, 0L, 0, 0, 0, false, emptyList())
        }
        if (root.isFile) {
            val len = runCatching { root.length() }.getOrDefault(0L).coerceAtLeast(0L)
            return Analysis(rootPath, rootName, len, 1, 0, 0, false, emptyList())
        }
        val childStats = mutableListOf<ChildAcc>()
        val stack = ArrayDeque<Frame>()
        stack.add(Frame(root, -1))
        var visited = 0
        var truncated = false
        var rootSkipped = 0
        outer@ while (!stack.isEmpty()) {
            if (isCancelled()) return null
            val frame = stack.removeLast()
            val children = frame.dir.listFiles()
            if (children == null) {
                if (frame.topIndex >= 0) childStats[frame.topIndex].skipped++ else rootSkipped++
                continue
            }
            val parentCanonical = runCatching { frame.dir.canonicalPath }
                .getOrDefault(frame.dir.absolutePath)
            for (child in children) {
                if (isCancelled()) return null
                visited++
                if (visited > MAX_VISITED_ENTRIES) { truncated = true; break@outer }
                if (onProgress != null && visited % 200 == 0) onProgress(visited)
                val isLink = runCatching {
                    child.canonicalPath != parentCanonical + "/" + child.name
                }.getOrDefault(false)
                var top = frame.topIndex
                if (top < 0) {
                    top = childStats.size
                    childStats.add(ChildAcc(child.name, child.absolutePath, child.isDirectory && !isLink))
                }
                if (isLink) continue
                val acc = childStats[top]
                if (child.isDirectory) {
                    acc.dirs++
                    stack.add(Frame(child, top))
                } else if (child.isFile) {
                    // 第141批：扫描中文件增删只影响本次快照（length 读不到按 0、已删除文件 listFiles 后消失自然不计）；
                    // 累加用饱和口径防回绕，总量以 aggregate(children) 复算为准与子项合计一致。
                    acc.bytes = CacheUsage.saturatingAdd(acc.bytes, runCatching { child.length() }.getOrDefault(0L))
                    acc.files++
                } else {
                    acc.files++
                }
            }
        }
        val children = childStats.map {
            ChildStat(it.name, it.path, it.isDir, it.bytes, it.files, it.dirs, it.skipped)
        }
        val totals = aggregate(children)
        return Analysis(
            rootPath, rootName, totals.bytes, totals.fileCount, totals.dirCount,
            totals.skippedDirs + rootSkipped, truncated, rankChildren(children)
        )
    }
}
