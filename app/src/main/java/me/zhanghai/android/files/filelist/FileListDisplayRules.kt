package me.zhanghai.android.files.filelist

/** 文件列表可见项与空状态口径纯逻辑（第 156 批）：工具栏计数、空状态显隐与搜索排序
 *  必须以隐藏文件过滤与搜索筛选之后的实际显示项为准，避免文件夹里全是隐藏文件或
 *  筛选后无项时仍显示非空计数或误报真空。 */
object FileListDisplayRules {

    /** 按隐藏开关过滤后的可见项数：开关开时原量，关时仅非隐藏项；负量钳零。 */
    fun visibleCount(totalCount: Int, hiddenCount: Int, showHidden: Boolean): Int {
        val total = totalCount.coerceAtLeast(0)
        if (showHidden) return total
        val hidden = hiddenCount.coerceIn(0, total)
        return total - hidden
    }

    /** 实际显示项数：筛选后项数钳到可见总数内，防止计数超过可见总数。 */
    fun displayedCount(visibleCount: Int, shownCount: Int): Int {
        val visible = visibleCount.coerceAtLeast(0)
        return shownCount.coerceIn(0, visible)
    }

    /** 空状态是否显示：仅成功加载且实际显示项为空时显示；加载中与失败恒不显示。 */
    fun showEmpty(isSuccess: Boolean, displayedCount: Int): Boolean =
        isSuccess && displayedCount <= 0
}
