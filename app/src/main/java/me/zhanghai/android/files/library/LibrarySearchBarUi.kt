package me.zhanghai.android.files.library

// 第375批：媒体库搜索框清除入口与标签芯片长标签纯逻辑。
// 搜索框此前只有前导搜索图标、无尾随清除钮；标签芯片此前全量拼名无截断。
// 下列口径只管显隐与展示文案，筛选与搜索的权威值不变。
object LibrarySearchBarUi {
    const val TAG_DISPLAY_LIMIT375 = 12
    fun shouldShowSearchClear375(fieldText: String?): Boolean = !fieldText.isNullOrEmpty()
    fun tagChipLabel375(tag: String?, count: Int): String {
        val raw = tag?.trim().orEmpty()
        val safeCount = count.coerceAtLeast(0)
        if (raw.length <= TAG_DISPLAY_LIMIT375) return "# " + raw + " · " + safeCount
        return "# " + raw.take(TAG_DISPLAY_LIMIT375 - 1) + "…" + " · " + safeCount
    }
    // Batch451 toolbar stats pure logic (per-type page scope).
    fun toolbarStatsText451(totalCount: Int, readingCount: Int, finishedCount: Int, percentKnown: Int, avgPercent: Int, totalSpentMs: Long, spentText: String, multiSelect: Boolean): String {
        if (multiSelect) return ""
        val safeTotal451 = totalCount.coerceAtLeast(0)
        val safePercentKnown451 = percentKnown.coerceAtLeast(0)
        val safeAvg451 = avgPercent.coerceAtLeast(0)
        val safeSpentText451 = spentText.trim()
        val base451 = "共 " + safeTotal451 + " 项 · 进行中 " + readingCount.coerceAtLeast(0) + " · 已读完 " + finishedCount.coerceAtLeast(0)
        val withPercent451 = if (safePercentKnown451 > 0) base451 + " · 平均 " + safeAvg451 + "%" else base451
        return if (totalSpentMs > 0L && safeSpentText451.isNotEmpty()) withPercent451 + " · 累计时长 " + safeSpentText451 else withPercent451
    }
    // Batch451 stale group filter pure logic; missing group resolves to null by caller.
    fun groupFilterClearsWhenMissing451(groupId: String?, groupExists: Boolean): Boolean = groupId != null && !groupExists
    // Batch451 group filter clear scope hint pure logic.
    fun groupFilterHint451(hasGroupFilter: Boolean): String = if (hasGroupFilter) "仅未分组区按此分组筛选；分组区拼贴保持原样" else ""
    fun groupFilterName375(name: String?): String {
        val raw = name?.trim().orEmpty()
        val limit = 24
        if (raw.length <= limit) return raw
        return raw.take(limit - 1) + "…"
    }
}
