package me.zhanghai.android.files.library

/** 第 85 批清理页布局纯逻辑：顶部计数行去重（原 summary 与底部 summaryLine 各报一次已选/可释放）、空状态文案。只拼文案不拷贝数据。 */
object CleanSummaryDedup {

    /** 顶部行（替代原 LargeFileCleaner.summary + " · 共 N 项" 二次拼接）：已选 %d 项 · 可释放 size · 共 total 项；total<=0 只前段。
     *  第二参数为格式化回调（MediaSize.format 口径），避免本文件持有 IO/环境依赖。 */
    fun topLine(selectedCount: Int, selectedBytes: Long, totalCount: Int, formatSize: (Long) -> String): String {
        val n = selectedCount.coerceAtLeast(0)
        val total = totalCount.coerceAtLeast(0)
        val base = "已选 " + n + " 项 · 可释放 " + formatSize(selectedBytes.coerceAtLeast(0L))
        return if (total > 0) base + " · 共 " + total + " 项" else base
    }

    /** 分组区底部行（替代原 TypedCleaner.summaryLine 重复报已选）：只报分组数与总项数，不再重复顶部已选/可释放数字。 */
    fun groupsLine(groupCount: Int, totalCount: Int): String {
        val g = groupCount.coerceAtLeast(0)
        val t = totalCount.coerceAtLeast(0)
        return if (g > 0 && t > 0) "共 " + g + " 组 · " + t + " 项" else if (g > 0) "共 " + g + " 组" else ""
    }

    // 第244批：分组区底部行去总数口径。顶部行已报共 total 项，此底部行原再报分组数加总项数与顶部同数双显；
    // 此行只报分组数（分组行本身各报项数与大小，底部汇总仅类别计数），不另拼总项数。
    fun groupsLineGroupedOnly(groupCount: Int): String {
        val g = groupCount.coerceAtLeast(0)
        return if (g > 0) "共 " + g + " 组" else ""
    }

    /** 空状态文案：扫描中不显示空状态（调用方控制显隐），已扫描无结果与未扫描分别一句话、不与计数行重复。 */
    fun emptyLine(hasScanned: Boolean, scanning: Boolean): String = when {
        scanning -> ""
        hasScanned -> "没有不小于所选阈值的文件。可换更大阈值或点「扫描」重扫。"
        else -> "点击顶部「扫描」开始。"
    }
}