package me.zhanghai.android.files.library

/**
 * 响应式布局纯判定（第 92 批）：只做宽度/高度数值判定，供横屏/窄屏/分屏/大屏自适应复用。
 * 不含 Compose/Android 依赖，便于单测；调用方用 LocalConfiguration 的 dp 数值传入。
 */
object ResponsiveLayout {

    /** 网格最小列宽（dp）：卡片低于此宽度即减少列数，避免过窄裁切。 */
    const val MIN_CARD_WIDTH_DP: Int = 120

    /** 窄屏阈值（dp）：小于此值视为分屏/小窗窄宽。 */
    const val NARROW_WIDTH_DP: Int = 420

    /**
     * 按可用宽度与期望列数计算实际列数：
     * 期望至少 MIN_CARD_WIDTH_DP/dp 一列时不增列；宽度不足以撑满期望列数时降列到能保证最小卡宽的最大列数，
     * 下限 1。可用宽度<=0（未测量）回退期望列数。期望列数<=0 回退 1。
     * 例：期望 4 列、宽 360、间距 8、内边距 24：可用内容 336；336/4=84<120 → 336/120 向下=2 列（两列 164dp/列）。
     */
    fun columnsForWidth(availableWidthDp: Int, desiredColumns: Int, horizontalSpacingDp: Int, contentPaddingDp: Int): Int {
        val desired = desiredColumns.coerceAtLeast(1)
        if (availableWidthDp <= 0) return desired
        val contentWidth = (availableWidthDp - contentPaddingDp).coerceAtLeast(0)
        if (contentWidth <= 0) return 1
        val spacing = spacingTotal(desired, horizontalSpacingDp)
        if (contentWidth - spacing >= desired * MIN_CARD_WIDTH_DP) return desired
        // 逐列下探：找满足最小卡宽的最大列数（上限 desired，下限 1）
        for (cols in desired - 1 downTo 1) {
            val usable = contentWidth - spacingTotal(cols, horizontalSpacingDp)
            if (usable >= cols * MIN_CARD_WIDTH_DP) return cols
        }
        return 1
    }

    private fun spacingTotal(columns: Int, spacingDp: Int): Int =
        if (columns <= 1) 0 else spacingDp.coerceAtLeast(0) * (columns - 1)

    /** 是否窄屏（分屏小窗/折叠小宽）：availableWidthDp>0 且 < NARROW_WIDTH_DP。未测量（<=0）不判窄。 */
    fun isNarrowWidth(availableWidthDp: Int): Boolean =
        availableWidthDp > 0 && availableWidthDp < NARROW_WIDTH_DP

    /**
     * 弹窗/设置面板最大高度（dp）：取 min(期望上限, 屏幕高 * ratio)，且不低于下限（避免横屏矮高时面板过小不可用）。
     * ratioPercent 为百分比整数（56=56%），钳制到 30..90；下限固定 240dp。
     * 例：期望 520、屏高 360（横屏）、56% → 201→钳到下限 240；屏高 800 → 448。
     */
    fun dialogMaxHeightDp(desiredMaxDp: Int, screenHeightDp: Int, ratioPercent: Int): Int {
        val floor = 240
        val desired = desiredMaxDp.coerceAtLeast(1)
        if (screenHeightDp <= 0) return maxOf(desired, floor)
        val ratio = ratioPercent.coerceIn(30, 90)
        val byScreen = (screenHeightDp * ratio) / 100
        val capped = minOf(desired, maxOf(byScreen, floor))
        return maxOf(capped, floor)
    }

    /** 第186批：大屏网格有效宽上限（dp）：窄于此宽原样、宽于此宽钳到上限并居中，避免卡片被拉成超长条或列数暴增。 */
    const val MAX_GRID_CONTENT_WIDTH_DP: Int = 840

    /** 大屏内容有效宽：屏幕宽钳到上限（未测量<=0 回退上限本身，调用方按上限决策）；窄屏原样。 */
    fun effectiveWidthDp(screenWidthDp: Int): Int =
        if (screenWidthDp <= 0) MAX_GRID_CONTENT_WIDTH_DP else minOf(screenWidthDp, MAX_GRID_CONTENT_WIDTH_DP)

    /** 有效宽相对屏幕宽是否需居中收窄：有效宽小于屏幕宽时需居中（调用方以 align CenterHorizontally 收窄到有效宽）。 */
    fun needsCentering(screenWidthDp: Int): Boolean =
        screenWidthDp > MAX_GRID_CONTENT_WIDTH_DP

    /** 弹窗内列表最大高（dp）：取期望与屏高 56%（经 dialogMaxHeightDp 钳 30..90 下限 240）更小者，避免小窗矮高溢出。 */
    fun dialogListMaxHeightDp(desiredMaxDp: Int, screenHeightDp: Int): Int =
        dialogMaxHeightDp(desiredMaxDp, screenHeightDp, 56)

    /** 阅读正文行宽上限（dp）：窄屏原样、大屏钳到上限；未测量<=0 回退上限本身（调用方按上限收窄）。 */
    fun readingTextWidthDp(screenWidthDp: Int, maxTextWidthDp: Int): Int {
        val cap = if (maxTextWidthDp <= 0) 720 else maxTextWidthDp
        return if (screenWidthDp <= 0) cap else minOf(screenWidthDp, cap)
    }

    /** 工具栏行是否需要横滑（窄屏）：控件需求宽 > 可用宽时需要横滑。需求<=0 或可用<=0 按可用测量回退不需要。 */
    fun needsHorizontalScroll(requiredWidthDp: Int, availableWidthDp: Int): Boolean {
        if (requiredWidthDp <= 0 || availableWidthDp <= 0) return false
        return requiredWidthDp > availableWidthDp
    }
}
