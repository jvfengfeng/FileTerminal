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
        val byHash = LinkedHashMap<String, MutableList<Entry>>()
        for (entry in entries) {
            if (entry.fullHash.isBlank()) continue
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
