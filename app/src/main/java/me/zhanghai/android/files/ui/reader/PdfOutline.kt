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
