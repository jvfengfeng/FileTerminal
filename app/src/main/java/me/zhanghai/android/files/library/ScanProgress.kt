package me.zhanghai.android.files.library

/**
 * MediaScanner 扫描进度回调的节流纯逻辑：避免每文件/每目录都触发一次 UI 更新。
 * 规则：达到每 [THROTTLE_DIRS] 个目录的边界触发一次（含首批），或找到的候选数变化且累计
 * 已扫描目录数达到节流边界时一并刷新；结束时由调用方强制发最后一次（[shouldReport] 的
 * 目录数为 0 或总数达上限时返回 true），取消后立即停发。
 * 无 Android 依赖，可单测。 */
object ScanProgress {
    /** 每扫描多少个目录最多向 UI 报告一次进度（本地 DFS 计数）。 */
    const val THROTTLE_DIRS = 50

    /**
     * @param scannedDirs 本次扫描开始后已访问的目录数（>=1 时按取模判定；0 视为首批强制报告）
     * @param foundSoFar 当前已找到的候选数（仅用于边界判定携带，不额外触发）
     * @param cancelled 已取消时不再报告
     * @param finished 扫描已结束（达上限/耗尽）时强制报告最终状态
     */
    fun shouldReport(scannedDirs: Int, foundSoFar: Int, cancelled: Boolean, finished: Boolean): Boolean {
        if (cancelled) return false
        if (finished) return true
        if (scannedDirs <= 0) return true
        return scannedDirs % THROTTLE_DIRS == 0
    }

    /** 扫描结果的载体：部分结果 + 是否被取消。旧调用点直接用 .results 即可保持原行为。 */
    data class ScanOutcome(val results: List<MediaCandidate>, val cancelled: Boolean)
}
