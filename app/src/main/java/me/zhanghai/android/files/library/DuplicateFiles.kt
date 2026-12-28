package me.zhanghai.android.files.library

import java.util.Locale

object DuplicateFiles {
    const val MAX_DIRS = 30000
    const val SAMPLE_BLOCK_BYTES = 64 * 1024
    const val LARGE_FILE_BYTES = 1024L * 1024L

    data class Entry(
        val path: String,
        val name: String,
        val size: Long,
        val modifiedAt: Long,
        val fullHash: String
    )

    data class Group(
        val hash: String,
        val size: Long,
        val files: List<Entry>,
        val keepPath: String,
        val redundantPaths: List<String>,
        val reclaimableBytes: Long
    ) {
        val count: Int get() = files.size
    }

    fun sameSizeCandidates(entries: List<Entry>): List<Entry> {
        val counts = HashMap<Long, Int>()
        for (entry in entries) {
            val size = entry.size.coerceAtLeast(0L)
            counts[size] = (counts[size] ?: 0) + 1
        }
        return entries.filter { (counts[it.size.coerceAtLeast(0L)] ?: 0) >= 2 }
    }

    fun keepPathOf(files: List<Entry>): String? {
        if (files.isEmpty()) return null
        return files.minWithOrNull(
            compareBy<Entry> { it.modifiedAt }
                .thenBy { it.path.length }
                .thenBy { it.path }
        )?.path
    }

    fun groups(entries: List<Entry>): List<Group> {
        // 第138批：空文件（size<=0）不入重复组——空文件无可释放空间，且其全同哈希
        // （e3b0…）会把整个存储的空文件误报成一组「可释放 0」，徒增误选删除风险。
        val byHash = LinkedHashMap<String, MutableList<Entry>>()
        for (entry in entries) {
            if (entry.fullHash.isBlank() || entry.size <= 0L) continue
            val list = byHash.getOrPut(entry.fullHash) { mutableListOf() }
            list.add(entry)
        }
        val out = ArrayList<Group>()
        for ((hash, files) in byHash) {
            if (files.size < 2) continue
            val keepPath = keepPathOf(files) ?: continue
            val redundant = files.map { it.path }.filter { it != keepPath }
            val size = files.firstOrNull { it.path == keepPath }?.size?.coerceAtLeast(0L) ?: 0L
            out.add(Group(hash, size, files.toList(), keepPath, redundant, size * redundant.size.toLong()))
        }
        return out.sortedWith(
            compareByDescending<Group> { it.reclaimableBytes }
                .thenBy { it.hash }
        )
    }

    fun redundantPaths(groups: List<Group>): Set<String> {
        val out = LinkedHashSet<String>()
        for (group in groups) out.addAll(group.redundantPaths)
        return out
    }

    fun reclaimableOf(groups: List<Group>, selectedPaths: Set<String>): Long {
        var total = 0L
        for (group in groups) {
            for (entry in group.files) {
                if (entry.path != group.keepPath && entry.path in selectedPaths) {
                    total += entry.size.coerceAtLeast(0L)
                }
            }
        }
        return total
    }

    fun totalReclaimable(groups: List<Group>): Long = groups.sumOf { it.reclaimableBytes.coerceAtLeast(0L) }

    fun summary(groups: List<Group>, selectedPaths: Set<String>): String {
        var selectedCount = 0
        for (group in groups) {
            selectedCount += group.redundantPaths.count { it in selectedPaths }
        }
        return "已选 " + selectedCount + " 个多余副本，可释放 " + MediaSize.format(reclaimableOf(groups, selectedPaths))
    }

    fun formatSize(bytes: Long): String = MediaSize.format(bytes.coerceAtLeast(0L))

    // ---- 第138批：样本/全哈希扫描中途变化判定（纯逻辑）----
    /** 扫描中途文件长度变化的一致性判定：两次读到（枚举时长度 / 样本时长度）不一致即视为已变，整项跳过不入组。
     *  两者均 <=0（未知/空）视为一致由调用方按空文件排除，此处仅比对正数长度。 */
    fun sizeUnchanged(expected: Long, actual: Long): Boolean =
        expected <= 0L || actual <= 0L || expected == actual

    // 全哈希读完字节数与枚举长度的一致判定（第175批）：枚举时长度为正时，实际读取必须一致才入组；
    // 枚举长度非正（未知）与 sizeUnchanged 同样放行，由调用方的空文件排除兜底。
    fun fullReadConsistent(expected: Long, actualRead: Long): Boolean =
        expected <= 0L || expected == actualRead

    /** 样本哈希采样范围：返回需读的字节区间 [start, end) 列表（首块 + 尾块，短文件只读一遍）。
     *  size<=0 时为空区间（调用方应按空文件跳过）；尾块起点钳到 [0, size)。 */
    fun sampleRanges(size: Long): List<LongRange> {
        if (size <= 0L) return emptyList()
        val block = SAMPLE_BLOCK_BYTES.toLong()
        val headEnd = minOf(size, block)
        if (size <= block) return listOf(0L until headEnd)
        val tailStart = (size - block).coerceIn(0L, size)
        return listOf(0L until headEnd, tailStart until size)
    }

    /** 批量移入回收站结果文案：部分失败时明确已移/未移数，不谎报全量释放。 */
    fun trashResultText(moved: Int, requested: Int): String =
        if (moved >= requested) "已移入回收站 " + moved + " 项"
        else "已移入回收站 " + moved + " 项（另有 " + (requested - moved) + " 项未移入，可能已被删除或移动，可重新扫描）"

    fun formatModified(modifiedAt: Long): String {
        if (modifiedAt <= 0L) return "未知时间"
        return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(java.util.Date(modifiedAt))
    }

    fun shouldSkip(name: String, isDirectory: Boolean, isSymbolicLink: Boolean): Boolean {
        if (isSymbolicLink) return true
        if (name.startsWith(".")) return true
        if (isDirectory && name == "Android") return true
        return false
    }
}
