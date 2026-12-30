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
            // 第291批：同哈希组内尺寸须一致才入组。正常全哈希同内容必同尺寸，此守卫防调用方混入
            // 样本哈希或尺寸未校准条目时同哈希不同尺寸被误报为可释放副本：按主导尺寸子组入组，
            // 少数派不同尺寸条目剔除不入组，主导子组不足两条则整组跳过。
            val sizeCounts = HashMap<Long, Int>()
            for (entry in files) {
                val s = entry.size.coerceAtLeast(0L)
                sizeCounts[s] = (sizeCounts[s] ?: 0) + 1
            }
            val dominantSize = sizeCounts.entries.maxByOrNull { it.value }?.key ?: continue
            val sameSizeFiles = files.filter { it.size.coerceAtLeast(0L) == dominantSize }
            if (sameSizeFiles.size < 2) continue
            val keepPath = keepPathOf(sameSizeFiles) ?: continue
            val redundant = sameSizeFiles.map { it.path }.filter { it != keepPath }
            val size = sameSizeFiles.firstOrNull { it.path == keepPath }?.size?.coerceAtLeast(0L) ?: 0L
            out.add(Group(hash, size, sameSizeFiles.toList(), keepPath, redundant, size * redundant.size.toLong()))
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

    /** 第232批：同一 inode 的硬链接路径集合判定：硬链接多路径共享同一数据，计为重复并批量删除冗余名会误删同一数据的全部路径而非释放副本空间。
     *  调用方以 (设备号, inode 号) 字符串入组前去重，本函数仅判两路径是否同 inode（大小写敏感精确相等），纯逻辑供单测。 */
    fun isSameInode(aDevice: Long, aInode: Long, bDevice: Long, bInode: Long): Boolean =
        aDevice == bDevice && aInode == bInode && aInode > 0L

    /** 第232批：硬链接去重后的条目保留口径：同组同哈希内同 inode 只保留路径字典序首条，其余同 inode 路径剔除不入组、不计可释放。
     *  入参为同哈希组内条目与各自的 inodeKey（设备:inode 文本，调用方以提供方 fileKey 拼出），未知 key（空串）按各自独立处理不合并。 */
    fun dedupeHardlinks(entries: List<Entry>, inodeKeyOf: (Entry) -> String): List<Entry> {
        val seen = HashSet<String>()
        val out = ArrayList<Entry>(entries.size)
        for (entry in entries.sortedBy { it.path }) {
            val key = inodeKeyOf(entry)
            if (key.isNotEmpty() && !seen.add(key)) continue
            out.add(entry)
        }
        return out
    }

    /** 第232批：扫描中文件被改名到新路径时的入组校验口径：条目路径与当前实际路径不一致（旧路径已不存在）整项跳过，
     *  避免以枚举旧路径哈希新内容或按旧路径批量删除已改名文件。exists 由调用方以 File.exists 现测传入。 */
    fun isEntryPathStale(entryPath: String, existsNow: Boolean): Boolean =
        entryPath.isNotEmpty() && !existsNow

    // Batch 316: zero-read guard for sample reads. A read returning 0 mid-range is not EOF;
    // only a bounded run of zero reads is tolerated before treating the entry as changed or unreadable.
    const val MAX_CONSECUTIVE_ZERO_READS = 1000

    fun shouldAbortZeroReads(consecutiveZeroReads: Int): Boolean =
        consecutiveZeroReads > MAX_CONSECUTIVE_ZERO_READS
}
