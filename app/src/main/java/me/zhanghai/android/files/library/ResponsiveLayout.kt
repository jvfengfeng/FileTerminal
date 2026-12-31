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

    /**
     * 第355批：系统栏与挖孔安全区横向留白（dp）：仅横屏且安全区在横向存在（left 或 right 非零）时取较大侧，
     * 供播放器顶栏返回钮与底栏左右两端让位；竖屏（挖孔在顶部短边）或无横向挖孔时回 0。
     * 调用方以 WindowInsets.displayCutout.getSafeInsetLeft/Right 的 dp 值（已钳非负）传入。
     * 例：横屏左挖孔 88 right 0 -> 88；两边 40 与 64 -> 64；竖屏 0 与 0 -> 0；负数按 0。
     */
    fun landscapeSafeInsetDp(isLandscapeWidthGtHeight: Boolean, leftDp: Int, rightDp: Int): Int {
        if (!isLandscapeWidthGtHeight) return 0
        val left = leftDp.coerceAtLeast(0)
        val right = rightDp.coerceAtLeast(0)
        return maxOf(left, right)
    }

    /**
     * 第355批：底部安全区让位（dp）：取系统栏与挖孔底部安全区的较大者并钳非负下限 0，
     * 供播放器底部控制栏让开手势条/三键导航条；未测量或双负回 0。
     * 例：手势条 16 挖孔底 0 -> 16；三键 48 挖孔底 12 -> 48；双 0 -> 0。
     */
    fun bottomSafeInsetDp(systemBarBottomDp: Int, cutoutBottomDp: Int): Int =
        maxOf(systemBarBottomDp.coerceAtLeast(0), cutoutBottomDp.coerceAtLeast(0))

    /**
     * 第356批：快速滚动拇指轨右侧留白（dp）：列表项数达到阈值（默认 20）时拇指轨恒显，
     * 需给右侧预留轨宽（默认 8dp，与 Md2 拇指轨宽同量级）避免行末按钮与轨重叠；
     * 项数不足回 0 不留白（短列表无快速滚动需求，与无索引不占位一致）。
     * 例：项数 19 -> 0；20 -> 8；500 -> 8；负数按 0；轨宽非正按默认 8。
     */
    fun fastScrollThumbInsetDp(itemCount: Int, trackWidthDp: Int): Int {
        if (itemCount < FAST_SCROLL_MIN_ITEMS) return 0
        val track = if (trackWidthDp <= 0) FAST_SCROLL_TRACK_DP else trackWidthDp
        return track
    }

    /** 第356批：快速滚动显形阈值（项数）：不足此数不显拇指轨也不留白。 */
    const val FAST_SCROLL_MIN_ITEMS: Int = 20

    /** 第356批：快速滚动拇指轨宽（dp）：Md2 样式轨宽量级，调用方以此为右侧预留。 */
    const val FAST_SCROLL_TRACK_DP: Int = 8

    /**
     * 第356批：快速滚动气泡文案归一：按名称排序时仅取名称首字大写（已大写原样）用于气泡字母，
     * 空名回退空串不显气泡；非名称排序文案原样（类型扩展名与大小与日期各走自身口径不在此钳）。
     * 例：name 首字 a -> A；Z 开头 -> Z；数字 9 开头 -> 9；空 -> 空；CJK 保持原字。
     * 调用方传原名由本函数以 ROOT 大写，禁止默认区域大写（土耳其 i 类问题）。
     */
    fun popupTextForName(name: String): String {
        if (name.isEmpty()) return ""
        val first = name.substring(0, 1)
        return first.uppercase(java.util.Locale.ROOT)
    }

    /**
     * 第357批：列表底部为悬浮按钮让位（dp）：悬浮钮可见时需预留钮高加底边距再加间隙（默认钮高 56、间隙 16），
     * 不可见回 0 不留白（与无拭指轨不占位同口径）；钮高非正回退默认 56，边距与间隙负数按 0。
     * 例：可见 56 与 16 与 16 -> 88；不可见 -> 0；钮高 0 回退 56 后 88；边距 -4 按 0 后 72。
     */
    fun fabBottomPaddingDp(fabVisible: Boolean, fabHeightDp: Int, fabBottomMarginDp: Int, gapDp: Int): Int {
        if (!fabVisible) return 0
        val height = if (fabHeightDp <= 0) FAB_DEFAULT_HEIGHT_DP else fabHeightDp
        val bottomMargin = if (fabBottomMarginDp < 0) 0 else fabBottomMarginDp
        val gap = if (gapDp < 0) 0 else gapDp
        return height + bottomMargin + gap
    }

    /** 第357批：悬浮钮默认高（dp）：材质标准悬浮钮尺寸与主列表 88dp 底部让位口径一致（56 加 16 加 16）。 */
    const val FAB_DEFAULT_HEIGHT_DP: Int = 56

    /** 第357批：底部栏出现时主列表加速拨盘是否显示：底栏活跃（粘贴或选目录工具栏）时隐藏拨盘避免压住底栏按钮，否则显示。 */
    fun speedDialVisibleWhenBottomBar(bottomBarActive: Boolean): Boolean = !bottomBarActive

    /**
     * 第357批：悬浮钮与底部栏竖向重叠量（dp）：底栏自屏幕底起占高，悬浮钮底边距屏底，
     * 重叠为底栏高减底边距并钳到钮高内；无底栏或底栏不高于底边距回 0。
     * 例：底栏 56 边距 16 钮高 56 -> 40；底栏 0 -> 0；底栏 16 边距 16 -> 0；底栏 200 钳到钮高 56。
     */
    fun fabBottomBarOverlapDp(bottomBarHeightDp: Int, fabHeightDp: Int, fabBottomMarginDp: Int): Int {
        val barHeight = bottomBarHeightDp.coerceAtLeast(0)
        val height = if (fabHeightDp <= 0) FAB_DEFAULT_HEIGHT_DP else fabHeightDp
        val bottomMargin = if (fabBottomMarginDp < 0) 0 else fabBottomMarginDp
        val overlap = barHeight - bottomMargin
        return overlap.coerceIn(0, height)
    }

    /**
     * 第358批：到两端时进度气泡水平内缩（dp）：气泡以拖动拇指中心在滑轨定位，
     * 拇指归 0 时气泡中心在左端、归满时在右端，半气泡宽会溢出屏外被裁；
     * 内缩取半气泡宽与归一化位置乘气泡宽的较小者，气泡宽非正按默认 72（约两位数加内边距）。
     * 例：位置 0 气泡 72 -> 36；位置 0.5 -> 36；位置 1 -> 36；位置 0.25 -> 18；气泡 0 回退 72 后 36；位置越界钳到端。
     */
    fun bubbleInsetDp(fraction: Float, bubbleWidthDp: Int): Int {
        val width = if (bubbleWidthDp <= 0) BUBBLE_DEFAULT_WIDTH_DP else bubbleWidthDp
        val clamped = fraction.coerceIn(0f, 1f)
        val half = width / 2
        // CI #545 修复：左端 fraction=0 时气泡中心贴左端，内缩须为半宽而非 0（原 minOf 公式在左端退化为 0）；其余位置保持原公式
        if (clamped <= 0f) return half
        val halfFromStart = (width.toFloat() * clamped).toInt()
        return minOf(halfFromStart, half)
    }

    /** 第358批：进度气泡默认宽（dp）：页码与时间两位数文案加横向内边距的量级，调用方以此为溢出内缩基准。 */
    const val BUBBLE_DEFAULT_WIDTH_DP: Int = 72

    /**
     * 第358批：拖动时主进度文案是否让位气泡（去重）：拖动中（userSeeking 或页码拖动标志）真值气泡接管时主行省略，
     * 非拖动回显主行；气泡文案为空时主行不让位避免拖动时无时间或无页码可读。
     * 例：拖动且气泡非空 -> 让位；拖动气泡空 -> 不让位；非拖动 -> 不让位。
     */
    fun showMainProgressWhileDragging(isDragging: Boolean, bubbleText: String): Boolean {
        if (!isDragging) return true
        return bubbleText.isBlank()
    }

    /**
     * 第358批：底栏时间行最小宽（dp）：时间行与键位行同排时，窄于此宽时间被挤到省略分辨不清，
     * 应给时间行至少此宽（默认 120，约已播斜杠总长加剩余片段）；时间行宽非正回退默认，钳制下限 40。
     * 例：传入 120 -> 120；传入 60 -> 60；传入 0 -> 120；传入 -5 -> 120；传入 30 钳到 40。
     */
    fun minTimeTextWidthDp(requestedDp: Int): Int {
        val requested = if (requestedDp <= 0) MIN_TIME_TEXT_WIDTH_DP else requestedDp
        return requested.coerceAtLeast(40)
    }

    /** 第358批：底栏时间行默认最小宽（dp）：已播与总长与剩余同行时的量级，调用方以 widthIn 最小宽套用。 */
    const val MIN_TIME_TEXT_WIDTH_DP: Int = 120

    /** 工具栏行是否需要横滑（窄屏）：控件需求宽 > 可用宽时需要横滑。需求<=0 或可用<=0 按可用测量回退不需要。 */
    fun needsHorizontalScroll(requiredWidthDp: Int, availableWidthDp: Int): Boolean {
        if (requiredWidthDp <= 0 || availableWidthDp <= 0) return false
        return requiredWidthDp > availableWidthDp
    }
}
