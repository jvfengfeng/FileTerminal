package me.zhanghai.android.files.library

import java.util.Locale

/** 大文件清理纯逻辑（第 65 批）：阈值筛选、降序排序、选中总大小与扫描跳过规则。
 *  实际扫描（DFS / 进度 / 取消）在 UI 层调用方逐文件喂入候选；本文件不做 IO。 */
object LargeFileCleaner {

    const val THRESHOLD_100MB = 100L * 1024L * 1024L
    const val THRESHOLD_500MB = 500L * 1024L * 1024L
    const val THRESHOLD_1GB = 1024L * 1024L * 1024L

    /** 扫描上限：目录数与结果数，防止整盘扫描爆内存/长时间卡顿。 */
    const val MAX_DIRS = 30000
    const val MAX_RESULTS = 2000

    data class Option(val bytes: Long, val label: String)
    val OPTIONS: List<Option> = listOf(
        Option(THRESHOLD_100MB, "100 MB"),
        Option(THRESHOLD_500MB, "500 MB"),
        Option(THRESHOLD_1GB, "1 GB")
    )

    data class Candidate(
        val path: String,
        val name: String,
        val size: Long,
        val modifiedAt: Long
    )

    fun thresholdFor(label: String): Long = OPTIONS.firstOrNull { it.label == label }?.bytes ?: THRESHOLD_100MB

    fun labelFor(bytes: Long): String = OPTIONS.firstOrNull { it.bytes == bytes }?.label ?: formatSize(bytes)

    /** 是否应纳入候选：大小达阈值且名称非空。 */
    fun isLarge(size: Long, thresholdBytes: Long): Boolean = size >= thresholdBytes.coerceAtLeast(0L)

    /** 筛选达阈值并按大小降序（同大小按修改时间倒序、再路径升序稳定次序）。 */
    fun filterSort(candidates: List<Candidate>, thresholdBytes: Long): List<Candidate> {
        val t = thresholdBytes.coerceAtLeast(0L)
        return candidates.filter { isLarge(it.size, t) }
            .sortedWith(compareByDescending<Candidate> { it.size }.thenByDescending { it.modifiedAt }.thenBy { it.path })
    }

    // 第221批：选中总大小饱和累加，畸形超大候选不回绕负数冒充可释放（与缓存/占用口径一致）。
    fun saturatingTotal(sizes: List<Long>): Long = sizes.fold(0L) { acc, s -> CacheUsage.saturatingAdd(acc, s) }

    /** 选中总大小（只统计仍存在的路径，缺失路径计 0）。 */
    fun selectedTotal(candidates: List<Candidate>, selectedPaths: Set<String>): Long =
        saturatingTotal(candidates.filter { it.path in selectedPaths }.map { it.size.coerceAtLeast(0L) })

    /** 已选计数与可释放总大小文案。 */
    fun summary(candidates: List<Candidate>, selectedPaths: Set<String>): String {
        val n = candidates.count { it.path in selectedPaths }
        return "已选 " + n + " 项，可释放 " + formatSize(selectedTotal(candidates, selectedPaths))
    }

    /** 扫描跳过判定：隐藏文件/目录、Android 目录、符号链接不下钻。 */
    fun shouldSkip(name: String, isDirectory: Boolean, isSymbolicLink: Boolean): Boolean {
        if (isSymbolicLink) return true
        if (name.startsWith(".")) return true
        if (isDirectory && name == "Android") return true
        return false
    }

    fun formatSize(bytes: Long): String = MediaSize.format(bytes.coerceAtLeast(0L))

    fun formatModified(modifiedAt: Long): String {
        if (modifiedAt <= 0L) return "未知时间"
        return java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(java.util.Date(modifiedAt))
    }
}
