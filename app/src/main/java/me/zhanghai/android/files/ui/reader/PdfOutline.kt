package me.zhanghai.android.files.ui.reader

/** PDF 大纲（书签树）节点纯数据：与 AndroidPdfViewer 的 PdfDocument.Bookmark 解耦，便于单测。 */
data class OutlineNode(
    val title: String?,
    /** 0 基页索引（与 PDFView.jumpTo 一致），未知时为 -1。 */
    val pageIdx: Int,
    val children: List<OutlineNode> = emptyList()
)

/** 扁平化后的大纲行：标题（已兜底）、层级（0 起）、钳制后的目标页（0 基）。 */
data class OutlineEntry(
    val title: String,
    val depth: Int,
    /** 钳制到 [0, maxPage] 后的 0 基目标页；totalPages<=0 时为 0。 */
    val pageIndex: Int
)

/** PDF 大纲扁平化纯逻辑：深度优先展开、标题兜底「未命名」、页码钳制。 */
object PdfOutline {
    const val UNTITLED = "未命名"

    fun clampPage(pageIdx: Int, totalPages: Int): Int {
        if (totalPages <= 0) return 0
        return pageIdx.coerceIn(0, totalPages - 1)
    }

    // 第372批：目录行是否为当前页纯逻辑（与缩略图 365 批 thumbIsHighlighted365 同口径）——
    // 目录关闭期间翻页后重开时当前条目无任何视觉定位，条目页码已在扁平化时钳到总页内，经此判定只亮当前条目一条。
    fun isCurrent372(entryPageIndex: Int, currentPage: Int): Boolean = entryPageIndex == currentPage

    /** 大纲层级缩进总宽纯逻辑（dp）：基线 8dp 加每级 16dp，封顶 56dp。深层条目此前按深度线性加缩进可把标题挤出框外，封顶后深层同缩进、标题恒留可见宽。 */
    fun indentDp372(depth: Int): Int = (8 + depth.coerceAtLeast(0) * 16).coerceAtMost(56)

    fun currentTitleText397(title: String, isCurrent: Boolean): String = if (isCurrent) "\u25cf " + title else title

    // B430_PAGE_LINE
    fun pageLine430(entryPageIndex: Int, isCurrent: Boolean): String {
        val base430 = "第 " + (entryPageIndex + 1) + " 页"
        return if (isCurrent) base430 + "（当前）" else base430
    }

    // B430_DISPLAY_TITLE
    fun displayTitle430(rawTitle: String?, flattenTitle: String?): String {
        val safeRaw430 = rawTitle?.trim().orEmpty()
        if (safeRaw430.isNotEmpty()) return safeRaw430
        val safeFlat430 = flattenTitle?.trim().orEmpty()
        return safeFlat430.ifEmpty { UNTITLED }
    }

    // 第500批：大纲行列表键纯逻辑——同页同标题同层级可有多个合法条目（如重复章名指向同页），
    // 列表键若不含序号会重复，懒列表按键复用首行其余行无法独立重组。键含行序号与层级页标题，行序变化自然换键。
    fun entryKey500(entry: OutlineEntry, index: Int): String =
        index.coerceAtLeast(0).toString() + ":" + entry.depth + ":" + entry.pageIndex + ":" + entry.title

    fun flatten(tree: List<OutlineNode>?, totalPages: Int): List<OutlineEntry> {
        if (tree.isNullOrEmpty()) return emptyList()
        val out = ArrayList<OutlineEntry>()
        fun walk(nodes: List<OutlineNode>, depth: Int) {
            for (node in nodes) {
                val title = node.title?.trim()?.takeIf { it.isNotEmpty() } ?: UNTITLED
                out.add(OutlineEntry(title, depth, clampPage(node.pageIdx, totalPages)))
                if (node.children.isNotEmpty()) walk(node.children, depth + 1)
            }
        }
        walk(tree, 0)
        return out
    }
}
