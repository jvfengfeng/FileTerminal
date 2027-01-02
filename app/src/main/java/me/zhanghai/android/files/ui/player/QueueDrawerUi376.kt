package me.zhanghai.android.files.ui.player

import java.util.Locale

// 第376批：选集与连播队列抽屉纯逻辑。当前集指示与行底高亮、浅色面操作钮色收口。
object QueueDrawerUi376 {
    // 当前集行底：半透明主色叠加（非当前行透明）；当前集另有尾标记与强调色，三通道可分。
    fun rowHighlightAlpha376(isCurrent: Boolean): Float = if (isCurrent) 0.14f else 0f
    // 操作钮启用色：浅色对话框面用 onSurface 深字，深色面（播放器黑底等）保持白字由调用方语义传入。
    fun actionTintIsDark376(isLightSurface: Boolean, enabled: Boolean): Boolean = !isLightSurface && enabled
    // 队列行操作钮在 Material 对话框（surface 底）上的可选色：启用用 onSurface、禁用用 onSurfaceVariant。
    fun queueActionUsesOnSurface376(enabled: Boolean): Boolean = enabled
    // 空队列文案：队列为空与单集不可管理分开；调用方在列表区只渲染一处结论，不在标题再报一次空。
    // 第402批：当前行标记按播放与暂停分档（暂停时不再误报正在播放）；非当前行空串不渲染占位。
    fun queueCurrentMarker402(isCurrent: Boolean, isPlaying: Boolean): String = when {
        !isCurrent -> ""
        isPlaying -> "正在播放 ▶"
        else -> "已暂停 ❚❚"
    }
    // 第402批：队列与选集行读屏状态（选中与播放两通道同报，非当前行回未选中三字，与轨道菜单选中态同口径）。
    // 第459批：选集与连播队列行读屏名纯逻辑——视觉行单行省略截长名，读屏以序号加全名保完整；
    // 入参全名为空时只回序号段，长名仅解锁态内存传入不落盘。
    // 第543批：选集/队列行读屏并行通道纯逻辑——行 contentDescription 走 459（序号+全名）、stateDescription 走 402（选中/播放态），
    // 行内 447 时长段只在视觉面尾随、读屏无通道：长队列中同名不同时长集读屏不可分辨。此口径在 459 标签后追加「，时长 <447 段>」（空回 459 本体）；
    // 459 与 402 函数本身不变（旧单测回归），本函数为其上层拼装口径，选集/队列两面同源。
    // 第543批：选集/队列弹窗标题整句读屏纯逻辑——标题「选集（N）/连播队列（N）」为界面层内联拼串，计数与同屏列表同源；只读标题时计数需单独扫列表尾，此口径回同一整句（计数负钳零），视觉标题不变。
    fun queueTitle543(kindLabel: String?, count: Int): String {
        val kind543 = kindLabel?.trim().orEmpty()
        return kind543 + "（" + count.coerceAtLeast(0) + "）"
    }
    fun queueRowContentDescription543(index: Int, fullName: String, durationText: String?): String {
        val base543 = queueRowAccessibilityLabel459(index, fullName)
        val dur543 = durationText?.trim().orEmpty()
        return if (dur543.isEmpty()) base543 else base543 + "，时长 " + dur543
    }
    fun queueRowAccessibilityLabel459(index: Int, fullName: String): String {
        val name459 = fullName.trim()
        return if (name459.isEmpty()) "第 " + (index + 1) + " 集" else "第 " + (index + 1) + " 集：" + name459
    }
    fun queueRowStateDescription402(isCurrent: Boolean, isPlaying: Boolean): String = when {
        !isCurrent -> "未选中"
        isPlaying -> "已选中，正在播放"
        else -> "已选中，已暂停"
    }
    // 空队列文案：队列为空与单集不可管理分开。
    // Batch447 queue row duration suffix pure logic; unknown duration or unsynced queue returns empty so no fake zero is shown.
    fun queueDurationText447(durationMs: Long, queueSynced: Boolean): String {
        val totalSeconds447 = durationMs / 1000L
        val shownMs447 = if (!queueSynced || durationMs <= 0L) 0L else durationMs
        if (shownMs447 <= 0L) return ""
        val hours447 = totalSeconds447 / 3600L
        val minutes447 = (totalSeconds447 % 3600L) / 60L
        val seconds447 = totalSeconds447 % 60L
        return if (hours447 > 0L) String.format(Locale.ROOT, "%d:%02d:%02d", hours447, minutes447, seconds447) else String.format(Locale.ROOT, "%02d:%02d", minutes447, seconds447)
    }
    // Batch447 play mode menu selected state pure logic; matches track and sleep menu wording.
    fun modeMenuState447(selected: Boolean): String = if (selected) "已选中" else "未选中"
    fun modeMenuText447(label: String, selected: Boolean): String = if (selected) label + "  ✓" else label
    // 第522批：队列/选集列表打开时滚动落点纯逻辑——两列表此前无 LazyListState，打开恒从首行起滚，
    // 长队列当前曲在数十集之后须手动狂滑才见；此口径当前下标钳制后即落点（越界就近钳端），空队列回 -1 跳过滚动，
    // 与目录 520 tocVisibleScrollTarget 同钳制口径（无筛选基集时位置即章号）。
    fun queueScrollTarget522(currentIndex: Int, size: Int): Int =
        if (size <= 0) -1 else currentIndex.coerceIn(0, size - 1)
    fun emptyLine376(size: Int): String = when {
        size <= 0 -> "队列为空，暂无可管理的视频。"
        size == 1 -> "当前队列只有正在播放的这一集，无法移除或调整顺序。"
        else -> ""
    }
}
