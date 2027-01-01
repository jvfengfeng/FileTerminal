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

    // 第454批：重复文件组头行口径——组头原同报可释放量与顶部已选可释放同数双显（组级可释放是本组全副本量，
    // 顶部是已选量，用户在未全选时易误读组头量为当前可释放）；此口径组头只报单文件大小与份数，
    // 可释放量只在顶部汇总与确认弹窗各一处承载。
    fun duplicateGroupHeadLine(sizeBytes: Long, count: Int, formatSize: (Long) -> String): String {
        val n = count.coerceAtLeast(0)
        return formatSize(sizeBytes.coerceAtLeast(0L)) + " · " + n + " 个文件"
    }

    // 第454批：清理列表路径行中截纯逻辑——路径行原仅靠单行尾省略，深路径尾部目录与文件名被挤出，
    // 与第427与449批中截保尾口径不一致；复用同算法（56字上限、首尾各保半、中间省略号、过短上限钳至8字），
    // 短路径原样，长路径保住尾部目录与文件名。两页路径行同走此口径。
    fun displayPath454(path: String?, maxChars: Int): String {
        val raw454 = path?.trim().orEmpty()
        if (raw454.isEmpty()) return ""
        val limit454 = maxChars.coerceAtLeast(8)
        if (raw454.length <= limit454) return raw454
        val head454 = (limit454 - 1) / 2
        val tail454 = limit454 - 1 - head454
        return raw454.substring(0, head454) + "…" + raw454.substring(raw454.length - tail454)
    }

    /** 空状态文案：扫描中不显示空状态（调用方控制显隐），已扫描无结果与未扫描分别一句话、不与计数行重复。 */
    fun emptyLine(hasScanned: Boolean, scanning: Boolean): String = when {
        scanning -> ""
        hasScanned -> "没有不小于所选阈值的文件。可换更大阈值或点「扫描」重扫。"
        else -> "点击顶部「扫描」开始。"
    }
}