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
    // 第525批：标签芯片与分组筛选行读屏纯逻辑——视觉走 375 十二字/二十四字截断，读屏须回完整原名，否则长标签同前缀不可分；
    // 标签芯片沿既有口径拼计数（规范化 trim、负数钳零与视觉同源），分组行只报分组筛选加完整组名；空名回空串不拼空引号。
    fun tagChipContentDescription525(tag: String?, count: Int): String {
        val raw = tag?.trim().orEmpty()
        if (raw.isEmpty()) return ""
        return raw + "，" + count.coerceAtLeast(0) + " 项"
    }
    // 第546批：状态筛选芯片读屏纯逻辑——Material FilterChip 选中态由框架承载，
    // 但「收藏」筛选与「收藏置顶」开关同屏同词，读屏只听收藏二字不可分辨是筛选还是排序；
    // 此口径对收藏态回「收藏筛选，已选中/未选中」，其余筛选沿框架选中态回空串由调用方不设（口径保持最小）。
    fun filterChipStateDescription546(filterLabel: String?, selected: Boolean): String {
        val raw546 = filterLabel?.trim().orEmpty()
        return if (raw546 == "收藏") if (selected) "收藏筛选，已选中" else "收藏筛选，未选中" else ""
    }
    fun groupFilterContentDescription525(name: String?): String {
        val raw = name?.trim().orEmpty()
        return if (raw.isEmpty()) "" else "分组筛选：" + raw
    }
    fun groupFilterName375(name: String?): String {
        val raw = name?.trim().orEmpty()
        val limit = 24
        if (raw.length <= limit) return raw
        return raw.take(limit - 1) + "…"
    }
}
