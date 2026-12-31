package me.zhanghai.android.files.ui.player

// 第376批：选集与连播队列抽屉纯逻辑。当前集指示与行底高亮、浅色面操作钮色收口。
object QueueDrawerUi376 {
    // 当前集行底：半透明主色叠加（非当前行透明）；当前集另有尾标记与强调色，三通道可分。
    fun rowHighlightAlpha376(isCurrent: Boolean): Float = if (isCurrent) 0.14f else 0f
    // 操作钮启用色：浅色对话框面用 onSurface 深字，深色面（播放器黑底等）保持白字由调用方语义传入。
    fun actionTintIsDark376(isLightSurface: Boolean, enabled: Boolean): Boolean = !isLightSurface && enabled
    // 队列行操作钮在 Material 对话框（surface 底）上的可选色：启用用 onSurface、禁用用 onSurfaceVariant。
    fun queueActionUsesOnSurface376(enabled: Boolean): Boolean = enabled
    // 空队列文案：队列为空与单集不可管理分开；调用方在列表区只渲染一处结论，不在标题再报一次空。
    fun emptyLine376(size: Int): String = when {
        size <= 0 -> "队列为空，暂无可管理的视频。"
        size == 1 -> "当前队列只有正在播放的这一集，无法移除或调整顺序。"
        else -> ""
    }
}
